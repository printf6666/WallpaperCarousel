package com.example.wallpapercarousel.util

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把壁纸**原文件**导出到系统相册（`Pictures/壁纸轮播`）。
 *
 * 走 MediaStore 而不是往公共目录直接写文件：Android 10+ 往相册插图片不需要任何存储权限，
 * 也不用关心各家的相册目录叫什么，系统相册会自己扫到。
 * IS_PENDING 先把条目藏起来，等字节写完再放出来，避免相册里出现半张图。
 *
 * 这里刻意**不解码再重新压缩**，而是直接把文件字节拷进相册：
 * 目的是"原图找回"，重编码会掉画质、丢 EXIF，就不是原图了。
 */
object GalleryExport {

    private const val ALBUM = "壁纸轮播"

    /**
     * 批量导出原图，返回成功的张数。
     *
     * 文件扩展名不可信（导入时统一存成 .jpg，实际可能是 PNG/WebP/HEIC），
     * 所以按解码出来的真实 mime 决定扩展名，避免相册里出现打不开的图。
     */
    fun saveOriginals(ctx: Context, files: List<File>): Int {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        var ok = 0
        files.forEachIndexed { index, file ->
            if (!file.exists() || file.length() <= 0L) return@forEachIndexed
            val mime = mimeOf(file) ?: return@forEachIndexed
            val ext = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/heic", "image/heif" -> "heic"
                "image/gif" -> "gif"
                else -> "jpg"
            }
            if (writeFile(ctx, file, mime, "壁纸_${stamp}_${index + 1}.$ext")) ok++
        }
        return ok
    }

    private fun mimeOf(file: File): String? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        opts.outMimeType
    }.getOrNull()

    private fun writeFile(ctx: Context, file: File, mime: String, name: String): Boolean {
        val resolver = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$ALBUM"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri: Uri = runCatching {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return false

        return try {
            val out = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("openOutputStream returned null")
            out.use { os -> file.inputStream().use { it.copyTo(os) } }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (t: Throwable) {
            // 写失败就把半成品条目删掉，别在相册里留个坏图
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }
}
