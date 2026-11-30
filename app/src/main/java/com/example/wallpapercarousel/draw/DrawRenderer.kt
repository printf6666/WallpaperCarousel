package com.example.wallpapercarousel.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * 把画板内容渲染成一张位图（导出 / 设为壁纸用）。
 *
 * 直接复用 [DrawPaint] 里的绘制代码（通过 CanvasDrawScope 把 Compose 的 DrawScope
 * 桥接到 android.graphics.Canvas），所以**画板上看到什么，导出就是什么**，
 * 不存在"屏幕一套算法、导出另一套"导致的对不上。
 *
 * 分三层合成：
 * 1. 背景（纯色或渐变）+ 图片；
 * 2. 墨迹层（单独一张透明位图，橡皮用 CLEAR 只擦这一层）；
 * 3. 图形 + 文字。
 */
object DrawRenderer {

    fun render(doc: DrawDoc, outW: Int, outH: Int): Bitmap {
        val w = outW.toFloat()
        val h = outH.toFloat()
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scope = CanvasDrawScope()
        val density = Density(1f)

        // 1. 背景 + 图片
        scope.draw(density, LayoutDirection.Ltr, ComposeCanvas(canvas), Size(w, h)) {
            drawBoardBackground(doc.background)
            drawBoardImages(doc.images)
        }

        // 2. 墨迹层：橡皮要擦掉"自己画的线"，所以单独一层透明位图，擦完再整体叠上去
        if (doc.strokes.isNotEmpty()) {
            val ink = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val inkCanvas = Canvas(ink)
            scope.draw(density, LayoutDirection.Ltr, ComposeCanvas(inkCanvas), Size(w, h)) {
                drawInkLayer(doc.strokes)
            }
            canvas.drawBitmap(ink, 0f, 0f, null)
            ink.recycle()
        }

        // 3. 图形 + 文字
        scope.draw(density, LayoutDirection.Ltr, ComposeCanvas(canvas), Size(w, h)) {
            drawOverlay(doc.shapes, doc.texts)
        }

        return out
    }
}
