package fr.auto.launcher206

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Tiroir avec toutes les applis. Appui long : ajouter / retirer du dock. */
class AppDrawerActivity : Activity() {

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        Palette.applyTheme(this)   // couleur choisie (menu Personnaliser)
        super.onCreate(savedInstanceState)
        val all = AppLauncher.launchableApps(this)
        val hidden = HiddenApps.load(this)
        var showHidden = false
        val apps = mutableListOf<AppEntry>()
        lateinit var refresh: () -> Unit

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(getColor(R.color.bg))
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            imageTintList = themedList(R.color.accent)
            background = getDrawable(R.drawable.bg_button)
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(52))
            setOnClickListener { finish() }
        })
        bar.addView(TextView(this).apply {
            text = tr("TOUTES LES APPLIS", "ALL APPS")
            Fonts.asLabel(this, 14f)
            setPadding(dp(16), 0, 0, 0)
        })
        bar.addView(TextView(this).apply {
            text = tr("appui long : raccourci / masquer", "long press: shortcut / hide")
            textSize = 13f
            setTextColor(themed(R.color.text_dim))
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        // Choix de la barre du haut : « 206 » (orange) ou d'origine
        bar.addView(TextView(this).apply {
            fun render() {
                text = if (Prefs.customBar(this@AppDrawerActivity)) tr("BARRE : 206", "BAR: 206") else tr("BARRE : D'ORIGINE", "BAR: STOCK")
            }
            render()
            Fonts.asLabel(this, 10f)
            background = getDrawable(R.drawable.bg_button)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(12) }
            setOnClickListener {
                Prefs.setCustomBar(this@AppDrawerActivity, !Prefs.customBar(this@AppDrawerActivity))
                render()
            }
        })
        // Voir / cacher les applis masquées
        val hiddenBtn = TextView(this).apply {
            Fonts.asLabel(this, 10f)
            background = getDrawable(R.drawable.bg_button)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
            setOnClickListener { showHidden = !showHidden; refresh() }
        }
        bar.addView(hiddenBtn)
        root.addView(bar)

        val grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(120)
            verticalSpacing = dp(8)
            horizontalSpacing = dp(8)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                .apply { topMargin = dp(10) }
        }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(p: Int) = apps[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
                val a = apps[p]
                val cell = (convert as? LinearLayout) ?: LinearLayout(this@AppDrawerActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(4), dp(10), dp(4), dp(10))
                    background = getDrawable(R.drawable.bg_panel)
                    // Hauteur FIXE pour toutes les cases : sinon la grille calcule mal le défilement
                    layoutParams = android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(124))
                    addView(ImageView(context).apply { layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)) })
                    addView(TextView(context).apply {
                        setTextColor(themed(R.color.text)); textSize = 14f
                        gravity = Gravity.CENTER; setLines(2)
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setPadding(0, dp(6), 0, 0)
                    })
                }
                (cell.getChildAt(0) as ImageView).setImageDrawable(
                    try { packageManager.getApplicationIcon(a.pkg) } catch (e: Exception) { null })
                (cell.getChildAt(1) as TextView).text = a.label
                cell.alpha = if (a.pkg in hidden) 0.35f else 1f   // masquée (visible seulement en mode « masquées »)
                return cell
            }
        }
        grid.setOnItemClickListener { _, _, p, _ ->
            AppLauncher.launch(this, apps[p].pkg)
            finish()
        }
        grid.setOnItemLongClickListener { _, _, p, _ ->
            val a = apps[p]
            val dockList = DockStore.load(this)
            val inDock = dockList.contains(a.pkg)
            val isHidden = a.pkg in hidden
            AlertDialog.Builder(this)
                .setTitle(a.label)
                .setItems(arrayOf(
                    if (inDock) tr("Retirer des raccourcis", "Remove from shortcuts") else tr("Ajouter aux raccourcis", "Add to shortcuts"),
                    if (isHidden) tr("Réafficher dans la liste", "Show in the list again") else tr("Masquer de la liste", "Hide from the list")
                )) { _, which ->
                    if (which == 0) {
                        if (inDock) dockList.remove(a.pkg) else dockList.add(a.pkg)
                        DockStore.save(this, dockList)
                    } else {
                        if (isHidden) hidden.remove(a.pkg) else hidden.add(a.pkg)
                        HiddenApps.save(this, hidden)
                        refresh()
                    }
                }
                .show()
            true
        }
        refresh = {
            apps.clear()
            apps.addAll(if (showHidden) all else all.filter { it.pkg !in hidden })
            val n = all.count { it.pkg in hidden }
            hiddenBtn.text = if (showHidden) tr("MASQUÉES : VISIBLES", "HIDDEN: SHOWN") else tr("MASQUÉES ($n)", "HIDDEN ($n)")
            (grid.adapter as BaseAdapter).notifyDataSetChanged()
        }
        refresh()
        root.addView(grid)
        setContentView(root)
    }
}
