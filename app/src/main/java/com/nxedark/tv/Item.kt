package com.nxedark.tv

import android.graphics.drawable.Drawable

data class Item(
    val label: String,
    val pkg: String? = null,
    val icon: (() -> Drawable?)? = null,
    val glyph: String? = null,
    val green: Boolean = false,
    val action: () -> Unit
)
