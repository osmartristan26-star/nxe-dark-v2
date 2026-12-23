package com.nxedark.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

/** Iconos sencillos dibujados con código (no hay archivos de imagen, así que ocupan casi nada). */
object Glyphs {
    private val path = Path()
    private val rect = RectF()

    fun draw(c: Canvas, name: String, cx: Float, cy: Float, s: Float, p: Paint) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.16f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        when (name) {
            "apps" -> {
                p.style = Paint.Style.FILL
                val a = s * 0.46f
                val g = s * 0.08f
                for (i in 0..1) {
                    for (j in 0..1) {
                        val x = cx + (if (i == 0) -a - g else g)
                        val y = cy + (if (j == 0) -a - g else g)
                        c.drawRect(x, y, x + a, y + a, p)
                    }
                }
            }
            "star" -> {
                p.style = Paint.Style.FILL
                path.reset()
                for (k in 0 until 10) {
                    val r = if (k % 2 == 0) s else s * 0.45f
                    val ang = -Math.PI / 2 + k * Math.PI / 5
                    val x = cx + (r * cos(ang)).toFloat()
                    val y = cy + (r * sin(ang)).toFloat()
                    if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                c.drawPath(path, p)
            }
            "clock" -> {
                c.drawCircle(cx, cy, s, p)
                c.drawLine(cx, cy, cx, cy - s * 0.6f, p)
                c.drawLine(cx, cy, cx + s * 0.45f, cy, p)
            }
            "tv" -> {
                rect.set(cx - s, cy - s * 0.6f, cx + s, cy + s * 0.6f)
                c.drawRect(rect, p)
                c.drawLine(cx - s * 0.5f, cy + s * 0.95f, cx + s * 0.5f, cy + s * 0.95f, p)
                c.drawLine(cx, cy - s * 0.6f, cx - s * 0.4f, cy - s * 1.05f, p)
                c.drawLine(cx, cy - s * 0.6f, cx + s * 0.4f, cy - s * 1.05f, p)
            }
            "gear" -> {
                c.drawCircle(cx, cy, s * 0.55f, p)
                val w = p.strokeWidth
                p.strokeWidth = s * 0.3f
                for (k in 0 until 8) {
                    val ang = k * Math.PI / 4
                    val x1 = cx + (s * 0.72f * cos(ang)).toFloat()
                    val y1 = cy + (s * 0.72f * sin(ang)).toFloat()
                    val x2 = cx + (s * 1.0f * cos(ang)).toFloat()
                    val y2 = cy + (s * 1.0f * sin(ang)).toFloat()
                    c.drawLine(x1, y1, x2, y2, p)
                }
                p.strokeWidth = w
            }
            "wifi" -> {
                val oy = cy + s * 0.55f
                for (r in floatArrayOf(0.5f, 0.9f, 1.3f)) {
                    rect.set(cx - r * s, oy - r * s, cx + r * s, oy + r * s)
                    c.drawArc(rect, 225f, 90f, false, p)
                }
                p.style = Paint.Style.FILL
                c.drawCircle(cx, oy, s * 0.12f, p)
            }
            "bt" -> {
                path.reset()
                path.moveTo(cx - s * 0.5f, cy - s * 0.45f)
                path.lineTo(cx + s * 0.5f, cy + s * 0.45f)
                path.lineTo(cx, cy + s * 0.95f)
                path.lineTo(cx, cy - s * 0.95f)
                path.lineTo(cx + s * 0.5f, cy - s * 0.45f)
                path.lineTo(cx - s * 0.5f, cy + s * 0.45f)
                c.drawPath(path, p)
            }
            "sound" -> {
                path.reset()
                path.moveTo(cx - s, cy - s * 0.3f)
                path.lineTo(cx - s * 0.5f, cy - s * 0.3f)
                path.lineTo(cx, cy - s * 0.8f)
                path.lineTo(cx, cy + s * 0.8f)
                path.lineTo(cx - s * 0.5f, cy + s * 0.3f)
                path.lineTo(cx - s, cy + s * 0.3f)
                path.close()
                c.drawPath(path, p)
                for (r in floatArrayOf(0.55f, 0.95f)) {
                    rect.set(cx + s * 0.1f - r * s, cy - r * s, cx + s * 0.1f + r * s, cy + r * s)
                    c.drawArc(rect, -45f, 90f, false, p)
                }
            }
            "screen" -> {
                rect.set(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.5f)
                c.drawRect(rect, p)
                c.drawLine(cx, cy + s * 0.5f, cx, cy + s * 0.9f, p)
                c.drawLine(cx - s * 0.5f, cy + s * 0.9f, cx + s * 0.5f, cy + s * 0.9f, p)
            }
            "info" -> {
                c.drawCircle(cx, cy, s, p)
                c.drawLine(cx, cy - s * 0.05f, cx, cy + s * 0.55f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy - s * 0.45f, s * 0.1f, p)
            }
            "moon" -> {
                p.style = Paint.Style.FILL
                val a = Path()
                a.addCircle(cx, cy, s, Path.Direction.CW)
                val b = Path()
                b.addCircle(cx + s * 0.55f, cy - s * 0.25f, s * 0.85f, Path.Direction.CW)
                a.op(b, Path.Op.DIFFERENCE)
                c.drawPath(a, p)
            }
            "home" -> {
                path.reset()
                path.moveTo(cx - s, cy)
                path.lineTo(cx, cy - s)
                path.lineTo(cx + s, cy)
                c.drawPath(path, p)
                rect.set(cx - s * 0.65f, cy, cx + s * 0.65f, cy + s)
                c.drawRect(rect, p)
            }
            "music" -> {
                p.style = Paint.Style.FILL
                c.drawCircle(cx - s * 0.4f, cy + s * 0.6f, s * 0.38f, p)
                p.style = Paint.Style.STROKE
                c.drawLine(cx - s * 0.05f, cy + s * 0.6f, cx - s * 0.05f, cy - s * 0.9f, p)
                c.drawLine(cx - s * 0.05f, cy - s * 0.9f, cx + s * 0.6f, cy - s * 0.5f, p)
            }
            "video" -> {
                rect.set(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f)
                c.drawRect(rect, p)
                p.style = Paint.Style.FILL
                path.reset()
                path.moveTo(cx - s * 0.25f, cy - s * 0.4f)
                path.lineTo(cx - s * 0.25f, cy + s * 0.4f)
                path.lineTo(cx + s * 0.4f, cy)
                path.close()
                c.drawPath(path, p)
            }
            "photo" -> {
                rect.set(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f)
                c.drawRect(rect, p)
                path.reset()
                path.moveTo(cx - s * 0.9f, cy + s * 0.55f)
                path.lineTo(cx - s * 0.2f, cy - s * 0.05f)
                path.lineTo(cx + s * 0.3f, cy + s * 0.4f)
                path.lineTo(cx + s * 0.55f, cy + s * 0.15f)
                path.lineTo(cx + s * 0.9f, cy + s * 0.55f)
                c.drawPath(path, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx - s * 0.45f, cy - s * 0.3f, s * 0.15f, p)
            }
            "hdmi" -> {
                path.reset()
                path.moveTo(cx - s, cy - s * 0.5f)
                path.lineTo(cx + s, cy - s * 0.5f)
                path.lineTo(cx + s, cy + s * 0.1f)
                path.lineTo(cx + s * 0.6f, cy + s * 0.6f)
                path.lineTo(cx - s * 0.6f, cy + s * 0.6f)
                path.lineTo(cx - s, cy + s * 0.1f)
                path.close()
                c.drawPath(path, p)
            }
            else -> c.drawCircle(cx, cy, s, p)
        }
    }
}

