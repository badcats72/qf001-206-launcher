package fr.auto.launcher206

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale

/**
 * Écoute des notifications : donne le droit de lire la musique en cours (Spotify),
 * et sert à savoir si Waze tourne encore en arrière-plan (il affiche alors
 * sa notification « Waze est ouvert »).
 */
class MediaListener : NotificationListenerService() {
    companion object {
        @Volatile var instance: MediaListener? = null
        /** Appelé quand Waze affiche sa notification (= il vient de passer en arrière-plan). */
        @Volatile var onWazeBackground: (() -> Unit)? = null

        fun hasNotification(pkg: String): Boolean = try {
            val i = instance
            if (i == null) android.util.Log.w("206L", "listener non connecté")
            i?.activeNotifications?.any { it.packageName == pkg } == true
        } catch (e: Exception) { android.util.Log.w("206L", "activeNotifications: $e"); false }
    }

    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }
    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?) {
        if (sbn?.packageName == Prefs.navApp(this)) onWazeBackground?.invoke()
    }
}

class MainActivity : Activity() {

    companion object {
        /** Mis à true au réveil de l'autoradio par le service : lancer Waze / préparer Spotify. */
        @Volatile var pendingAutostart = false
        /** Bouton physique GPS : ouvrir Waze dans son cadre. */
        @Volatile var pendingOpenWaze = false
        @Volatile var current: MainActivity? = null
    }

    /** Au réveil : Waze dans son cadre et Spotify prêt (en pause), selon les réglages. */
    fun runAutostartIfPending() {
        if (pendingOpenWaze && isResumed) {
            pendingOpenWaze = false
            handler.postDelayed({
                if (AppLauncher.navRunning(this)) restoreWazeIfRunning()
                else AppLauncher.launchWaze(this, wazePanel)
            }, 300)
        }
        if (!pendingAutostart || !isResumed) return
        pendingAutostart = false
        handler.postDelayed({
            if (Prefs.autoWaze(this)) {
                if (AppLauncher.navRunning(this)) restoreWazeIfRunning()
                else AppLauncher.launchWaze(this, wazePanel)
            }
            if (Prefs.autoSpotify(this) && controller == null) startSpotifyInBackground()
        }, 1200)
    }

    private lateinit var wazePanel: View
    private lateinit var wazeModeText: TextView
    private lateinit var spotifyPanel: View
    private lateinit var albumArt: ImageView
    private lateinit var trackTitle: TextView
    private lateinit var trackArtist: TextView
    private lateinit var trackProgress: ProgressBar
    private lateinit var consoText: TextView
    private lateinit var dock: LinearLayout
    private lateinit var btnLaunchSpotify: View
    private lateinit var forceStopIcon: ImageView
    private lateinit var forceStopButton: View
    private lateinit var forceStopText: TextView
    private var forceStopArmed = false
    private var isResumed = false
    private var lastWazeRestore = 0L
    private val restoreWazeCheck = Runnable { restoreWazeIfRunning() }
    private val disarmForceStop = Runnable { setForceStopArmed(false) }

