package com.nxedark.tv

import android.service.dreams.DreamService

/** Salvapantallas del sistema: cielo de Toluca según la hora y la fecha. Funciona sin conexión. */
class SkyDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        setContentView(SkyView(this))
    }
}
