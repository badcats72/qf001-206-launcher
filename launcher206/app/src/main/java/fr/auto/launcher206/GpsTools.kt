package fr.auto.launcher206

import android.content.Context
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast

/**
 * Réinitialisation du GPS sans redémarrer l'autoradio : on coupe la localisation,
 * puis on la rallume (la puce GPS redémarre), et on demande de recharger l'heure et
 * les données d'aide satellites pour retrouver une position plus vite.
 * Nécessite WRITE_SECURE_SETTINGS (accordée par ADB).
 */
object GpsTools {
    private const val MODE_OFF = 0
    private const val MODE_HIGH_ACCURACY = 3
    @Volatile private var running = false

    fun reset(ctx: Context, reason: String = "") {
        if (running) return
        val app = ctx.applicationContext
        val cr = app.contentResolver
        @Suppress("DEPRECATION")
        val before = try { Settings.Secure.getInt(cr, Settings.Secure.LOCATION_MODE) } catch (_: Exception) { MODE_HIGH_ACCURACY }
        running = true
        Toast.makeText(app, tr("Réinitialisation du GPS…$reason", "Resetting the GPS…$reason"), Toast.LENGTH_SHORT).show()
        try {
            @Suppress("DEPRECATION")
            Settings.Secure.putInt(cr, Settings.Secure.LOCATION_MODE, MODE_OFF)
        } catch (e: SecurityException) {
            running = false
            Toast.makeText(app, tr("Impossible de réinitialiser le GPS (autorisation manquante)", "Cannot reset the GPS (missing permission)"), Toast.LENGTH_LONG).show()
            return
        }
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                @Suppress("DEPRECATION")
                Settings.Secure.putInt(cr, Settings.Secure.LOCATION_MODE,
                    if (before == MODE_OFF) MODE_HIGH_ACCURACY else before)
                val lm = app.getSystemService(LocationManager::class.java)
                for (cmd in listOf("force_time_injection", "force_xtra_injection")) {
                    try { lm?.sendExtraCommand(LocationManager.GPS_PROVIDER, cmd, null) } catch (_: Exception) { }
                }
            } catch (_: Exception) { }
            running = false
        }, 2000)
    }
}
