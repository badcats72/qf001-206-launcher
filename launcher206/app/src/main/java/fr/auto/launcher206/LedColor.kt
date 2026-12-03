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

    /** Envoie une couleur aux LED. Renvoie false si l'autoradio ne le permet pas. */
    fun send(ctx: Context, color: Int, animated: Boolean = false): Boolean = try {
        val mcu = ctx.applicationContext.getSystemService("mcu_service")
            ?: throw IllegalStateException("mcu_service introuvable")
        val data = byteArrayOf(Color.red(color).toByte(), Color.green(color).toByte(),
            Color.blue(color).toByte(), (if (animated) 1 else 0).toByte())
        mcu.javaClass.getMethod("RPC_SendSetQicaideng", ByteArray::class.java, Int::class.javaPrimitiveType)
            .invoke(mcu, data, data.size)
        Log.i(TAG, "LED -> #%06X".format(color and 0xFFFFFF))
        // Trace (diagnostic) : dernière couleur envoyée
        Prefs.prefs(ctx).edit().putString("led_last", "#%06X @%d".format(color and 0xFFFFFF, System.currentTimeMillis() / 1000)).apply()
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

    /** Applique la couleur du thème si l'option « LED des boutons » est active. */
    fun applyTheme(ctx: Context) {
        if (!Prefs.ledFollow(ctx)) return
        forTheme(ctx)?.let { send(ctx, it) }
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
