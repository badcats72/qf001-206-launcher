package fr.auto.launcher206

import android.content.Context

/**
 * Silhouettes proposées dans le menu Personnaliser.
 *
 * Ajouter une silhouette : déposer une image PNG dans res/drawable-nodpi/ avec le nom indiqué
 * (trait blanc sur fond transparent, 1100 px de large, voiture de profil, avant à gauche).
 * tools/silhouette.ps1 la fabrique à partir d'un dessin (trait de couleur sur fond transparent).
 * Elle apparaît d'elle-même dans le menu ; sinon le choix est masqué.
 */
object CarModels {
    data class Model(val key: String, val label: String, val drawable: String, val caption: String)

    // Dessins de l'auteur (dossier Image/), convertis par tools/silhouette.ps1
    val ALL = listOf(
        Model("206", "206", "car_outline_206", "PEUGEOT 206"),               // 3 / 5 portes
        Model("206cc", "206 CC", "car_outline", "PEUGEOT 206cc"),              // coupé-cabriolet
        Model("206sw", "206 SW", "car_outline_206sw", "PEUGEOT 206 SW"),        // break
        Model("206s", "206 Sedan", "car_outline_206s", "PEUGEOT 206 SEDAN"),       // berline 4 portes (hors Europe)
    )

    private fun res(ctx: Context, m: Model) =
        ctx.resources.getIdentifier(m.drawable, "drawable", ctx.packageName)

    /** Silhouettes dont l'image existe. */
    fun available(ctx: Context) = ALL.filter { res(ctx, it) != 0 }

    fun outlineRes(ctx: Context, key: String): Int {
        val m = ALL.firstOrNull { it.key == key } ?: default()
        return res(ctx, m).takeIf { it != 0 } ?: R.drawable.car_outline
    }

    private fun default() = ALL.first { it.key == "206cc" }

    fun label(key: String) = ALL.firstOrNull { it.key == key }?.label ?: default().label

    /** Texte sous la silhouette de l'écran conso (modifiable dans le menu). */
    /** Longueur maximale du texte sous la silhouette (ex. « PEUGEOT 206 SEDAN 1,8L 16S » = 26). */
    const val CAPTION_MAX = 28

    fun caption(ctx: Context): String =
        Prefs.prefs(ctx).getString("car_caption", null) ?: "PEUGEOT 206cc"
    fun setCaption(ctx: Context, v: String) = Prefs.prefs(ctx).edit().putString("car_caption", v).apply()
}
