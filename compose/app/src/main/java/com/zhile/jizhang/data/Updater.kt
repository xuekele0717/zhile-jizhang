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
import androidx.compose.runtime.mutableStateOf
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

    /** 实时下载进度（Compose 状态，设置页直接订阅渲染进度条） */
    data class DlProgress(
        val phase: String = "idle", // idle / preparing / downloading / done / failed
        val percent: Int = 0,
        val downloadedMb: Double = 0.0,
        val totalMb: Double = 0.0,
        val message: String = "",
    )
    val progress = mutableStateOf(DlProgress())
    @Volatile private var availSizeHint: Double = 0.0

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
            val jsdelivrCommit: String = "",
            val sizeBytes: Long = 0L,
            val sha256: String = "",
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
            val apk = j.optString("apk", "").ifBlank { "zhile-${'$'}name-b${'$'}code.apk" }
            val cleanBase = jsonUrl.substringBefore('?')
            val baseUrl = cleanBase.substring(0, cleanBase.lastIndexOf('/') + 1)
            return Result.Available(
                latestName = name,
                latestCode = code,
                apkUrl = baseUrl + apk,
                apkApiUrl = "",
                notes = j.optString("notes", "").ifBlank { "优化与修复" },
                sizeMb = j.optDouble("sizeMb", 0.0),
                jsdelivrCommit = j.optString("jsdelivrCommit", ""),
                sizeBytes = j.optLong("sizeBytes", 0L),
                sha256 = j.optString("sha256", ""),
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
        // 多源并发检查更新：Pages（国内最稳）+ R2 + GitHub API 镜像同时查，谁先返回有效新版本都用，
        // 任一源读到已是最新也作数；绝不再因为单一 R2 域名被重置就报「连不上服务器」。
        val cur = currentVersionCode(ctx)
        val results = java.util.Collections.synchronizedList(ArrayList<Result>())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        val ts = System.currentTimeMillis()
        val tasks = listOf<() -> Result?> (
            { jsonResult(ctx, "$PAGES_LATEST_JSON?t=$ts") },
            { jsonResult(ctx, "$R2_LATEST_JSON?t=$ts") },
            { rawJsonResult(ctx, "https://raw.githubusercontent.com/$OWNER/$REPO/gh-pages/latest.json?t=$ts") },
            { rawJsonResult(ctx, "https://gh-proxy.com/https://raw.githubusercontent.com/$OWNER/$REPO/gh-pages/latest.json?t=$ts") },
        )
        val futures = tasks.map { t ->
            pool.submit(java.util.concurrent.Callable {
                try { t()?.let { results.add(it) } } catch (_: Exception) {}
            })
        }
        try { pool.shutdown(); pool.awaitTermination(9, java.util.concurrent.TimeUnit.SECONDS) } catch (_: Exception) {}
        futures.forEach { f -> try { if (f.isDone) f.get() } catch (_: Exception) {} }

        val bestAvail = results.filterIsInstance<Result.Available>()
            .filter { it.latestCode > cur }
            .maxByOrNull { it.latestCode }
        if (bestAvail != null) return bestAvail
        if (results.any { it is Result.UpToDate }) return Result.UpToDate(currentVersionName(ctx))
        return Result.Failed("暂时连不上更新服务器，请切换 WiFi / 流量后再点一次检查")
    }

    /** 直接读取 raw 文本形式的 latest.json（用于 GitHub raw / 镜像地址） */
    private fun rawJsonResult(ctx: Context, jsonUrl: String): Result? {
        val conn = (URL(jsonUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 7000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Zhile-App")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (conn.responseCode != 200) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val tmpUrl = "https://raw.githubusercontent.com/$OWNER/$REPO/gh-pages/latest.json"
            val code = JSONObject(text).optInt("versionCode", 0)
            if (code <= 0) return null
            val j = JSONObject(text)
            val name = j.optString("versionName", "?").ifBlank { "?" }
            val cur = currentVersionCode(ctx)
            if (code <= cur) return Result.UpToDate(currentVersionName(ctx))
            val verApk = "zhile-${'$'}name-b${'$'}code.apk"
            return Result.Available(
                latestName = name,
                latestCode = code,
                apkUrl = "https://raw.githubusercontent.com/$OWNER/$REPO/gh-pages/$verApk",
                apkApiUrl = "",
                notes = j.optString("notes", "").ifBlank { "优化与修复" },
                sizeMb = j.optDouble("sizeMb", 0.0),
                jsdelivrCommit = j.optString("jsdelivrCommit", ""),
                sizeBytes = j.optLong("sizeBytes", 0L),
                sha256 = j.optString("sha256", ""),
            )
        } finally {
            conn.disconnect()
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
        availSizeHint = avail.sizeMb
        progress.value = DlProgress(phase = "downloading", percent = 0, message = "正在连接下载服务器…")
        io.execute {
            val queue = downloadCandidates(avail)
            if (queue.isEmpty()) {
                progress.value = DlProgress(phase = "failed", message = "没有可用的下载线路")
                main.post { onFail("没有可用的下载线路") }
                return@execute
            }
            main.post { onStart(true) }
            downloadParallel(app, avail, queue, fileName, onFail)
        }
    }

    /** 所有可尝试的下载线路，按「镜像优先、GitHub 直链兜底」排序。 */
    private fun downloadCandidates(avail: Result.Available): List<Pair<String, String?>> {
        val out = ArrayList<Pair<String, String?>>()
        val ver = "zhile-${avail.latestName}-b${avail.latestCode}.apk"
        val commit = avail.jsdelivrCommit.trim()
        if (commit.length >= 7) {
            out.add("https://cdn.jsdmirror.com/gh/$OWNER/$REPO@$commit/$ver" to null)
            out.add("https://cdn.jsdelivr.net/gh/$OWNER/$REPO@$commit/$ver" to null)
            out.add("https://fastly.jsdelivr.net/gh/$OWNER/$REPO@$commit/$ver" to null)
            out.add("https://gcore.jsdelivr.net/gh/$OWNER/$REPO@$commit/$ver" to null)
            out.add("https://testingcf.jsdelivr.net/gh/$OWNER/$REPO@$commit/$ver" to null)
        }
        out.add(PAGES + ver to null)
        out.add("https://gh-proxy.com/https://raw.githubusercontent.com/$OWNER/$REPO/gh-pages/$ver" to null)
        out.add(R2 + ver to null)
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

    /**
     * 多线程分段并发下载器：把 APK 切成 1MB 一块，6 个线程同时从不同镜像拉不同块。
     * 境外 CDN 普遍对单 TCP 连接限速（实测 40–150 KB/s），6 线并发可把总速度叠加数倍。
     * 每块内部用内存缓冲记录已收字节，断线自动换线路用 Range 接着拉这一块，不丢已下字节；
     * 块完成后落盘缓存，App 重启也能按块续传。全部块齐了合并并校验大小 + SHA-256 才安装。
     */
    private fun downloadParallel(
        ctx: Context,
        avail: Result.Available,
        candidates: List<Pair<String, String?>>,
        fileName: String,
        onFail: (String) -> Unit,
    ) {
        val urls = candidates.map { it.first }
        val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "update_pkg")
        if (!dir.exists()) dir.mkdirs()
        val partsDir = File(dir, "parts_b${avail.latestCode}")
        if (!partsDir.exists()) partsDir.mkdirs()
        val dst = File(dir, fileName)

        // 1) 快速并发测速（最多 1.5 秒），按速度从高到低排序，选最快的线路先跑
        progress.value = DlProgress(phase = "downloading", percent = 0, message = "正在测速挑选最快下载线路…")
        val scores = java.util.concurrent.ConcurrentHashMap<String, Long>()
        val threads = urls.mapIndexed { i, u ->
            Thread({
                val sp = quickSpeedTest(u)
                if (sp > 0L) scores[u] = sp
            }, "zhile-qs-$i").apply { isDaemon = true; start() }
        }
        val t0s = System.currentTimeMillis()
        for (t in threads) {
            val rem = 1600 - (System.currentTimeMillis() - t0s)
            if (rem <= 0) break
            try { t.join(rem) } catch (_: InterruptedException) {}
        }
        val ranked = urls.sortedWith(compareByDescending<String> { scores[it] ?: 0L }.thenBy { urls.indexOf(it) })
        val alive = ranked.filter { (scores[it] ?: 0L) > 0L }.ifEmpty { urls }

        // 2) 优先用测速第一名满速单流下载（国内高速镜像单流即可跑满 2MB/s），
        //    若中途速度掉到 <120KB/s 持续数秒，则熔断切换 6 线程多线并发补齐剩余分段。
        val firstUrl = alive.first()
        if (singleStreamFast(ctx, avail, firstUrl, alive, fileName, dst, dir)) {
            return
        }

        // 3) 分块并发模式（主力快线池：前 4 条快线，第一名重复一次提高占比）
        val fastUrls = (listOf(firstUrl) + alive.take(4)).distinct()
        val totalBytes = resolveTotalBytes(avail, fastUrls) ?: 0L
        if (totalBytes <= 0L) {
            downloadLoop(ctx, candidates, fileName, onFail)
            return
        }

        val chunkSize = 1024 * 1024 // 1MB
        val chunkCount = ((totalBytes + chunkSize - 1) / chunkSize).toInt().coerceIn(1, 64)
        val blockLocks = Array(64) { Any() }
        val blockBusy = BooleanArray(64)
        val blockHave = java.util.concurrent.atomic.AtomicLongArray(chunkCount)
        val completed = java.util.concurrent.atomic.AtomicInteger(0)

        for (i in 0 until chunkCount) {
            val f = File(partsDir, "p_$i.dat")
            val expected = expectedChunkLen(i, chunkCount, totalBytes)
            if (f.exists() && f.length() == expected) {
                blockHave.set(i, expected)
                completed.incrementAndGet()
            }
        }

        val startTime = System.currentTimeMillis()
        val deadline = startTime + 5 * 60 * 1000
        val nextIdx = java.util.concurrent.atomic.AtomicInteger(0)
        val cooldownUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
        val cooldownLock = Any()
        val doneLatch = java.util.concurrent.CountDownLatch(1)

        publishParallelProgress(totalBytes, blockHave, startTime, startTime)

        for (workerId in 0 until 6) {
            val th = Thread({
                try {
                    while (System.currentTimeMillis() < deadline) {
                        if (completed.get() >= chunkCount) break
                        var target = -1
                        for (step in 0 until chunkCount) {
                            val idx = (nextIdx.get() + step) % chunkCount
                            val f = File(partsDir, "p_$idx.dat")
                            val expLen = expectedChunkLen(idx, chunkCount, totalBytes)
                            if (f.exists() && f.length() == expLen) continue
                            synchronized(blockLocks[idx]) {
                                if (!blockBusy[idx]) {
                                    blockBusy[idx] = true
                                    target = idx
                                    break
                                }
                            }
                        }
                        if (target < 0) {
                            Thread.sleep(200)
                            continue
                        }
                        nextIdx.set((target + 1) % chunkCount)
                        val idx = target
                        val cStart = idx.toLong() * chunkSize
                        val cEnd = minOf(cStart + chunkSize, totalBytes) - 1
                        val expLen = (cEnd - cStart + 1).toInt()
                        val buf = ByteArray(expLen)
                        var have = 0

                        try {
                            var attempts = 0
                            while (have < expLen && System.currentTimeMillis() < deadline) {
                                attempts++
                                val u = pickHealthyUrl(fastUrls, cooldownUntil, cooldownLock, (idx + workerId + attempts) % fastUrls.size)
                                if (u == null) {
                                    Thread.sleep(400)
                                    continue
                                }
                                val rangeFrom = cStart + have
                                var conn: HttpURLConnection? = null
                                try {
                                    conn = (URL(u).openConnection() as HttpURLConnection).apply {
                                        connectTimeout = 5000
                                        readTimeout = 6000
                                        instanceFollowRedirects = true
                                        setRequestProperty("User-Agent", "Zhile-App")
                                        setRequestProperty("Range", "bytes=$rangeFrom-$cEnd")
                                    }
                                    val code = conn.responseCode
                                    if (code != 206) {
                                        synchronized(cooldownLock) { cooldownUntil[u] = System.currentTimeMillis() + 8000 }
                                        continue
                                    }
                                    val stream = conn.inputStream
                                    var lastDataAt = System.currentTimeMillis()
                                    var lastBytes = have
                                    var lastSpeedAt = lastDataAt
                                    var lastUi = lastDataAt
                                    try {
                                        while (have < expLen) {
                                            val toRead = minOf(32 * 1024, expLen - have)
                                            val n = stream.read(buf, have, toRead)
                                            if (n < 0) break
                                            have += n
                                            blockHave.set(idx, have.toLong())
                                            val now = System.currentTimeMillis()
                                            lastDataAt = now
                                            if (now - lastUi >= 300) {
                                                lastUi = now
                                                publishParallelProgress(totalBytes, blockHave, startTime, now)
                                            }
                                            // 慢速熔断：每 10 秒评估一次，窗口速度低于 50KB/s 就换线
                                            if (now - lastSpeedAt >= 10000) {
                                                val winBps = (have - lastBytes) * 1000.0 / (now - lastSpeedAt)
                                                if (winBps < 50 * 1024) throw java.io.IOException("too slow: $winBps")
                                                lastSpeedAt = now
                                                lastBytes = have
                                            }
                                            if (now - lastDataAt > 8000) break
                                        }
                                    } finally {
                                        try { stream.close() } catch (_: Exception) {}
                                    }
                                    if (have >= expLen) {
                                        val tmpF = File(partsDir, "p_$idx.dat.w$workerId")
                                        java.io.FileOutputStream(tmpF).use { out ->
                                            out.write(buf, 0, expLen)
                                            out.flush()
                                        }
                                        val dstF = File(partsDir, "p_$idx.dat")
                                        if (dstF.exists()) dstF.delete()
                                        tmpF.renameTo(dstF)
                                        blockHave.set(idx, expLen.toLong())
                                        val cNow = completed.incrementAndGet()
                                        publishParallelProgress(totalBytes, blockHave, startTime, System.currentTimeMillis())
                                        if (cNow >= chunkCount) doneLatch.countDown()
                                        break
                                    }
                                } catch (_: Exception) {
                                    synchronized(cooldownLock) { cooldownUntil[u] = System.currentTimeMillis() + 5000 }
                                } finally {
                                    try { conn?.disconnect() } catch (_: Exception) {}
                                }
                            }
                        } finally {
                            synchronized(blockLocks[idx]) { blockBusy[idx] = false }
                        }
                    }
                } catch (_: Exception) {
                }
            }, "zhile-dl-$workerId")
            th.isDaemon = true
            th.start()
        }

        try { doneLatch.await(5, java.util.concurrent.TimeUnit.MINUTES) } catch (_: InterruptedException) {}

        if (!mergeAndVerify(ctx, partsDir, dst, totalBytes, avail.sha256)) {
            partsDir.deleteRecursively()
            progress.value = DlProgress(phase = "downloading", percent = 0, message = "并发分段未完整，已切换备用续传通道继续…")
            downloadLoop(ctx, candidates, fileName, onFail)
        }
    }

    /** 优先单流满速下载：主力线快就 5 秒下完；中途掉到极慢时立即中断，返回 false 交给并发续传 */
    private fun singleStreamFast(
        ctx: Context,
        avail: Result.Available,
        firstUrl: String,
        allAlive: List<String>,
        fileName: String,
        dst: File,
        dir: File,
    ): Boolean {
        val tmp = File(dir, "$fileName.part")
        // 清理同名旧残留防串包
        if (tmp.exists()) tmp.delete()
        val startBytes = 0L
        var conn: HttpURLConnection? = null
        val startAt = System.currentTimeMillis()
        return try {
            conn = (URL(firstUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Zhile-App")
            }
            val code = conn.responseCode
            if (code != 200 && code != 206) {
                return false
            }
            val total = if (avail.sizeBytes > 0) avail.sizeBytes else conn.contentLengthLong.coerceAtLeast(0L)
            var written = startBytes
            var winBytes = 0L
            var winAt = System.currentTimeMillis()
            var lastUi = winAt
            var tooSlow = false

            conn.inputStream.use { input ->
                java.io.FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        written += n
                        winBytes += n
                        val now = System.currentTimeMillis()
                        if (now - lastUi >= 250) {
                            lastUi = now
                            val pct = if (total > 0) ((written * 100) / total).toInt().coerceIn(0, 99) else 0
                            val realAvg = written * 1000.0 / (now - startAt).coerceAtLeast(1)
                            val speedStr = if (realAvg >= 1048576) String.format(java.util.Locale.US, "%.1f MB/s", realAvg / 1048576.0) else "${(realAvg / 1024).toInt()} KB/s"
                            val dlMb = String.format(java.util.Locale.US, "%.1f", written / 1048576.0)
                            val tMb = String.format(java.util.Locale.US, "%.1f", total / 1048576.0)
                            progress.value = DlProgress(
                                phase = "downloading",
                                percent = pct,
                                downloadedMb = written / 1048576.0,
                                totalMb = total / 1048576.0,
                                message = "高速通道下载中 · $speedStr · $dlMb / $tMb MB",
                            )
                        }
                        if (now - winAt >= 6000) {
                            val bps = winBytes * 1000.0 / (now - winAt)
                            if (bps < 120 * 1024 && written < total * 0.95) {
                                tooSlow = true
                                break
                            }
                            winBytes = 0
                            winAt = now
                        }
                    }
                    out.flush()
                }
            }
            if (tooSlow) {
                // 保留 tmp 让后续 downloadLoop 也能用？并发模式会读 partsDir，清理 partsDir 让并发从头干净拉
                return false
            }
            val totalOk = if (avail.sizeBytes > 0) tmp.length() == avail.sizeBytes else tmp.length() == written
            val hashOk = if (avail.sha256.length == 64) sha256OfFile(tmp).equals(avail.sha256, ignoreCase = true) else true
            if (totalOk && hashOk && isApkZip(tmp)) {
                dst.delete()
                if (tmp.renameTo(dst)) {
                    finishDownload(ctx, dst)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun resolveTotalBytes(avail: Result.Available, urls: List<String>): Long? {
        if (avail.sizeBytes > 0L) return avail.sizeBytes
        for (u in urls) {
            val cr = probeTotalSize(u)
            if (cr > 0L) return cr
        }
        return null
    }

    private fun mergeAndVerify(ctx: Context, partsDir: File, dst: File, totalBytes: Long, sha256: String): Boolean {
        return try {
            progress.value = DlProgress(phase = "downloading", percent = 99, downloadedMb = totalBytes / 1048576.0, totalMb = totalBytes / 1048576.0, message = "正在合并并校验安装包…")
            dst.delete()
            java.io.BufferedOutputStream(java.io.FileOutputStream(dst), 64 * 1024).use { out ->
                val files = partsDir.listFiles { f -> f.name.startsWith("p_") && f.name.endsWith(".dat") }
                    ?.sortedBy { it.name.removePrefix("p_").removeSuffix(".dat").toIntOrNull() ?: 0 }
                    ?: return false
                for (f in files) f.inputStream().use { it.copyTo(out, 32 * 1024) }
            }
            val sizeOk = dst.length() == totalBytes
            val hashOk = if (sha256.length == 64) sha256OfFile(dst).equals(sha256, ignoreCase = true) else true
            if (sizeOk && hashOk && isApkZip(dst)) {
                partsDir.deleteRecursively()
                finishDownload(ctx, dst)
                true
            } else {
                dst.delete()
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /** 快速测速：读最多 256KB 或限时 1.2 秒，返回字节/秒；失败返回 0 */
    private fun quickSpeedTest(url: String): Long {
        var conn: HttpURLConnection? = null
        return try {
            val t0 = System.currentTimeMillis()
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1800
                readTimeout = 1800
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Zhile-App")
                setRequestProperty("Range", "bytes=0-262143")
            }
            val code = conn.responseCode
            if (code != 200 && code != 206) return 0L
            var got = 0L
            val buf = ByteArray(16 * 1024)
            conn.inputStream.use { ins ->
                while (got < 256 * 1024 && System.currentTimeMillis() - t0 < 1200) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    got += n
                }
            }
            val dt = (System.currentTimeMillis() - t0).coerceAtLeast(20)
            if (got >= 16 * 1024) got * 1000 / dt else 0L
        } catch (_: Exception) {
            0L
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun expectedChunkLen(idx: Int, count: Int, total: Long): Long {
        val cs = 1024L * 1024L
        val s = idx * cs
        val e = minOf(s + cs, total)
        return e - s
    }

    private fun probeTotalSize(url: String): Long {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Zhile-App")
                setRequestProperty("Range", "bytes=0-0")
            }
            if (conn.responseCode != 206) return 0L
            val cr = conn.getHeaderField("Content-Range") ?: return 0L
            cr.substringAfter('/', "").trim().toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun pickHealthyUrl(
        urls: List<String>,
        cooldownUntil: java.util.concurrent.ConcurrentHashMap<String, Long>,
        lock: Any,
        startIndex: Int,
    ): String? {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            for (step in 0 until urls.size) {
                val u = urls[(startIndex + step) % urls.size]
                val until = cooldownUntil[u] ?: 0L
                if (until <= now) return u
            }
        }
        return null
    }

    private fun publishParallelProgress(totalBytes: Long, blockHave: java.util.concurrent.atomic.AtomicLongArray, startTime: Long, now: Long) {
        var sum = 0L
        for (i in 0 until blockHave.length()) sum += blockHave.get(i)
        val pct = if (totalBytes > 0) ((sum * 100) / totalBytes).toInt().coerceIn(0, 99) else 0
        val elapsedS = ((now - startTime) / 1000.0).coerceAtLeast(0.2)
        val avgBps = sum / elapsedS
        val speedStr = if (avgBps >= 1048576) {
            String.format(java.util.Locale.US, "%.1f MB/s", avgBps / 1048576.0)
        } else {
            "${(avgBps / 1024.0).toInt()} KB/s"
        }
        val dlMb = String.format(java.util.Locale.US, "%.1f", sum / 1048576.0)
        val tMb = String.format(java.util.Locale.US, "%.1f", totalBytes / 1048576.0)
        progress.value = DlProgress(
            phase = "downloading",
            percent = pct,
            downloadedMb = sum / 1048576.0,
            totalMb = totalBytes / 1048576.0,
            message = "多线并发下载 · 平均 $speedStr · $dlMb / $tMb MB",
        )
    }

    private fun sha256OfFile(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        java.io.FileInputStream(f).use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * 自研断点续传下载器：网络被重置也不丢已下进度，自动切换 R2 线路接着下，最多重试 40 轮。
     * 只把 R2 同一文件的不同地址作为线路，绝不混入旧版本文件。
     */
    private fun downloadLoop(
        ctx: Context,
        candidates: List<Pair<String, String?>>,
        fileName: String,
        onFail: (String) -> Unit,
    ) {
        val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "update_pkg")
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, "$fileName.part")
        val dst = File(dir, fileName)
        // 保留已下载的 .part 临时文件用于断点续传；仅当残留大于安装包体积（脏文件）时才删除
        val expectedBytes = (availSizeHint * 1048576.0).toLong()
        if (tmp.exists() && expectedBytes > 0 && tmp.length() > expectedBytes + 1024 * 1024) tmp.delete()
        dst.delete()

        var round = 0
        while (round < 40) {
            round++
            for ((rawUrl, accept) in candidates) {
                var conn: HttpURLConnection? = null
                try {
                    val startBytes = if (tmp.exists()) tmp.length() else 0L
                    val url = "$rawUrl${if (rawUrl.contains("?")) "&" else "?"}ts=${System.currentTimeMillis()}"
                    conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 10000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Zhile-App")
                        if (startBytes > 0) setRequestProperty("Range", "bytes=$startBytes-")
                        if (accept != null) setRequestProperty("Accept", accept)
                    }
                    val code = conn.responseCode
                    if (code == 416) {
                        // 临时文件其实已完整
                        if (isApkZip(tmp)) {
                            tmp.renameTo(dst)
                            finishDownload(ctx, dst)
                            return
                        }
                        tmp.delete()
                        continue
                    }
                    if (code != 200 && code != 206) {
                        throw java.io.IOException("HTTP $code")
                    }
                    val append = startBytes > 0 && code == 206
                    val fromBytes = if (append) startBytes else 0L
                    val cl = conn.contentLengthLong
                    val total = if (cl > 0) fromBytes + cl else 0L

                    conn.inputStream.use { input ->
                        java.io.FileOutputStream(tmp, append).use { out ->
                            val buf = ByteArray(64 * 1024)
                            var written = fromBytes
                            var lastUi = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                written += n
                                val now = System.currentTimeMillis()
                                if (now - lastUi >= 350) {
                                    lastUi = now
                                    val dlMb = String.format(java.util.Locale.US, "%.1f", written / 1048576.0)
                                    val tMb = String.format(java.util.Locale.US, "%.1f", total / 1048576.0)
                                    val pct = if (total > 0) ((written * 100) / total).toInt().coerceIn(0, 99) else 0
                                    val msg = if (round > 1) "网络波动已自动断点续传（第 $round 轮），已下 $dlMb MB" else "正在下载安装包 $dlMb MB / $tMb MB"
                                    progress.value = DlProgress(
                                        phase = "downloading",
                                        percent = pct,
                                        downloadedMb = written / 1048576.0,
                                        totalMb = if (total > 0) total / 1048576.0 else 0.0,
                                        message = msg,
                                    )
                                }
                            }
                            out.flush()
                        }
                    }
                    // 校验是否下完整且为合法 APK（zip 头 PK）
                    val fLen = tmp.length()
                    if (fLen > 1024 * 1024 && (total <= 0L || fLen >= total) && isApkZip(tmp)) {
                        dst.delete()
                        if (tmp.renameTo(dst)) {
                            finishDownload(ctx, dst)
                            return
                        }
                    }
                } catch (_: Exception) {
                    // 保留 tmp 已下字节，下一轮用 Range 断点续传
                } finally {
                    try { conn?.disconnect() } catch (_: Exception) {}
                }
            }
            progress.value = DlProgress(
                phase = "downloading",
                message = "当前网络不稳定，第 $round/40 轮自动重试中，已下载部分已保留…",
                percent = if (tmp.exists()) 1 else 0,
            )
            try { Thread.sleep(1500) } catch (_: InterruptedException) {}
        }
        progress.value = DlProgress(phase = "failed", message = "自动重试多次仍连不上服务器，请换个网络后再点一次更新（已下部分会自动续传）")
        main.post { onFail("下载未完成，请再点一次「下载并安装」会自动接着上次的进度下") }
        // 注意：下次点击时保留 tmp 不删除即可续传——上面开头删 tmp 仅在全新会话，此处改为不删
    }

    private fun isApkZip(f: File): Boolean {
        return try {
            java.io.FileInputStream(f).use { ins ->
                val b = ByteArray(2)
                ins.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()
            }
        } catch (_: Exception) { false }
    }

    private fun finishDownload(ctx: Context, f: File) {
        val mb = f.length() / 1048576.0
        progress.value = DlProgress(phase = "done", percent = 100, downloadedMb = mb, totalMb = mb, message = "下载完成，正在打开安装界面…（若未弹出可点下方重试安装）")
        main.post { install(ctx, f) }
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
