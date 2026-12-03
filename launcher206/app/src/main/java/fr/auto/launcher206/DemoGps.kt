package fr.auto.launcher206

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Position GPS factice, pour les captures d'écran du projet (ne pas révéler où l'on habite).
 * Déclenchée uniquement par ADB (le shell a la permission DUMP) :
 *   appops set fr.auto.launcher206 android:mock_location allow
 *   am broadcast -n fr.auto.launcher206/.DemoGps --ef lat 47.5085 --ef lon 6.8262 --ei minutes 10
 *   am broadcast -n fr.auto.launcher206/.DemoGps --ez stop true
 */
class DemoGps : BroadcastReceiver() {

    companion object {
        private val handler = Handler(Looper.getMainLooper())
        private var task: Runnable? = null
        private val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        val lm = ctx.applicationContext.getSystemService(LocationManager::class.java)
        task?.let { handler.removeCallbacks(it) }; task = null
        if (intent.getBooleanExtra("stop", false)) { stop(lm); return }

        val lat = intent.getFloatExtra("lat", 47.5085f).toDouble()
        val lon = intent.getFloatExtra("lon", 6.8262f).toDouble()
        val until = SystemClock.elapsedRealtime() + intent.getIntExtra("minutes", 10) * 60_000L
        try {
            for (p in providers) {
                try { lm.removeTestProvider(p) } catch (_: Exception) { }
                lm.addTestProvider(p, false, false, false, false, true, true, true,
                    Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
                lm.setTestProviderEnabled(p, true)
            }
        } catch (e: SecurityException) { return }   // autorisation « position fictive » absente

        val r = object : Runnable {
            override fun run() {
                if (SystemClock.elapsedRealtime() > until) { stop(lm); return }
                for (p in providers) try {
                    lm.setTestProviderLocation(p, Location(p).apply {
                        latitude = lat; longitude = lon; accuracy = 4f; altitude = 330.0
                        time = System.currentTimeMillis()
                        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                    })
                } catch (_: Exception) { }
                handler.postDelayed(this, 1000)
            }
        }
        task = r
        handler.post(r)
    }

    private fun stop(lm: LocationManager) {
        task?.let { handler.removeCallbacks(it) }; task = null
        for (p in providers) try { lm.removeTestProvider(p) } catch (_: Exception) { }
    }
}
