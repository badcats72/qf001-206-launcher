package fr.auto.launcher206

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/** Fond sobre du cadre Waze : quadrillage discret et quelques axes, dessiné une fois. */
class MapBackgroundView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    private var cache: Bitmap? = null

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cache?.recycle()
        cache = if (w > 0 && h > 0) render(w, h) else null
    }

    override fun onDraw(c: Canvas) {
        cache?.let { c.drawBitmap(it, 0f, 0f, null) }
    }

    private fun render(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val c = Canvas(bmp)
        val s = resources.displayMetrics.density
        val day = Palette.isDay(context)   // mode jour : fausse carte claire
        c.drawColor(if (day) Color.rgb(0xF2, 0xF2, 0xF2) else Color.rgb(0x08, 0x08, 0x09))

        // Quadrillage très discret
        val grid = Paint().apply { color = if (day) Color.rgb(0xE6, 0xE6, 0xE6) else Color.rgb(0x11, 0x11, 0x13); strokeWidth = 1f * s }
        val step = 56f * s
        var x = step / 2; while (x < w) { c.drawLine(x, 0f, x, h.toFloat(), grid); x += step }
        var y = step / 2; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, grid); y += step }

        // Trois axes un peu plus marqués
        val road = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f * s; color = if (day) Color.rgb(0xD6, 0xD6, 0xD6) else Color.rgb(0x1C, 0x1C, 0x1F)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawPath(Path().apply { moveTo(-10f, h * 0.68f); cubicTo(w * 0.3f, h * 0.6f, w * 0.6f, h * 0.78f, w + 10f, h * 0.62f) }, road)
        c.drawPath(Path().apply { moveTo(w * 0.36f, -10f); cubicTo(w * 0.40f, h * 0.35f, w * 0.30f, h * 0.7f, w * 0.38f, h + 10f) }, road)
        road.strokeWidth = 2.5f * s
        c.drawPath(Path().apply { moveTo(w * 0.62f, -10f); lineTo(w * 0.86f, h + 10f) }, road)
        return bmp
    }
}

/**
 * Tracé de la 206 CC (cabriolet ouvert), en trait rouge-orangé avec un léger halo.
 * Le tracé vient de res/drawable-nodpi/car_outline.png (blanc sur transparent).
 */
class CarView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    var color: Int = ctx.themed(R.color.accent)
        set(v) { field = v; rebuild(); invalidate() }

    /** Silhouette choisie dans le menu Personnaliser (voir CarModels). */
    var model: String = Prefs.carModel(ctx)
        set(v) { field = v; source = load(v); rebuild(); invalidate() }

    private fun load(m: String): Bitmap =
        android.graphics.BitmapFactory.decodeResource(resources, CarModels.outlineRes(context, m))

    private var source: Bitmap = load(model)
    private var line: Bitmap? = null
    private var glow: Bitmap? = null
    private val glowOffset = IntArray(2)
    private var left = 0f
    private var top = 0f
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = rebuild()

    private fun rebuild() {
        line?.recycle(); glow?.recycle(); line = null; glow = null
        val w = width; val h = height
        if (w <= 0 || h <= 0) return
        val s = min(w * 0.96f / source.width, h * 0.96f / source.height)
        val bw = (source.width * s).toInt().coerceAtLeast(1)
        val bh = (source.height * s).toInt().coerceAtLeast(1)
        // En petit, le trait (≈ 6 px dans l'image source) deviendrait plus fin qu'un pixel et
        // se couperait : on l'épaissit avant réduction pour garder ≈ 1,6 px à l'écran.
        val strokeOnScreen = SOURCE_STROKE_PX * s
        val src = if (strokeOnScreen < MIN_STROKE_PX) {
            val r = ((MIN_STROKE_PX / s - SOURCE_STROKE_PX) / 2f).toInt().coerceIn(1, 40)
            thicken(source, r)
        } else source
        val scaled = smoothScale(src, bw, bh)
        if (src !== source) src.recycle()
        line = scaled
        left = (w - bw) / 2f; top = (h - bh) / 2f
        val blur = Paint().apply {
            maskFilter = android.graphics.BlurMaskFilter(
                5f * resources.displayMetrics.density, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        glow = scaled.extractAlpha(blur, glowOffset)
        linePaint.colorFilter = android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN)
        glowPaint.color = color
        glowPaint.alpha = 90
    }

    private companion object {
        const val SOURCE_STROKE_PX = 6.5f   // épaisseur du trait dans car_outline.png
        const val MIN_STROKE_PX = 1.7f      // épaisseur minimale voulue à l'écran
    }

    /**
     * Réduction par moitiés successives : chaque pixel final moyenne bien tous ceux d'origine,
     * ce qui garde un trait d'épaisseur régulière (une seule grosse réduction le rend inégal).
     */
    private fun smoothScale(src: Bitmap, w: Int, h: Int): Bitmap {
        var cur = src
        while (cur.width / 2 >= w && cur.height / 2 >= h) {
            val next = Bitmap.createScaledBitmap(cur, cur.width / 2, cur.height / 2, true)
            if (cur !== src) cur.recycle()
            cur = next
        }
        val out = Bitmap.createScaledBitmap(cur, w, h, true)
        if (cur !== src && cur !== out) cur.recycle()
        return out
    }

    /** Épaissit le tracé (dilatation) en le redessinant décalé dans un disque de rayon r. */
    private fun thicken(src: Bitmap, r: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width + 2 * r, src.height + 2 * r, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        for (dx in -r..r) for (dy in -r..r) {
            if (dx * dx + dy * dy <= r * r) c.drawBitmap(src, (r + dx).toFloat(), (r + dy).toFloat(), p)
        }
        return out
    }

    override fun onDraw(c: Canvas) {
        glow?.let { c.drawBitmap(it, left + glowOffset[0], top + glowOffset[1], glowPaint) }
        line?.let { c.drawBitmap(it, left, top, linePaint) }
    }
}

