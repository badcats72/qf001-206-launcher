package fr.auto.launcher206

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/**
 * Boutons physiques de l'autoradio (QF001).
 *
 * L'autoradio filtre lui-même les touches (son propre filtre remplace celui d'Android),
 * on ne peut donc pas les intercepter normalement. À la place :
 *  1. dans /great/key/panel_study.*, BAND / APPEL / MODE ont été réassociés à des
 *     flèches (19 / 20 / 21) qui n'ont aucune action propre sur l'autoradio ;
 *  2. l'autoradio écrit chaque appui dans son journal (« KeyStudyManager: scancode=… keycode=… ») :
 *     on lit ce journal en direct (autorisation READ_LOGS accordée par ADB).
 */
object KeyActions {
    const val KEY_BAND = KeyEvent.KEYCODE_DPAD_UP      // 19
    const val KEY_CALL = KeyEvent.KEYCODE_DPAD_DOWN    // 20
    const val KEY_MODE = KeyEvent.KEYCODE_DPAD_LEFT    // 21

    /**
     * Bouton MODE : bascule entre ces applis, dans l'ordre (la 1re installée de chaque ligne).
     * Pour d'autres usages, remplacer par exemple par :
     *   listOf("com.qf.musicplayer"),          // musique USB / carte SD de l'autoradio
     *   listOf("com.android.fmradio.ext"),     // radio FM de l'autoradio
     *   listOf("com.qf.backcar"),              // entrée AUX / vidéo
     *   listOf("com.deezer.android.app"),      // n'importe quelle appli installée
     */
    val MODE_CYCLE: List<List<String>> = listOf(
        listOf("app.revanced.android.youtube", "com.google.android.youtube"),   // YouTube (ReVanced en priorité)
        listOf("tv.twitch.android.app"),                                       // Twitch
    )

    /** Appli au premier plan (mise à jour par le service d'accessibilité). */
    @Volatile var foreground: String = ""

    private var thread: Thread? = null
    private val main = Handler(Looper.getMainLooper())
    private val regex = Regex("""scancode=(\d+) keycode=(\d+).*isLongPress=(true|false)""")

    /** Démarre la lecture du journal (une seule fois). */
    fun start(service: AccessibilityService) {
        if (thread?.isAlive == true) return
        thread = Thread {
            while (true) {
                try {
                    val p = ProcessBuilder("logcat", "-T", "1", "-v", "brief", "-s", "KeyStudyManager:D").start()
                    android.util.Log.i("206-boutons", "lecture du journal démarrée")
                    p.inputStream.bufferedReader().forEachLine { line ->
                        regex.find(line)?.let { m ->
                            val code = m.groupValues[2].toInt()
                            val long = m.groupValues[3] == "true"
                            main.post { onKey(service, code, long) }
                        }
                    }
                } catch (e: Exception) { android.util.Log.w("206-boutons", "journal : $e") }
                Thread.sleep(3000)   // le journal s'est arrêté : on relance
            }
        }.apply { isDaemon = true; name = "206-boutons"; start() }
    }

    fun onKey(service: AccessibilityService, code: Int, long: Boolean) {
        android.util.Log.i("206-boutons", "touche $code (long=$long) premier plan=$foreground")
        when (code) {
            KEY_BAND -> toggleSpotify(service)
            KEY_MODE -> cycleVideo(service)
            KEY_CALL -> GpsTools.reset(service, tr(" (bouton APPEL)", " (CALL button)"))
        }
    }

    /** BAND : Spotify en plein écran ; s'il est déjà affiché, retour à l'accueil. */
    private fun toggleSpotify(service: AccessibilityService) {
        if (current(service) == SPOTIFY) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        else AppLauncher.launch(service, SPOTIFY)
    }

    /** MODE : appli suivante de MODE_CYCLE (YouTube ↔ Twitch). L'accueil : bouton Maison. */
    private fun cycleVideo(service: AccessibilityService) {
        val slots = MODE_CYCLE.mapNotNull { line -> line.firstOrNull { installed(service, it) }?.let { line to it } }
        if (slots.isEmpty()) return
        val fg = current(service)
        val cur = slots.indexOfFirst { (line, _) -> fg in line }
        val next = slots[(cur + 1) % slots.size].second   // pas sur une appli du cycle : la 1re
        AppLauncher.launch(service, next)
    }

    /** Appli réellement affichée au moment de l'appui (plus fiable que le dernier événement reçu). */
    private fun current(service: AccessibilityService): String =
        try { service.rootInActiveWindow?.packageName?.toString() } catch (_: Exception) { null }
            ?.takeIf { it != "com.android.systemui" && it != service.packageName + ".overlay" } ?: foreground

    private fun installed(ctx: Context, pkg: String) =
        ctx.packageManager.getLaunchIntentForPackage(pkg) != null
}