    private val handler = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var mediaPermissionMissing = false

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> pickController(list) }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = renderMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = renderMedia()
        override fun onSessionDestroyed() = setController(null)
    }

    private val ticker = object : Runnable {
        override fun run() { updateProgress(); handler.postDelayed(this, 1000) }
    }

    /**
     * Bouton physique GPS : l'autoradio ouvre « l'appli de navigation » (= nous) avec un
     * lancement classique (catégorie LAUNCHER), alors que le bouton Maison utilise HOME.
     */
    private fun checkGpsButton(i: Intent?) {
        val cats = i?.categories ?: return
        if (Intent.CATEGORY_LAUNCHER in cats && Intent.CATEGORY_HOME !in cats) pendingOpenWaze = true
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        checkGpsButton(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Palette.applyTheme(this)   // couleur choisie (menu Personnaliser)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        if (savedInstanceState == null) checkGpsButton(intent)

        wazePanel = findViewById(R.id.wazePanel)
        wazeModeText = findViewById(R.id.wazeModeText)
        spotifyPanel = findViewById(R.id.spotifyPanel)
        albumArt = findViewById(R.id.albumArt)
        trackTitle = findViewById(R.id.trackTitle)
        trackArtist = findViewById(R.id.trackArtist)
        trackProgress = findViewById(R.id.trackProgress)
        consoText = findViewById(R.id.consoText)
        dock = findViewById(R.id.dock)
        btnLaunchSpotify = findViewById(R.id.btnLaunchSpotify)
        findViewById<TextView>(R.id.btnLaunchSpotifyText).text = tr("LANCER", "START")
        forceStopIcon = findViewById(R.id.forceStopIcon)
        forceStopButton = findViewById(R.id.forceStopButton)
        forceStopText = findViewById(R.id.forceStopText)
        btnLaunchSpotify.setOnClickListener {
            if (mediaPermissionMissing) onSpotifyPanelTap() else startSpotifyInBackground()
        }

        // Waze : lancé uniquement quand on touche le cadre
        wazePanel.setOnClickListener { AppLauncher.launchWaze(this, wazePanel) }
        wazePanel.setOnLongClickListener {
            Prefs.setWazeInFrame(this, !Prefs.wazeInFrame(this))
            updateWazeModeText(); true
        }

        // Spotify : affichage seul (les commandes sont sur l'autoradio).
        // Toucher la zone ouvre Spotify ; le lecteur n'écoute QUE Spotify (voir pickController).
        spotifyPanel.setOnClickListener { onSpotifyPanelTap() }

        // Voiture
        findViewById<View>(R.id.carPanel).setOnClickListener {
            startActivity(Intent(this, CarActivity::class.java))
        }

        // Dock
        findViewById<View>(R.id.allAppsButton).setOnClickListener {
            startActivity(Intent(this, AppDrawerActivity::class.java))
        }
        // Fermer Waze : 1er appui = armé (« ENCORE ? » 3 s), 2e appui = fermeture
        forceStopButton.setOnClickListener {
            if (forceStopArmed) {
                setForceStopArmed(false)
                Prefs.navApp(this).let { nav -> AppLauncher.navStarted = false; ForceStopper.forceStop(this, nav, AppLauncher.navName(this)) }
            } else {
                setForceStopArmed(true)
            }
        }
    }

    private fun setForceStopArmed(armed: Boolean) {
        forceStopArmed = armed
        handler.removeCallbacks(disarmForceStop)
        forceStopButton.background = getDrawable(if (armed) R.drawable.bg_danger_filled else R.drawable.bg_button_quiet)
        // Même carré : l'icône est remplacée par « FERMER WAZE ? »
        forceStopIcon.visibility = if (armed) View.GONE else View.VISIBLE
        forceStopText.visibility = if (armed) View.VISIBLE else View.GONE
        if (armed) handler.postDelayed(disarmForceStop, 3000)
    }

    private var look = ""

    override fun onResume() {
        super.onResume()
        // Couleur / silhouette changées dans le menu Personnaliser : on redessine l'accueil
        if (look.isNotEmpty() && Palette.lookKey(this) != look) { recreate(); return }
        look = Palette.lookKey(this)
        ForceStopper.ensureServiceEnabled(this)
        isResumed = true
        current = this
        handler.post { runAutostartIfPending() }
        // Si Waze tourne encore en arrière-plan (bouton Maison…), on le remet dans son cadre
        MediaListener.onWazeBackground = { handler.post { if (isResumed) restoreWazeIfRunning() } }
        handler.removeCallbacks(restoreWazeCheck)
        handler.postDelayed(restoreWazeCheck, 700)
        updateWazeModeText()
        buildDock()
        refreshConso()
        connectMedia()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        isResumed = false
        handler.removeCallbacks(restoreWazeCheck)
        handler.removeCallbacks(ticker)
    }

    override fun onDestroy() {
        msm?.removeOnActiveSessionsChangedListener(sessionsListener)
        controller?.unregisterCallback(mediaCallback)
        super.onDestroy()
    }

    @Deprecated("Lanceur : le bouton retour ne quitte pas l'accueil")
    override fun onBackPressed() { /* rien */ }

    // ---------- Waze ----------

    private fun updateWazeModeText() {
        val name = AppLauncher.navName(this)
        findViewById<TextView>(R.id.navTapText).text = tr("Toucher pour lancer $name", "Tap to open $name")
        forceStopText.text = tr("FERMER\n${name.uppercase()} ?", "CLOSE\n${name.uppercase()}?")
        wazeModeText.text = if (Prefs.wazeInFrame(this))
            tr("S'ouvre dans ce cadre · appui long : plein écran", "Opens in this frame · long press: full screen")
        else
            tr("S'ouvre en plein écran · appui long : dans le cadre", "Opens full screen · long press: in the frame")
    }

    /** Remet Waze dans son cadre s'il tourne encore en arrière-plan (jamais s'il a été fermé). */
    private fun restoreWazeIfRunning() {
        if (!isResumed || !Prefs.wazeInFrame(this)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastWazeRestore < 2000) return
        val running = AppLauncher.navRunning(this)
        if (!running) return
        lastWazeRestore = now
        AppLauncher.launchWaze(this, wazePanel)
    }

    // ---------- Spotify ----------

    /**
     * « LANCER » : démarre Spotify entièrement en arrière-plan (aucune fenêtre) et SANS lancer
     * la musique : son lecteur est juste prêt, en pause. On envoie la touche multimédia
     * « lecture/pause » comme le ferait un bouton du volant ; si Spotify se met à jouer,
     * on le remet aussitôt en pause.
     */
    private var systemKeySent = false

    private fun mediaKey(code: Int, toSpotifyOnly: Boolean) {
        for (action in intArrayOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) {
            val ev = android.view.KeyEvent(action, code)
            if (toSpotifyOnly) {
                sendBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(SPOTIFY)
                    .putExtra(Intent.EXTRA_KEY_EVENT, ev))
            } else {
                getSystemService(android.media.AudioManager::class.java).dispatchMediaKeyEvent(ev)
            }
        }
    }

    private fun startSpotifyInBackground() {
        trackArtist.text = tr("démarrage…", "starting…")
        // 1) Touche envoyée directement à Spotify
        mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, toSpotifyOnly = true)
        val start = SystemClock.uptimeMillis()
        systemKeySent = false
        val poll = object : Runnable {
            override fun run() {
                connectMedia()   // rafraîchit la liste des sessions
                val c = controller
                val elapsed = SystemClock.uptimeMillis() - start
                if (c != null) {
                    // Lecteur prêt : on s'assure qu'il reste en pause (pas de musique imposée)
                    if (isPlaying(c)) c.transportControls.pause()
                    if (elapsed < 6000) handler.postDelayed(this, 700)   // re-vérifie un court moment
                    return
                }
                if (elapsed >= 2500 && !systemKeySent) {
                    // 2) Spotify n'a pas réagi : touche multimédia passée par le système,
                    //    qui la remet à la dernière appli de musique utilisée (Spotify).
                    systemKeySent = true
                    mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, toSpotifyOnly = false)
                }
                if (elapsed < 12_000) handler.postDelayed(this, 500)
                else trackArtist.text = tr("toucher la pochette pour ouvrir Spotify", "tap the cover to open Spotify")
            }
        }
        handler.postDelayed(poll, 800)
    }

    private fun onSpotifyPanelTap() {
        if (mediaPermissionMissing) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } else {
            AppLauncher.launch(this, controller?.packageName ?: SPOTIFY)
        }
    }

    private fun connectMedia() {
        val m = getSystemService(MediaSessionManager::class.java) ?: return
        val cn = ComponentName(this, MediaListener::class.java)
        try {
            if (msm == null) {
                m.addOnActiveSessionsChangedListener(sessionsListener, cn, handler)
                msm = m
            }
            mediaPermissionMissing = false
            pickController(m.getActiveSessions(cn))
        } catch (e: SecurityException) {
            mediaPermissionMissing = true
            setController(null)
        }
    }

    private fun pickController(list: List<MediaController>?) {
        // Réglage « Tous les lecteurs » : celui qui joue, sinon le plus récent (Deezer, YouTube Music…)
        val c = if (Prefs.musicAny(this))
            list?.firstOrNull { isPlaying(it) } ?: list?.firstOrNull()
        else list?.firstOrNull { it.packageName == SPOTIFY }
        if (c?.sessionToken != controller?.sessionToken) setController(c) else renderMedia()
    }

    private fun setController(c: MediaController?) {
        controller?.unregisterCallback(mediaCallback)
        controller = c
        c?.registerCallback(mediaCallback, handler)
        renderMedia()
    }

    private fun isPlaying(c: MediaController) =
        c.playbackState?.state == PlaybackState.STATE_PLAYING ||
            c.playbackState?.state == PlaybackState.STATE_BUFFERING

    private fun renderMedia() {
        val c = controller
        if (c == null) {
            albumArt.setImageResource(R.drawable.ic_music)
            albumArt.scaleType = ImageView.ScaleType.CENTER_INSIDE
            if (mediaPermissionMissing) {
                trackTitle.text = tr("Accès à la musique requis", "Music access needed")
                trackArtist.text = tr("Le bouton ouvre le réglage", "The button opens the setting")
            } else {
                trackTitle.text = "Spotify"
                trackArtist.text = tr("n'est pas lancé", "is not running")
            }
            trackProgress.progress = 0
            trackProgress.visibility = View.GONE
            btnLaunchSpotify.visibility = View.VISIBLE
            return
        }
        trackProgress.visibility = View.VISIBLE
        btnLaunchSpotify.visibility = View.GONE
        val md = c.metadata
        trackTitle.text = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "—"
        trackArtist.text = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (art != null) {
            albumArt.scaleType = ImageView.ScaleType.CENTER_CROP
            albumArt.setImageBitmap(art)
        } else {
            albumArt.scaleType = ImageView.ScaleType.CENTER_INSIDE
            albumArt.setImageResource(R.drawable.ic_music)
        }
        updateProgress()
    }

    private fun updateProgress() {
        val c = controller ?: return
        val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val st = c.playbackState ?: return
        if (dur <= 0) { trackProgress.progress = 0; return }
        var pos = st.position
        if (st.state == PlaybackState.STATE_PLAYING) {
            pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        }
        trackProgress.progress = (pos.coerceIn(0, dur) * 1000 / dur).toInt()
    }

    // ---------- Voiture ----------

    private fun refreshConso() {
        val avg = FuelStore.average(FuelStore.load(this))
        consoText.text = lcdNumber(avg, 1)
        // Petite clé à côté de la conso si un entretien approche ou est dépassé
        val alert = findViewById<ImageView>(R.id.maintAlert)
        when (MaintStore.worst(this)) {
            MaintState.OVERDUE -> { alert.visibility = View.VISIBLE; alert.imageTintList = getColorStateList(R.color.danger) }
            MaintState.SOON -> { alert.visibility = View.VISIBLE; alert.imageTintList = getColorStateList(R.color.warning) }
            else -> alert.visibility = View.GONE
        }
    }

    // ---------- Dock ----------

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun buildDock() {
        dock.removeAllViews()
        val entries = DockStore.load(this)
        for (pkg in entries) {
            val icon = try { packageManager.getApplicationIcon(pkg) }
                       catch (e: PackageManager.NameNotFoundException) { continue }
            // Petit bouton : pictogramme orange (ou icône de l'appli teintée en orange)
            val label = AppLauncher.label(this@MainActivity, pkg)
            val custom = when {
                pkg == "com.android.vending" -> R.drawable.ic_store
                label.lowercase().replace(" ", "").contains("camsam") -> R.drawable.ic_radar
                else -> 0
            }
            val item = ImageView(this).apply {
                if (custom != 0) {
                    setImageResource(custom)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                } else {
                    setImageDrawable(icon)
                    colorFilter = orangeFilter()
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                }
                contentDescription = label
                background = getDrawable(R.drawable.bg_button)
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(6) }
            }
            item.setOnClickListener {
                if (pkg == Prefs.navApp(this)) AppLauncher.launchWaze(this, wazePanel) else AppLauncher.launch(this, pkg)
            }
            item.setOnLongClickListener { dockMenu(pkg); true }
            dock.addView(item)
        }
    }

    /** Teinte une icône d'appli en dégradé orange (le clair devient orange, le sombre reste sombre). */
    private fun orangeFilter(): android.graphics.ColorMatrixColorFilter {
        // Luminance -> R,G,B proportionnels à l'orange du thème (jour ou nuit)
        val a = themed(R.color.accent)
        val r = android.graphics.Color.red(a) / 255f
        val g = android.graphics.Color.green(a) / 255f
        val b = android.graphics.Color.blue(a) / 255f
        val l = floatArrayOf(0.299f, 0.587f, 0.114f)
        return android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(floatArrayOf(
            l[0] * r, l[1] * r, l[2] * r, 0f, 0f,
            l[0] * g, l[1] * g, l[2] * g, 0f, 0f,
            l[0] * b, l[1] * b, l[2] * b, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )))
    }

    private fun dockMenu(pkg: String) {
        val list = DockStore.load(this)
        val idx = list.indexOf(pkg)
        AlertDialog.Builder(this)
            .setTitle(AppLauncher.label(this, pkg))
            .setItems(arrayOf(tr("Déplacer à gauche", "Move left"), tr("Déplacer à droite", "Move right"), tr("Retirer des raccourcis", "Remove from shortcuts"))) { _, which ->
                when (which) {
                    0 -> if (idx > 0) { list.removeAt(idx); list.add(idx - 1, pkg) }
                    1 -> if (idx >= 0 && idx < list.size - 1) { list.removeAt(idx); list.add(idx + 1, pkg) }
                    2 -> list.remove(pkg)
                }
                DockStore.save(this, list)
                buildDock()
            }
            .show()
    }
}
