package fr.auto.launcher206

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Un passage à la pompe. Tous les champs chiffrés sont facultatifs.
 * km    : distance du compteur partiel depuis le passage précédent
 * liters: litres affichés à la borne
 * price : prix payé
 * full  : plein complet (jusqu'au déclic) ou plein partiel
 * kept  : valeur inhabituelle volontairement gardée (plus d'alerte)
 */
data class FuelEntry(
    val time: Long,
    val km: Double?,
    val liters: Double?,
    val price: Double?,
    val full: Boolean = true,
    val kept: Boolean = false
)

/** Écart (en proportion) au-delà duquel une conso est jugée inhabituelle. */
const val OUTLIER_THRESHOLD = 0.25

/** Nombre minimum d'autres pleins valides pour juger qu'une valeur est inhabituelle. */
const val OUTLIER_MIN_REFERENCE = 2

/**
 * Un « tronçon » = tous les passages depuis le dernier plein complet, jusqu'au plein complet suivant inclus.
 * Méthode du plein à plein : litres du tronçon / km du tronçon.
 * Un tronçon n'est utilisé pour la moyenne que si tous ses passages ont km ET litres.
 */
data class Segment(
    val entries: List<FuelEntry>,
    val km: Double,
    val liters: Double,
    val price: Double?,      // null si un prix manque dans le tronçon
    val valid: Boolean
) {
    val per100: Double get() = liters / km * 100.0
}

data class FuelStats(
    val avgPer100: Double?,       // conso moyenne (tronçons valides)
    val lastPer100: Double?,      // dernier tronçon valide
    val bestPer100: Double?,
    val costPer100: Double?,      // € / 100 km (tronçons valides avec prix)
    val pricePerLiter: Double?,   // € / L (passages avec litres et prix)
    val totalKm: Double,
    val totalLiters: Double,
    val totalPrice: Double,
    val validSegments: Int,
    val entries: Int,
    /** L/100 affiché sur la ligne qui clôt un tronçon valide (clé = time). */
    val per100ByEntry: Map<Long, Double>,
    /** Passages qui ne comptent pas dans la moyenne (clé = time). */
    val excluded: Set<Long>,
    /** Pleins partiels en attente du prochain plein complet. */
    val pending: Set<Long>,
    /**
     * Valeurs inhabituelles : clé = time de la ligne qui clôt le tronçon,
     * valeur = moyenne des AUTRES pleins valides (référence de comparaison).
     */
    val outliers: Map<Long, Double> = emptyMap()
)

object FuelStore {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("fuel", Context.MODE_PRIVATE)

    private fun JSONObject.optD(k: String): Double? =
        if (has(k) && !isNull(k)) getDouble(k).takeIf { it > 0 } else null

    /** Liste triée du plus récent au plus ancien. */
    fun load(ctx: Context): MutableList<FuelEntry> {
        val arr = try { JSONArray(sp(ctx).getString("log", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            FuelEntry(o.getLong("t"), o.optD("km"), o.optD("l"), o.optD("p"),
                o.optBoolean("full", true), o.optBoolean("kept", false))
        }.sortedByDescending { it.time }.toMutableList()
    }

    fun save(ctx: Context, list: List<FuelEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().put("t", e.time).put("full", e.full).put("kept", e.kept).apply {
                e.km?.let { put("km", it) }
                e.liters?.let { put("l", it) }
                e.price?.let { put("p", it) }
            })
        }
        sp(ctx).edit().putString("log", arr.toString()).apply()
    }

    fun stats(list: List<FuelEntry>): FuelStats {
        val asc = list.sortedBy { it.time }
        val segs = mutableListOf<Segment>()
        var cur = mutableListOf<FuelEntry>()
        for (e in asc) {
            cur.add(e)
            if (e.full) {
                val ok = cur.all { it.km != null && it.liters != null }
                val km = cur.sumOf { it.km ?: 0.0 }
                val l = cur.sumOf { it.liters ?: 0.0 }
                val price = if (cur.all { it.price != null }) cur.sumOf { it.price!! } else null
                segs.add(Segment(cur, km, l, price, ok && km > 0 && l > 0))
                cur = mutableListOf()
            }
        }
        val valid = segs.filter { it.valid }
        val vKm = valid.sumOf { it.km }
        val withPrice = valid.filter { it.price != null }
        val pKm = withPrice.sumOf { it.km }
        val pl = asc.filter { it.price != null && it.liters != null }
        val plL = pl.sumOf { it.liters!! }

        val excluded = mutableSetOf<Long>()
        segs.filter { !it.valid }.forEach { s -> s.entries.forEach { excluded.add(it.time) } }
        cur.forEach { excluded.add(it.time) }   // partiels en attente du prochain plein complet

        // Valeurs inhabituelles : comparées à la moyenne des autres pleins valides
        val outliers = mutableMapOf<Long, Double>()
        for (s in valid) {
            val closing = s.entries.last()
            if (closing.kept) continue
            val others = valid.filter { it !== s }
            if (others.size < OUTLIER_MIN_REFERENCE) continue
            val ref = others.sumOf { it.liters } / others.sumOf { it.km } * 100
            if (kotlin.math.abs(s.per100 - ref) / ref > OUTLIER_THRESHOLD) outliers[closing.time] = ref
        }

        return FuelStats(
            avgPer100 = if (vKm > 0) valid.sumOf { it.liters } / vKm * 100 else null,
            lastPer100 = valid.lastOrNull()?.per100,
            bestPer100 = valid.minOfOrNull { it.per100 },
            costPer100 = if (pKm > 0) withPrice.sumOf { it.price!! } / pKm * 100 else null,
            pricePerLiter = if (plL > 0) pl.sumOf { it.price!! } / plL else null,
            totalKm = asc.sumOf { it.km ?: 0.0 },
            totalLiters = asc.sumOf { it.liters ?: 0.0 },
            totalPrice = asc.sumOf { it.price ?: 0.0 },
            validSegments = valid.size,
            entries = asc.size,
            per100ByEntry = valid.associate { it.entries.last().time to it.per100 },
            excluded = excluded,
            pending = cur.map { it.time }.toSet(),
            outliers = outliers
        )
    }

    fun average(list: List<FuelEntry>): Double? = stats(list).avgPer100
}
