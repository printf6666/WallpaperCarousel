package com.example.wallpapercarousel.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore

/**
 * 把位图导出到系统相册（`Pictures/壁纸轮播`）。
 *
 * 走 MediaStore 而不是往公共目录直接写文件：Android 10+ 往相册插图片不需要任何存储权限，
 * 也不用关心各家的相册目录叫什么，系统相册会自己扫到。
 * IS_PENDING 先把条目藏起来，等字节写完再放出来，避免相册里出现半张图。
 */
object GalleryExport {

    private const val ALBUM = "壁纸轮播"

    fun save(ctx: Context, bmp: Bitmap): Boolean {
        val resolver = ctx.contentResolver
        val fileName = "wallpaper_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$ALBUM"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = runCatching {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return false

        return try {
            val out = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("openOutputStream returned null")
            out.use {
                if (!bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)) {
                    throw IllegalStateException("compress failed")
                }
            }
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