/** Valeur chiffrée mise en avant (conso, stats) : police système, couleur d'accent. */
class SegmentTextView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : android.widget.TextView(ctx, attrs) {
    init {
        typeface = Fonts.lcd(ctx)
        includeFontPadding = false
        setTextColor(ctx.themed(R.color.accent))
    }
}

/** Formate un nombre à la française ; tiret long si la valeur manque. */
fun lcdNumber(v: Double?, decimals: Int, @Suppress("UNUSED_PARAMETER") emptyDigits: Int = 2): String {
    if (v == null) return "—"
    return String.format(java.util.Locale.FRANCE, "%,.${decimals}f", v)
}

/**
 * Afficheur à segments (écran conso) : les segments éteints (« 88.8 ») restent
 * visibles en fond, les chiffres allumés brillent par-dessus, comme sur la clim 206.
 */
class LcdTextView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : android.widget.TextView(ctx, attrs) {

    private val ghostColor = ctx.themed(R.color.ghost)

    init {
        typeface = Fonts.segments(ctx)
        includeFontPadding = false
        setTextColor(ctx.themed(R.color.accent))
        setShadowLayer(10f, 0f, 0f, (ctx.themed(R.color.accent) and 0x00FFFFFF) or (0xAA shl 24))
    }

    override fun onDraw(c: Canvas) {
        val l = layout
        val t = text?.toString().orEmpty()
        if (l != null && t.isNotEmpty()) {
            val ghost = t.map { if (it.isDigit() || it == '-') '8' else it }.joinToString("")
            val p = paint
            val old = p.color
            p.clearShadowLayer()
            p.color = ghostColor
            c.drawText(ghost, compoundPaddingLeft + l.getLineLeft(0), extendedPaddingTop + l.getLineBaseline(0).toFloat(), p)
            p.color = old
            p.setShadowLayer(shadowRadius, shadowDx, shadowDy, shadowColor)
        }
        super.onDraw(c)
    }
}

/** Nombre pour l'afficheur à segments : point décimal, tirets si la valeur manque. */
fun segNumber(v: Double?, decimals: Int, emptyDigits: Int = 2): String {
    if (v == null) return "-".repeat(emptyDigits) + if (decimals > 0) "." + "-".repeat(decimals) else ""
    return String.format(java.util.Locale.US, "%.${decimals}f", v)
}