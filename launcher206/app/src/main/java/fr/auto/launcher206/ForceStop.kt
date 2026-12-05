package fr.auto.launcher206

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import java.io.File
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * Forcer l'arrêt d'une appli, par ordre de préférence :
 *  1. root (su)                      -> immédiat, invisible
 *  2. assistant d'accessibilité      -> ouvre la fiche de l'appli et appuie sur « Forcer l'arrêt » + « OK »
 *  3. secours                        -> ouvre la fiche de l'appli, tu appuies toi-même
 */
object ForceStopper {
    private val suPaths = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
        "/system_ext/bin/su", "/debug_ramdisk/su", "/vendor/bin/su"
    )

    fun hasRoot() = suPaths.any { File(it).exists() }

    /**
     * L'autoradio efface la liste des services d'accessibilité au démarrage.
     * Si l'appli a reçu WRITE_SECURE_SETTINGS (accordée par ADB), elle se réactive elle-même.
     */
    fun ensureServiceEnabled(ctx: Context) {
        if (ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) return
        try {
            val me = "${ctx.packageName}/${ForceStopService::class.java.name}"
            val cr = ctx.contentResolver
            val cur = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val list = cur.split(':').filter { it.isNotBlank() }
            if (me !in list) {
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (list + me).joinToString(":"))
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        } catch (_: Exception) { }
    }

    fun forceStop(ctx: Context, pkg: String, label: String) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            val ok = hasRoot() && runRoot("am force-stop $pkg")
            main.post {
                when {
                    ok -> Toast.makeText(ctx, tr("$label fermé", "$label closed"), Toast.LENGTH_SHORT).show()
                    ForceStopService.isActive() -> ForceStopService.request(ctx, pkg, label)
                    else -> {
                        openAppInfo(ctx, pkg)
                        Toast.makeText(
                            ctx,
                            tr("Appuie sur « Forcer l'arrêt ». (Active l'assistant « 206 Launcher » dans Accessibilité pour l'automatiser)", "Press \"Force stop\". (Turn on the \"206 Launcher\" assistant in Accessibility to automate it)"),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }.start()
    }

    private fun runRoot(cmd: String): Boolean = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        if (!p.waitFor(6, TimeUnit.SECONDS)) { p.destroy(); false } else p.exitValue() == 0
    } catch (e: Exception) { false }

    fun openAppInfo(ctx: Context, pkg: String) {
        val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        ctx.startActivity(i)
    }
}

/**
 * Service d'accessibilité : il ne fait RIEN tant qu'on ne lui a pas demandé
 * de fermer une appli. Quand on le lui demande, il appuie sur « Forcer l'arrêt »
 * puis confirme, et revient à l'accueil. Abandon automatique après 8 s.
 */
class ForceStopService : AccessibilityService() {

    companion object {
        @Volatile private var instance: ForceStopService? = null
        fun isActive() = instance != null
        fun request(ctx: Context, pkg: String, label: String) {
            instance?.start(ctx, pkg, label)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pkg: String? = null
    private var label = ""
    private var step = 0
    private var deadline = 0L

    private val loop = object : Runnable {
        override fun run() {
            if (pkg == null) return
            scan()
            if (pkg != null) handler.postDelayed(this, 250)
        }
    }

    // Barre du haut « 206 », dessinée par ce service (seul autorisé à passer au-dessus de la barre d'origine)
    private var bar: StatusBarOverlay? = null
    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            "custom_bar" -> handler.post { applyBar() }
            // Couleur ou heure changées (menu Personnaliser) : on redessine la barre
            "accent_color", "show_clock", "lang", "display_mode", "text_size" -> handler.post { Lang.init(this); barDay = Palette.isDay(this); bar?.hide(); bar = null; applyBar() }
        }
    }

    private fun applyBar() {
        val b = bar ?: StatusBarOverlay(this).also { bar = it }
        if (Prefs.customBar(this)) b.show() else b.hide()
    }

    // ---- Réveil de l'autoradio (contact remis) -------------------------------------------
    // Pendant la veille profonde, le processeur est arrêté : l'écart entre l'horloge « réelle »
    // (elapsedRealtime) et l'horloge « en marche » (uptimeMillis) grandit. On le surveille.
    private var sleepGap = 0L
    private val wakeWatch = object : Runnable {
        override fun run() {
            val gap = SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()
            if (gap - sleepGap > 15_000) onWake()
            sleepGap = gap
            handler.postDelayed(this, 2000)
        }
    }

