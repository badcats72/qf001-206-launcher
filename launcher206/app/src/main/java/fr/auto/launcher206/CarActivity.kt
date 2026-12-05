package fr.auto.launcher206

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CarActivity : Activity() {

    private lateinit var entries: MutableList<FuelEntry>
    private lateinit var stats: FuelStats
    private lateinit var statsRow: LinearLayout
    private lateinit var adapter: BaseAdapter
    private lateinit var overlay: FrameLayout
    private lateinit var emptyText: TextView
    private lateinit var maintButton: TextView

    private val look by lazy { Palette.lookKey(this) }

    override fun onResume() {
        super.onResume()
        if (Palette.lookKey(this) != look) { recreate(); return }   // couleur / silhouette changées
        // Le bouton Entretien prend la couleur de l'échéance la plus urgente
        val c = when (MaintStore.worst(this)) {
            MaintState.OVERDUE -> R.color.danger
            MaintState.SOON -> R.color.warning
            else -> R.color.accent
        }
        maintButton.setTextColor(col(c))
        maintButton.compoundDrawableTintList = themedList(c)
    }

    // Saisie / modification
    private val fieldLabels = arrayOf(tr("DISTANCE PARCOURUE", "DISTANCE DRIVEN"), tr("LITRES AJOUTÉS", "LITRES ADDED"), tr("PRIX DU PLEIN", "PRICE PAID"))
    private val fieldUnits = arrayOf("km", "L", "€")
    private val fieldMax = doubleArrayOf(3000.0, 120.0, 500.0)
    private val values = Array(3) { StringBuilder() }
    private val fieldViews = arrayOfNulls<LinearLayout>(3)
    private val valueViews = arrayOfNulls<TextView>(3)
    private var active = 0
    private var full = true
    private var editingTime: Long? = null
    /** Distance proposée par le GPS : la première touche tapée la remplace. */
    private var suggested = false
    private lateinit var formTitle: TextView
    private lateinit var fullToggle: TextView
    private lateinit var formError: TextView

    private val fmtDate = SimpleDateFormat("dd/MM/yy", Lang.locale)

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun f0(v: Double) = String.format(Locale.FRANCE, "%,.0f", v)
    private fun f1(v: Double) = String.format(Locale.FRANCE, "%.1f", v)
    private fun f2(v: Double) = String.format(Locale.FRANCE, "%.2f", v)
    private fun col(id: Int) = themed(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        Palette.applyTheme(this)   // couleur choisie (menu Personnaliser)
        super.onCreate(savedInstanceState)
        entries = FuelStore.load(this)

        val root = FrameLayout(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(col(R.color.bg))
        }
        root.addView(buildMain())
        overlay = buildEntryForm()
        overlay.visibility = View.GONE
        root.addView(overlay)
        setContentView(root)
        refresh()
    }

    @Deprecated("Ferme d'abord le formulaire s'il est ouvert")
    override fun onBackPressed() {
        if (overlay.visibility == View.VISIBLE) overlay.visibility = View.GONE
        else @Suppress("DEPRECATION") super.onBackPressed()
    }

    // ===================== Écran principal =====================

    private fun buildMain(): View {
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // ----- Barre du haut : retour, entretien | logo 206cc + nom au centre | « Plein effectué » -----
        val bar = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(70))
        }
        bar.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            imageTintList = themedList(R.color.accent)
            background = getDrawable(R.drawable.bg_button)
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(dp(64), dp(54), Gravity.START or Gravity.CENTER_VERTICAL))
        // Toucher la silhouette : menu Personnaliser (couleur, silhouette, heure…)
        val logo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = getDrawable(android.R.drawable.list_selector_background)
            setPadding(dp(10), dp(2), dp(10), dp(2))
            setOnClickListener { startActivity(android.content.Intent(this@CarActivity, PersonalizeActivity::class.java)) }
        }
        val carRow = LinearLayout(this).apply { gravity = Gravity.CENTER }   // centré sur la largeur du texte
        // Cale invisible de la largeur de l'icône palette : la voiture reste au centre exact
        carRow.addView(View(this), LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(6) })
        carRow.addView(CarView(this), LinearLayout.LayoutParams(dp(150), dp(42)))
        carRow.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_palette)
            imageTintList = themedList(R.color.accent_dark)
        }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginStart = dp(6) })
        logo.addView(carRow)
        logo.addView(TextView(this).apply {
            text = CarModels.caption(this@CarActivity)
            typeface = Fonts.wide(this@CarActivity); textSize = 10f
            letterSpacing = 0.08f
            gravity = Gravity.CENTER; maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            includeFontPadding = false
            setTextColor(col(R.color.accent_dark))
            setPadding(0, dp(5), 0, 0)
        })
        bar.addView(logo, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        // « ENTRETIEN » à gauche (après le retour), « PLEIN EFFECTUÉ » à droite : le centre reste
        // libre pour la silhouette, même avec les traductions longues et le texte en « Grand »
        val rightBtns = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        maintButton = TextView(this).apply {
            text = tr("ENTRETIEN", "MAINTENANCE")
            typeface = Fonts.label(this@CarActivity); setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16f); letterSpacing = 0.06f   // taille fixe : ne suit pas « Taille du texte »
            gravity = Gravity.CENTER
            setTextColor(col(R.color.accent))
            background = getDrawable(R.drawable.bg_button)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_wrench, 0, 0, 0)
            compoundDrawablePadding = dp(8)
            setPadding(dp(18), 0, dp(20), 0)
            setOnClickListener { startActivity(android.content.Intent(this@CarActivity, MaintenanceActivity::class.java)) }
        }
        bar.addView(maintButton, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54),
            Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = dp(64 + 8) })
        bar.addView(rightBtns, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54), Gravity.END or Gravity.CENTER_VERTICAL))
        rightBtns.addView(TextView(this).apply {
            text = tr("PLEIN EFFECTUÉ", "FILL-UP DONE")
            typeface = Fonts.label(this@CarActivity); setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 18f); letterSpacing = 0.06f   // taille fixe
            gravity = Gravity.CENTER
            setTextColor(col(R.color.on_accent))
            background = getDrawable(R.drawable.bg_accent)
            setPadding(dp(22), 0, dp(26), 0)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_fuel, 0, 0, 0)
            compoundDrawableTintList = themedList(R.color.on_accent)
            compoundDrawablePadding = dp(10)
            setOnClickListener { openForm(null) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54)))
        main.addView(bar)

        // ----- Les 6 compteurs, style écran de clim -----
        statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(6) }
        }
        main.addView(statsRow)

        // ----- Historique -----
        val hist = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_panel)
            setPadding(dp(14), dp(10), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                .apply { topMargin = dp(6) }
        }
        hist.addView(row(isHeader = true).also {
            fillRow(it, "DATE", "KM", "LITRES", tr("PRIX", "PRICE"), tr("CONSO", "FUEL USE"), null)
        })
        emptyText = TextView(this).apply {
            text = tr("Aucun plein enregistré. Touche « PLEIN EFFECTUÉ » à la pompe.", "No fill-up yet. Touch \"FILL-UP DONE\" at the pump.")
            textSize = 16f; setTextColor(col(R.color.text_dim))
            setPadding(0, dp(18), 0, 0)
        }
        hist.addView(emptyText)
        val list = ListView(this).apply {
            divider = null
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        adapter = object : BaseAdapter() {
            override fun getCount() = entries.size
            override fun getItem(p: Int) = entries[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
                val r = (convert as? LinearLayout) ?: row(isHeader = false)
                val e = entries[p]
                val warn = if (e.time in stats.outliers) "⚠ " else ""
                val conso = stats.per100ByEntry[e.time]?.let { warn + f1(it) + " L/100" }
                    ?: when {
                        e.time in stats.pending -> tr("partiel…", "partial…")
                        e.time in stats.excluded -> tr("hors moy.", "not counted")
                        !e.full -> tr("partiel", "partial")
                        else -> "—"
                    }
                fillRow(r,
                    fmtDate.format(Date(e.time)),
                    e.km?.let { f0(it) } ?: "—",
                    e.liters?.let { f2(it) } ?: "—",
                    e.price?.let { f2(it) + " €" } ?: "—",
                    conso,
                    e)
                return r
            }
        }
        list.adapter = adapter
        hist.addView(list)
        main.addView(hist)
        return main
    }

    /** Une ligne du tableau : 5 colonnes + boutons modifier / supprimer. */
    private fun row(isHeader: Boolean): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(if (isHeader) 30 else 56)
        }
        val weights = floatArrayOf(1.1f, 0.9f, 0.9f, 1.0f, 1.3f)
        for (w in weights) {
            r.addView(TextView(this).apply {
                textSize = if (isHeader) 12f else 18f
                if (isHeader) { typeface = Fonts.label(this@CarActivity); letterSpacing = 0.08f }
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
            })
        }
        for (icon in intArrayOf(R.drawable.ic_edit, R.drawable.ic_close)) {
            r.addView(ImageButton(this).apply {
                setImageResource(icon)
                background = getDrawable(R.drawable.bg_button_quiet)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                isFocusable = false
                visibility = if (isHeader) View.INVISIBLE else View.VISIBLE
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(if (isHeader) 1 else 46)).apply { marginStart = dp(6) }
            })
        }
        return r
    }

    private fun fillRow(r: LinearLayout, d: String, km: String, l: String, pr: String, conso: String, e: FuelEntry?) {
        val dim = e != null && e.time in stats.excluded
        for (i in 0..4) {
            val tv = r.getChildAt(i) as TextView
            tv.text = arrayOf(d, km, l, pr, conso)[i]
            tv.setTextColor(col(when {
                e == null -> R.color.text_dim
                dim -> R.color.text_dim
                i == 4 && e.time in stats.outliers -> R.color.warning
                i == 4 -> R.color.accent
                else -> R.color.text
            }))
        }
        if (e != null) {
            r.getChildAt(5).setOnClickListener { openForm(e) }
            r.getChildAt(6).setOnClickListener { confirmDelete(e) }
            // Toucher une valeur inhabituelle (⚠) rouvre l'alerte
            r.getChildAt(4).setOnClickListener(
                if (e.time in stats.outliers) View.OnClickListener { showOutlierAlert(e) } else null)
            r.getChildAt(4).isClickable = e.time in stats.outliers
        }
    }

    private fun stat(label: String, value: String, unit: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_lcd)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        box.addView(TextView(this).apply {
            text = label; typeface = Fonts.wide(this@CarActivity); textSize = 8f
            includeFontPadding = false
            setTextColor(col(R.color.text_dim))
        })
        box.addView(LcdTextView(this).apply {
            text = value; textSize = 24f
            setPadding(0, dp(8), 0, dp(4))
        })
        box.addView(TextView(this).apply {
            text = unit; textSize = 11f; maxLines = 1
            setTextColor(col(R.color.text_dim))
        })
        statsRow.addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            .apply { setMargins(dp(3), 0, dp(3), 0) })
    }

    private fun refresh() {
        stats = FuelStore.stats(entries)
        adapter.notifyDataSetChanged()
        emptyText.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        statsRow.removeAllViews()
        val n = stats.validSegments
        stat(tr("CONSO MOY.", "AVG USE"), segNumber(stats.avgPer100, 1), tr("L/100 km · $n plein(s)", "L/100 km · $n fill-up(s)"))
        stat(tr("DERNIÈRE", "LAST"), segNumber(stats.lastPer100, 1), "L/100 km")
        stat(tr("COÛT MOY.", "AVG COST"), segNumber(stats.costPer100, 2), "€ / 100 km")
        stat(tr("PRIX MOY.", "AVG PRICE"), segNumber(stats.pricePerLiter, 2, 1), "€ / litre")
        stat("DISTANCE", segNumber(stats.totalKm.takeIf { it > 0 }, 0, 4), tr("km enregistrés", "km logged"))
        stat(tr("DÉPENSÉ", "SPENT"), segNumber(stats.totalPrice.takeIf { it > 0 }, 0, 3), "€ · ${f0(stats.totalLiters)} L")
    }

    private fun confirmDelete(e: FuelEntry) {
        AlertDialog.Builder(this)
            .setTitle(tr("Supprimer cette mesure ?", "Delete this entry?"))
            .setMessage(fmtDate.format(Date(e.time)) + " · " +
                (e.km?.let { f0(it) + " km" } ?: "— km") + " · " +
                (e.liters?.let { f2(it) + " L" } ?: "— L") + " · " +
                (e.price?.let { f2(it) + " €" } ?: "— €"))
            .setPositiveButton(tr("Supprimer", "Delete")) { _, _ ->
                entries.removeAll { it.time == e.time }; FuelStore.save(this, entries); refresh()
            }
            .setNegativeButton(tr("Annuler", "Cancel"), null)
            .show()
    }

    /** Alerte « valeur inhabituelle » : garder, modifier ou supprimer. */
    private fun showOutlierAlert(e: FuelEntry) {
        val value = stats.per100ByEntry[e.time] ?: return
        val ref = stats.outliers[e.time] ?: return
        val low = value < ref
        AlertDialog.Builder(this)
            .setTitle(tr("⚠ Valeur inhabituelle", "⚠ Unusual value"))
            .setMessage(
                tr("Conso de ce plein : ${f1(value)} L/100\n", "This fill-up: ${f1(value)} L/100\n") +
                tr("Ta moyenne habituelle : ${f1(ref)} L/100\n\n", "Your usual average: ${f1(ref)} L/100\n\n") +
                (if (low)
                    tr("C'est nettement plus bas que d'habitude. Un plein (ou un plein partiel) a peut-être été oublié, ", "This is much lower than usual. A fill-up (or a partial one) may have been forgotten, ") +
                    tr("ou le compteur partiel n'a pas été remis à zéro.", "or the trip counter was not reset.")
                else
                    tr("C'est nettement plus haut que d'habitude. Un plein partiel a peut-être été oublié, ", "This is much higher than usual. A partial fill-up may have been forgotten, ") +
                    tr("ou le plein précédent n'était pas jusqu'au déclic.", "or the previous fill-up did not go up to the click.")) +
                tr("\n\nSi la valeur est réelle (embouteillages, longue attente moteur allumé…), garde-la.", "\n\nIf the value is real (traffic jams, long idling…), keep it.")
            )
            .setPositiveButton(tr("Garder", "Keep")) { _, _ ->
                val idx = entries.indexOfFirst { it.time == e.time }
                if (idx >= 0) { entries[idx] = entries[idx].copy(kept = true); FuelStore.save(this, entries); refresh() }
            }
            .setNeutralButton(tr("Modifier", "Edit")) { _, _ -> openForm(entries.firstOrNull { it.time == e.time } ?: e) }
            .setNegativeButton(tr("Supprimer", "Delete")) { _, _ ->
                entries.removeAll { it.time == e.time }; FuelStore.save(this, entries); refresh()
            }
            .show()
    }

    // ===================== Formulaire (nouveau plein / modification) =====================

    private fun buildEntryForm(): FrameLayout {
        val ov = FrameLayout(this).apply {
            setBackgroundColor((col(R.color.bg) and 0x00FFFFFF) or (0xF0 shl 24))
            isClickable = true
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = getDrawable(R.drawable.bg_panel)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(330), ViewGroup.LayoutParams.MATCH_PARENT)
        }
        formTitle = TextView(this).apply {
            Fonts.asLabel(this, 14f)
            setPadding(0, dp(4), 0, dp(10))
        }
        fields.addView(formTitle)
        for (i in 0..2) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(4), dp(12), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64))
                    .apply { bottomMargin = dp(6) }
                setOnClickListener { setActive(i) }
            }
            box.addView(TextView(this).apply {
                text = fieldLabels[i]; typeface = Fonts.wide(this@CarActivity); textSize = 8f
                setTextColor(col(R.color.text_dim))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val v = LcdTextView(this).apply { textSize = 26f }
            box.addView(v)
            box.addView(TextView(this).apply {
                text = " " + fieldUnits[i]; textSize = 16f
                setTextColor(col(R.color.text_dim))
            })
            fieldViews[i] = box; valueViews[i] = v
            fields.addView(box)
        }
        fullToggle = TextView(this).apply {
            textSize = 15f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = getDrawable(R.drawable.bg_button)
            setOnClickListener { full = !full; renderForm() }
        }
        fields.addView(fullToggle)
        formError = TextView(this).apply {
            textSize = 13f; setTextColor(col(R.color.danger))
            setPadding(0, dp(4), 0, 0)
        }
        fields.addView(formError)
        fields.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(TextView(this).apply {
            text = tr("ANNULER", "CANCEL"); gravity = Gravity.CENTER
            Fonts.asLabel(this, 12f, col(R.color.text))
            background = getDrawable(R.drawable.bg_button)
            layoutParams = LinearLayout.LayoutParams(0, dp(60), 1f).apply { marginEnd = dp(8) }
            setOnClickListener { this@CarActivity.overlay.visibility = View.GONE }
        })
        actions.addView(TextView(this).apply {
            text = tr("ENREGISTRER", "SAVE"); textSize = 16f; gravity = Gravity.CENTER
            typeface = Fonts.label(this@CarActivity); letterSpacing = 0.06f
            setTextColor(col(R.color.on_accent))
            background = getDrawable(R.drawable.bg_accent)
            layoutParams = LinearLayout.LayoutParams(0, dp(60), 1.4f)
            setOnClickListener { saveEntry() }
        })
        fields.addView(actions)
        panel.addView(fields)

        // Pavé numérique
        val pad = GridLayout(this).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.MATCH_PARENT)
                .apply { marginStart = dp(14) }
        }
        val keys = listOf("7", "8", "9", "4", "5", "6", "1", "2", "3", ",", "0", "⌫")
        for (k in keys) {
            val b = TextView(this).apply {
                text = k; textSize = 28f; gravity = Gravity.CENTER
                typeface = if (k == "⌫") Typeface.DEFAULT else Fonts.lcd(this@CarActivity)
                setTextColor(col(if (k == "⌫") R.color.accent else R.color.text))
                background = getDrawable(R.drawable.bg_button)
                setOnClickListener { key(k) }
                if (k == "⌫") setOnLongClickListener { values[active].setLength(0); renderForm(); true }
            }
            pad.addView(b, GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0; height = 0; setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }
        val next = TextView(this).apply {
            text = tr("SUIVANT ›", "NEXT ›"); gravity = Gravity.CENTER
            Fonts.asLabel(this, 12f)
            background = getDrawable(R.drawable.bg_button)
            setOnClickListener { setActive((active + 1) % 3) }
        }
        pad.addView(next, GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(0, 3, 1f)
        ).apply { width = 0; height = 0; setMargins(dp(4), dp(4), dp(4), dp(4)) })
        panel.addView(pad)

        ov.addView(panel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER
        ).apply { topMargin = dp(10); bottomMargin = dp(10) })
        return ov
    }

    /** Ouvre le formulaire : vide pour un nouveau plein, prérempli pour modifier une mesure. */
    private fun openForm(e: FuelEntry?) {
        editingTime = e?.time
        values.forEach { it.setLength(0) }
        if (e != null) {
            e.km?.let { values[0].append(toInput(it)) }
            e.liters?.let { values[1].append(toInput(it)) }
            e.price?.let { values[2].append(toInput(it)) }
        }
        // Nouveau plein : distance mesurée au GPS depuis le plein précédent, à corriger si besoin
        suggested = false
        if (e == null) GpsOdo.sinceFill(this)?.takeIf { it >= 1.0 }?.let { values[0].append(Math.round(it).toString()); suggested = true }
        full = e?.full ?: true
        formTitle.text = if (e == null) tr("PLEIN EFFECTUÉ", "FILL-UP DONE") else tr("MODIFIER · ", "EDIT · ") + fmtDate.format(Date(e.time))
        formError.text = ""
        setActive(0)
        overlay.visibility = View.VISIBLE
    }

    private fun toInput(d: Double): String =
        if (d % 1.0 == 0.0) d.toLong().toString()
        else String.format(Locale.FRANCE, "%.2f", d).trimEnd('0').trimEnd(',')

    private fun setActive(i: Int) { active = i; renderForm() }

    private fun key(k: String) {
        val sb = values[active]
        formError.text = ""
        if (suggested && active == 0) { sb.setLength(0); suggested = false; if (k == "⌫") { renderForm(); return } }
        when (k) {
            "⌫" -> if (sb.isNotEmpty()) sb.setLength(sb.length - 1)
            "," -> if (!sb.contains(",") && sb.length < 6) { if (sb.isEmpty()) sb.append("0"); sb.append(",") }
            else -> {
                val dec = sb.indexOf(",")
                val tooManyDecimals = dec >= 0 && sb.length - dec > 2
                if (sb.length < 7 && !tooManyDecimals) {
                    if (sb.toString() == "0") sb.setLength(0)
                    sb.append(k)
                }
            }
        }
        renderForm()
    }

    private fun renderForm() {
        for (i in 0..2) {
            fieldViews[i]?.background = getDrawable(if (i == active) R.drawable.bg_field_active else R.drawable.bg_field)
            valueViews[i]?.text = if (values[i].isEmpty()) "-" else values[i].toString().replace(',', '.')
        }
        fullToggle.text = if (full) tr("☑  PLEIN COMPLET (jusqu'au déclic)", "☑  FULL TANK (up to the click)") else tr("☐  PLEIN PARTIEL (pas jusqu'au déclic)", "☐  PARTIAL FILL-UP (not up to the click)")
        fullToggle.setTextColor(col(if (full) R.color.accent else R.color.text))
    }

    private fun parse(i: Int): Double? =
        values[i].toString().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    private fun saveEntry() {
        val v = (0..2).map { parse(it) }
        if (v.all { it == null }) { formError.text = tr("Entre au moins une valeur.", "Enter at least one value."); return }
        for (i in 0..2) {
            val x = v[i] ?: continue
            if (x > fieldMax[i]) {
                setActive(i)
                formError.text = tr("Valeur trop grande pour « ${fieldLabels[i].lowercase()} ».", "Value too large for \"${fieldLabels[i].lowercase()}\".")
                return
            }
        }
        val editing = editingTime
        val e = FuelEntry(editing ?: System.currentTimeMillis(), v[0], v[1], v[2], full)
        if (editing != null) {
            val idx = entries.indexOfFirst { it.time == editing }
            if (idx >= 0) entries[idx] = e else entries.add(0, e)
        } else {
            entries.add(0, e)
            GpsOdo.markFill(this)   // la distance GPS du prochain plein part d'ici
        }
        FuelStore.save(this, entries)
        overlay.visibility = View.GONE
        refresh()
        val res = stats.per100ByEntry[e.time]
        if (e.time in stats.outliers) { showOutlierAlert(e); return }
        val msg = when {
            editing != null -> tr("Mesure modifiée", "Entry updated")
            res != null -> tr("Enregistré : ${f1(res)} L/100 km", "Saved: ${f1(res)} L/100 km")
            !full -> tr("Enregistré (partiel) : compté au prochain plein complet", "Saved (partial): counted at the next full tank")
            else -> tr("Enregistré (hors moyenne : valeur manquante)", "Saved (not counted: a value is missing)")
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}
