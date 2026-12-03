package fr.auto.launcher206

import android.accessibilityservice.AccessibilityService
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Barre du haut « 206 » : dessinée par le service d'accessibilité au-dessus de la barre
 * d'origine (qui reste en place dessous, intacte). Orange, horloge au centre.
 * Boutons Maison / Applis récentes / Retour via les actions globales d'accessibilité.
 */
class StatusBarOverlay(private val service: AccessibilityService) {

    private val ctx: Context = service
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var root: View? = null

    private val accent = ctx.themed(R.color.accent)
    private val dim = ctx.themed(R.color.accent_dim)

    private lateinit var btIcon: ImageView
    private lateinit var wifiIcon: ImageView
    private lateinit var netType: TextView
    private lateinit var bars: SignalBars
    private lateinit var voltText: TextView
    private lateinit var volIcon: ImageView
    private lateinit var volText: TextView

    private var signalLevel = 0
    private var phoneListener: PhoneStateListener? = null

    // GPS : état de la puce (satellites utilisés pour la position)
    private lateinit var gpsIcon: ImageView
    private lateinit var gpsText: TextView
    private var gpsEngineOn = false
    private var gpsUsed = 0
    private var gpsVisible = 0
    private var gpsLastStatus = 0L
    private var gpsLowSince = 0L
    private var lastAutoReset = -3_600_000L
    private var gpsBlindSince = 0L
    private var autoResetDelay = 600_000L
    private val gnssCallback = object : android.location.GnssStatus.Callback() {
        override fun onStarted() { gpsEngineOn = true; gpsLowSince = 0L }
        override fun onStopped() { gpsEngineOn = false }
        override fun onSatelliteStatusChanged(status: android.location.GnssStatus) {
            gpsEngineOn = true
            gpsLastStatus = android.os.SystemClock.elapsedRealtime()
            gpsVisible = status.satelliteCount
            gpsUsed = (0 until status.satelliteCount).count { status.usedInFix(it) }
        }
    }

    private fun dp(v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { refreshConnectivity() }
    }

    private val poll = object : Runnable {
        override fun run() {
            refreshProps()
            refreshConnectivity()
            handler.postDelayed(this, 1000)
        }
    }

    val isShown get() = root != null

    fun show() {
        if (root != null) return
        val h = statusBarHeight()
        val v = buildView(h)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = 0 }
        try { wm.addView(v, lp) } catch (e: Exception) { return }
        root = v
        barLp = lp

        // Vidéo en plein écran (YouTube…) : l'appli demande à masquer la barre d'état.
        // Android prévient toutes les fenêtres : on s'efface aussi, et on revient ensuite.
        @Suppress("DEPRECATION")
        v.setOnSystemUiVisibilityChangeListener { vis ->
            setFullscreenHidden(vis and View.SYSTEM_UI_FLAG_FULLSCREEN != 0)
        }

