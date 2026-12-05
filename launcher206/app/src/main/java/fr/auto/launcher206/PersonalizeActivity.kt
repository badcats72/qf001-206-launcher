package fr.auto.launcher206

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Menu Personnaliser (ouvert en touchant la silhouette de l'écran conso) :
 * couleur, silhouette, heure, appli de navigation, lecteur de musique.
 */
class PersonalizeActivity : Activity() {

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        Palette.applyTheme(this)
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(20))
        }
        // En-tête
        val bar = FrameLayout(this)
        bar.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            imageTintList = themedList(R.color.accent)
            background = getDrawable(R.drawable.bg_button)
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(dp(64), dp(54), Gravity.START or Gravity.CENTER_VERTICAL))
        bar.addView(TextView(this).apply {
            text = tr("PERSONNALISER", "CUSTOMISE")
            Fonts.asLabel(this, 16f)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        page.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(66)))

        // ---- Langue ----
        page.addView(section("LANGUE / LANGUAGE"))
        page.addView(choiceRow(Lang.LANGUAGES.map { (code, name) -> name to code }, Prefs.lang(this)) {
            Lang.set(this, it)   // les autres écrans se redessinent en revenant (voir lookKey)
        })

        // ---- Thème jour / nuit ----
        page.addView(section(tr("THÈME", "THEME")))
        page.addView(choiceRow(listOf(
            "Auto" to "auto",
            tr("Jour", "Day") to "day",
            tr("Nuit", "Night") to "night",
        ), Prefs.displayMode(this)) { Prefs.setDisplayMode(this, it) })

        // ---- Taille du texte (launcher et barre du haut) ----
        page.addView(section(tr("TAILLE DU TEXTE", "TEXT SIZE")))
        page.addView(choiceRow(listOf(
            tr("Petit", "Small") to "small",
            tr("Normal", "Normal") to "normal",
            tr("Grand", "Large") to "large",
        ), Prefs.textSize(this)) { Prefs.setTextSize(this, it); recreate() })

        // ---- Sons des touches ----
        page.addView(section(tr("SONS DES TOUCHES", "TOUCH SOUNDS")))
        page.addView(choiceRow(listOf(
            tr("Désactivés", "Off") to "off",
            tr("Activés", "On") to "on",
        ), if (Prefs.touchSounds(this)) "on" else "off") { Prefs.setTouchSounds(this, it == "on"); Sounds.tick(this) })

        // ---- Couleur ----
        page.addView(section(tr("COULEUR", "COLOUR")))
        val swatches = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val cur = Prefs.color(this)
        for ((name, key) in Palette.PRESETS) swatches.addView(swatch(name, key, key == cur))
        page.addView(HorizontalScrollView(this).apply { addView(swatches); isHorizontalScrollBarEnabled = false })

        val freeRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, 0) }
        freeRow.addView(TextView(this).apply {
            text = tr("COULEUR LIBRE", "FREE COLOUR")
            Fonts.asLabel(this, 11f, themed(R.color.text_dim))
        }, LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT))
        val preview = View(this)
        val seek = SeekBar(this).apply {
            max = 35
            progress = if (cur.startsWith("h")) cur.removePrefix("h").toIntOrNull() ?: 1 else 1   // 1 ≈ orange
            // Barre arc-en-ciel : chaque position = une teinte
            progressDrawable = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                IntArray(13) { Color.HSVToColor(floatArrayOf(it * 30f, 0.88f, 1f)) }).apply { cornerRadius = dp(6).toFloat() }
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    preview.background = circle(Palette.color(this@PersonalizeActivity, R.color.accent, "h$p"), false)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) = choose("h${s.progress}")
            })
        }
        preview.background = circle(Palette.color(this, R.color.accent, "h${seek.progress}"), false)
        freeRow.addView(seek, LinearLayout.LayoutParams(0, dp(40), 1f))
        freeRow.addView(preview, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(14) })
        page.addView(freeRow)

        // ---- LED des boutons de l'autoradio ----
        page.addView(section(tr("LED DES BOUTONS DE L'AUTORADIO", "HEAD UNIT BUTTON LEDS")))
        val ledMode = Prefs.ledMode(this)
        page.addView(choiceRow(listOf(
            tr("Défaut", "Default") to "default",
            tr("Thème", "Theme") to "theme",
            tr("Perso", "Custom") to "custom",
            "RGB" to "rainbow",
            tr("Respiration", "Breathing") to "breath",
        ), ledMode) { m ->
            Prefs.setLedMode(this, m)
            LedColor.apply(this, force = true)
        })
        page.addView(TextView(this).apply {
            text = when {
                ledMode == "theme" -> tr("Les LED prennent la couleur de l'interface (« Orange 206 » : la couleur des Paramètres).",
                    "The LEDs take the interface colour (\"206 Orange\": the unit's own colour).")
                ledMode == "custom" -> tr("Couleur des LED choisie à part, quelle que soit la couleur de l'interface.",
                    "LED colour chosen separately, whatever the interface colour.")
                ledMode == "rainbow" -> tr("Arc-en-ciel : les LED passent d'une couleur à l'autre en continu.", "Rainbow: the LEDs flow from one colour to the next.")
                ledMode == "breath" -> tr("Respiration : effet de l'autoradio, chaque couleur s'allume puis s'éteint.", "Breathing: the unit's own effect, each colour fades in and out.")
                else -> tr("Couleur réglée dans les Paramètres de l'autoradio.", "Colour set in the unit's settings.")
            }
            textSize = 12f; setTextColor(themed(R.color.text_dim)); setPadding(0, dp(6), 0, 0)
        })
        // Perso : barre de couleur des LED, indépendante de l'interface (aperçu en direct sur les LED)
        if (ledMode == "custom") {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
            row.addView(TextView(this).apply {
                text = tr("COULEUR DES LED", "LED COLOUR")
                Fonts.asLabel(this, 11f, themed(R.color.text_dim))
            }, LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT))
            val dot = View(this)
            var lastSend = 0L
            val bar = SeekBar(this).apply {
                max = 359
                progress = Prefs.ledCustomHue(this@PersonalizeActivity)
                progressDrawable = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    IntArray(13) { Color.HSVToColor(floatArrayOf(it * 30f, 0.9f, 1f)) }).apply { cornerRadius = dp(6).toFloat() }
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                        dot.background = circle(Color.HSVToColor(floatArrayOf(p.toFloat(), 0.9f, 1f)), false)
                        val now = android.os.SystemClock.uptimeMillis()
                        if (user && now - lastSend > 120) { lastSend = now; LedColor.send(this@PersonalizeActivity, LedColor.forHue(p.toDouble()), trace = false) }
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {
                        Prefs.setLedCustomHue(this@PersonalizeActivity, s.progress)
                        LedColor.apply(this@PersonalizeActivity)
                    }
                })
            }
            dot.background = circle(Color.HSVToColor(floatArrayOf(bar.progress.toFloat(), 0.9f, 1f)), false)
            row.addView(bar, LinearLayout.LayoutParams(0, dp(40), 1f))
            row.addView(dot, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(14) })
            page.addView(row)
        }

        // Ajustement fin : les LED ne rendent pas les couleurs comme l'écran
        if (Prefs.ledFollow(this) && cur != "206") {
            val adjRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
            adjRow.addView(TextView(this).apply {
                text = tr("AJUSTER LES LED", "ADJUST LEDS")
                Fonts.asLabel(this, 11f, themed(R.color.text_dim))
            }, LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT))
            val adjValue = TextView(this).apply { textSize = 13f; setTextColor(themed(R.color.text)); gravity = Gravity.END }
            var lastSend = 0L
            val adj = SeekBar(this).apply {
                max = 120
                progress = LedColor.adjust(this@PersonalizeActivity, cur) + 60
                adjValue.text = "%+d°".format(progress - 60)
                // Fond : teintes LED de -60° à +60° autour de la couleur choisie
                progressDrawable = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    IntArray(7) { Palette.color(this@PersonalizeActivity, R.color.accent,
                        "h" + ((((cur.removePrefix("h").toIntOrNull() ?: 1) + (it - 3) * 2) % 36 + 36) % 36)) })
                    .apply { cornerRadius = dp(6).toFloat() }
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                        adjValue.text = "%+d°".format(p - 60)
                        val now = android.os.SystemClock.uptimeMillis()
                        if (user && now - lastSend > 150) {   // aperçu en direct sur les LED
                            lastSend = now
                            LedColor.send(this@PersonalizeActivity, LedColor.forKey(cur, p - 60))
                        }
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {
                        LedColor.setAdjust(this@PersonalizeActivity, cur, s.progress - 60)
                        LedColor.applyTheme(this@PersonalizeActivity)
                    }
                })
            }
            adjRow.addView(adj, LinearLayout.LayoutParams(0, dp(40), 1f))
            adjRow.addView(adjValue, LinearLayout.LayoutParams(dp(60), ViewGroup.LayoutParams.WRAP_CONTENT))
            page.addView(adjRow)
        }

        // ---- Silhouette ----
        page.addView(section(tr("SILHOUETTE", "CAR OUTLINE")))
        val models = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        for (m in CarModels.available(this)) {
            val selected = m.key == Prefs.carModel(this)
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = getDrawable(if (selected) R.drawable.bg_field_active else R.drawable.bg_button)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                setOnClickListener {
                    Prefs.setCarModel(this@PersonalizeActivity, m.key)
                    CarModels.setCaption(this@PersonalizeActivity, m.caption)
                    recreate()
                }
            }
            box.addView(CarView(this).apply { model = m.key }, LinearLayout.LayoutParams(dp(150), dp(42)))
            box.addView(TextView(this).apply {
                text = m.label; gravity = Gravity.CENTER
                Fonts.asLabel(this, 11f, themed(if (selected) R.color.accent else R.color.text_dim))
                setPadding(0, dp(6), 0, 0)
            })
            models.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) })
        }
        page.addView(models)
        page.addView(option(tr("Texte sous la silhouette : ${CarModels.caption(this)}", "Text under the outline: ${CarModels.caption(this)}"), false) { editCaption() }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)
        })

        // ---- Barre du haut ----
        page.addView(section(tr("BARRE DU HAUT", "STATUS BAR")))
        page.addView(choiceRow(listOf(tr("Sans l'heure", "No clock") to false, tr("Avec l'heure", "With clock") to true), Prefs.showClock(this)) {
            Prefs.setShowClock(this, it)
        })

        // ---- Navigation ----
        page.addView(section(tr("NAVIGATION (CADRE DE L'ACCUEIL ET BOUTON GPS)", "NAVIGATION (HOME FRAME AND GPS BUTTON)")))
        val navs = listOf("Waze" to WAZE, "Google Maps" to GOOGLE_MAPS)
            .filter { packageManager.getLaunchIntentForPackage(it.second) != null }
        page.addView(choiceRow(navs, Prefs.navApp(this)) { Prefs.setNavApp(this, it) })

        // ---- Musique ----
        page.addView(section(tr("BANDEAU MUSIQUE", "MUSIC STRIP")))
        page.addView(choiceRow(listOf(tr("Spotify seulement", "Spotify only") to false, tr("Tous les lecteurs", "All players") to true), Prefs.musicAny(this)) {
            Prefs.setMusicAny(this, it)
        })

        val root = ScrollView(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(themed(R.color.bg))
            addView(page)
        }
        setContentView(root)
    }

    private fun choose(colorKey: String) {
        if (colorKey == Prefs.color(this)) return
        Prefs.setColor(this, colorKey)
        LedColor.apply(this)   // LED des boutons, selon leur mode
        recreate()   // la page se redessine dans la nouvelle couleur
    }

    private fun section(title: String) = TextView(this).apply {
        text = title
        Fonts.asLabel(this, 11f, themed(R.color.text_dim))
        setPadding(0, dp(18), 0, dp(8))
    }

    private fun circle(color: Int, selected: Boolean) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        if (selected) setStroke(dp(3), themed(R.color.text))
    }

    private fun swatch(name: String, key: String, selected: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(6), 0, dp(6), 0)
        addView(View(context).apply {
            background = if (key == "rgb") GradientDrawable().apply {   // pastille arc-en-ciel
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.SWEEP_GRADIENT
                colors = IntArray(7) { Color.HSVToColor(floatArrayOf(it * 60f, 0.9f, 1f)) }
                if (selected) setStroke(dp(3), themed(R.color.text))
            } else circle(Palette.color(this@PersonalizeActivity, R.color.accent, key), selected)
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        addView(TextView(context).apply {
            text = name; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(themed(if (selected) R.color.text else R.color.text_dim))
            setPadding(0, dp(4), 0, 0)
        })
        setOnClickListener { choose(key) }
        layoutParams = LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun option(label: String, selected: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(themed(if (selected) R.color.on_accent else R.color.text))
        background = getDrawable(if (selected) R.drawable.bg_accent else R.drawable.bg_button)
        setPadding(dp(18), 0, dp(18), 0)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply { marginEnd = dp(10) }
    }

    private fun <T> choiceRow(items: List<Pair<String, T>>, current: T, set: (T) -> Unit) =
        LinearLayout(this).apply {
            for ((label, value) in items) addView(option(label, value == current) { set(value); recreate() })
        }

    private fun editCaption() {
        val input = EditText(this).apply {
            setText(CarModels.caption(this@PersonalizeActivity))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setSelectAllOnFocus(true)
            filters = arrayOf(android.text.InputFilter.LengthFilter(CarModels.CAPTION_MAX))   // reste sur une ligne, centré
        }
        AlertDialog.Builder(this)
            .setTitle(tr("Texte sous la silhouette", "Text under the outline"))
            .setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input) })
            .setPositiveButton("OK") { _, _ ->
                CarModels.setCaption(this, input.text.toString().trim().uppercase())
                recreate()
            }
            .setNegativeButton(tr("Annuler", "Cancel"), null)
            .show()
    }
}
