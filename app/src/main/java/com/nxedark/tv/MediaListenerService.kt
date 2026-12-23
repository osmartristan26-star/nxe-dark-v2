package com.nxedark.tv

import android.service.notification.NotificationListenerService

/**
 * Servicio vacío. Existe solo para que el sistema pueda concederle a la app el "acceso a notificaciones",
 * que es el permiso que Android exige para leer la canción y la portada que publica Spotify.
 */
class MediaListenerService : NotificationListenerService()