        val f = IntentFilter().apply {
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        }
        ctx.registerReceiver(receiver, f)
        listenSignal(true)
        try {
            ctx.getSystemService(android.location.LocationManager::class.java)
                ?.registerGnssStatusCallback(gnssCallback, handler)
        } catch (_: SecurityException) { }
        handler.post(poll)
    }

    private var barLp: WindowManager.LayoutParams? = null
    private var fullscreenHidden = false

    /** Masque la barre (invisible et laisse passer les appuis) pendant un plein écran. */
    private fun setFullscreenHidden(hidden: Boolean) {
        val v = root ?: return
        val lp = barLp ?: return
        if (hidden == fullscreenHidden) return
        fullscreenHidden = hidden
        v.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
        lp.flags = if (hidden) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                   else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) { }
    }

    fun hide() {
        val v = root ?: return
        handler.removeCallbacks(poll)
        try { ctx.unregisterReceiver(receiver) } catch (_: Exception) { }
        listenSignal(false)
        try {
            ctx.getSystemService(android.location.LocationManager::class.java)
                ?.unregisterGnssStatusCallback(gnssCallback)
        } catch (_: Exception) { }
        try { wm.removeView(v) } catch (_: Exception) { }
        root = null
        barLp = null
        fullscreenHidden = false
    }

    private fun statusBarHeight(): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val h = if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
        val prop = SysProps.get("sys.status_bar_height").toIntOrNull() ?: 0
        return maxOf(h, prop, dp(40f))
    }

    // ------------------------------------------------------------------ vue

    private fun icon(res: Int, sizeDp: Float = 26f) = ImageView(ctx).apply {
        setImageResource(res)
        imageTintList = android.content.res.ColorStateList.valueOf(accent)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    private fun text(sizeSp: Float) = TextView(ctx).apply {
        setTextColor(accent)
        textSize = sizeSp
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        includeFontPadding = false
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(5f) }
    }

    private fun button(res: Int, action: Int, desc: String) = ImageView(ctx).apply {
        setImageResource(res)
        imageTintList = android.content.res.ColorStateList.valueOf(accent)
        contentDescription = desc
        setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
        background = ctx.getDrawable(android.R.drawable.list_selector_background)
        setOnClickListener { service.performGlobalAction(action) }
        layoutParams = LinearLayout.LayoutParams(dp(56f), ViewGroup.LayoutParams.MATCH_PARENT)
    }

    /** Taille commune à toutes les icônes et à tous les chiffres de la barre. */
    private val ICON_DP = 26f
    private val TEXT_SP = 18f

    private fun cell(vararg views: View) = LinearLayout(ctx).apply {
        gravity = Gravity.CENTER
        views.forEachIndexed { i, v ->
            (v.layoutParams as? LinearLayout.LayoutParams)?.marginStart = if (i == 0) 0 else dp(6f)
            addView(v)
        }
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
    }

    private fun separator() = View(ctx).apply {
        setBackgroundColor(ctx.themed(R.color.stroke))
        layoutParams = LinearLayout.LayoutParams(dp(1f), dp(30f)).apply { marginStart = dp(6f); marginEnd = dp(6f) }
    }

    private fun buildView(h: Int): View {
        // Maison | GPS · Bluetooth · Wi-Fi · 4G · tension · volume (répartis) | récentes · retour
        val row = SwipeDownRow(ctx, dp(22f)) {
            // Glisser vers le bas sur la barre : volet des notifications, comme la barre d'origine
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }.apply {
            setBackgroundColor(Color.BLACK)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10f), 0, dp(10f), 0)
        }
        row.addView(button(R.drawable.sb_home, AccessibilityService.GLOBAL_ACTION_HOME, tr("Accueil", "Home")))
        row.addView(separator())

        val center = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        // Heure (option du menu Personnaliser)
        if (Prefs.showClock(ctx)) {
            clockText = text(TEXT_SP).apply { (layoutParams as LinearLayout.LayoutParams).marginStart = 0 }
            center.addView(cell(clockText!!))
        }
        gpsIcon = icon(R.drawable.sb_gps, ICON_DP); gpsText = text(TEXT_SP)
        center.addView(cell(gpsIcon, gpsText).apply {
            // Appui : infos ; appui long : réinitialiser le GPS
            setOnClickListener {
                android.widget.Toast.makeText(ctx, tr("GPS : $gpsUsed satellite(s) utilisé(s) sur $gpsVisible visibles · appui long pour réinitialiser", "GPS: $gpsUsed satellite(s) used out of $gpsVisible seen · long press to reset"),
                    android.widget.Toast.LENGTH_LONG).show()
            }
            setOnLongClickListener { GpsTools.reset(ctx); gpsLowSince = 0L; true }
        })
        btIcon = icon(R.drawable.sb_bt, ICON_DP)
        center.addView(cell(btIcon).apply {
            setOnClickListener { openBluetoothApp() }
            setOnLongClickListener { openSettings(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS); true }
        })
        wifiIcon = icon(R.drawable.sb_wifi, ICON_DP)
        center.addView(cell(wifiIcon).apply {
            setOnClickListener { toggleWifi() }
            setOnLongClickListener { openSettings(android.provider.Settings.ACTION_WIFI_SETTINGS); true }
        })
        netType = text(TEXT_SP)
        bars = SignalBars(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(20f)) }
        center.addView(cell(netType, bars))
        voltText = text(TEXT_SP)
        center.addView(cell(icon(R.drawable.sb_battery, ICON_DP), voltText))
        volIcon = icon(R.drawable.sb_volume, ICON_DP); volText = text(TEXT_SP)
        val volCell = cell(volIcon, volText)
        center.addView(volCell)
        row.addView(center)

        row.addView(separator())
        row.addView(button(R.drawable.sb_recents, AccessibilityService.GLOBAL_ACTION_RECENTS, tr("Applis récentes", "Recent apps")))
        row.addView(button(R.drawable.sb_back, AccessibilityService.GLOBAL_ACTION_BACK, tr("Retour", "Back")))

        // Toucher le volume : affiche le réglage du volume
        volCell.setOnClickListener {
            val am = ctx.getSystemService(android.media.AudioManager::class.java)
            am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,
                android.media.AudioManager.ADJUST_SAME, android.media.AudioManager.FLAG_SHOW_UI)
        }
        return row
    }

    // ------------------------------------------------------------------ valeurs

    private var clockText: TextView? = null
    private val clockFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE)

    private fun refreshProps() {
        clockText?.text = clockFormat.format(java.util.Date())
        // Tension : propriété de l'autoradio en dixièmes de volt (122 = 12,2 V)
        val p = SysProps.get("sys.qf.update_battery_power").toIntOrNull()
        voltText.text = if (p != null && p > 0) String.format(java.util.Locale.FRANCE, "%.1fV", p / 10f) else "--V"
        // Volume affiché par l'autoradio
        val vol = SysProps.get("sys.media.vol").toIntOrNull()
        volText.text = vol?.toString() ?: ""
        volIcon.setImageResource(if (vol == 0) R.drawable.sb_mute else R.drawable.sb_volume)
    }

    /**
     * GPS : orange = position satellite OK (≥ 4 satellites utilisés),
     * jaune = la puce cherche, rouge = plus de 30 s sans position alors qu'une appli la demande.
     * Masqué quand aucune appli n'utilise le GPS.
     */
    private fun refreshGps() {
        val now = android.os.SystemClock.elapsedRealtime()
        val active = gpsEngineOn && now - gpsLastStatus < 5000
        // GPS coupé (aucune appli ne s'en sert) : l'icône reste à sa place, atténuée,
        // pour que les autres icônes de la barre ne bougent pas.
        if (!active) {
            gpsLowSince = 0L
            gpsText.text = "–"
            gpsIcon.imageTintList = android.content.res.ColorStateList.valueOf(dim)
            gpsText.setTextColor(dim)
            return
        }
        gpsText.text = gpsUsed.toString()
        val color = when {
            gpsUsed >= 4 -> { gpsLowSince = 0L; gpsBlindSince = 0L; autoResetDelay = 600_000L; accent }
            else -> {
                if (gpsLowSince == 0L) gpsLowSince = now
                // Réinitialisation automatique SEULEMENT si la puce ne voit plus AUCUN satellite
                // depuis 3 min (puce bloquée). S'il en voit quelques-uns, elle est en train de
                // chercher : la réinitialiser la ferait repartir de zéro (ancien bug : une
                // réinitialisation toutes les 10 min empêchait de trouver une position).
                // Attente entre deux tentatives : 10 min, puis 20, 40, 60 min max.
                if (gpsVisible == 0) { if (gpsBlindSince == 0L) gpsBlindSince = now } else gpsBlindSince = 0L
                if (gpsBlindSince != 0L && now - gpsBlindSince > 180_000 && now - lastAutoReset > autoResetDelay) {
                    lastAutoReset = now
                    gpsBlindSince = 0L
                    autoResetDelay = (autoResetDelay * 2).coerceAtMost(3_600_000L)
                    GpsTools.reset(ctx, tr(" (aucun satellite visible depuis 3 min)", " (no satellite seen for 3 min)"))
                }
                if (now - gpsLowSince > 30_000) ctx.getColor(R.color.danger) else ctx.getColor(R.color.warning)
            }
        }
        gpsIcon.imageTintList = android.content.res.ColorStateList.valueOf(color)
        gpsText.setTextColor(color)
    }

    private fun refreshConnectivity() {
        refreshGps()
        // Wi-Fi
        val wifi = ctx.applicationContext.getSystemService(WifiManager::class.java)
        // Éteint : icône très atténuée (reste touchable pour rallumer) ;
        // allumé sans connexion : orange foncé ; connecté : orange.
        if (wifi == null) {
            (wifiIcon.parent as View).visibility = View.GONE
        } else if (!wifi.isWifiEnabled) {
            (wifiIcon.parent as View).visibility = View.VISIBLE
            wifiIcon.imageTintList = android.content.res.ColorStateList.valueOf(dim); wifiIcon.alpha = 0.45f
        } else {
            (wifiIcon.parent as View).visibility = View.VISIBLE
            wifiIcon.alpha = 1f
            val info = wifi.connectionInfo
            val connected = info != null && info.networkId != -1
            wifiIcon.imageTintList = android.content.res.ColorStateList.valueOf(if (connected) accent else dim)
        }
        // Bluetooth
        val bt = BluetoothAdapter.getDefaultAdapter()
        if (bt == null) {
            (btIcon.parent as View).visibility = View.GONE
        } else if (!bt.isEnabled) {
            (btIcon.parent as View).visibility = View.VISIBLE
            btIcon.imageTintList = android.content.res.ColorStateList.valueOf(dim); btIcon.alpha = 0.45f
        } else {
            (btIcon.parent as View).visibility = View.VISIBLE
            btIcon.alpha = 1f
            val connected = try {
                bt.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED ||
                    bt.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
            } catch (_: Exception) { false }
            btIcon.imageTintList = android.content.res.ColorStateList.valueOf(if (connected) accent else dim)
        }
        // Réseau mobile
        val tm = ctx.getSystemService(TelephonyManager::class.java)
        val type = try { tm?.dataNetworkType ?: 0 } catch (_: SecurityException) { -1 }
        netType.text = when (type) {
            TelephonyManager.NETWORK_TYPE_LTE -> "4G"
            20 -> "5G"
            TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
            -1 -> "4G"
            else -> ""
        }
        val hasSim = tm != null && tm.simState == TelephonyManager.SIM_STATE_READY
        (netType.parent as View).visibility = if (hasSim) View.VISIBLE else View.GONE
        bars.level = signalLevel
    }

    @Suppress("DEPRECATION")
    private fun listenSignal(on: Boolean) {
        val tm = ctx.getSystemService(TelephonyManager::class.java) ?: return
        if (on) {
            val l = object : PhoneStateListener() {
                override fun onSignalStrengthsChanged(s: SignalStrength?) {
                    signalLevel = s?.level ?: 0
                    bars.level = signalLevel
                }
            }
            phoneListener = l
            tm.listen(l, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS)
        } else {
            phoneListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
            phoneListener = null
        }
    }

    // ------------------------------------------------------------------ actions

    /**
     * Le Bluetooth de l'autoradio reste toujours allumé (kit mains-libres) : Android refuse
     * de le couper. Un appui ouvre donc l'appli Bluetooth de l'autoradio (téléphone, appairage).
     */
    private fun openBluetoothApp() {
        try {
            ctx.startActivity(Intent().setClassName("com.qf.bluetooth", "com.qf.bluetooth.BluetoothActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            openSettings(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
        }
    }

    @Suppress("DEPRECATION")
    private fun toggleWifi() {
        val wifi = ctx.applicationContext.getSystemService(WifiManager::class.java) ?: return
        try { wifi.isWifiEnabled = !wifi.isWifiEnabled } catch (_: SecurityException) { }
        handler.postDelayed({ refreshConnectivity() }, 600)
    }

    private fun openSettings(action: String) {
        try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
    }

    /** Ligne qui repère un glissement vers le bas (sans gêner les appuis sur les icônes). */
    class SwipeDownRow(ctx: Context, private val threshold: Int, private val onSwipe: () -> Unit) : LinearLayout(ctx) {
        private var downY = 0f
        private var fired = false
        override fun onInterceptTouchEvent(ev: android.view.MotionEvent): Boolean {
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { downY = ev.rawY; fired = false }
                android.view.MotionEvent.ACTION_MOVE -> if (!fired && ev.rawY - downY > threshold) {
                    fired = true; onSwipe(); return true
                }
            }
            return false
        }
        override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) { downY = ev.rawY; fired = false; return true }
            if (ev.actionMasked == android.view.MotionEvent.ACTION_MOVE && !fired && ev.rawY - downY > threshold) {
                fired = true; onSwipe()
            }
            return true
        }
    }

    /** Petites barres de réseau (0 à 4). */
    class SignalBars(ctx: Context) : View(ctx) {
        var level = 0
            set(v) { field = v.coerceIn(0, 4); invalidate() }
        private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ctx.themed(R.color.accent) }
        private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ctx.themed(R.color.accent_dim) }
        override fun onDraw(c: Canvas) {
            val n = 4; val gap = width * 0.08f; val bw = (width - gap * (n - 1)) / n
            for (i in 0 until n) {
                val top = height * (1f - (i + 1) / n.toFloat())
                val x = i * (bw + gap)
                c.drawRect(x, top, x + bw, height.toFloat(), if (i < level) on else off)
            }
        }
    }
}

/** Lecture des propriétés système (réflexion, puis commande getprop en secours). */
object SysProps {
    private val getter: java.lang.reflect.Method? by lazy {
        try { Class.forName("android.os.SystemProperties").getMethod("get", String::class.java) }
        catch (_: Throwable) { null }
    }

    fun get(key: String): String {
        try { (getter?.invoke(null, key) as? String)?.let { if (it.isNotEmpty()) return it } } catch (_: Throwable) { }
        return try {
            val p = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
            p.inputStream.bufferedReader().readText().trim().also { p.waitFor() }
        } catch (_: Exception) { "" }
    }
}
