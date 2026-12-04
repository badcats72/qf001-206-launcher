package fr.auto.launcher206

import android.content.Context
import java.util.Locale

/**
 * Langue de l'interface, choisie dans le menu Personnaliser.
 *  - français et anglais : écrits côte à côte à l'endroit où le texte est utilisé, tr("Bonjour", "Hello") ;
 *  - autres langues : tables de Translations*.kt, indexées par le texte anglais.
 */
object Lang {
    /** Langues proposées : code -> nom affiché (dans sa propre langue). */
    val LANGUAGES = listOf(
        "fr" to "Français", "en" to "English", "de" to "Deutsch", "it" to "Italiano",
        "es" to "Español", "pt" to "Português", "nl" to "Nederlands", "pl" to "Polski",
    )

    @Volatile var code = "fr"
        private set

    /** Relit le réglage (appelé au démarrage de chaque écran et du service). */
    fun init(ctx: Context) { code = Prefs.lang(ctx) }

    fun set(ctx: Context, c: String) { Prefs.setLang(ctx, c); code = c }

    /** Dates (noms des mois). */
    val locale: Locale get() = when (code) {
        "fr" -> Locale.FRANCE
        "en" -> Locale.UK
        else -> Locale.forLanguageTag(code)
    }
}

/** Texte dans la langue choisie (français, anglais, ou traduction du texte anglais). */
fun tr(fr: String, en: String): String = when (Lang.code) {
    "fr" -> fr
    "en" -> en
    else -> Translations.get(Lang.code, en)
}

/**
 * Traductions depuis l'anglais. Une clé peut contenir « {} » à la place d'un nombre ou d'un nom :
 * « Saved: {} L/100 km » traduit aussi « Saved: 7,2 L/100 km ». Texte inconnu : l'anglais.
 */
object Translations {
    private val TABLES: Map<String, Map<String, String>> = mapOf(
        "de" to DE, "it" to IT, "es" to ES, "pt" to PT, "nl" to NL, "pl" to PL,
    )

    private val templates = HashMap<String, List<Pair<Regex, String>>>()

    private fun templatesOf(lang: String, table: Map<String, String>) = templates.getOrPut(lang) {
        table.filterKeys { "{}" in it }.map { (k, v) ->
            Regex(k.split("{}").joinToString("(.*?)") { Regex.escape(it) }, RegexOption.DOT_MATCHES_ALL) to v
        }
    }

    @Synchronized fun get(lang: String, en: String): String {
        val table = TABLES[lang] ?: return en
        table[en]?.let { return it }
        for ((re, tpl) in templatesOf(lang, table)) {
            val m = re.matchEntire(en) ?: continue
            var i = 0
            return Regex("\\{\\}").replace(tpl) { m.groupValues.getOrElse(++i) { "" } }
        }
        return en
    }
}
