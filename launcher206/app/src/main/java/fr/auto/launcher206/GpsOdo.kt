package fr.auto.launcher206

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper

/**
 * Compteur kilométrique GPS, qui tourne en fond (lancé par le service d'accessibilité).
 * Il additionne les déplacements de la voiture, mesurés par le GPS, depuis l'installation.
 * Sert à faire avancer le compteur de l'entretien et à préremplir « distance parcourue »
 * au plein suivant. Approximatif (virages coupés, tunnels…) : les valeurs restent modifiables.
 */
object GpsOdo {
    private const val MAX_ACCURACY = 25f      // m : points trop imprécis ignorés
    private const val MIN_STEP = 15f          // m : en dessous, c'est la dérive du GPS à l'arrêt
    private const val MAX_SPEED = 70f         // m/s (250 km/h) : au-delà, point aberrant
    private const val SAVE_EVERY = 100.0      // m : écrit sur la mémoire tous les 100 m

    private var meters = -1.0
    private var unsaved = 0.0
    private var anchor: Location? = null
    private var started = false

    private fun sp(ctx: Context) = ctx.getSharedPreferences("gps_odo", Context.MODE_PRIVATE)

    /** Total parcouru (km) depuis l'installation, tel que mesuré par le GPS. */
    fun totalKm(ctx: Context): Double {
        if (meters < 0) meters = sp(ctx).getFloat("m", 0f).toDouble()
        return meters / 1000.0
    }

    private fun save(ctx: Context) {
        sp(ctx).edit().putFloat("m", meters.toFloat()).apply()
        unsaved = 0.0
    }

    @SuppressLint("MissingPermission")
    fun start(ctx: Context) {
        if (started) return
        val app = ctx.applicationContext
        totalKm(app)
        MaintStore.linkGps(app)
        val lm = app.getSystemService(LocationManager::class.java) ?: return
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) = onFix(app, loc)
            override fun onStatusChanged(p: String?, s: Int, b: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) { anchor = null }
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            started = true
        } catch (_: Exception) { }
    }

    private fun onFix(ctx: Context, loc: Location) {
        if (loc.isFromMockProvider) return                       // position de démonstration
        if (!loc.hasAccuracy() || loc.accuracy > MAX_ACCURACY) return
        val a = anchor
        if (a == null) { anchor = loc; return }
        val d = a.distanceTo(loc)
        if (d < MIN_STEP) return
        val dt = (loc.time - a.time) / 1000f
        anchor = loc
        if (dt <= 0f || d / dt > MAX_SPEED) return
        meters += d
        unsaved += d
        if (unsaved >= SAVE_EVERY) save(ctx)
    }

    /** Plein enregistré : le compteur « depuis le dernier plein » repart de zéro. */
    fun markFill(ctx: Context) { sp(ctx).edit().putFloat("at_fill", totalKm(ctx).toFloat()).apply() }

    /** Km mesurés depuis le dernier plein (null tant qu'aucun plein n'a été fait avec le GPS). */
    fun sinceFill(ctx: Context): Double? {
        val s = sp(ctx)
        if (!s.contains("at_fill")) return null
        return (totalKm(ctx) - s.getFloat("at_fill", 0f)).coerceAtLeast(0.0)
    }

    /** À l'extinction : ne rien perdre des derniers mètres. */
    fun flush(ctx: Context) { if (unsaved > 0) save(ctx.applicationContext) }
}
