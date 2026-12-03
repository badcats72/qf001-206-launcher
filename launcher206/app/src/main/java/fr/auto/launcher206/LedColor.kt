package fr.auto.launcher206

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.Log

/**
 * LED RGB des boutons de l'autoradio (QF001).
 *
 * Les Paramètres d'usine envoient la couleur au microcontrôleur par le service « mcu_service » :
 *   McuManager.RPC_SendSetQicaideng(byte[] { rouge, vert, bleu, animation }, 4)
 * (« qicaideng » = « lumière sept couleurs »), puis la retiennent dans persist.sys.color.light.value.
 * L'autoradio renvoie cette couleur retenue au démarrage : le lanceur renvoie donc la sienne
 * à chaque réveil (voir ForceStopService).
 */
object LedColor {
    private const val TAG = "206-led"

    /** Couleur des LED réglée dans l'autoradio (celle des Paramètres), lue au premier usage. */
    fun factoryColor(): Int? = SysProps.get("persist.sys.color.light.value").toIntOrNull()

    private var mcu: Any? = null
    private var method: java.lang.reflect.Method? = null

    /** Envoie une couleur aux LED. Renvoie false si l'autoradio ne le permet pas. */
    fun send(ctx: Context, color: Int, animated: Boolean = false, trace: Boolean = true): Boolean = try {
        val m = mcu ?: (ctx.applicationContext.getSystemService("mcu_service")
            ?: throw IllegalStateException("mcu_service introuvable")).also { mcu = it }
        val f = method ?: m.javaClass.getMethod("RPC_SendSetQicaideng", ByteArray::class.java, Int::class.javaPrimitiveType)
            .also { method = it }
        val data = byteArrayOf(Color.red(color).toByte(), Color.green(color).toByte(),
            Color.blue(color).toByte(), (if (animated) 1 else 0).toByte())
        f.invoke(m, data, data.size)
        if (trace) {
            Log.i(TAG, "LED -> #%06X".format(color and 0xFFFFFF))
            // Trace (diagnostic) : dernière couleur envoyée
            Prefs.prefs(ctx).edit().putString("led_last", "#%06X @%d".format(color and 0xFFFFFF, System.currentTimeMillis() / 1000)).apply()
        }
        true
    } catch (e: Throwable) {
        Log.w(TAG, "LED : échec ${e.javaClass.simpleName} ${e.cause ?: e.message}")
        false
    }
    /**
     * Couleur des LED pour le réglage du lanceur :
     *  - « Orange 206 » : la couleur réglée dans l'autoradio (ton profil, inchangé) ;
     *  - autre couleur : la teinte choisie, pleine intensité.
     */
    fun forTheme(ctx: Context): Int? {
        val key = Prefs.color(ctx)
        if (key == "206") return Prefs.ledOriginal(ctx) ?: factoryColor()
        return forKey(key, adjust(ctx, key))
    }

    /**
     * Conversion écran -> LED (calée à l'œil sur l'autoradio QF001) :
     *  1. teinte « vue » : l'écran rend le vert (130°) comme un vert pomme (~90°) ;
     *  2. passage en lumière linéaire (gamma 2,2) ;
     *  3. la LED verte éclaire ~4,5 fois plus que la rouge, la bleue ~3 fois : on divise d'autant,
     *     puis on remonte la plus forte composante à 255.
     * Contrôles : vert (130°) -> #FFFF00 (validé à l'œil) ; orange (12°) -> ≈ #FF0200
     * (l'orange réglé à la main dans les Paramètres était #8F0400).
     * Ajustement par couleur (± degrés) : menu Personnaliser.
     */
    private val HUE_ANCHORS = listOf(0.0 to 0.0, 40.0 to 40.0, 130.0 to 90.0, 180.0 to 172.0, 360.0 to 360.0)
    var WEIGHT_G = 4.5
    var WEIGHT_B = 3.0

    private fun apparentHue(h: Double): Double {
        for (i in 1 until HUE_ANCHORS.size) {
            val (x0, y0) = HUE_ANCHORS[i - 1]; val (x1, y1) = HUE_ANCHORS[i]
            if (h <= x1) return y0 + (h - x0) / (x1 - x0) * (y1 - y0)
        }
        return h
    }

    /** Couleur LED pour un réglage (« h13 », « white »…) et un ajustement de teinte en degrés. */
    /**
     * Couleurs des préréglages calibrées à l'œil sur l'autoradio de test (écran et LED côte à côte).
     * Elles priment sur le calcul ci-dessous quand le curseur d'ajustement est à 0.
     */
    private val CALIBRATED = mapOf(
        "red" to 0xFF0600,    // l'écran ne sait pas faire un rouge pur : il tire un peu vers l'orange
        "h4" to 0xFF3000,     // ambre
        "h13" to 0xFFFF00,    // vert : l'écran le rend vert pomme
        "h18" to 0x30FF80,    // cyan : un peu de rouge pour l'éclaircir
        "violet" to 0xB010FF, // violet-lilas (l'écran affiche le violet pur à 280° en lilas)
        "h33" to 0xFF1838,    // rose clair
        // bleu (h21) : la valeur calculée convient (#0039FF)
    )