class GlyphView(ctx: Context) : View(ctx) {
    var name: String? = null
        set(v) {
            field = v
            invalidate()
        }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    override fun onDraw(c: Canvas) {
        val n = name ?: return
        val s = minOf(width, height) * 0.24f
        Glyphs.draw(c, n, width / 2f, height * 0.44f, s, p)
    }
}

/**
 * Mosaico estilo Xbox 360 (2011): rectángulo plano, texto abajo a la izquierda.
 * Con el foco muestra un marco verde neón y crece un poco.
 */
class TileView(ctx: Context) : FrameLayout(ctx) {
    var item: Item? = null

    private val image = ImageView(ctx)
    private val glyph = GlyphView(ctx)
    private val scrim = View(ctx)
    private val badge = TextView(ctx)
    private val label = TextView(ctx)
    private val sub = TextView(ctx)
    private val normal = GradientDrawable()
    private val focused = GradientDrawable()

    private fun px(v: Int): Int = context.dp(v)

    init {
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = true
        isLongClickable = true

        normal.setColor(0xFF222622.toInt())
        normal.setStroke(ctx.dp(1), 0xFF0E110E.toInt())
        focused.setColor(0xFF222622.toInt())
        focused.setStroke(ctx.dp(3), Nxe.NEON)
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), normal)
        }

        addView(image, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(glyph, LayoutParams(MATCH_PARENT, MATCH_PARENT))

        scrim.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x00000000, 0xDD000000.toInt())
        )
        addView(scrim, LayoutParams(MATCH_PARENT, ctx.dp(110), Gravity.BOTTOM))

        badge.textSize = 12f
        badge.setTextColor(Nxe.NEON)
        badge.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val bl = LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START)
        bl.setMargins(ctx.dp(12), ctx.dp(10), 0, 0)
        addView(badge, bl)

        label.setTextColor(Color.WHITE)
        label.maxLines = 1
        label.ellipsize = TextUtils.TruncateAt.END
        label.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        label.setShadowLayer(4f, 0f, 1f, 0xCC000000.toInt())
        sub.textSize = 13f
        sub.setTextColor(0xFFCFE8CF.toInt())
        sub.maxLines = 1
        sub.ellipsize = TextUtils.TruncateAt.END
        sub.setShadowLayer(4f, 0f, 1f, 0xCC000000.toInt())
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ctx.dp(12), 0, ctx.dp(12), ctx.dp(10))
        box.addView(label)
        box.addView(sub)
        addView(box, LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
    }

    private fun setTone(color: Int) {
        normal.setColor(color)
        focused.setColor(color)
    }

    fun bind(i: Item) {
        item = i
        setTone(if (i.green) Nxe.GREEN else 0xFF222622.toInt())
        label.textSize = 15f
        label.text = i.label
        sub.visibility = GONE
        badge.visibility = GONE
        val d = i.icon?.invoke()
        if (d != null) {
            val lp = LayoutParams(MATCH_PARENT, MATCH_PARENT)
            lp.setMargins(px(14), px(14), px(14), px(40))
            image.layoutParams = lp
            image.scaleType = ImageView.ScaleType.CENTER_INSIDE
            image.setImageDrawable(d)
            image.visibility = VISIBLE
            glyph.visibility = GONE
        } else {
            image.setImageDrawable(null)
            image.visibility = GONE
            glyph.name = i.glyph ?: "apps"
            glyph.visibility = VISIBLE
        }
        scrim.visibility = GONE
    }

    /** Modo "ahora suena": portada a pantalla completa, título y artista encima. */
    fun showWidget(cover: Bitmap?, title: String, subtitle: String, tagText: String) {
        setTone(0xFF0E3A12.toInt())
        label.textSize = 22f
        label.text = title
        sub.text = subtitle
        sub.visibility = if (subtitle.isEmpty()) GONE else VISIBLE
        badge.text = tagText
        badge.visibility = VISIBLE
        if (cover != null) {
            image.layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
            image.scaleType = ImageView.ScaleType.CENTER_CROP
            image.setImageBitmap(cover)
            image.visibility = VISIBLE
            glyph.visibility = GONE
            scrim.visibility = VISIBLE
        } else {
            image.setImageDrawable(null)
            image.visibility = GONE
            glyph.name = "music"
            glyph.visibility = VISIBLE
            scrim.visibility = GONE
        }
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        val s = if (gainFocus) 1.05f else 1f
        animate().scaleX(s).scaleY(s).setDuration(110).start()
        translationZ = if (gainFocus) 8f else 0f
    }
}
