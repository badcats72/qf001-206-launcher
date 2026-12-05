package fr.auto.launcher206

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Un poste d'entretien (vidange, contrôle technique…).
 * lastTime / lastKm : dernière fois que c'est été fait (facultatifs).
 * everyKm / everyMonths : périodicité (l'une ou l'autre peut être absente).
 */
data class MaintItem(
    val id: Long,
    val name: String,
    val lastTime: Long? = null,
    val lastKm: Double? = null,
    val everyKm: Int? = null,
    val everyMonths: Int? = null
)

enum class MaintState { UNKNOWN, OK, SOON, OVERDUE }

data class MaintStatus(
    val state: MaintState,
    val dueKm: Double?,          // kilométrage auquel le refaire
    val dueTime: Long?,          // date à laquelle le refaire
    val remainingKm: Double?,    // km restants (négatif = dépassé)
    val remainingDays: Long?     // jours restants (négatif = dépassé)
)

object MaintStore {
    /** Seuils « bientôt » : moins de 1 000 km ou moins de 30 jours. */
    const val SOON_KM = 1000.0
    const val SOON_DAYS = 30L

    private fun sp(ctx: Context) = ctx.getSharedPreferences("maintenance", Context.MODE_PRIVATE)

    /**
     * Postes proposés au départ pour une 206 / 206 CC 2.0 16V essence (EW10J4), modifiables.
     * Sources : Revue Technique Automobile, Odopass, Vroomly (voir le récapitulatif donné).
     */
    /** Postes par défaut dans les deux langues : un nom enregistré dans une langue s'affiche dans l'autre. */
    private val DEFAULT_NAMES = listOf(
        "Vidange + filtres (huile, air, habitacle)" to "Oil change + filters (oil, air, cabin)",
        "Bougies" to "Spark plugs",
        "Distribution (courroie + pompe à eau)" to "Timing belt + water pump",
        "Plaquettes de frein (contrôle)" to "Brake pads (check)",
        "Pneus (contrôle)" to "Tyres (check)",
        "Contrôle technique" to "Roadworthiness test",
    )

    fun displayName(name: String): String =
        DEFAULT_NAMES.firstOrNull { it.first == name || it.second == name }?.let { tr(it.first, it.second) } ?: name

    fun defaults(): List<MaintItem> = listOf(
        // Fait d'un coup : vidange + filtre à huile + filtre à air + filtre d'habitacle
        MaintItem(1, tr("Vidange + filtres (huile, air, habitacle)", "Oil change + filters (oil, air, cabin)"), everyKm = 15000, everyMonths = 12),
        MaintItem(4, tr("Bougies", "Spark plugs"), everyKm = 60000, everyMonths = 48),
        MaintItem(5, tr("Distribution (courroie + pompe à eau)", "Timing belt + water pump"), everyKm = 120000, everyMonths = 120),
        MaintItem(7, tr("Plaquettes de frein (contrôle)", "Brake pads (check)"), everyKm = 30000),
        MaintItem(8, tr("Pneus (contrôle)", "Tyres (check)"), everyKm = 20000, everyMonths = 12),
        MaintItem(9, tr("Contrôle technique", "Roadworthiness test"), everyMonths = 24)
    )

    private const val DEFAULTS_VERSION = 4

