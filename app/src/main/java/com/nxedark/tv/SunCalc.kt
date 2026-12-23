package com.nxedark.tv

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Posición del Sol para Toluca, Estado de México (cálculo astronómico de baja precisión, sin red). */
object SunCalc {
    const val LAT = 19.2826
    const val LON = -99.6557

    class Pos(val elevation: Double, val hourAngle: Double)

    private fun norm360(x: Double): Double {
        val r = x % 360.0
        return if (r < 0) r + 360.0 else r
    }

    fun position(utcMillis: Long): Pos {
        val jd = utcMillis / 86400000.0 + 2440587.5
        val n = jd - 2451545.0
        val l = norm360(280.460 + 0.9856474 * n)
        val g = Math.toRadians(norm360(357.528 + 0.9856003 * n))
        val lambda = Math.toRadians(l + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val eps = Math.toRadians(23.439 - 0.0000004 * n)
        val ra = atan2(cos(eps) * sin(lambda), cos(lambda))
        val dec = asin(sin(eps) * sin(lambda))
        val gmst = norm360(280.46061837 + 360.98564736629 * n)
        var ha = norm360(gmst + LON - Math.toDegrees(ra))
        if (ha > 180.0) ha -= 360.0
        val lat = Math.toRadians(LAT)
        val h = Math.toRadians(ha)
        val sinEl = sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(h)
        val el = Math.toDegrees(asin(sinEl.coerceIn(-1.0, 1.0)))
        return Pos(el, ha)
    }

    /** Devuelve (amanecer, atardecer) en milisegundos UTC para el día local que empieza en dayStartUtc. */
    fun riseSet(dayStartUtc: Long): Pair<Long, Long> {
        var rise = -1L
        var set = -1L
        var prev = position(dayStartUtc).elevation
        var m = 1
        while (m <= 1440) {
            val t = dayStartUtc + m * 60_000L
            val e = position(t).elevation
            if (rise < 0 && prev < -0.833 && e >= -0.833) rise = t
            if (set < 0 && prev >= -0.833 && e < -0.833) set = t
            prev = e
            m++
        }
        return Pair(rise, set)
    }
}
