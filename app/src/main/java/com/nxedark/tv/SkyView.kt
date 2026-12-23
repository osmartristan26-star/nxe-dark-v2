package com.nxedark.tv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import kotlin.math.sin

fun lerpColor(a: Int, b: Int, f: Float): Int {
    val ff = f.coerceIn(0f, 1f)
    fun ch(s: Int): Int {
        val x = (a shr s) and 0xFF
        val y = (b shr s) and 0xFF
        return (x + (y - x) * ff).toInt()
    }
    return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/** Colores del cielo (cenit, horizonte) según la elevación del Sol en grados. */
object SkyPalette {
    private val e = doubleArrayOf(-18.0, -12.0, -6.0, -1.0, 4.0, 12.0, 30.0)
    private val top = intArrayOf(
        Color.parseColor("#02040C"), Color.parseColor("#050B22"), Color.parseColor("#111E4A"),
        Color.parseColor("#2D3E7E"), Color.parseColor("#4A74B8"), Color.parseColor("#4A8FD8"),
        Color.parseColor("#2A78D4")
    )
    private val bot = intArrayOf(
        Color.parseColor("#0A1022"), Color.parseColor("#1A2442"), Color.parseColor("#58406E"),
        Color.parseColor("#DD7A58"), Color.parseColor("#F3B57A"), Color.parseColor("#B0D8F2"),
        Color.parseColor("#8EC9F0")
    )

    fun colors(elev: Double): Pair<Int, Int> {
        if (elev <= e[0]) return Pair(top[0], bot[0])
        if (elev >= e[e.size - 1]) return Pair(top[e.size - 1], bot[e.size - 1])
        var i = 0
        while (elev > e[i + 1]) i++
        val f = ((elev - e[i]) / (e[i + 1] - e[i])).toFloat()
        return Pair(lerpColor(top[i], top[i + 1], f), lerpColor(bot[i], bot[i + 1], f))
    }
}

/**
 * Cielo de Toluca. El color, el Sol, la Luna y las estrellas salen de la posición real del Sol
 * para la fecha y la hora (sin internet), así que de noche nunca aparece un Sol de mediodía.
 * Abajo se dibuja la silueta del Nevado de Toluca (Xinantécatl).
 */
class SkyView(ctx: Context, private val showText: Boolean = true) : View(ctx) {

    private val tz = Nxe.MX_TZ
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val sky = Paint()
    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cloud = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ridge = Path()

    private val rnd = Random(11)
    private val starX = FloatArray(120) { rnd.nextFloat() }
    private val starY = FloatArray(120) { rnd.nextFloat() * 0.72f }
    private val starR = FloatArray(120) { 0.8f + rnd.nextFloat() * 1.6f }
    private val starP = FloatArray(120) { rnd.nextFloat() * 6.28f }

    private val cloudY = floatArrayOf(0.18f, 0.30f, 0.42f, 0.24f, 0.52f)
    private val cloudS = floatArrayOf(1.0f, 0.7f, 1.2f, 0.85f, 0.6f)
    private val cloudP = longArrayOf(310000L, 420000L, 360000L, 280000L, 400000L)
    private val cloudO = longArrayOf(0L, 90000L, 160000L, 40000L, 220000L)

    private val rx = floatArrayOf(0f, 0.10f, 0.20f, 0.28f, 0.34f, 0.38f, 0.42f, 0.46f, 0.50f, 0.60f, 0.72f, 0.86f, 1f)
    private val ry = floatArrayOf(0.85f, 0.83f, 0.80f, 0.75f, 0.70f, 0.73f, 0.735f, 0.72f, 0.70f, 0.77f, 0.82f, 0.84f, 0.83f)

    private val timeFmt = SimpleDateFormat("HH:mm", Locale("es", "MX")).apply { timeZone = tz }
    private val dateFmt = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale("es", "MX")).apply { timeZone = tz }

    private val hourNames = arrayOf(
        "Cielo nocturno", "Noche profunda", "Cielo oscuro", "Noche",
        "Primeros cambios de iluminación", "Inicio del amanecer", "Primeras luces", "Amanecer",
        "Cielo matutino", "Mañana luminosa", "Cielo azul", "Luz intensa",
        "Mediodía", "Sol alto", "Cielo despejado", "Tarde",
        "Luz cálida", "Atardecer aproximándose", "Puesta de sol", "Crepúsculo",
        "Últimas luces", "Cielo nocturno", "Noche", "Noche profunda"
    )

    private var elev = -30.0
    private var morning = true
    private var sunX = 0.5f
    private var sunY = 1f
    private var sunR = 30f
    private var moonX = 0.5f
    private var moonY = 1f
    private var moonEl = -30.0
    private var botC = 0
    private var cloudColor = 0
    private var sunColor = Color.WHITE
    private var caption = ""
    private var riseSetText = ""
    private var dayStart = -1L
    private var lastCompute = 0L
    private var shiftSlot = 0
    private var sunGlow: Shader? = null

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            handler.postDelayed(this, if (showText) 80L else 250L)
        }
    }

    init {
        clockPaint.color = Color.WHITE
        clockPaint.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        clockPaint.setShadowLayer(10f, 0f, 3f, 0xAA000000.toInt())
        datePaint.color = Color.WHITE
        datePaint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        datePaint.setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt())
        subPaint.color = 0xFFE6F0E6.toInt()
        subPaint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        subPaint.setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt())
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        keepScreenOn = true
        if (!running) {
            running = true
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        ridge.reset()
        ridge.moveTo(0f, hf)
        for (i in rx.indices) ridge.lineTo(rx[i] * wf, ry[i] * hf)
        ridge.lineTo(wf, hf)
        ridge.close()
        clockPaint.textSize = hf * 0.11f
        datePaint.textSize = hf * 0.036f
        subPaint.textSize = hf * 0.028f
        lastCompute = 0L
    }

    private fun normalize(a: Double): Double {
        var x = a % 360.0
        if (x > 180.0) x -= 360.0
        if (x < -180.0) x += 360.0
        return x
    }

    private fun sceneName(hour: Int, e: Double, am: Boolean): String = when {
        e < -18.0 -> hourNames[hour]
        e < -6.0 -> if (am) "Primeras luces" else "Crepúsculo"
        e < 2.0 -> if (am) "Amanecer" else "Puesta de sol"
        e < 15.0 -> if (am) "Cielo matutino" else "Luz cálida"
        else -> hourNames[hour]
    }

    private fun compute(now: Long) {
        lastCompute = now
        val p = SunCalc.position(now)
        elev = p.elevation
        morning = p.hourAngle < 0

        val (t, b) = SkyPalette.colors(elev)
        botC = b
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        sky.shader = LinearGradient(0f, 0f, 0f, h * 0.86f, t, b, Shader.TileMode.CLAMP)

        sunX = (0.5f + (p.hourAngle / 180.0).toFloat()).coerceIn(-0.1f, 1.1f)
        sunY = 0.84f - (elev / 90.0).toFloat() * 0.74f
        sunR = h * (0.042f + 0.014f * (1f - (elev.toFloat() / 25f).coerceIn(0f, 1f)))
        sunColor = when {
            elev < 3.0 -> lerpColor(0xFFFF7A1E.toInt(), 0xFFFFB347.toInt(), ((elev + 2.0) / 5.0).toFloat())
            else -> lerpColor(0xFFFFB347.toInt(), 0xFFFFF4C8.toInt(), ((elev - 3.0) / 20.0).toFloat())
        }
        val gc = (sunColor and 0x00FFFFFF)
        sunGlow = RadialGradient(
            sunX * w, sunY * h, sunR * 7f,
            intArrayOf(gc or 0x99000000.toInt(), gc or 0x00000000),
            null, Shader.TileMode.CLAMP
        )

        val mha = normalize(p.hourAngle + 180.0)
        moonX = 0.5f + (mha / 180.0).toFloat()
        moonEl = -elev
        moonY = 0.84f - (moonEl / 90.0).toFloat() * 0.74f

        val warm = 0xA0FFB985.toInt()
        val day = 0xB0FFFFFF.toInt()
        val nightC = 0x40303A55
        cloudColor = when {
            elev > 8.0 -> day
            elev > -2.0 -> lerpColor(warm, day, ((elev + 2.0) / 10.0).toFloat())
            elev > -12.0 -> lerpColor(nightC, warm, ((elev + 12.0) / 10.0).toFloat())
            else -> nightC
        }
        ground.color = lerpColor(botC, 0xFF000000.toInt(), 0.82f)

        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = now
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        shiftSlot = cal.get(Calendar.MINUTE) % 7 - 3
        caption = sceneName(hour, elev, morning)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        if (start != dayStart) {
            dayStart = start
            val (rise, set) = SunCalc.riseSet(start)
            val r = if (rise > 0) timeFmt.format(Date(rise)) else "--:--"
            val s = if (set > 0) timeFmt.format(Date(set)) else "--:--"
            riseSetText = "Amanecer $r  ·  Atardecer $s"
        }
    }

    override fun onDraw(c: Canvas) {
        val now = System.currentTimeMillis()
        if (lastCompute == 0L || now - lastCompute > 20_000L) compute(now)
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawRect(0f, 0f, w, h, sky)

        val tt = (now % 628318L) / 1000f

        // Estrellas
        val night = ((-4.0 - elev) / 12.0).coerceIn(0.0, 1.0).toFloat()
        if (night > 0.02f) {
            for (i in starX.indices) {
                val tw = 0.65f + 0.35f * sin(tt + starP[i])
                star.alpha = (255 * night * tw).toInt().coerceIn(0, 255)
                c.drawCircle(starX[i] * w, starY[i] * h, starR[i] * h / 540f, star)
            }
        }

        // Luna (solo cuando el Sol está bajo el horizonte)
        val moonVis = ((3.0 - elev) / 8.0).coerceIn(0.0, 1.0).toFloat()
        if (moonVis > 0.02f && moonEl > -4.0) {
            val mr = h * 0.04f
            val mx = moonX * w
            val my = moonY * h
            glow.shader = null
            glow.color = 0xFFDDE6FF.toInt()
            glow.alpha = (40 * moonVis).toInt()
            c.drawCircle(mx, my, mr * 2.6f, glow)
            body.color = 0xFFF4F1E6.toInt()
            body.alpha = (255 * moonVis).toInt()
            c.drawCircle(mx, my, mr, body)
            body.color = 0xFFD9D5C4.toInt()
            body.alpha = (150 * moonVis).toInt()
            c.drawCircle(mx - mr * 0.3f, my - mr * 0.2f, mr * 0.22f, body)
            c.drawCircle(mx + mr * 0.25f, my + mr * 0.3f, mr * 0.16f, body)
        }

        // Sol
        if (elev > -6.0) {
            val g = sunGlow
            if (g != null) {
                glow.alpha = 255
                glow.shader = g
                c.drawCircle(sunX * w, sunY * h, sunR * 7f, glow)
                glow.shader = null
            }
            body.color = sunColor
            body.alpha = 255
            c.drawCircle(sunX * w, sunY * h, sunR, body)
        }

        // Nubes
        cloud.color = cloudColor
        for (i in cloudY.indices) {
            val prog = ((now + cloudO[i]) % cloudP[i]).toFloat() / cloudP[i].toFloat()
            val cx = (prog * 1.5f - 0.25f) * w
            val cy = cloudY[i] * h
            val s = cloudS[i] * h / 540f
            c.drawOval(cx - 90f * s, cy - 22f * s, cx + 90f * s, cy + 22f * s, cloud)
            c.drawOval(cx - 55f * s, cy - 42f * s, cx + 25f * s, cy + 6f * s, cloud)
            c.drawOval(cx - 5f * s, cy - 34f * s, cx + 65f * s, cy + 8f * s, cloud)
        }

        // Silueta del Nevado de Toluca
        c.drawPath(ridge, ground)

        if (!showText) return

        // Reloj y fecha (se desplazan unos píxeles cada minuto para evitar marcas en pantallas OLED)
        val tx = w * 0.06f + shiftSlot * w * 0.006f
        val ty = shiftSlot * h * 0.004f
        val now0 = Date(now)
        c.drawText(timeFmt.format(now0), tx, h * 0.17f + ty, clockPaint)
        c.drawText(dateFmt.format(now0).replaceFirstChar { it.uppercase() }, tx, h * 0.22f + ty, datePaint)
        c.drawText("Toluca  ·  $caption", tx, h * 0.265f + ty, subPaint)
        c.drawText(riseSetText, tx, h * 0.305f + ty, subPaint)
    }
}
