package fr.auto.launcher206

import android.content.Context
import java.util.Locale

/**
 * Langue de l'interface : français (par défaut) ou anglais, choisie dans le menu Personnaliser.
 * Chaque texte est écrit dans les deux langues à l'endroit où il est utilisé : tr("Bonjour", "Hello").
 */
object Lang {
    @Volatile var en = false
        private set

    /** Relit le réglage (appelé au démarrage de chaque écran et du service). */
    fun init(ctx: Context) { en = Prefs.lang(ctx) == "en" }

    fun set(ctx: Context, code: String) { Prefs.setLang(ctx, code); en = code == "en" }

    /** Dates (noms des mois). */
    val locale: Locale get() = if (en) Locale.UK else Locale.FRANCE
}

/** Texte dans la langue choisie. */
fun tr(fr: String, en: String): String = if (Lang.en) en else fr
