package com.example.wallpapercarousel.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.wallpapercarousel.logic.WallpaperApplier
import org.json.JSONObject
import java.io.File

/**
 * 一个副本的摘要信息（列表页只需要这些，不用把整份画板读进内存）。
 *
 * @param elements 笔画 + 图形 + 图片 + 文字的总数，用来在列表里给个"画了多少"的直观量
 */
data class DraftMeta(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val elements: Int,
    val thumb: File?,
)

/**
 * 画板副本的本地仓库。
 *
 * 目录结构：`files/drafts/<id>/`
 * - `meta.json`  名称 / 更新时间 / 元素数（列表页只读它）
 * - `doc.json`   画板内容（见 [DrawDocCodec]）
 * - `thumb.jpg`  列表缩略图
 * - `img_<id>.png|jpg` 贴进画板的图片，按位图 id 命名
 *
 * 全部在应用私有目录，卸载即清空，不涉及任何权限。
 */
object DraftStore {

    private const val META = "meta.json"
    private const val DOC = "doc.json"
    private const val THUMB = "thumb.jpg"
    private const val THUMB_W = 300

    private fun root(ctx: Context): File = File(ctx.filesDir, "drafts").apply { mkdirs() }

    private fun dir(ctx: Context, id: String): File = File(root(ctx), id)

    // ── 读 ──

    fun list(ctx: Context): List<DraftMeta> = runCatching {
        root(ctx).listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { readMeta(it) }
            .sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())

    fun load(ctx: Context, id: String): DrawDoc {
        val d = dir(ctx, id)
        val f = File(d, DOC)
        if (!f.exists()) return DrawDoc()
        return runCatching {
            DrawDocCodec.decode(JSONObject(f.readText())) { name ->
                BitmapFactory.decodeFile(File(d, name).absolutePath)
            }
        }.getOrElse { DrawDoc() }
    }

    // ── 写 ──

    /** 新建一个空副本，名称默认「副本 N」 */
    fun create(ctx: Context, name: String? = null): DraftMeta {
        val id = "d${System.currentTimeMillis()}"
        val d = dir(ctx, id).apply { mkdirs() }
        val n = name ?: nextName(ctx)
        writeMeta(d, n, 0)
        return DraftMeta(id, n, System.currentTimeMillis(), 0, null)
    }

    fun save(ctx: Context, id: String, name: String, doc: DrawDoc) = runCatching {
        val d = dir(ctx, id).apply { mkdirs() }
        val used = HashSet<String>()

        val json = DrawDocCodec.encode(doc) { img ->
            // 位图有透明通道才用 PNG，普通照片走 JPEG（体积差好几倍）
            val ext = if (img.bitmap.hasAlpha()) "png" else "jpg"
            val f = File(d, "img_${img.id}.$ext")
            if (!f.exists()) writeBitmap(f, img.bitmap, ext)
            used.add(f.name)
            f.name
        }
        File(d, DOC).writeText(json.toString())

        // 从画板上删掉的图片，文件也一起清掉，不然目录会越攒越大
        d.listFiles()?.forEach { f ->
            if (f.name.startsWith("img_") && f.name !in used) f.delete()
        }

        writeThumb(ctx, d, doc)
        writeMeta(d, name, doc.strokes.size + doc.shapes.size + doc.images.size + doc.texts.size)
    }

    /** 复制一份副本（图片、doc、缩略图整目录复制），方便在旧稿上改新东西 */
    fun duplicate(ctx: Context, id: String): DraftMeta? {
        val src = dir(ctx, id)
        if (!src.exists()) return null
        val dst = dir(ctx, "d${System.currentTimeMillis()}").apply { mkdirs() }
        val copied = runCatching {
            src.listFiles()?.forEach { f -> f.copyTo(File(dst, f.name), overwrite = true) }
            val old = readMeta(dst)
            val srcName = old?.name ?: "副本"
            // 自动命名的「副本 1」再拼「副本」会变成「副本 1 副本」，这种情况直接取下一个序号
            val copyName = if (srcName.startsWith("副本 ")) nextName(ctx)
            else nextNameFor(ctx, "$srcName 副本")
            writeMeta(dst, copyName, old?.elements ?: 0)
        }
        if (copied.isFailure) {
            dst.deleteRecursively()
            return null
        }
        return readMeta(dst)
    }

    fun rename(ctx: Context, id: String, name: String) {
        val d = dir(ctx, id)
        if (!d.exists()) return
        val old = readMeta(d)
        writeMeta(d, name, old?.elements ?: 0)
    }

    fun delete(ctx: Context, id: String) {
        dir(ctx, id).deleteRecursively()
    }

    // ── 内部 ──

    private fun readMeta(d: File): DraftMeta? {
        val o = runCatching { JSONObject(File(d, META).readText()) }.getOrNull() ?: return null
        return DraftMeta(
            id = d.name,
            name = o.optString("name").ifBlank { "未命名" },
            updatedAt = o.optLong("updatedAt"),
            elements = o.optInt("elements"),
            thumb = File(d, THUMB).takeIf { it.exists() }
        )
    }

    private fun writeMeta(d: File, name: String, elements: Int) {
        val o = JSONObject()
            .put("name", name)
            .put("updatedAt", System.currentTimeMillis())
            .put("elements", elements)
        File(d, META).writeText(o.toString())
    }

    private fun nextNameFor(ctx: Context, base: String): String {
        val used = list(ctx).map { it.name }.toSet()
        if (base !in used) return base
        var i = 2
        while ("$base $i" in used) i++
        return "$base $i"
    }

    private fun nextName(ctx: Context): String {
        val used = list(ctx).map { it.name }.toSet()
        var i = 1
        while ("副本 $i" in used) i++
        return "副本 $i"
    }

    private fun writeBitmap(f: File, bmp: Bitmap, ext: String) {
        runCatching {
            f.outputStream().use { out ->
                if (ext == "png") bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                else bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
    }

    private fun writeThumb(ctx: Context, d: File, doc: DrawDoc) {
        runCatching {
            val t = WallpaperApplier.targetSizePx(ctx)
            if (t[0] <= 0 || t[1] <= 0) return
            val w = THUMB_W
            val h = (w.toFloat() * t[1] / t[0]).toInt().coerceAtLeast(1)
            val bmp = DrawRenderer.render(doc, w, h)
            File(d, THUMB).outputStream().use {
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, it)
            }
            bmp.recycle()
        }
    }
}
