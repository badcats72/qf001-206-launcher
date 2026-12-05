package fr.auto.launcher206

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Écran « Entretien » : une ligne par poste — dernière fois / à refaire. */
class MaintenanceActivity : Activity() {

    private lateinit var items: MutableList<MaintItem>
    private lateinit var adapter: BaseAdapter
    private lateinit var odoText: TextView
    private var currentKm: Double? = null

    private val fmtDate = SimpleDateFormat("dd/MM/yy", Lang.locale)
    private val fmtMonth = SimpleDateFormat("MMM yyyy", Lang.locale)

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
    private fun col(id: Int) = themed(id)
    private fun km(v: Double) = String.format(Locale.FRANCE, "%,.0f km", v)

    override fun onCreate(savedInstanceState: Bundle?) {
        Palette.applyTheme(this)   // couleur choisie (menu Personnaliser)
        super.onCreate(savedInstanceState)
        items = MaintStore.load(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(col(R.color.bg))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // ---- Barre du haut : retour | titre | compteur kilométrique
        val bar = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(70))
        }
        bar.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            imageTintList = themedList(R.color.accent)
            background = getDrawable(R.drawable.bg_button)
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(dp(64), dp(54), Gravity.START or Gravity.CENTER_VERTICAL))
        bar.addView(TextView(this).apply {
            text = tr("ENTRETIEN", "MAINTENANCE"); Fonts.asLabel(this, 16f)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_wrench, 0, 0, 0)
            compoundDrawableTintList = themedList(R.color.accent)
            compoundDrawablePadding = dp(10)
            gravity = Gravity.CENTER_VERTICAL
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        val odo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            background = getDrawable(R.drawable.bg_lcd)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener { editOdometer() }
        }
        odo.addView(TextView(this).apply {
            text = tr("COMPTEUR (≈)  ✎", "ODOMETER (≈)  ✎"); typeface = Fonts.wide(this@MaintenanceActivity); textSize = 8f
            setTextColor(col(R.color.text_dim))
        })
        odoText = LcdTextView(this).apply { textSize = 22f; setPadding(0, dp(6), 0, 0) }
        odo.addView(odoText)
        bar.addView(odo, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL))
        root.addView(bar)

        // ---- Tableau
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_panel)
            setPadding(dp(14), dp(8), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) }
        }
        panel.addView(row(true).also { fillHeader(it) })
        val list = ListView(this).apply {
            divider = null
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = items[p].id
            override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
                val r = (convert as? LinearLayout) ?: row(false)
                fillRow(r, items[p]); return r
            }
        }
        list.adapter = adapter
        panel.addView(list)
        panel.addView(TextView(this).apply {
            text = tr("+ AJOUTER UN POSTE", "+ ADD AN ITEM"); Fonts.asLabel(this, 10f)
            gravity = Gravity.CENTER
            background = getDrawable(R.drawable.bg_button)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
            setOnClickListener { editItem(null) }
        })
        root.addView(panel)
        setContentView(root)
        refresh()
    }

    private fun refresh() {
        currentKm = MaintStore.currentKm(this)
        odoText.text = currentKm?.let { String.format(Locale.US, "%.0f", it) } ?: "------"
        adapter.notifyDataSetChanged()
    }

    // ------------------------------------------------------------ lignes

    private val weights = floatArrayOf(1.5f, 1.1f, 1.6f)

    private fun row(header: Boolean): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(if (header) 28 else 56)
        }
        for (w in weights) {
            r.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
                addView(TextView(context).apply {
                    textSize = if (header) 12f else 17f; maxLines = 1
                    if (header) { typeface = Fonts.label(context); letterSpacing = 0.08f }
                })
                if (!header) addView(TextView(context).apply { textSize = 13f; maxLines = 1 })
            })
        }
        r.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_edit)
            background = getDrawable(R.drawable.bg_button_quiet)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            isFocusable = false
            visibility = if (header) View.INVISIBLE else View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(if (header) 1 else 46)).apply { marginStart = dp(6) }
        })
        return r
    }

    private fun cellText(r: LinearLayout, i: Int, line: Int) =
        (r.getChildAt(i) as LinearLayout).getChildAt(line) as TextView

    private fun fillHeader(r: LinearLayout) {
        arrayOf(tr("POSTE", "ITEM"), tr("DERNIÈRE FOIS", "LAST DONE"), tr("À REFAIRE", "NEXT")).forEachIndexed { i, t ->
            cellText(r, i, 0).apply { text = t; setTextColor(col(R.color.text_dim)) }
        }
    }

    private fun fillRow(r: LinearLayout, m: MaintItem) {
        val st = MaintStore.status(m, currentKm)
        cellText(r, 0, 0).apply { text = MaintStore.displayName(m.name); setTextColor(col(R.color.text)) }
        cellText(r, 0, 1).apply {
            text = listOfNotNull(m.everyKm?.let { km(it.toDouble()) }, m.everyMonths?.let { tr("$it mois", "$it months") })
                .joinToString(tr(" ou ", " or ")).let { if (it.isEmpty()) tr("périodicité ?", "interval?") else tr("tous les $it", "every $it") }
            setTextColor(col(R.color.text_dim))
        }
        cellText(r, 1, 0).apply {
            text = m.lastTime?.let { fmtDate.format(Date(it)) } ?: "—"
            setTextColor(col(R.color.text))
        }
        cellText(r, 1, 1).apply { text = m.lastKm?.let { km(it) } ?: ""; setTextColor(col(R.color.text_dim)) }

        val due = listOfNotNull(st.dueKm?.let { "à " + km(it) }, st.dueTime?.let { fmtMonth.format(Date(it)) })
        cellText(r, 2, 0).apply {
            text = if (due.isEmpty()) tr("à renseigner", "to fill in") else due.joinToString(" · ")
            setTextColor(col(if (due.isEmpty()) R.color.text_dim else R.color.text))
        }
        cellText(r, 2, 1).apply {
            text = when (st.state) {
                MaintState.UNKNOWN -> if (m.lastTime == null && m.lastKm == null) tr("✎ pour indiquer la dernière fois", "✎ to enter the last time") else ""
                MaintState.OVERDUE -> tr("⚠ dépassé ", "⚠ overdue ") + remaining(st, overdue = true)
                MaintState.SOON -> tr("bientôt : ", "soon: ") + remaining(st, overdue = false)
                MaintState.OK -> remaining(st, overdue = false)
            }
            setTextColor(col(when (st.state) {
                MaintState.OVERDUE -> R.color.danger
                MaintState.SOON -> R.color.warning
                MaintState.OK -> R.color.accent
                MaintState.UNKNOWN -> R.color.text_dim
            }))
        }
        r.getChildAt(3).setOnClickListener { editItem(m) }
        r.setOnClickListener { editItem(m) }
    }

    private fun remaining(st: MaintStatus, overdue: Boolean): String {
        // Dépassé : on n'affiche que l'échéance dépassée (« dépassé de 30 jours »),
        // pas celle qui reste à venir (sinon : « dépassé dans 4 480 km / de 30 jours »).
        val parts = mutableListOf<String>()
        st.remainingKm?.let { if (!overdue || it < 0) parts.add((if (overdue) tr("de ", "by ") else tr("dans ", "in ")) + km(kotlin.math.abs(it))) }
        st.remainingDays?.let {
            if (overdue && it >= 0) return@let
            val d = kotlin.math.abs(it)
            val t = if (d >= 60) tr("${d / 30} mois", "${d / 30} months") else tr("$d jours", "$d days")
            parts.add((if (overdue) tr("de ", "by ") else tr("dans ", "in ")) + t)
        }
        return parts.joinToString(" / ")
    }

    // ------------------------------------------------------------ édition

    private fun numberField(hint: String, value: String?) = EditText(this).apply {
        this.hint = hint
        setText(value ?: "")
        inputType = InputType.TYPE_CLASS_NUMBER
        textSize = 18f
        setTextColor(col(R.color.text)); setHintTextColor(col(R.color.text_dim))
        background = getDrawable(R.drawable.bg_input)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
    }

    private fun label(t: String) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(col(R.color.text_dim))
        setPadding(0, dp(12), 0, 0)
    }

    private fun editItem(m: MaintItem?) {
        var date: Long? = m?.lastTime
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val name = EditText(this).apply {
            hint = tr("Nom (ex. Vidange)", "Name (e.g. Oil change)"); setText(m?.name?.let { MaintStore.displayName(it) } ?: ""); textSize = 18f
            setTextColor(col(R.color.text)); setHintTextColor(col(R.color.text_dim))
            background = getDrawable(R.drawable.bg_input); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        box.addView(name)
        box.addView(label(tr("Dernière fois", "Last time")))
        val dateBtn = TextView(this).apply {
            textSize = 18f; setTextColor(col(R.color.accent))
            background = getDrawable(R.drawable.bg_button); setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        fun renderDate() { dateBtn.text = tr("Date : ", "Date: ") + (date?.let { fmtDate.format(Date(it)) } ?: tr("non renseignée  (toucher pour choisir)", "not set  (tap to choose)")) }
        renderDate()
        dateBtn.setOnClickListener {
            val c = Calendar.getInstance().apply { date?.let { timeInMillis = it } }
            DatePickerDialog(this, { _, y, mo, d ->
                date = Calendar.getInstance().apply { set(y, mo, d, 12, 0, 0) }.timeInMillis; renderDate()
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }
        box.addView(dateBtn)
        val lastKm = numberField(tr("Kilométrage au compteur ce jour-là", "Odometer reading that day"), m?.lastKm?.toLong()?.toString())
        box.addView(lastKm)
        box.addView(label(tr("À refaire tous les… (laisser vide si sans objet)", "Repeat every… (leave empty if not relevant)")))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val everyKm = numberField("km", m?.everyKm?.toString()).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(8); marginEnd = dp(8) }
        }
        val everyMonths = numberField(tr("mois", "months"), m?.everyMonths?.toString()).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(8) }
        }
        row.addView(everyKm); row.addView(everyMonths); box.addView(row)
        // Raccourci : « fait aujourd'hui » au kilométrage actuel estimé
        box.addView(TextView(this).apply {
            text = tr("FAIT AUJOURD'HUI", "DONE TODAY"); Fonts.asLabel(this, 10f); gravity = Gravity.CENTER
            background = getDrawable(R.drawable.bg_button); setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            setOnClickListener {
                date = System.currentTimeMillis(); renderDate()
                currentKm?.let { lastKm.setText(it.toLong().toString()) }
            }
        })

        val dlg = AlertDialog.Builder(this)
            .setTitle(if (m == null) tr("Nouveau poste", "New item") else MaintStore.displayName(m.name))
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setPositiveButton(tr("Enregistrer", "Save"), null)
            .setNegativeButton(tr("Annuler", "Cancel"), null)
            .apply { if (m != null) setNeutralButton(tr("Supprimer", "Delete")) { _, _ -> confirmDelete(m) } }
            .create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = name.text.toString().trim()
                if (n.isEmpty()) { name.error = tr("Nom ?", "Name?"); return@setOnClickListener }
                val k = lastKm.text.toString().trim().toDoubleOrNull()
                val item = MaintItem(
                    m?.id ?: System.currentTimeMillis(), n, date, k,
                    everyKm.text.toString().trim().toIntOrNull()?.takeIf { it > 0 },
                    everyMonths.text.toString().trim().toIntOrNull()?.takeIf { it > 0 }
                )
                val idx = items.indexOfFirst { it.id == item.id }
                if (idx >= 0) items[idx] = item else items.add(item)
                MaintStore.save(this, items)
                // Un kilométrage relevé plus récent que la référence la remplace
                if (k != null) {
                    val t = date ?: System.currentTimeMillis()
                    val ref = MaintStore.odoRef(this)
                    if (ref == null || t >= ref.second) MaintStore.setOdoRef(this, k, t)
                }
                refresh()
                dlg.dismiss()
            }
        }
        dlg.show()
    }

    private fun confirmDelete(m: MaintItem) {
        AlertDialog.Builder(this)
            .setTitle(MaintStore.displayName(m.name).let { n -> tr("Supprimer « $n » ?", "Delete \"$n\"?") })
            .setPositiveButton(tr("Supprimer", "Delete")) { _, _ ->
                items.removeAll { it.id == m.id }; MaintStore.save(this, items); refresh()
            }
            .setNegativeButton(tr("Annuler", "Cancel"), null)
            .show()
    }

    private fun editOdometer() {
        val f = numberField(tr("Kilométrage affiché au compteur", "Odometer reading"), currentKm?.toLong()?.toString())
        val box = LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), dp(4)); addView(f) }
        AlertDialog.Builder(this)
            .setTitle(tr("Kilométrage actuel", "Current mileage"))
            .setMessage(tr("Entre le kilométrage total du compteur. Ensuite, il avance tout seul grâce au GPS et aux km de tes pleins. C'est une estimation : corrige-le quand tu veux.", "Enter the total odometer reading. It then moves on by itself using the GPS and the km of your fill-ups. It is an estimate: correct it whenever you like."))
            .setView(box)
            .setPositiveButton(tr("Enregistrer", "Save")) { _, _ ->
                f.text.toString().trim().toDoubleOrNull()?.let {
                    MaintStore.setOdoRef(this, it); refresh()
                    Toast.makeText(this, tr("Compteur : ${km(it)}", "Odometer: ${km(it)}"), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(tr("Annuler", "Cancel"), null)
            .show()
    }
}
