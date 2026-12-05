package fr.auto.launcher206

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.widget.Toast

const val WAZE = "com.waze"
const val SPOTIFY = "com.spotify.music"

/** Polices système simples (Roboto). */
object Fonts {
    private val label = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    private val lcd = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
    @Suppress("UNUSED_PARAMETER") fun label(ctx: Context): android.graphics.Typeface = label
    @Suppress("UNUSED_PARAMETER") fun lcd(ctx: Context): android.graphics.Typeface = lcd

    // Écran conso uniquement : style « écran de clim 206 »
    private var seg: android.graphics.Typeface? = null
    private var wide: android.graphics.Typeface? = null
    /** Chiffres à segments (DSEG7, licence OFL). */
    fun segments(ctx: Context) = seg ?: ctx.resources.getFont(R.font.dseg7).also { seg = it }
    /** Libellés larges façon AUTO / TEMP (Michroma, licence OFL). */
    fun wide(ctx: Context) = wide ?: ctx.resources.getFont(R.font.michroma).also { wide = it }

    /** Libellé court en majuscules, sobre. */
    fun asLabel(tv: android.widget.TextView, sizeSp: Float, color: Int = ctx(tv).themed(R.color.accent)) {
        tv.typeface = label
        tv.textSize = sizeSp * 1.25f
        tv.letterSpacing = 0.06f
        tv.setTextColor(color)
        tv.includeFontPadding = false
        tv.setShadowLayer(0f, 0f, 0f, 0)
    }
    private fun ctx(v: View) = v.context
}

