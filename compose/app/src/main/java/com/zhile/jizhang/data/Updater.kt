package com.zhile.jizhang.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 检查更新：从 GitHub Releases 读取最新版本，比对 versionCode，
 * 有新版本就用系统 DownloadManager 下载并通过 FileProvider 调起安装器。
 *
 * 下载线路：GitHub 直连在国内网络常被重置，每次下载前并行测速
 * gh-proxy / ghproxy 等镜像、GitHub API 资产直链和原始直链，挑最快的一条。
 */
object Updater {

    /** GitHub 公开仓库（不含密钥，Anyone 可读 Releases API） */
    private const val OWNER = "xuekele0717"
    private const val REPO = "zhile-jizhang"
    private const val API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    /** 稳定下载线路：Cloudflare R2 公开桶（不依赖 GitHub，国内可直连） */
    private const val R2 = "https://pub-a7ef12e48fc64ccca82b4da2ef957456.r2.dev/"
    private const val R2_LATEST_JSON = R2 + "latest.json"
    /** GitHub Pages 上的静态下载页（jsDelivr 对分支有 12 小时缓存，不可靠，故不用） */
    private const val PAGES = "https://xuekele0717.github.io/zhile-jizhang/"
    private const val PAGES_LATEST_JSON = PAGES + "latest.json"

