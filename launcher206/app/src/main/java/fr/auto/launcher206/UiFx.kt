package fr.auto.launcher206

import android.app.Activity
import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.animation.AlphaAnimation
import android.view.animation.AnimationSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.ScaleAnimation

/**
 * Petits effets de confort :
 *  - apparition rapide de chaque écran (fondu + léger zoom, 110 ms). L'autoradio a ses animations
 *    système quasi coupées (échelle 0,1), donc on anime le contenu nous-mêmes ;
 *  - son discret à chaque appui sur un bouton (option « Sons des touches » du menu Personnaliser).
 */
object UiFx {
    private var installed = false

    /** Appelé par Palette.applyTheme : une seule fois pour toute l'appli. */
    fun install(app: Application) {
        if (installed) return
        installed = true
        Sounds.prepare(app)
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, b: Bundle?) {
                if (a is WazeShortcutActivity) return
                a.window.callback = TouchTick(a, a.window.callback)
                // Fond de fenêtre = fond du thème (blanc le jour) : le fondu ne passe pas par le noir
                a.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(a.themed(R.color.bg)))
            }
            override fun onActivityStarted(a: Activity) {
                if (a is WazeShortcutActivity) return
                a.findViewById<View>(android.R.id.content)?.startAnimation(enter())
            }
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun enter() = AnimationSet(true).apply {
        addAnimation(AlphaAnimation(0.3f, 1f))   // part de 30 % : doux sans « écran vide »
        addAnimation(ScaleAnimation(0.985f, 1f, 0.985f, 1f,
            ScaleAnimation.RELATIVE_TO_SELF, 0.5f, ScaleAnimation.RELATIVE_TO_SELF, 0.5f))
        duration = 110
        interpolator = DecelerateInterpolator()
    }

    /** Joue le son quand un appui court se termine sur un élément cliquable (pas pendant un défilement). */
    private class TouchTick(val a: Activity, val d: Window.Callback) : Window.Callback by d {
        private var target: View? = null
        private var x0 = 0f
        private var y0 = 0f
        private val slop = ViewConfiguration.get(a).scaledTouchSlop

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { target = clickableAt(a.window.decorView, e.rawX.toInt(), e.rawY.toInt()); x0 = e.rawX; y0 = e.rawY }
                MotionEvent.ACTION_UP -> {
                    val t = target; target = null
                    if (t != null && Math.hypot((e.rawX - x0).toDouble(), (e.rawY - y0).toDouble()) < slop) Sounds.tick(a)
                }
                MotionEvent.ACTION_CANCEL -> target = null
            }
            return d.dispatchTouchEvent(e)
        }

        private val loc = IntArray(2)
        private fun clickableAt(v: View, x: Int, y: Int): View? {
            if (v.visibility != View.VISIBLE) return null
            v.getLocationOnScreen(loc)
            if (x < loc[0] || y < loc[1] || x >= loc[0] + v.width || y >= loc[1] + v.height) return null
            if (v is ViewGroup) for (i in v.childCount - 1 downTo 0) clickableAt(v.getChildAt(i), x, y)?.let { return it }
            return if (v.isEnabled && (v.isClickable || v.isLongClickable)) v else null
        }
    }
}

/** Son des touches : un « tic » court et doux (res/raw/tick.wav), joué seulement si l'option est activée. */
object Sounds {
    private var pool: SoundPool? = null
    private var id = 0
    @Volatile private var ready = false

    fun prepare(ctx: Context) {
        if (pool != null) return
        pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build().also { p ->
            p.setOnLoadCompleteListener { _, _, status -> ready = status == 0 }
            id = p.load(ctx.applicationContext, R.raw.tick, 1)
        }
    }

    fun tick(ctx: Context) {
        if (!Prefs.touchSounds(ctx)) return
        prepare(ctx)
        if (ready) pool?.play(id, 0.6f, 0.6f, 1, 0, 1f)
    }
}