    fun load(ctx: Context): MutableList<MaintItem> {
        val s = sp(ctx)
        // Nouvelle liste par défaut : on l'applique tant que rien n'a encore été renseigné
        if (s.getInt("defaults_version", 1) < DEFAULTS_VERSION) {
            val untouched = s.getString("items", null)?.let { raw ->
                try {
                    val a = JSONArray(raw)
                    (0 until a.length()).none { a.getJSONObject(it).has("t") || a.getJSONObject(it).has("km") }
                } catch (e: Exception) { true }
            } ?: true
            val e = s.edit().putInt("defaults_version", DEFAULTS_VERSION)
            if (untouched) e.remove("items")
            e.apply()
        }
        val raw = s.getString("items", null) ?: return defaults().toMutableList()
        val arr = try { JSONArray(raw) } catch (e: Exception) { return defaults().toMutableList() }
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            MaintItem(
                o.getLong("id"), o.getString("name"),
                if (o.has("t")) o.getLong("t") else null,
                if (o.has("km")) o.getDouble("km") else null,
                if (o.has("ek")) o.getInt("ek") else null,
                if (o.has("em")) o.getInt("em") else null
            )
        }.toMutableList()
    }

    fun save(ctx: Context, list: List<MaintItem>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("name", m.name).apply {
                m.lastTime?.let { put("t", it) }
                m.lastKm?.let { put("km", it) }
                m.everyKm?.let { put("ek", it) }
                m.everyMonths?.let { put("em", it) }
            })
        }
        sp(ctx).edit().putString("items", arr.toString()).apply()
    }

    // ---------------------------------------------------------------- kilométrage

    /** Dernier kilométrage relevé au compteur (et sa date). */
    fun odoRef(ctx: Context): Pair<Double, Long>? {
        val s = sp(ctx)
        if (!s.contains("odo_km")) return null
        return s.getFloat("odo_km", 0f).toDouble() to s.getLong("odo_t", 0L)
    }

    /** Nouveau relevé du compteur : le GPS repart de ce chiffre (pas de zéro). */
    fun setOdoRef(ctx: Context, km: Double, time: Long = System.currentTimeMillis()) {
        sp(ctx).edit().putFloat("odo_km", km.toFloat()).putLong("odo_t", time)
            .putFloat("odo_gps", GpsOdo.totalKm(ctx).toFloat()).apply()
    }

    /** Relevé saisi avant l'arrivée du compteur GPS : le GPS compte à partir de maintenant. */
    fun linkGps(ctx: Context) {
        val s = sp(ctx)
        if (s.contains("odo_km") && !s.contains("odo_gps")) s.edit().putFloat("odo_gps", GpsOdo.totalKm(ctx).toFloat()).apply()
    }

    /** Km mesurés par le GPS depuis le dernier relevé du compteur (null : relevé fait avant le GPS). */
    fun gpsSinceRef(ctx: Context): Double? {
        val s = sp(ctx)
        if (!s.contains("odo_gps")) return null
        return (GpsOdo.totalKm(ctx) - s.getFloat("odo_gps", 0f)).coerceAtLeast(0.0)
    }

    /**
     * Kilométrage actuel estimé : dernier relevé du compteur + le plus grand de
     * « km mesurés au GPS depuis » et « km saisis dans les pleins depuis » (compteur partiel).
     * Le GPS fait avancer le compteur au fil des trajets ; les pleins rattrapent ce qu'il a raté.
     */
    fun estimateOdometer(ref: Pair<Double, Long>?, fuel: List<FuelEntry>, gpsKm: Double? = null): Double? {
        ref ?: return null
        val fuelKm = fuel.filter { it.time > ref.second }.sumOf { it.km ?: 0.0 }
        return ref.first + maxOf(fuelKm, gpsKm ?: 0.0)
    }

    fun currentKm(ctx: Context): Double? = estimateOdometer(odoRef(ctx), FuelStore.load(ctx), gpsSinceRef(ctx))

    // ---------------------------------------------------------------- échéances

    fun addMonths(time: Long, months: Int): Long =
        Calendar.getInstance().apply { timeInMillis = time; add(Calendar.MONTH, months) }.timeInMillis

    fun status(m: MaintItem, currentKm: Double?, now: Long = System.currentTimeMillis()): MaintStatus {
        val dueKm = if (m.lastKm != null && m.everyKm != null) m.lastKm + m.everyKm else null
        val dueTime = if (m.lastTime != null && m.everyMonths != null) addMonths(m.lastTime, m.everyMonths) else null
        val remKm = if (dueKm != null && currentKm != null) dueKm - currentKm else null
        val remDays = dueTime?.let { (it - now) / 86_400_000L }
        val state = when {
            remKm == null && remDays == null -> MaintState.UNKNOWN
            (remKm != null && remKm < 0) || (remDays != null && remDays < 0) -> MaintState.OVERDUE
            (remKm != null && remKm < SOON_KM) || (remDays != null && remDays < SOON_DAYS) -> MaintState.SOON
            else -> MaintState.OK
        }
        return MaintStatus(state, dueKm, dueTime, remKm, remDays)
    }

    /** Pire état parmi tous les postes (pour l'alerte sur l'accueil). */
    fun worst(ctx: Context): MaintState {
        val km = currentKm(ctx)
        return load(ctx).map { status(it, km).state }
            .maxByOrNull { listOf(MaintState.UNKNOWN, MaintState.OK, MaintState.SOON, MaintState.OVERDUE).indexOf(it) }
            ?: MaintState.UNKNOWN
    }
}