    sealed interface Result {
        /** 已是最新 */
        data class UpToDate(val current: String) : Result
        /** 有新版本，可下载 */
        data class Available(
            val latestName: String,
            val latestCode: Int,
            /** GitHub 直链（browser_download_url），国内网络常被重置，只作最后兜底 */
            val apkUrl: String,
            /** GitHub API 资产直链（api.github.com/.../assets/{id}），带 Accept 头可下载 */
            val apkApiUrl: String,
            val notes: String,
            val sizeMb: Double,
        ) : Result
        /** 失败（网络 / 解析 / 无 release） */
        data class Failed(val message: String) : Result
    }

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** 当前 App 的 versionCode / versionName */
    fun currentVersionCode(ctx: Context): Int = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode.toInt()
    } catch (e: Exception) {
        0
    }

    fun currentVersionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    /**
     * 异步检查更新。回调在主线程。
     * 不要在 IO 线程直接跑网络，避免 StrictMode / ANR。
     */
    fun check(ctx: Context, callback: (Result) -> Unit) {
        val app = ctx.applicationContext
        io.execute {
            val r = try {
                fetch(app)
            } catch (e: Exception) {
                Result.Failed(
                    when {
                        e is java.net.UnknownHostException -> "无法连接，请检查网络"
                        e is java.net.SocketTimeoutException -> "连接超时，请稍后重试"
                        else -> e.message ?: "检查失败"
                    }
                )
            }
            main.post { callback(r) }
        }
    }

    /** 读 R2 / GitHub Pages 上的 latest.json（稳定线路，不受 GitHub 限流影响）；读不到返回 null 走 GitHub 兜底 */
    private fun jsonResult(ctx: Context, jsonUrl: String): Result? {
        val conn = (URL(jsonUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Zhile-App")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (conn.responseCode != 200) return null
            val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val code = j.optInt("versionCode", 0)
            if (code <= 0) return null
            val cur = currentVersionCode(ctx)
            if (code <= cur) return Result.UpToDate(currentVersionName(ctx))
            val name = j.optString("versionName", "?").ifBlank { "?" }
            val apk = j.optString("apk", "").ifBlank { "zhile-latest.apk" }
            val baseUrl = jsonUrl.substring(0, jsonUrl.lastIndexOf('/') + 1)
            return Result.Available(
                latestName = name,
                latestCode = code,
                apkUrl = baseUrl + apk,
                apkApiUrl = "",
                notes = j.optString("notes", "").ifBlank { "优化与修复" },
                sizeMb = j.optDouble("sizeMb", 0.0),
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Releases API 的候选线路：GitHub 直连 + 国内可达的镜像，逐个尝试 */
    private val apiCandidates = listOf(
        API,
        "https://gh-proxy.com/$API",
        "https://ghproxy.net/$API",
    )

    private fun fetch(ctx: Context): Result {
        for (url in listOf(R2_LATEST_JSON, PAGES_LATEST_JSON)) {
            try {
                jsonResult(ctx, url)?.let { return it }
            } catch (_: Exception) {
            }
        }
        var lastErr: Exception? = null
        var json: JSONObject? = null
        var lastCode = 0
        for (url in apiCandidates) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Zhile-App")
            }
            try {
                val code = conn.responseCode
                lastCode = code
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    json = JSONObject(body)
                    break
                }
                if (code == 404) return Result.Failed("仓库还没有发布任何版本")
            } catch (e: Exception) {
                lastErr = e
            } finally {
                conn.disconnect()
            }
        }
        val j = json ?: throw (lastErr ?: java.io.IOException("服务器返回 $lastCode"))
        try {
            val json = j

            // Release 的 tag 形如 v3.4；versionCode 取 tag 里数字部分，
            // 或者从 asset 名 wuji-3.4-b7.apk 的 bN 解析。
            val tag = json.optString("tag_name", "").trimStart('v', 'V')
            val body2 = json.optString("body", "").ifBlank { "优化与修复" }

            val assets = json.optJSONArray("assets")
            if (assets == null || assets.length() == 0) return Result.Failed("该版本没有附带安装包")

            var apkUrl = ""
            var apkApiUrl = ""
            var apkName = ""
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val n = a.optString("name", "")
                if (n.endsWith(".apk")) {
                    apkUrl = a.optString("browser_download_url", "")
                    apkApiUrl = a.optString("url", "")
                    apkName = n
                    apkSize = a.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isEmpty()) return Result.Failed("该版本没有 .apk 文件")

            val latestCode = parseVersionCode(apkName, tag)
            val cur = currentVersionCode(ctx)

            return if (latestCode > cur) {
                Result.Available(
                    latestName = tag.ifBlank { "?" },
                    latestCode = latestCode,
                    apkUrl = apkUrl,
                    apkApiUrl = apkApiUrl,
                    notes = body2,
                    sizeMb = apkSize / 1048576.0,
                )
            } else {
                Result.UpToDate(currentVersionName(ctx))
            }
        } finally {
        }
    }

    /**
     * 解析 versionCode：优先 asset 名里的 bN（如 wuji-3.4-b7.apk 的 7），
     * 没有就用 tag 的 major*10000+minor*100+patch 兜底。
     */
    private fun parseVersionCode(apkName: String, tag: String): Int {
        Regex("""-b(\d+)\.apk$""").find(apkName)?.let {
            return it.groupValues[1].toIntOrNull() ?: 0
        }
        val nums = Regex("""\d+""").findAll(tag).map { it.value.toIntOrNull() ?: 0 }.toList()
        return when (nums.size) {
            0 -> 0
            1 -> nums[0] * 10000
            2 -> nums[0] * 10000 + nums[1] * 100
            else -> nums[0] * 10000 + nums[1] * 100 + nums[2]
        }
    }

    /**
     * 异步测速并挑最快的线路（GitHub 直链在国内常被重置），再用系统 DownloadManager 下载，
     * 下载完自动调起安装器。[onStart] 在主线程回调：true=已开始下载。
     * [onFail] 在全部线路都失败时回到主线程，方便界面给出持久提示（Toast 在部分 ROM 上不可靠）。
     */
    fun download(
        ctx: Context,
        avail: Result.Available,
        fileName: String,
        onStart: (Boolean) -> Unit = {},
        onFail: (String) -> Unit = { msg ->
            Toast.makeText(ctx.applicationContext, msg, Toast.LENGTH_LONG).show()
        },
    ) {
        val app = ctx.applicationContext
        io.execute {
            val candidates = downloadCandidates(avail)
            val first = pickDownloadUrl(avail)
            val startAt = if (first == null) 0 else candidates.indexOf(first).coerceAtLeast(0)
            val queue = candidates.drop(startAt).ifEmpty { candidates }
            val started = if (queue.isNotEmpty()) enqueue(app, queue, fileName, onFail) else -1L
            main.post { onStart(started > 0) }
        }
    }

    /** 所有可尝试的下载线路，按「镜像优先、GitHub 直链兜底」排序。 */
    private fun downloadCandidates(avail: Result.Available): List<Pair<String, String?>> {
        if (avail.apkUrl.startsWith(R2) || avail.apkUrl.startsWith(PAGES)) {
            val out = ArrayList<Pair<String, String?>>()
            val ver = "zhile-${avail.latestName}-b${avail.latestCode}.apk"
            out.add(R2 + "zhile-latest.apk" to null) // R2 最新包（稳定线路）
            out.add(R2 + ver to null) // R2 版本包
            out.add(PAGES + "zhile-latest.apk" to null) // GitHub Pages 兜底
            val gh = "https://github.com/$OWNER/$REPO/releases/download/v${avail.latestName}/$ver"
            out.add("https://gh-proxy.com/$gh" to null)
            out.add("https://ghproxy.net/$gh" to null)
            out.add(gh to null)
            return out.distinctBy { it.first }
        }
        val raw = avail.apkUrl.removePrefix("https://").removePrefix("http://")
        val out = ArrayList<Pair<String, String?>>()
        out.add("https://gh-proxy.com/https://$raw" to null)
        out.add("https://ghproxy.net/https://$raw" to null)
        out.add("https://ghfast.top/https://$raw" to null)
        out.add("https://ghproxy.cc/https://$raw" to null)
        out.add("https://mirror.ghproxy.com/https://$raw" to null)
        out.add("https://gh.llkk.cc/https://$raw" to null)
        out.add("https://github.moeyy.xyz/https://$raw" to null)
        if (avail.apkApiUrl.isNotBlank()) out.add(avail.apkApiUrl to "application/octet-stream")
        out.add(avail.apkUrl to null)
        return out.distinctBy { it.first }
    }

    /**
     * 并行测速：每个候选线路读一小段数据（最多 128KB / 2.5 秒）算出速度，
     * 选最快的一条；都失败返回 null。测试窗口约 3.4 秒，不会让下载启动等太久。
     */
    private fun pickDownloadUrl(avail: Result.Available): Pair<String, String?>? {
        val candidates = downloadCandidates(avail)

        val scores = java.util.concurrent.ConcurrentHashMap<Int, Long>()
        candidates.forEachIndexed { i, (url, accept) ->
            Thread({
                val speed = measureSpeed(url, accept)
                if (speed > 0) scores[i] = speed
            }, "zhile-speed-$i").apply {
                isDaemon = true
                start()
            }
        }

        // 等第一条线路测完（最多 3.2 秒），再给 200ms 让其他快线路也报上来
        val deadline = System.currentTimeMillis() + 3200
        while (scores.isEmpty() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(60)
            } catch (_: InterruptedException) {
                break
            }
        }
        if (scores.isNotEmpty()) {
            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {
            }
        }
        val best = scores.entries.maxByOrNull { it.value }?.key ?: return null
        return candidates[best]
    }

    /** 读最多约 128KB 测下载速度（字节/秒）；连不上或没数据返回 0 */
    private fun measureSpeed(url: String, accept: String?): Long {
        val maxBytes = 128 * 1024
        val maxMs = 2500L
        var conn: HttpURLConnection? = null
        try {
            val ts = System.currentTimeMillis()
            conn = (URL("$url${if (url.contains("?")) "&" else "?"}ts=$ts").openConnection() as HttpURLConnection).apply {
                // 部分镜像不支持 Range 且限流：先不带 Range，被拒再带 Range 试
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Zhile-App")
                if (accept != null) setRequestProperty("Accept", accept)
            }
            if (conn.responseCode !in 200..299) return 0
            val buf = ByteArray(16 * 1024)
            var total = 0
            val t0 = System.nanoTime()
            conn.inputStream.use { stream ->
                while (total < maxBytes && (System.nanoTime() - t0) / 1_000_000 < maxMs) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    total += n
                }
            }
            val ms = ((System.nanoTime() - t0) / 1_000_000).coerceAtLeast(1)
            return if (total >= 4 * 1024) total.toLong() * 1000 / ms else 0
        } catch (e: Exception) {
            return 0
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun enqueue(
        ctx: Context,
        candidates: List<Pair<String, String?>>,
        fileName: String,
        onFail: (String) -> Unit,
    ): Long {
        return try {
            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            // 每次都删掉旧文件，否则 DownloadManager 会存成 xxx-1.apk
            val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "")
            dir.listFiles()?.forEach { it.delete() }

            val done = AtomicBoolean(false)
            var currentId = -1L
            var attempt = 0

            fun startAttempt(i: Int): Long {
                val (rawUrl, accept) = candidates[i]
                // 加时间戳参数：绕过 DownloadManager 缓存的旧失败结果（镜像会忽略未知参数）
                val url = "$rawUrl${if (rawUrl.contains("?")) "&" else "?"}ts=${System.currentTimeMillis()}"
                return DownloadManager.Request(Uri.parse(url))
                    .setTitle(fileName)
                    .setDescription("正在下载新版本")
                    .setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                    .setDestinationInExternalFilesDir(
                        ctx, Environment.DIRECTORY_DOWNLOADS, fileName
                    )
                    .setMimeType("application/vnd.android.package-archive")
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                    .let { req ->
                        if (accept != null) req.addRequestHeader("Accept", accept)
                        req
                    }
                    .let { dm.enqueue(it) }
            }

            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    if (done.get()) return
                    if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != currentId) return
                    val f = File(
                        c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        fileName
                    )
                    var ok = false
                    try {
                        dm.query(DownloadManager.Query().setFilterById(currentId))?.use { cur ->
                            if (cur.moveToFirst()) {
                                val i = cur.getColumnIndex(DownloadManager.COLUMN_STATUS)
                                ok = i >= 0 && cur.getInt(i) == DownloadManager.STATUS_SUCCESSFUL
                            }
                        }
                    } catch (_: Exception) {
                    }
                    if (ok && f.exists()) {
                        done.set(true)
                        try {
                            c.unregisterReceiver(this)
                        } catch (_: Exception) {
                        }
                        install(c, f)
                    } else {
                        attempt++
                        if (attempt < candidates.size) {
                            try {
                                dm.remove(currentId)
                            } catch (_: Exception) {
                            }
                            f.delete()
                            currentId = startAttempt(attempt)
                        } else {
                            done.set(true)
                            try {
                                c.unregisterReceiver(this)
                            } catch (_: Exception) {
                            }
                            main.post { onFail("下载失败，请检查网络后重试") }
                        }
                    }
                }
            }

            ctx.registerReceiver(
                r,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                Context.RECEIVER_EXPORTED
            )
            currentId
        } catch (e: Exception) {
            -1
        }
    }

    /** 用 FileProvider 把文件交给系统安装器（Android 7+ 不允许直接 file:// ） */
    fun install(ctx: Context, apk: File) {
        try {
            val uri = FileProvider.getUriForFile(
                ctx, "${ctx.packageName}.fileprovider", apk
            )
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
        } catch (e: Exception) {
            // 兜底：直接用系统意图打开下载好的文件
            try {
                val i = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(
                        Uri.parse("content://downloads/all_downloads/" + 0),
                        "application/vnd.android.package-archive"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
            } catch (_: Exception) {
            }
        }
    }
}