    fun forKey(key: String, adjustDeg: Int = 0): Int {
        if (adjustDeg == 0) CALIBRATED[key]?.let { return it or 0xFF000000.toInt() }
        val white = key == "white"
        val hue = Palette.PURE[key]?.toDouble() ?: ((key.removePrefix("h").toIntOrNull() ?: 1) * 10.0)
        val seen = if (white) Color.WHITE
            else Color.HSVToColor(floatArrayOf((((apparentHue(hue) + adjustDeg) % 360 + 360) % 360).toFloat(), 1f, 1f))
        fun lin(v: Int) = Math.pow(v / 255.0, 2.2)
        val r = lin(Color.red(seen)); val g = lin(Color.green(seen)) / WEIGHT_G; val b = lin(Color.blue(seen)) / WEIGHT_B
        val m = maxOf(r, g, b).takeIf { it > 0 } ?: 1.0
        fun out(v: Double) = (v / m * 255).toInt().coerceIn(0, 255)
        return Color.rgb(out(r), out(g), out(b))
    }

    /** Ajustement de teinte des LED mémorisé pour une couleur (degrés). */
    fun adjust(ctx: Context, key: String) = Prefs.prefs(ctx).getInt("led_adj_$key", 0)
    fun setAdjust(ctx: Context, key: String, v: Int) = Prefs.prefs(ctx).edit().putInt("led_adj_$key", v).apply()

    /**
     * Couleur LED d'une teinte quelconque (0 à 360°, échelle des teintes de l'écran) :
     * interpolation entre les couleurs calibrées à l'œil. Sert au mode Perso et à l'arc-en-ciel.
     */
    private val HUE_LED = listOf(
        0.0 to 0xFF0600, 40.0 to 0xFF3000, 130.0 to 0xFFFF00, 180.0 to 0x30FF80,
        210.0 to 0x0039FF, 280.0 to 0xB010FF, 330.0 to 0xFF1838, 360.0 to 0xFF0600,
    )

    fun forHue(hue: Double): Int {
        val h = ((hue % 360) + 360) % 360
        for (i in 1 until HUE_LED.size) {
            val (h0, c0) = HUE_LED[i - 1]; val (h1, c1) = HUE_LED[i]
            if (h <= h1) {
                val t = (h - h0) / (h1 - h0)
                fun mix(s: Int) = ((c0 shr s and 0xFF) * (1 - t) + (c1 shr s and 0xFF) * t).toInt()
                return Color.rgb(mix(16), mix(8), mix(0))
            }
        }
        return HUE_LED[0].second or 0xFF000000.toInt()
    }

    /** Couleur « Défaut » : celle réglée dans les Paramètres de l'autoradio. */
    fun defaultColor(ctx: Context): Int? = Prefs.ledOriginal(ctx) ?: factoryColor()

    /**
     * Applique le mode LED choisi (au réveil, au changement de couleur, depuis le menu).
     * « Défaut » ne renvoie rien de lui-même (l'autoradio remet sa couleur au démarrage),
     * sauf [force] (on vient de choisir « Défaut » dans le menu).
     */
    fun apply(ctx: Context, force: Boolean = false) {
        val mode = Prefs.ledMode(ctx)
        val rgbUi = Prefs.color(ctx) == "rgb"
        // Animation : LED en arc-en-ciel, ou interface « RGB » (les deux restent synchronisées)
        if (mode == "rainbow" || rgbUi) Rainbow.start(ctx) else Rainbow.stop()
        when (mode) {
            "theme" -> if (!rgbUi) forTheme(ctx)?.let { send(ctx, it) }   // interface RGB : l'animation s'en charge
            "custom" -> send(ctx, forHue(Prefs.ledCustomHue(ctx).toDouble()))
            "breath" -> send(ctx, defaultColor(ctx) ?: Color.RED, animated = true)
            "rainbow" -> { }
            else -> if (force) defaultColor(ctx)?.let { send(ctx, it) }
        }
    }

    /** Ancien nom. */
    fun applyTheme(ctx: Context) = apply(ctx)

    /**
     * Arc-en-ciel : une teinte qui tourne (tour complet en ~15 s), partagée par
     *  - les LED, en mode « RGB » (ou « Thème » avec l'interface RGB) : couleurs calibrées, sans extinction
     *    (le mode animé de l'autoradio, lui, fait une « respiration ») ;
     *  - l'interface « RGB » (voir RgbUi), qui fait tourner ses teintes au même rythme.
     * Ne tourne que si l'un des deux est choisi : rien ne s'exécute sinon.
     */
    object Rainbow {
        private val handler = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile var hue = 0.0
            private set
        private var app: Context? = null
        private val listeners = java.util.concurrent.CopyOnWriteArraySet<(Float) -> Unit>()
        private val step = object : Runnable {
            override fun run() {
                val c = app ?: return
                val mode = Prefs.ledMode(c)
                if (mode == "rainbow" || (mode == "theme" && Prefs.color(c) == "rgb")) send(c, forHue(hue), trace = false)
                for (l in listeners) l(hue.toFloat())
                hue = (hue + 3) % 360
                handler.postDelayed(this, 125)
            }
        }
        val running get() = app != null
        fun start(ctx: Context) {
            if (running) return
            app = ctx.applicationContext
            handler.post(step)
        }
        fun stop() { app = null; handler.removeCallbacks(step) }
        fun listen(l: (Float) -> Unit) = listeners.add(l)
        fun unlisten(l: (Float) -> Unit) = listeners.remove(l)
    }
}
/** Test par ADB : am broadcast -n fr.auto.launcher206/.LedTest --ei color 0x00FF00 (DUMP requis). */
class LedTest : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.getBooleanExtra("theme", false)) { LedColor.applyTheme(ctx); resultData = Prefs.prefs(ctx).getString("led_last", ""); return }
        val c = if (intent.hasExtra("color")) intent.getIntExtra("color", 0) else LedColor.factoryColor() ?: return
        resultData = if (LedColor.send(ctx, c, intent.getBooleanExtra("animated", false))) "ok" else "echec"
    }
}
