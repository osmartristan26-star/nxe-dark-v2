package com.nxedark.tv

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.net.URL

class NowPlaying(val title: String, val artist: String, val cover: Bitmap?, val playing: Boolean)

/**
 * Observa la sesión multimedia de Spotify (título, artista, portada, estado) y permite pausar,
 * reproducir y cambiar de canción. Necesita el acceso a notificaciones concedido a MediaListenerService.
 * onChange(nowPlaying, permisoOk) siempre se llama en el hilo principal.
 */
class SpotifyWatcher(
    private val ctx: Context,
    private val onChange: (NowPlaying?, Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerName = ComponentName(ctx, MediaListenerService::class.java)

    private var controller: MediaController? = null
    private var started = false
    private var coverUri: String? = null
    private var coverBmp: Bitmap? = null
    private var lastSrc: Bitmap? = null
    private var lastScaled: Bitmap? = null

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(list) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
        }

        override fun onSessionDestroyed() {
            controller = null
            publish()
        }
    }

    fun start() {
        if (started) {
            publish()
            return
        }
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, listenerName, handler)
            started = true
            attach(msm.getActiveSessions(listenerName))
        } catch (e: SecurityException) {
            started = false
            onChange(null, false)
        } catch (e: Exception) {
            started = false
            onChange(null, true)
        }
    }

    fun stop() {
        if (started) {
            try {
                msm.removeOnActiveSessionsChangedListener(sessionsListener)
            } catch (e: Exception) {
            }
            started = false
        }
        controller?.unregisterCallback(callback)
        controller = null
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun next() {
        controller?.transportControls?.skipToNext()
    }

    fun previous() {
        controller?.transportControls?.skipToPrevious()
    }

    private fun attach(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.packageName.startsWith("com.spotify") }
        if (c?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = c
            c?.registerCallback(callback, handler)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        if (c == null) {
            onChange(null, true)
            return
        }
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) {
            onChange(null, true)
            return
        }
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        var cover: Bitmap? = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (cover == null) {
            val uri = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (uri != null) {
                if (uri == coverUri) {
                    cover = coverBmp
                } else {
                    coverUri = uri
                    coverBmp = null
                    loadCover(uri)
                }
            }
        }
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        val shown = if (cover != null) scaled(cover) else null
        onChange(NowPlaying(title, artist, shown, playing), true)
    }

    private fun scaled(b: Bitmap): Bitmap {
        if (b === lastSrc) return lastScaled ?: b
        val m = maxOf(b.width, b.height)
        val out = if (m <= 640) {
            b
        } else {
            val f = 640f / m
            Bitmap.createScaledBitmap(b, (b.width * f).toInt(), (b.height * f).toInt(), true)
        }
        lastSrc = b
        lastScaled = out
        return out
    }

    private fun loadCover(uri: String) {
        Thread {
            var bmp: Bitmap? = null
            try {
                val u = Uri.parse(uri)
                val stream = when (u.scheme) {
                    "http", "https" -> {
                        val conn = URL(uri).openConnection()
                        conn.connectTimeout = 5000
                        conn.readTimeout = 5000
                        conn.getInputStream()
                    }
                    "content", "file", "android.resource" -> ctx.contentResolver.openInputStream(u)
                    else -> null
                }
                if (stream != null) {
                    stream.use { bmp = BitmapFactory.decodeStream(it) }
                }
            } catch (e: Exception) {
            }
            val result = bmp
            handler.post {
                if (uri == coverUri) {
                    coverBmp = result
                    if (result != null) publish()
                }
            }
        }.start()
    }
}
