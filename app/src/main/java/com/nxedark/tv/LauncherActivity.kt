package com.nxedark.tv

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla principal "NXE Dark" con la disposición del dashboard del Xbox 360 (2011):
 * pestañas arriba (inicio, aplicaciones, multimedia, entradas, sistema) y mosaicos debajo.
 * Se maneja con flechas, OK, Atrás, teclado, mouse o un mando Bluetooth genérico.
 */
class LauncherActivity : Activity() {

    private val tabNames = listOf("inicio", "aplicaciones", "multimedia", "entradas", "sistema")

    private lateinit var tabViews: List<TextView>
    private lateinit var scroller: HorizontalScrollView
    private lateinit var stage: FrameLayout
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var watcher: SpotifyWatcher

    private var sw = 0
    private var sh = 0
    private var rowH = 0
    private var gap = 0
    private var x0 = 0
    private var pad = 0
    private var stageH = 0

    private var selected = 0
    private val tileViews = ArrayList<TileView>()
    private var spotifyTile: TileView? = null
    private var playing: NowPlaying? = null
    private var spotifyOk = true
    private var lastStick = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("nxe", MODE_PRIVATE) }
    private val faceLight: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val faceMedium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private val timeFmt = SimpleDateFormat("HH:mm", Locale("es", "MX")).apply { timeZone = Nxe.MX_TZ }
    private val dateFmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "MX")).apply { timeZone = Nxe.MX_TZ }
    private val tick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 10_000)
        }
    }

    private val defaultFavs = listOf(
        "com.google.android.youtube.tv",
        "com.netflix.ninja",
        "com.amazon.amazonvideo.livingroom"
    )

    // ---------- Ciclo de vida ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dm = resources.displayMetrics
        sw = dm.widthPixels
        sh = dm.heightPixels
        gap = maxOf(dp(4), (sh * 0.009f).toInt())
        pad = dp(14)
        var r = ((sh * 0.60f - 2 * gap) / 3f).toInt()
        val byWidth = ((sw - 2 * dp(40) - 3 * gap) / 6.36f).toInt()
        if (byWidth < r) r = byWidth
        rowH = r
        stageH = 3 * rowH + 2 * gap + 2 * pad
        val totalW = (6.36f * rowH).toInt() + 3 * gap
        x0 = maxOf(dp(40), (sw - totalW) / 2)

        watcher = SpotifyWatcher(this) { np, ok ->
            playing = np
            spotifyOk = ok
            applyNowPlaying()
        }

        val root = FrameLayout(this)
        root.setBackgroundColor(Nxe.BLACK)
        // Fondo: el cielo de Toluca oscurecido (como el paisaje desenfocado del Xbox).
        root.addView(SkyView(this, false), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        val scrim = View(this)
        scrim.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xB0000A02.toInt(), 0xD0000A02.toInt(), 0xF2000000.toInt())
        )
        root.addView(scrim, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // Pestañas
        val tabRow = LinearLayout(this)
        tabRow.orientation = LinearLayout.HORIZONTAL
        tabRow.gravity = Gravity.BOTTOM
        tabViews = tabNames.mapIndexed { i, n -> makeTab(i, n) }
        tabViews.forEach { tabRow.addView(it) }
        val tabLp = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        tabLp.leftMargin = x0 - dp(8)
        tabLp.topMargin = (sh * 0.07f).toInt()
        root.addView(tabRow, tabLp)

        // Reloj arriba a la derecha
        val clockBox = LinearLayout(this)
        clockBox.orientation = LinearLayout.VERTICAL
        clockBox.gravity = Gravity.END
        clock = TextView(this)
        clock.textSize = 30f
        clock.typeface = faceLight
        clock.setTextColor(Nxe.WHITE)
        date = TextView(this)
        date.textSize = 14f
        date.setTextColor(0xFF9CC79C.toInt())
        clockBox.addView(clock)
        clockBox.addView(date)
        val cLp = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END or Gravity.TOP)
        cLp.topMargin = (sh * 0.045f).toInt()
        cLp.rightMargin = x0
        root.addView(clockBox, cLp)

        // Zona de mosaicos (se desplaza en horizontal cuando hay muchos)
        scroller = HorizontalScrollView(this)
        scroller.isHorizontalScrollBarEnabled = false
        scroller.overScrollMode = View.OVER_SCROLL_NEVER
        scroller.clipChildren = false
        scroller.clipToPadding = false
        stage = FrameLayout(this)
        stage.clipChildren = false
        scroller.addView(stage, FrameLayout.LayoutParams(sw, stageH))
        val sLp = FrameLayout.LayoutParams(MATCH_PARENT, stageH)
        sLp.topMargin = (sh * 0.20f).toInt() - pad
        root.addView(scroller, sLp)

        // Ayuda de botones abajo a la izquierda
        val hints = LinearLayout(this)
        hints.orientation = LinearLayout.HORIZONTAL
        hints.gravity = Gravity.CENTER_VERTICAL
        addHint(hints, "A", 0xFF3FA535.toInt(), "Seleccionar")
        addHint(hints, "B", 0xFFD2382F.toInt(), "Atrás")
        addHint(hints, "X", 0xFF1F7FD6.toInt(), "Favorito")
        addHint(hints, "Y", 0xFFE8B21D.toInt(), "Spotify: pausa/play")
        val hLp = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.START)
        hLp.leftMargin = x0
        hLp.bottomMargin = (sh * 0.05f).toInt()
        root.addView(hints, hLp)

        setContentView(root)
        styleTabs()
    }

    override fun onResume() {
        super.onResume()
        showPage(false)
        updateClock()
        handler.removeCallbacks(tick)
        handler.post(tick)
        watcher.start()
        stage.post {
            if (currentFocus == null) {
                (tileViews.firstOrNull() ?: tabViews[selected]).requestFocus()
            }
        }
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        watcher.stop()
        super.onPause()
    }

    // Botón Inicio pulsado estando ya en el launcher: volver a la pestaña "inicio".
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        goTab(0, true)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        goUp()
    }

    // ---------- Entrada: teclas, mando y mouse ----------

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> if (navigate(View.FOCUS_UP, true)) return true
                KeyEvent.KEYCODE_DPAD_DOWN -> if (navigate(View.FOCUS_DOWN, true)) return true
                KeyEvent.KEYCODE_BUTTON_B -> {
                    goUp()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    cycleTab(-1)
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    cycleTab(1)
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_START -> {
                    goTab(0, true)
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    val f = currentFocus
                    if (f is TileView) {
                        val current = f.item
                        if (current != null) onLongPress(current)
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    watcher.playPause()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L2 -> {
                    watcher.previous()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R2 -> {
                    watcher.next()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(e)
    }

    // Palanca izquierda del mando: mueve el foco (la cruceta ya llega como flechas).
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if ((ev.source and InputDevice.SOURCE_JOYSTICK) != 0 && ev.action == MotionEvent.ACTION_MOVE) {
            val x = ev.getAxisValue(MotionEvent.AXIS_X)
            val y = ev.getAxisValue(MotionEvent.AXIS_Y)
            val now = SystemClock.uptimeMillis()
            if (now - lastStick > 220) {
                val dir = when {
                    x > 0.6f -> View.FOCUS_RIGHT
                    x < -0.6f -> View.FOCUS_LEFT
                    y > 0.6f -> View.FOCUS_DOWN
                    y < -0.6f -> View.FOCUS_UP
                    else -> 0
                }
                if (dir != 0) {
                    lastStick = now
                    navigate(dir, false)
                    return true
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    /** Reglas de salto entre pestañas y mosaicos. Devuelve true si movió el foco. */
    private fun navigate(dir: Int, boundaryOnly: Boolean): Boolean {
        val f = currentFocus ?: return false
        val onTab = tabViews.any { it === f }
        if (dir == View.FOCUS_DOWN && onTab) {
            val t = tileViews.firstOrNull()
            if (t != null) {
                t.requestFocus()
                return true
            }
            return false
        }
        if (dir == View.FOCUS_UP && f is TileView && f.top < pad + rowH / 2) {
            tabViews[selected].requestFocus()
            return true
        }
        if (boundaryOnly) return false
        val n = f.focusSearch(dir) ?: return false
        n.requestFocus()
        return true
    }

    private fun goUp() {
        val f = currentFocus
        if (f is TileView) {
            tabViews[selected].requestFocus()
        } else if (selected != 0) {
            goTab(0, true)
        }
    }

    private fun cycleTab(d: Int) {
        goTab((selected + d + tabNames.size) % tabNames.size, true)
    }

    // ---------- Pestañas y páginas ----------

    private fun makeTab(i: Int, name: String): TextView {
        val tv = TextView(this)
        tv.text = name
        tv.isFocusable = true
        tv.isFocusableInTouchMode = false
        tv.isClickable = true
        tv.setPadding(dp(8), dp(4), dp(20), dp(6))
        tv.setOnFocusChangeListener { _, has ->
            if (has && i != selected) goTab(i, false)
            styleTabs()
        }
        tv.setOnClickListener { goTab(i, true) }
        return tv
    }

    private fun styleTabs() {
        tabViews.forEachIndexed { i, tv ->
            val sel = i == selected
            tv.textSize = if (sel) 32f else 22f
            tv.typeface = if (sel) faceMedium else faceLight
            tv.setTextColor(
                when {
                    tv.hasFocus() -> Nxe.NEON
                    sel -> Nxe.WHITE
                    else -> 0x88FFFFFF.toInt()
                }
            )
        }
    }

    private fun goTab(i: Int, focusContent: Boolean) {
        selected = i
        styleTabs()
        showPage(focusContent)
    }

    private fun showPage(focusContent: Boolean) {
        tileViews.clear()
        spotifyTile = null
        stage.removeAllViews()
        scroller.scrollTo(0, 0)
        if (selected == 0) {
            buildHome()
        } else {
            val items = when (selected) {
                1 -> appItems()
                2 -> mediaItems()
                3 -> inputItems()
                else -> systemItems()
            }
            buildFlow(items)
        }
        stage.alpha = 0f
        stage.translationX = dp(36).toFloat()
        stage.animate().alpha(1f).translationX(0f).setDuration(180).start()
        if (focusContent) stage.post { tileViews.firstOrNull()?.requestFocus() }
    }

    private fun setStageWidth(w: Int) {
        stage.layoutParams = FrameLayout.LayoutParams(w, stageH)
    }

    private fun put(item: Item, x: Int, y: Int, w: Int, h: Int): TileView {
        val t = TileView(this)
        t.bind(item)
        val lp = FrameLayout.LayoutParams(w, h)
        lp.leftMargin = x
        lp.topMargin = y
        t.setOnClickListener { item.action() }
        t.setOnLongClickListener {
            if (item.pkg != null) {
                onLongPress(item)
                true
            } else {
                false
            }
        }
        stage.addView(t, lp)
        tileViews.add(t)
        return t
    }

    /** INICIO: misma rejilla que el dashboard de referencia, con el widget de Spotify en el mosaico grande. */
    private fun buildHome() {
        setStageWidth(sw)
        val wl = (1.43f * rowH).toInt()
        val wh = (1.75f * rowH).toInt()
        val xM = x0 + wl + gap
        val xH2 = xM + wh + gap
        val xR = xH2 + wh + gap
        val y0 = pad
        val y1 = pad + rowH + gap
        val y2 = pad + 2 * (rowH + gap)

        val favs = favItems()
        put(favs[0], x0, y0, wl, rowH)
        put(Item("Aplicaciones", glyph = "apps", green = true) { goTab(1, true) }, x0, y1, wl, rowH)
        put(Item("Salvapantallas", glyph = "moon", green = true) { openPreview() }, x0, y2, wl, rowH)

        val widget = put(
            Item("Spotify", glyph = "music", green = true) { widgetClick() },
            xM, y0, 2 * wh + gap, 2 * rowH + gap
        )
        widget.setOnLongClickListener {
            openPkg("com.spotify.tv.android")
            true
        }
        spotifyTile = widget
        applyNowPlaying()

        put(Item("TV y entradas", glyph = "tv", green = true) { goTab(3, true) }, xM, y2, wh, rowH)
        put(Item("Configuración", glyph = "gear", green = true) { openSettings(Settings.ACTION_SETTINGS) }, xH2, y2, wh, rowH)

        put(favs[1], xR, y0, wl, rowH)
        put(favs[2], xR, y1, wl, rowH)
        put(favs[3], xR, y2, wl, rowH)
    }

    /** Otras pestañas: mosaicos pequeños en 3 filas, que se desplazan hacia la derecha. */
    private fun buildFlow(items: List<Item>) {
        val wh = (1.75f * rowH).toInt()
        val cols = (items.size + 2) / 3
        setStageWidth(maxOf(sw, 2 * x0 + cols * (wh + gap)))
        items.forEachIndexed { i, item ->
            val col = i / 3
            val row = i % 3
            put(item, x0 + col * (wh + gap), pad + row * (rowH + gap), wh, rowH)
        }
    }

    private fun favItems(): List<Item> {
        val out = ArrayList<Item>()
        for (pkg in loadFavs()) {
            if (out.size >= 4) break
            val item = appItem(pkg)
            if (item != null) out.add(item)
        }
        while (out.size < 4) {
            out.add(Item("Añadir app", glyph = "star") { goTab(1, true) })
        }
        return out
    }

    // ---------- Spotify ----------

    private fun applyNowPlaying() {
        val t = spotifyTile ?: return
        val np = playing
        if (!spotifyOk) {
            t.showWidget(null, "Spotify", "Falta activar el acceso (ver README)", "SPOTIFY")
        } else if (np == null) {
            t.showWidget(null, "Spotify", "Pulsa OK para abrir", "SPOTIFY")
        } else {
            t.showWidget(np.cover, np.title, np.artist, if (np.playing) "SPOTIFY · REPRODUCIENDO" else "SPOTIFY · EN PAUSA")
        }
    }

    private fun widgetClick() {
        if (spotifyOk && playing != null) watcher.playPause() else openPkg("com.spotify.tv.android")
    }

    private fun openPkg(pkg: String) {
        val i = launchIntentFor(pkg)
        if (i == null || !launch(i)) toast("No se pudo abrir la aplicación")
    }

    // ---------- Reloj ----------

    private fun updateClock() {
        val now = Date()
        clock.text = timeFmt.format(now)
        date.text = dateFmt.format(now).replaceFirstChar { it.uppercase() }
    }

    private fun addHint(parent: LinearLayout, letter: String, color: Int, text: String) {
        val badge = TextView(this)
        badge.text = letter
        badge.gravity = Gravity.CENTER
        badge.textSize = 13f
        badge.typeface = Typeface.DEFAULT_BOLD
        badge.setTextColor(Nxe.WHITE)
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(color)
        badge.background = bg
        parent.addView(badge, LinearLayout.LayoutParams(dp(26), dp(26)))
        val t = TextView(this)
        t.text = text
        t.textSize = 14f
        t.gravity = Gravity.CENTER_VERTICAL
        t.setTextColor(0xFFDDE8DD.toInt())
        t.setPadding(dp(8), 0, dp(28), 0)
        parent.addView(t, LinearLayout.LayoutParams(WRAP_CONTENT, dp(26)))
    }

    // ---------- Favoritos ----------

    private fun loadFavs(): List<String> {
        val s = prefs.getString("fav", null)
        if (s == null) {
            val d = defaultFavs.filter { launchIntentFor(it) != null }
            saveFavs(d)
            return d
        }
        return if (s.isEmpty()) emptyList() else s.split("|")
    }

    private fun saveFavs(l: List<String>) {
        prefs.edit().putString("fav", l.joinToString("|")).apply()
    }

    private fun onLongPress(item: Item) {
        val pkg = item.pkg ?: return
        val favs = loadFavs().toMutableList()
        if (favs.contains(pkg)) {
            favs.remove(pkg)
            toast("Quitado de Inicio: ${item.label}")
        } else {
            favs.add(0, pkg)
            toast("Añadido a Inicio: ${item.label}")
        }
        saveFavs(favs)
        if (selected == 0) showPage(false)
    }

    // ---------- Contenido de cada pestaña ----------

    private fun appItems(): List<Item> {
        val seen = HashSet<String>()
        val out = ArrayList<Item>()
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val q = Intent(Intent.ACTION_MAIN).addCategory(cat)
            for (ri in packageManager.queryIntentActivities(q, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || !seen.add(pkg)) continue
                val item = appItem(pkg)
                if (item != null) out.add(item)
            }
        }
        out.sortBy { it.label.lowercase() }
        return out
    }

    private fun mediaItems(): List<Item> {
        val cands = listOf(
            Triple("com.tcl.videoplayer", "Vídeos", "video"),
            Triple("com.tcl.audioplayer", "Música", "music"),
            Triple("com.tcl.imageplayer", "Fotos", "photo"),
            Triple("com.tcl.ui_mediaCenter", "Centro multimedia", "apps"),
            Triple("com.spotify.tv.android", "Spotify", "music"),
            Triple("com.google.android.youtube.tv", "YouTube", "video"),
            Triple("com.google.android.youtube.tvmusic", "YouTube Music", "music"),
            Triple("com.google.android.videos", "Google TV", "video")
        )
        val out = ArrayList<Item>()
        for ((pkg, label, glyph) in cands) {
            val item = appItem(pkg, label, glyph)
            if (item != null) out.add(item)
        }
        if (out.isEmpty()) out.add(Item("Buscar en aplicaciones", glyph = "apps", green = true) { goTab(1, true) })
        return out
    }

    private fun inputItems(): List<Item> {
        val out = ArrayList<Item>()
        try {
            val tvm = getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            val list = tvm?.tvInputList
            if (list != null) {
                for (info in list) {
                    val custom = info.loadCustomLabel(this)?.toString()
                    val label = if (!custom.isNullOrBlank()) custom else (info.loadLabel(this)?.toString() ?: info.id)
                    val g = if (info.isPassthroughInput) "hdmi" else "tv"
                    out.add(Item(label, glyph = g, green = true) { openInput(info) })
                }
            }
        } catch (e: Exception) {
            // Si el firmware no permite listar entradas, se muestra el acceso genérico.
        }
        if (out.isEmpty()) out.add(Item("TV y entradas", glyph = "tv", green = true) { openTvApp() })
        return out
    }

    private fun systemItems(): List<Item> = listOf(
        Item("Configuración", glyph = "gear", green = true) { openSettings(Settings.ACTION_SETTINGS) },
        Item("Wi-Fi", glyph = "wifi", green = true) { openSettings(Settings.ACTION_WIFI_SETTINGS) },
        Item("Bluetooth y mandos", glyph = "bt", green = true) { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) },
        Item("Pantalla", glyph = "screen", green = true) { openSettings(Settings.ACTION_DISPLAY_SETTINGS) },
        Item("Sonido", glyph = "sound", green = true) { openSettings(Settings.ACTION_SOUND_SETTINGS) },
        Item("Aplicaciones", glyph = "apps", green = true) { openSettings(Settings.ACTION_APPLICATION_SETTINGS) },
        Item("Información del TV", glyph = "info", green = true) { openSettings(Settings.ACTION_DEVICE_INFO_SETTINGS) },
        Item("Ajuste de salvapantallas", glyph = "moon", green = true) { openSettings(Settings.ACTION_DREAM_SETTINGS) },
        Item("Vista previa: Cielo de Toluca", glyph = "moon", green = true) { openPreview() },
        Item("Launcher original de Google", glyph = "home", green = true) {
            val i = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setComponent(ComponentName("com.google.android.tvlauncher", "com.google.android.tvlauncher.MainActivity"))
            if (!launch(i)) toast("No se pudo abrir el launcher original")
        }
    )

    // ---------- Utilidades ----------

    private fun launchIntentFor(pkg: String): Intent? =
        packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: packageManager.getLaunchIntentForPackage(pkg)

    private fun appIcon(pkg: String): Drawable? = try {
        packageManager.getApplicationBanner(pkg) ?: packageManager.getApplicationIcon(pkg)
    } catch (e: Exception) {
        null
    }

    private fun appItem(pkg: String, labelOverride: String? = null, glyph: String? = null): Item? {
        val intent = launchIntentFor(pkg) ?: return null
        val label = labelOverride ?: try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            return null
        }
        return Item(label, pkg, { appIcon(pkg) }, glyph) {
            if (!launch(intent)) toast("No se pudo abrir $label")
        }
    }

    private fun launch(i: Intent): Boolean {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun openPreview() {
        if (!launch(Intent(this, SkyPreviewActivity::class.java))) toast("No se pudo abrir la vista previa")
    }

    private fun openSettings(action: String) {
        if (!launch(Intent(action))) toast("No disponible en este televisor")
    }

    private fun openInput(info: TvInputInfo) {
        val uri = if (info.isPassthroughInput) {
            TvContract.buildChannelUriForPassthroughInput(info.id)
        } else {
            TvContract.Channels.CONTENT_URI
        }
        if (!launch(Intent(Intent.ACTION_VIEW, uri))) openTvApp()
    }

    private fun openTvApp() {
        val i = launchIntentFor("com.tcl.tv")
        if (i == null || !launch(i)) toast("Usa el botón de fuente del televisor")
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
