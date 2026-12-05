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
        tr("Rouge", "Red") to "red",          // rouge pur (le 0° habituel paraît orange sur l'écran)
        tr("Ambre", "Amber") to "h4",
        tr("Vert", "Green") to "h13",
        "Cyan" to "h18",
        tr("Bleu", "Blue") to "h21",
        tr("Violet", "Purple") to "violet",    // violet pur (le 270° habituel paraît mauve)
        tr("Rose", "Pink") to "h33",
        tr("Blanc", "White") to "white",
        "RGB" to "rgb",                         // arc-en-ciel animé, synchronisé avec les LED (voir RgbUi)
    )

    /** Teintes « pures » (saturation 100 %) : le rendu habituel paraît orange / mauve sur l'écran. */
    val PURE = mapOf("red" to 0f, "violet" to 280f, "rgb" to 0f)   // « rgb » : rouge pur, que RgbUi fait tourner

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

    /**
     * Mode jour : couleurs neutres lisibles en plein soleil (fond blanc, textes foncés).
     * Mêmes valeurs que le style DayOverlay (themes.xml). L'accent ne change pas.
     */
    private val DAY: Map<Int, Int> = mapOf(
        R.color.bg to 0xFFFFFFFF.toInt(),
        R.color.panel to 0xFFF4F4F4.toInt(),
        R.color.panel_light to 0xFFFFFFFF.toInt(),
        R.color.stroke to 0xFFDDDDDD.toInt(),
        R.color.text to 0xFF1A1A1A.toInt(),
        R.color.text_dim to 0xFF6B6B6B.toInt(),
        R.color.accent_dim to 0xFFD2D2D2.toInt(),
        R.color.on_accent to 0xFFFFFFFF.toInt(),   // texte sur fond d'accent (accent foncé le jour)
    )

    /**
     * Jour ou nuit ? « Auto » suit le mode nuit d'Android, que l'autoradio
     * passe en nuit quand les phares s'allument (persist.sys.dark_mode_headlight).
     */
    fun isDay(ctx: Context): Boolean = when (Prefs.displayMode(ctx)) {
        "day" -> true
        "night" -> false
        else -> (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    @Volatile private var cacheKey: String? = null
    private val cache = HashMap<Int, Int>()

    /** Couleur d'un rôle pour un réglage donné (« 206 », « white », « h12 »). */
    fun color(ctx: Context, id: Int, key: String = Prefs.color(ctx)): Int {
        if (isDay(ctx)) {
            DAY[id]?.let { return it }
            if (id in DAY_ACCENT) return dayAccent(id, key)
        }
        val role = ROLES[id]
        if (role == null || key == "206") return ctx.getColor(id)
        val (s, v, a) = role
        val white = key == "white"
        val pure = PURE[key]                       // rouge / violet purs
        val red = pure != null
        val hue = when { white -> 0f; pure != null -> pure; else -> (key.removePrefix("h").toIntOrNull() ?: 1) * 10f }
        val vv = if (white && id == R.color.accent) 0.92f else v
        val ss = when { white -> 0f; red -> minOf(1f, s / 0.88f); else -> s }   // même formule que generer_couleurs.ps1
        val rgb = Color.HSVToColor(floatArrayOf(hue, ss, vv))
        return (a shl 24) or (rgb and 0xFFFFFF)
    }

    /**
     * Mode jour : accent plus foncé pour ressortir sur le blanc (mêmes formules que les styles
     * DayAccent.* de generer_couleurs.ps1). Teintes claires foncées davantage, blanc → gris foncé.
     */
    private val DAY_ACCENT = setOf(R.color.accent, R.color.accent_soft, R.color.ghost, R.color.accent_dark, R.color.lcd)

    private fun dayAccent(id: Int, key: String): Int {
        val white = key == "white"
        val pure = PURE[key]
        val hue = when { key == "206" -> 11.73f; white -> 0f; pure != null -> pure; else -> (key.removePrefix("h").toIntOrNull() ?: 1) * 10f }
        val s = when { white -> 0f; pure != null -> 1f; else -> 0.88f }
        var v = when { white -> 0.22f; hue in 35f..200f -> 0.62f; else -> 0.80f }
        if (id == R.color.accent_dark) v *= 0.75f
        if (id == R.color.lcd) return Color.HSVToColor(floatArrayOf(hue, s * 0.085f, if (white) 0.965f else 1f))   // cases LCD : à peine teintées
        val a = when (id) { R.color.accent_soft -> 0x66; R.color.ghost -> 0x10; else -> 0xFF }
        return (a shl 24) or (Color.HSVToColor(floatArrayOf(hue, s, v)) and 0xFFFFFF)
    }

    private fun dayAccentStyle(ctx: Context, key: String): Int = when (key) {
        "206" -> R.style.DayAccent_Orange
        "white" -> R.style.DayAccent_White
        "red", "rgb" -> R.style.DayAccent_Red
        "violet" -> R.style.DayAccent_Violet
        else -> ctx.resources.getIdentifier("DayAccent.H%02d".format(key.removePrefix("h").toIntOrNull() ?: 1),
            "style", ctx.packageName).takeIf { it != 0 } ?: R.style.DayAccent_Orange
    }

    /** Version mise en cache du réglage actuel. */
    @Synchronized fun current(ctx: Context, id: Int): Int {
        val key = Prefs.color(ctx)
        val ck = key + if (isDay(ctx)) "|jour" else "|nuit"
        if (ck != cacheKey) { cache.clear(); cacheKey = ck }
        return cache.getOrPut(id) { color(ctx, id, key) }
    }

    fun themeRes(ctx: Context): Int = when (val k = Prefs.color(ctx)) {
        "206" -> R.style.AppTheme
        "white" -> R.style.Accent_White
        "red", "rgb" -> R.style.Accent_Red
        "violet" -> R.style.Accent_Violet
        else -> ctx.resources.getIdentifier("Accent.H%02d".format(k.removePrefix("h").toIntOrNull() ?: 1),
            "style", ctx.packageName).takeIf { it != 0 } ?: R.style.AppTheme
    }

    /** Tout ce qui change l'apparence : si cette valeur change, l'écran doit se redessiner. */
    fun lookKey(ctx: Context) = Prefs.color(ctx) + "|" + Prefs.carModel(ctx) + "|" + CarModels.caption(ctx) + "|" + Prefs.lang(ctx) + "|" + isDay(ctx) + "|" + Prefs.textSize(ctx)

    /** À appeler au début de onCreate, avant setContentView (couleur, langue, taille du texte). */
    fun applyTheme(a: Activity) {
        Lang.init(a); RgbUi.install(a.application); UiFx.install(a.application)
        applyTextScale(a)
        a.setTheme(themeRes(a))
        if (isDay(a)) {   // mode jour par-dessus la couleur choisie : fond blanc + accent plus foncé
            a.theme.applyStyle(R.style.DayOverlay, true)
            a.theme.applyStyle(dayAccentStyle(a, Prefs.color(a)), true)
        }
    }

    /** Taille du texte : agit sur tous les textes en « sp » de l'écran (pas sur les marges ni les icônes). */
    @Suppress("DEPRECATION")
    private fun applyTextScale(a: Activity) {
        val res = a.resources
        val want = android.content.res.Resources.getSystem().configuration.fontScale * Prefs.textScale(a)
        if (res.configuration.fontScale == want) return
        val cfg = android.content.res.Configuration(res.configuration).apply { fontScale = want }
        res.updateConfiguration(cfg, res.displayMetrics)
    }
}

/** Couleur de l'interface qui suit la teinte choisie (les autres couleurs sont inchangées). */
fun Context.themed(id: Int): Int = Palette.current(this, id)
fun Context.themedList(id: Int): ColorStateList = ColorStateList.valueOf(themed(id))