    /** Au réveil (ou au démarrage) : l'accueil reprend la main, puis Waze et Spotify. */
    private fun onWake() {
        // On laisse l'autoradio restaurer ses applis, puis on revient à l'accueil.
        // L'autoradio renvoie sa couleur LED au démarrage : on remet ensuite celle du lanceur
        handler.postDelayed({ LedColor.applyTheme(this) }, 8000)
        handler.postDelayed({
            MainActivity.pendingAutostart = true
            performGlobalAction(GLOBAL_ACTION_HOME)
            MainActivity.current?.runAutostartIfPending()
        }, 4500)
    }

    // Mode jour / nuit : la barre du haut se redessine quand on passe de l'un à l'autre (phares)
    private var barDay: Boolean? = null
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val day = Palette.isDay(this)
        if (barDay != null && day != barDay) { bar?.hide(); bar = null; applyBar() }
        barDay = day
    }

    override fun onServiceConnected() {
        barDay = Palette.isDay(this)
        instance = this
        Lang.init(this)
        Prefs.prefs(this).registerOnSharedPreferenceChangeListener(prefListener)
        applyBar()
        sleepGap = SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()
        handler.removeCallbacks(wakeWatch)
        handler.postDelayed(wakeWatch, 2000)
        KeyActions.start(this)   // boutons physiques BAND / MODE / APPEL
        GpsOdo.start(this)       // km parcourus mesurés au GPS (compteur de l'entretien, pleins)
        // LED en arc-en-ciel : l'animation vit dans ce processus, on la relance s'il a redémarré
        handler.postDelayed({ if (Prefs.ledMode(this) == "rainbow") LedColor.apply(this) }, 3000)
        // Démarrage de l'autoradio : même traitement qu'un réveil
        if (SystemClock.elapsedRealtime() < 180_000) onWake()
    }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; bar?.hide(); return super.onUnbind(intent) }
    override fun onDestroy() {
        instance = null
        GpsOdo.flush(this)
        bar?.hide()
        Prefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onDestroy()
    }
    override fun onInterrupt() {}


    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Appli au premier plan (pour les boutons BAND / MODE)
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val p = event.packageName?.toString().orEmpty()
            if (p.isNotEmpty() && p != "com.android.systemui" && p != packageName + ".overlay") KeyActions.foreground = p
        }
        if (pkg != null) scan()
    }

    fun start(ctx: Context, p: String, l: String) {
        pkg = p; label = l; step = 0
        deadline = SystemClock.uptimeMillis() + 8000
        ForceStopper.openAppInfo(ctx, p)
        handler.removeCallbacks(loop)
        handler.postDelayed(loop, 300)
    }

    private fun scan() {
        if (pkg == null) return
        if (SystemClock.uptimeMillis() > deadline) {
            finish(tr("Échec : ferme $label manuellement", "Failed: close $label by hand"), goHome = false); return
        }
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() == packageName) return   // encore sur le lanceur

        if (step == 0) {
            val node = find(root) { isStopLabel(it) } ?: return
            val target = clickable(node) ?: return
            if (!target.isEnabled) { finish(tr("$label était déjà arrêté", "$label was already stopped"), goHome = true); return }
            target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            step = 1
            deadline = SystemClock.uptimeMillis() + 4000
        } else {
            val ok = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull()
                ?: find(root) { n -> norm(n.text) == "ok" && n.className?.contains("Button") == true }
                ?: return
            (clickable(ok) ?: return).performAction(AccessibilityNodeInfo.ACTION_CLICK)
            finish(tr("$label fermé", "$label closed"), goHome = true)
        }
    }

    private fun finish(msg: String, goHome: Boolean) {
        pkg = null
        handler.removeCallbacks(loop)
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        if (goHome) handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 350)
    }

    private fun isStopLabel(n: AccessibilityNodeInfo): Boolean {
        val t = norm(n.text ?: n.contentDescription)
        return t.contains("forcer") || t.contains("force stop") || t.contains("arret force")
    }

    private fun norm(cs: CharSequence?): String {
        if (cs == null) return ""
        val s = Normalizer.normalize(cs.toString(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return s.replace('’', '\'').lowercase().trim()
    }

    private fun find(n: AccessibilityNodeInfo?, pred: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (n == null) return null
        if (pred(n)) return n
        for (i in 0 until n.childCount) {
            find(n.getChild(i), pred)?.let { return it }
        }
        return null
    }

    private fun clickable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var x: AccessibilityNodeInfo? = n
        while (x != null && !x.isClickable) x = x.parent
        return x
    }
}
