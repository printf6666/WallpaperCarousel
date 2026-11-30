package com.example.wallpapercarousel.draw

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * [DrawDoc] 与 JSON 之间的编解码。
 *
 * 图片位图**不**塞进 JSON（转 base64 会撑成几 MB，解析还慢），只记文件名，
 * 由 [DraftStore] 负责把位图写到同一个目录下。
 *
 * 坐标本来就是归一化的 0..1，所以存盘时不需要记录画板尺寸，换屏幕打开也不会错位。
 */
object DrawDocCodec {

    private const val VERSION = 1

    /** 坐标保留 4 位小数：在 1080px 宽的画板上误差约 0.1px，肉眼看不出，文件小一半 */
    private fun q(v: Float): Double = (v * 10000f).roundToInt() / 10000.0

    fun encode(doc: DrawDoc, imageFile: (PlacedImage) -> String): JSONObject {
        val o = JSONObject()
        o.put("v", VERSION)
        o.put(
            "bg",
            JSONObject()
                .put("top", doc.background.top.toArgb())
                .put("bottom", doc.background.bottom.toArgb())
        )

        val strokes = JSONArray()
        doc.strokes.forEach { s ->
            // 点坐标压成一个扁平数组 [x0,y0,x1,y1,...]，比 [{"x":..,"y":..}] 省一半体积
            val pts = JSONArray()
            s.points.forEach {
                pts.put(q(it.x))
                pts.put(q(it.y))
            }
            strokes.put(
                JSONObject()
                    .put("p", pts)
                    .put("c", s.color.toArgb())
                    .put("w", q(s.width))
                    .put("k", s.kind.name)
            )
        }
        o.put("strokes", strokes)

        val shapes = JSONArray()
        doc.shapes.forEach { s ->
            shapes.put(
                JSONObject()
                    .put("id", s.id)
                    .put("t", s.type.name)
                    .put("sx", q(s.start.x))
                    .put("sy", q(s.start.y))
                    .put("ex", q(s.end.x))
                    .put("ey", q(s.end.y))
                    .put("c", s.color.toArgb())
                    .put("w", q(s.width))
                    .put("f", s.filled)
                    .put("r", q(s.rotation))
            )
        }
        o.put("shapes", shapes)

        val images = JSONArray()
        doc.images.forEach { img ->
            images.put(
                JSONObject()
                    .put("id", img.id)
                    .put("file", imageFile(img))
                    .put("cx", q(img.center.x))
                    .put("cy", q(img.center.y))
                    .put("wf", q(img.widthFrac))
                    .put("r", q(img.rotation))
            )
        }
        o.put("images", images)

        val texts = JSONArray()
        doc.texts.forEach { t ->
            texts.put(
                JSONObject()
                    .put("id", t.id)
                    .put("text", t.text)
                    .put("cx", q(t.center.x))
                    .put("cy", q(t.center.y))
                    .put("sf", q(t.sizeFrac))
                    .put("c", t.color.toArgb())
                    .put("r", q(t.rotation))
                    .put("b", t.bold)
            )
        }
        o.put("texts", texts)
        return o
    }

    fun decode(o: JSONObject, loadImage: (String) -> Bitmap?): DrawDoc {
        val bg = o.optJSONObject("bg")
        val background = BoardBackground(
            top = Color(bg?.optInt("top") ?: Color.White.toArgb()),
            bottom = Color(bg?.optInt("bottom") ?: Color.White.toArgb())
        )

        val strokes = ArrayList<Stroke>()
        o.optJSONArray("strokes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val pts = so.optJSONArray("p") ?: continue
                val list = ArrayList<Offset>(pts.length() / 2)
                var j = 0
                while (j + 1 < pts.length()) {
                    list.add(
                        Offset(pts.optDouble(j).toFloat(), pts.optDouble(j + 1).toFloat())
                    )
                    j += 2
                }
                if (list.isEmpty()) continue
                strokes.add(
                    Stroke(
                        points = list,
                        color = Color(so.optInt("c")),
                        width = so.optDouble("w").toFloat(),
                        kind = runCatching { BrushKind.valueOf(so.optString("k")) }
                            .getOrDefault(BrushKind.PEN)
                    )
                )
            }
        }

        val shapes = ArrayList<ShapeItem>()
        o.optJSONArray("shapes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val type = runCatching { ShapeType.valueOf(so.optString("t")) }.getOrNull()
                    ?: continue
                shapes.add(
                    ShapeItem(
                        id = so.optLong("id", i.toLong() + 1),
                        type = type,
                        start = Offset(
                            so.optDouble("sx").toFloat(),
                            so.optDouble("sy").toFloat()
                        ),
                        end = Offset(so.optDouble("ex").toFloat(), so.optDouble("ey").toFloat()),
                        color = Color(so.optInt("c")),
                        width = so.optDouble("w").toFloat(),
                        filled = so.optBoolean("f"),
                        rotation = so.optDouble("r").toFloat()
                    )
                )
            }
        }

        val images = ArrayList<PlacedImage>()
        o.optJSONArray("images")?.let { arr ->
            for (i in 0 until arr.length()) {
                val io = arr.optJSONObject(i) ?: continue
                val file = io.optString("file")
                // 图片文件丢了就跳过这一张，不让整份草稿打不开
                val bmp = runCatching { loadImage(file) }.getOrNull() ?: continue
                images.add(
                    PlacedImage(
                        id = io.optLong("id", i.toLong() + 1),
                        bitmap = bmp,
                        center = Offset(
                            io.optDouble("cx").toFloat(),
                            io.optDouble("cy").toFloat()
                        ),
                        widthFrac = io.optDouble("wf").toFloat(),
                        rotation = io.optDouble("r").toFloat()
                    )
                )
            }
        }

        val texts = ArrayList<TextItem>()
        o.optJSONArray("texts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val to = arr.optJSONObject(i) ?: continue
                texts.add(
                    TextItem(
                        id = to.optLong("id", i.toLong() + 1),
                        text = to.optString("text"),
                        center = Offset(
                            to.optDouble("cx").toFloat(),
                            to.optDouble("cy").toFloat()
                        ),
                        sizeFrac = to.optDouble("sf").toFloat(),
                        color = Color(to.optInt("c")),
                        rotation = to.optDouble("r").toFloat(),
                        bold = to.optBoolean("b", true)
                    )
                )
            }
        }

        return DrawDoc(
            strokes = strokes,
            shapes = shapes,
            images = images,
            texts = texts,
            background = background
        )
    }
}
