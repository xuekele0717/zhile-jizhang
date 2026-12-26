package com.zhile.jizhang.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * 订单截图：图片复制到应用私有目录 files/order_shots/{订单id}/ 下，
 * 截图信息以 JSON 存在订单的 [Order.shotsJson] 字段里，随订单数据一起持久化。
 */
object ShotStore {
    private const val DIR = "order_shots"
    private const val MAX_SIDE = 1600
    private const val JPEG_QUALITY = 85

    /** 把相册选到的图片压缩后存进订单目录，返回新截图的 JSON（失败返回 null） */
    fun importImage(context: Context, orderId: String, uri: Uri): JSONObject? {
        return try {
            val bmp0 = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
            val bmp = scaleDown(bmp0)
            val dir = File(context.filesDir, "$DIR/$orderId").apply { mkdirs() }
            val fileName = "shot_${System.currentTimeMillis()}.jpg"
            val file = File(dir, fileName)
            FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }
            JSONObject().apply {
                put("id", newId())
                put("file", fileName)
                put("caption", "")
                put("addedAt", nowStamp())
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val max = maxOf(src.width, src.height)
        if (max <= MAX_SIDE) return src
        val k = MAX_SIDE.toFloat() / max
        val w = (src.width * k).toInt().coerceAtLeast(1)
        val h = (src.height * k).toInt().coerceAtLeast(1)
        val out = Bitmap.createScaledBitmap(src, w, h, true)
        if (out !== src) src.recycle()
        return out
    }

    fun fileOf(context: Context, orderId: String, shot: Shot): File = File(context.filesDir, "$DIR/$orderId/${shot.file}")

    fun deleteFile(context: Context, orderId: String, shot: Shot) {
        try {
            fileOf(context, orderId, shot).delete()
        } catch (_: Throwable) {
        }
    }

    fun deleteAll(context: Context, orderId: String) {
        try {
            File(context.filesDir, "$DIR/$orderId").deleteRecursively()
        } catch (_: Throwable) {
        }
    }
}

data class Shot(
    val id: String = newId(),
    val file: String = "",
    val caption: String = "",
    val addedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("file", file)
        put("caption", caption)
        put("addedAt", addedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Shot(
            id = o.str("id").ifBlank { newId() },
            file = o.str("file"),
            caption = o.str("caption"),
            addedAt = o.str("addedAt"),
        )

        fun listOf(json: String): List<Shot> {
            if (json.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }.filter { it.file.isNotBlank() }
            } catch (_: Throwable) {
                emptyList()
            }
        }

        fun toListJson(list: List<Shot>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

/** 载入订单截图并缩小，用于列表缩略图与详情预览 */
fun loadShotBitmap(context: Context, orderId: String, shot: Shot, maxSide: Int = 1400): ImageBitmap? {
    return try {
        val f = ShotStore.fileOf(context, orderId, shot)
        if (!f.exists()) return null
        val bmp = BitmapFactory.decodeFile(f.absolutePath) ?: return null
        val max = maxOf(bmp.width, bmp.height)
        val out = if (max > maxSide) {
            val k = maxSide.toFloat() / max
            Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
        } else bmp
        out.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}
