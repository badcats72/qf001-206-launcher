package fr.auto.launcher206

import android.app.Activity
import android.app.Application
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interface « RGB » (couleur du menu Personnaliser) : les teintes de l'écran tournent en continu,
 * au rythme de l'arc-en-ciel des LED (LedColor.Rainbow), à partir du thème rouge pur.
 * Un filtre de rotation de teinte est posé sur la fenêtre (calque matériel) : rien n'est redessiné
 * côté appli, et rien ne s'exécute quand une autre couleur est choisie.
 * La pochette de l'album tourne aussi (effet assumé). Waze, fenêtre séparée, n'est pas touché.
 */
object RgbUi {
    /** Matrice de rotation de teinte (formule « hueRotate » du W3C). */
    fun matrix(deg: Float): ColorMatrix {
        val a = Math.toRadians(deg.toDouble()); val c = cos(a).toFloat(); val s = sin(a).toFloat()
        return ColorMatrix(floatArrayOf(
            0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
            0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
            0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
    }

    private val attached = HashMap<View, (Float) -> Unit>()

    /** Fait tourner les teintes d'une vue (et de ses enfants) avec l'arc-en-ciel. */
    fun attach(view: View) {
        if (attached.containsKey(view)) return
        val paint = Paint()
        view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        val l: (Float) -> Unit = { h ->
            paint.colorFilter = ColorMatrixColorFilter(matrix(h))
            view.setLayerPaint(paint)
        }
        attached[view] = l
        l(LedColor.Rainbow.hue.toFloat())
        LedColor.Rainbow.listen(l)
        LedColor.Rainbow.start(view.context)
    }

    fun detach(view: View) {
        val l = attached.remove(view) ?: return
        LedColor.Rainbow.unlisten(l)
        view.setLayerType(View.LAYER_TYPE_NONE, null)
        // Plus personne ne regarde : l'arc-en-ciel ne continue que pour les LED, si elles l'utilisent
        if (attached.isEmpty()) LedColor.apply(view.context)
    }

    private var installed = false
    private var resumed: Activity? = null
    private val looks = java.util.WeakHashMap<Activity, String>()

    /** Branche automatiquement chaque écran de l'appli (au premier appel de Palette.applyTheme). */
    fun install(app: Application) {
        if (installed) return
        installed = true
        // Mode jour / nuit automatique : quand les phares changent l'état « nuit » d'Android,
        // l'écran affiché se redessine dans la bonne palette (les écrans en arrière-plan
        // le font en revenant, voir lookKey).
        app.registerComponentCallbacks(object : android.content.ComponentCallbacks {
            override fun onConfigurationChanged(c: android.content.res.Configuration) {
                val a = resumed ?: return
                val before = looks[a] ?: return
                // configuration de l'appli (déjà à jour ici, contrairement à celle de l'écran)
                if (Palette.lookKey(app) != before) a.recreate()
            }
            override fun onLowMemory() {}
        })
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) {
                resumed = a
                if (Prefs.color(a) == "rgb") attach(a.window.decorView)
            }
            override fun onActivityPaused(a: Activity) { if (resumed === a) resumed = null; detach(a.window.decorView) }
            override fun onActivityCreated(a: Activity, b: Bundle?) { looks[a] = Palette.lookKey(a) }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) { looks.remove(a) }
        })
    }
}
