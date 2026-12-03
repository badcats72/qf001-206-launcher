package fr.auto.launcher206

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color

/**
 * Couleur de l'interface choisie dans le menu Personnaliser.
 *  - fichiers XML (icônes, fonds) : thèmes Accent.Hxx / Accent.White (accent_themes.xml, généré)
 *  - code : Context.themed(R.color.xxx), qui applique les mêmes formules
 *    (à garder identiques à tools/generer_couleurs.ps1).
 */
object Palette {

    /** Couleurs proposées d'office : nom affiché -> réglage. */
    val PRESETS get() = listOf(
        tr("Orange 206", "206 Orange") to "206",
        tr("Rouge", "Red") to "h0",
        tr("Ambre", "Amber") to "h4",
        tr("Vert", "Green") to "h13",
        "Cyan" to "h18",
        tr("Bleu", "Blue") to "h21",
        tr("Violet", "Purple") to "h27",
        tr("Rose", "Pink") to "h33",
        tr("Blanc", "White") to "white",
    )

    // saturation, luminosité, opacité de chaque rôle (tirées de l'orange 206)
    private val ROLES = mapOf(
        R.color.accent to Triple(0.88f, 1.00f, 0xFF),
        R.color.accent_dim to Triple(0.89f, 0.42f, 0xFF),
        R.color.accent_soft to Triple(0.88f, 1.00f, 0x66),
        R.color.accent_dark to Triple(0.85f, 0.66f, 0xFF),
        R.color.ghost to Triple(0.88f, 1.00f, 0x10),
        R.color.stroke to Triple(0.76f, 0.18f, 0xFF),
        R.color.lcd to Triple(0.85f, 0.075f, 0xFF),
        R.color.text to Triple(0.10f, 0.95f, 0xFF),
        R.color.text_dim to Triple(0.30f, 0.54f, 0xFF),
        R.color.panel to Triple(0.36f, 0.043f, 0xFF),
        R.color.panel_light to Triple(0.31f, 0.09f, 0xFF),
    )

    @Volatile private var cacheKey: String? = null
    private val cache = HashMap<Int, Int>()

    /** Couleur d'un rôle pour un réglage donné (« 206 », « white », « h12 »). */
    fun color(ctx: Context, id: Int, key: String = Prefs.color(ctx)): Int {
        val role = ROLES[id]
        if (role == null || key == "206") return ctx.getColor(id)
        val (s, v, a) = role
        val white = key == "white"
        val hue = if (white) 0f else (key.removePrefix("h").toIntOrNull() ?: 1) * 10f
        val vv = if (white && id == R.color.accent) 0.92f else v
        val rgb = Color.HSVToColor(floatArrayOf(hue, if (white) 0f else s, vv))
        return (a shl 24) or (rgb and 0xFFFFFF)
    }

    /** Version mise en cache du réglage actuel. */
    @Synchronized fun current(ctx: Context, id: Int): Int {
        val key = Prefs.color(ctx)
        if (key != cacheKey) { cache.clear(); cacheKey = key }
        return cache.getOrPut(id) { color(ctx, id, key) }
    }

    fun themeRes(ctx: Context): Int = when (val k = Prefs.color(ctx)) {
        "206" -> R.style.AppTheme
        "white" -> R.style.Accent_White
        else -> ctx.resources.getIdentifier("Accent.H%02d".format(k.removePrefix("h").toIntOrNull() ?: 1),
            "style", ctx.packageName).takeIf { it != 0 } ?: R.style.AppTheme
    }

    /** Tout ce qui change l'apparence : si cette valeur change, l'écran doit se redessiner. */
    fun lookKey(ctx: Context) = Prefs.color(ctx) + "|" + Prefs.carModel(ctx) + "|" + CarModels.caption(ctx) + "|" + Prefs.lang(ctx)

    /** À appeler au début de onCreate, avant setContentView (couleur et langue). */
    fun applyTheme(a: Activity) { Lang.init(a); a.setTheme(themeRes(a)) }
}

/** Couleur de l'interface qui suit la teinte choisie (les autres couleurs sont inchangées). */
fun Context.themed(id: Int): Int = Palette.current(this, id)
fun Context.themedList(id: Int): ColorStateList = ColorStateList.valueOf(themed(id))
