package com.nxedark.tv

import android.content.Context
import java.util.TimeZone

object Nxe {
    val BLACK = 0xFF050805.toInt()
    val GREEN = 0xFF107C10.toInt()
    val NEON = 0xFF39FF14.toInt()
    val GRAY = 0xFF7C8C7C.toInt()
    val WHITE = 0xFFFFFFFF.toInt()

    // Toluca usa UTC-6 fijo desde octubre de 2022 (sin horario de verano).
    // Se fija aquí para no depender de que el televisor tenga datos de zona horaria al día.
    val MX_TZ: TimeZone = TimeZone.getTimeZone("GMT-06:00")
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