/** Réglages simples du lanceur. */
object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    /** true : Waze s'ouvre dans le cadre ; false : plein écran. */
    fun wazeInFrame(ctx: Context) = sp(ctx).getBoolean("waze_in_frame", true)
    fun setWazeInFrame(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("waze_in_frame", v).apply()

    /** true : barre du haut « 206 » (orange) ; false : barre d'origine. */
    fun customBar(ctx: Context) = sp(ctx).getBoolean("custom_bar", true)
    fun setCustomBar(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("custom_bar", v).apply()
    fun prefs(ctx: Context) = sp(ctx)

    /** Au réveil : ouvrir Waze dans son cadre / préparer Spotify (sans lancer la musique). */
    fun autoWaze(ctx: Context) = sp(ctx).getBoolean("auto_waze", true)
    fun setAutoWaze(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("auto_waze", v).apply()
    fun autoSpotify(ctx: Context) = sp(ctx).getBoolean("auto_spotify", true)
    fun setAutoSpotify(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("auto_spotify", v).apply()

    // ---- Menu Personnaliser ----
    /** Affichage : « auto » (jour / nuit selon les phares, comme l'autoradio), « day » ou « night ». */
    fun displayMode(ctx: Context) = sp(ctx).getString("display_mode", "auto") ?: "auto"
    fun setDisplayMode(ctx: Context, v: String) = sp(ctx).edit().putString("display_mode", v).apply()
    /**
     * Taille du texte : « small » (tailles des maquettes), « normal » (+15 %, plus confortable
     * en voiture, choix par défaut) ou « large » (+25 %). Écart volontairement réduit.
     */
    fun textSize(ctx: Context) = sp(ctx).getString("text_size", "normal") ?: "normal"
    fun setTextSize(ctx: Context, v: String) = sp(ctx).edit().putString("text_size", v).apply()
    fun textScale(ctx: Context): Float = when (textSize(ctx)) { "small" -> 1f; "large" -> 1.25f; else -> 1.15f }
    /** Petit son à chaque appui sur un bouton (désactivé par défaut). */
    fun touchSounds(ctx: Context) = sp(ctx).getBoolean("touch_sounds", false)
    fun setTouchSounds(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("touch_sounds", v).apply()
    /** Langue de l'interface : « fr » ou « en ». */
    fun lang(ctx: Context) = sp(ctx).getString("lang", "fr") ?: "fr"
    fun setLang(ctx: Context, v: String) = sp(ctx).edit().putString("lang", v).apply()
    /** Couleur : « 206 » (orange d'origine), « white », ou « h0 » à « h35 » (teinte, 10° d'écart). */
    fun color(ctx: Context) = sp(ctx).getString("accent_color", "206") ?: "206"
    fun setColor(ctx: Context, v: String) = sp(ctx).edit().putString("accent_color", v).apply()
    /** Silhouette affichée : « 206cc », « 206 », « 206sw » (voir CarModels). */
    fun carModel(ctx: Context) = sp(ctx).getString("car_model", "206cc") ?: "206cc"
    fun setCarModel(ctx: Context, v: String) = sp(ctx).edit().putString("car_model", v).apply()
    /** Heure dans la barre du haut. */
    fun showClock(ctx: Context) = sp(ctx).getBoolean("show_clock", false)
    fun setShowClock(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("show_clock", v).apply()
    /** Appli de navigation du cadre et du bouton GPS : Waze ou Google Maps. */
    fun navApp(ctx: Context) = sp(ctx).getString("nav_app", WAZE) ?: WAZE
    fun setNavApp(ctx: Context, v: String) = sp(ctx).edit().putString("nav_app", v).apply()
    /** Bandeau musique : Spotify seulement (false) ou n'importe quel lecteur (true). */
    fun musicAny(ctx: Context) = sp(ctx).getBoolean("music_any", false)
    fun setMusicAny(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("music_any", v).apply()
    /**
     * LED des boutons de l'autoradio :
     *  « default » couleur réglée dans les Paramètres de l'autoradio, « theme » couleur de l'interface,
     *  « custom » couleur choisie à part, « rainbow » arc-en-ciel continu, « breath » respiration (mode de l'autoradio).
     */
    fun ledMode(ctx: Context): String = sp(ctx).getString("led_mode", null)
        ?: if (sp(ctx).getBoolean("led_follow", false)) "theme" else "default"   // ancien réglage
    fun setLedMode(ctx: Context, v: String) {
        val e = sp(ctx).edit().putString("led_mode", v)
        // Premier changement : on retient la couleur LED réglée dans l'autoradio (pour la remettre)
        if (v != "default" && !sp(ctx).contains("led_original")) LedColor.factoryColor()?.let { e.putInt("led_original", it) }
        e.apply()
    }
    fun ledFollow(ctx: Context) = ledMode(ctx) == "theme"
    /** Teinte de la couleur « Perso » des LED (0 à 359). */
    fun ledCustomHue(ctx: Context) = sp(ctx).getInt("led_custom_hue", 0)
    fun setLedCustomHue(ctx: Context, v: Int) = sp(ctx).edit().putInt("led_custom_hue", v).apply()
    fun ledOriginal(ctx: Context): Int? = if (sp(ctx).contains("led_original")) sp(ctx).getInt("led_original", 0) else null
}

const val GOOGLE_MAPS = "com.google.android.apps.maps"

/** Applis masquées du tiroir (elles restent installées et fonctionnelles). */
object HiddenApps {
    private val DEFAULTS = setOf(
        "com.qf.backcar",                 // AUX (entrée vidéo / caméra de recul : se lance toute seule)
        "com.example.lenovo.dramtest",    // test mémoire d'usine
        "com.sprd.fileexplorer",          // doublon de « Fichiers »
        "com.qf.bluetooth",               // ouvert par l'icône Bluetooth de la barre
        "com.qf.manual",                  // mode d'emploi
        "com.qf.vehicle",                 // applications automobiles d'origine (boîtier CAN)
        "com.chartcross.gpstest",         // GPS Test
        "com.qf.musicplayer",             // Musique (USB / SD)
        "com.txz.radio",                  // Network Radio
        "com.android.fmradio.ext",        // Radio FM
        "org.prowl.torque",               // Torque (OBD)
        "com.google.android.youtube",     // YouTube officiel (on utilise ReVanced)
        "com.qf.keystudy",                // Étude touches (garde le réglage des boutons : NE PAS désactiver)
    )
    private const val VERSION = 2   // augmenter pour ajouter les nouvelles valeurs par défaut aux réglages existants
    private fun sp(ctx: Context) = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    fun load(ctx: Context): MutableSet<String> {
        val p = sp(ctx)
        val cur = p.getStringSet("hidden", null)?.toMutableSet() ?: DEFAULTS.toMutableSet()
        if (p.getInt("hidden_version", 0) < VERSION) {
            cur.addAll(DEFAULTS)
            cur.remove("app.revanced.android.youtube")   // finalement c'est ReVanced qui est utilisé
            p.edit().putStringSet("hidden", cur.toSet()).putInt("hidden_version", VERSION).apply()
        }
        return cur
    }
    fun save(ctx: Context, s: Set<String>) = sp(ctx).edit().putStringSet("hidden", s.toSet()).apply()
}

/** Petits raccourcis de la colonne de droite. Une entrée « label:xxx » est retrouvée par son nom affiché. */
object DockStore {
    private val DEFAULTS = listOf("label:camsam", "com.android.vending")

    fun load(ctx: Context): MutableList<String> {
        val sp = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        val raw = sp.getString("dock", null)
        val list = raw?.split(",")?.filter { it.isNotBlank() } ?: DEFAULTS
        return list.mapNotNull { resolve(ctx, it) }.distinct().toMutableList()
    }

    fun save(ctx: Context, list: List<String>) {
        ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit().putString("dock", list.joinToString(",")).apply()
    }

    private fun resolve(ctx: Context, entry: String): String? {
        if (!entry.startsWith("label:")) {
            return if (ctx.packageManager.getLaunchIntentForPackage(entry) != null) entry else null
        }
        val needle = entry.removePrefix("label:").lowercase()
        return AppLauncher.launchableApps(ctx)
            .firstOrNull { it.label.lowercase().replace(" ", "").contains(needle) }?.pkg
    }
}

data class AppEntry(val pkg: String, val label: String)

object AppLauncher {

    fun launchableApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    fun label(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    /**
     * setLaunchWindowingMode est une méthode cachée d'Android. Un appel direct est bloqué
     * en silence ; on passe par une « double réflexion », qui fonctionne sur Android 10.
     */
    private val setWindowingMode: java.lang.reflect.Method? by lazy {
        try {
            val getDeclared = Class::class.java.getDeclaredMethod(
                "getDeclaredMethod", String::class.java, arrayOf<Class<*>>()::class.java)
            (getDeclared.invoke(ActivityOptions::class.java, "setLaunchWindowingMode",
                arrayOf<Class<*>>(Int::class.javaPrimitiveType!!)) as java.lang.reflect.Method)
                .also { it.isAccessible = true }
        } catch (_: Throwable) {
            try { ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType) }
            catch (_: Throwable) { null }
        }
    }

    /** Options de lancement avec le mode d'affichage voulu (1 = plein écran, 5 = fenêtre libre). */
    private fun withWindowingMode(o: ActivityOptions, mode: Int): BundleOptions {
        try { setWindowingMode?.invoke(o, mode) } catch (_: Throwable) { }
        // Clé lue par le système (ActivityOptions.KEY_LAUNCH_WINDOWING_MODE) : marche même
        // si la méthode cachée est bloquée.
        val b = o.toBundle()
        b.putInt("android.activity.windowingMode", mode)
        return BundleOptions(b)
    }

    /** Petit adaptateur pour garder l'écriture « options.toBundle() ». */
    class BundleOptions(private val b: android.os.Bundle) {
        fun toBundle(): android.os.Bundle = b
    }

    /**
     * Démarre une appli dans une petite fenêtre libre dans le coin de l'écran.
     * L'accueil est ensuite ramené par-dessus (comme le bouton Maison) : l'appli
     * tourne normalement (lecture possible) sans être visible.
     */
    fun launchHidden(act: Activity, pkg: String): Boolean {
        // Lancement normal (plein écran) sans animation ; l'accueil est ramené juste après.
        // (Une petite fenêtre serait invisible, mais Spotify y resterait coincé ensuite :
        //  une appli ne peut pas remettre une autre appli en plein écran.)
        val i = act.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        val o = withWindowingMode(ActivityOptions.makeCustomAnimation(act, 0, 0), 1)
        return try { act.startActivity(i, o.toBundle()); true } catch (_: Throwable) { false }
    }

    /** Ramène l'accueil au premier plan, exactement comme le bouton Maison. */
    fun goHome(ctx: Context) {
        ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .setPackage(ctx.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
    }

    /** Ouvre une appli en plein écran (même si elle a déjà tourné dans une petite fenêtre). */
    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) {
            Toast.makeText(ctx, tr("${label(ctx, pkg)} n'est pas installé", "${label(ctx, pkg)} is not installed"), Toast.LENGTH_SHORT).show()
            return false
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            // WINDOWING_MODE_FULLSCREEN = 1
            ctx.startActivity(i, withWindowingMode(ActivityOptions.makeBasic(), 1).toBundle())
        } catch (_: Throwable) {
            ctx.startActivity(i)
        }
        return true
    }



    /** Appli de navigation lancée depuis l'accueil (et pas fermée depuis). */
    @Volatile var navStarted = false

    fun navName(ctx: Context) = if (Prefs.navApp(ctx) == GOOGLE_MAPS) "Maps" else "Waze"

    /**
     * L'appli de navigation tourne-t-elle encore ? Waze affiche toujours une notification
     * quand il tourne ; Google Maps seulement pendant un guidage : pour lui, on se fie aussi
     * au fait qu'on l'a lancé (et pas fermé) depuis l'accueil.
     */
    fun navRunning(ctx: Context): Boolean {
        val nav = Prefs.navApp(ctx)
        return MediaListener.hasNotification(nav) || (nav != WAZE && navStarted)
    }

    /**
     * Lance l'appli de navigation choisie (Waze par défaut). En mode « cadre », on demande à Android d'ouvrir Waze dans une
     * fenêtre placée exactement sur le cadre (nécessite le mode fenêtres libres,
     * activé par ADB). Si ce n'est pas possible, Waze s'ouvre en plein écran.
     */
    fun launchWaze(act: Activity, frame: View) {
        val nav = Prefs.navApp(act)
        val i = act.packageManager.getLaunchIntentForPackage(nav)
        if (i == null) {
            Toast.makeText(act, tr("${navName(act)} n'est pas installé", "${navName(act)} is not installed"), Toast.LENGTH_SHORT).show()
            return
        }
        navStarted = true
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Prefs.wazeInFrame(act) && frame.width > 0) {
            val loc = IntArray(2)
            frame.getLocationOnScreen(loc)
            val r = Rect(loc[0], loc[1], loc[0] + frame.width, loc[1] + frame.height)
            // WINDOWING_MODE_FREEFORM = 5
            val o = withWindowingMode(ActivityOptions.makeBasic().setLaunchBounds(r), 5)
            try {
                act.startActivity(i, o.toBundle())
                return
            } catch (_: Throwable) { }
        }
        // Mode plein écran (même si Waze tournait déjà dans le cadre)
        try { act.startActivity(i, withWindowingMode(ActivityOptions.makeBasic(), 1).toBundle()) }
        catch (_: Throwable) { act.startActivity(i) }
    }
}
