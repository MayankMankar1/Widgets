package com.hundredwidgets.v2.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgDocument
import com.hundredwidgets.v2.widget.svg.SvgFonts
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import com.hundredwidgets.v2.widget.svg.SvgParser
import com.hundredwidgets.v2.widget.svg.SvgRenderer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where a widget's design canvas (340 × 340 or 760 × 340 design px) sits inside the real
 * widget, in device px. The design is scaled to fit and centred; the black face and its corners
 * fill the whole widget, so a cell that is a little wider or taller than the design still looks
 * whole.
 */
class WidgetFrame(
    val widthPx: Int,
    val heightPx: Int,
    val designWidth: Float,
    val designHeight: Float,
    val density: Float,
) {
    val scale: Float = min(widthPx / designWidth, heightPx / designHeight)
    val left: Float = (widthPx - designWidth * scale) / 2f
    val top: Float = (heightPx - designHeight * scale) / 2f

    /** The design's corner (72 of 340), scaled, at the widget's own edges. */
    val radiusPx: Float = 72f * scale

    fun x(designX: Float): Float = left + designX * scale
    fun y(designY: Float): Float = top + designY * scale
    fun px(design: Float): Float = design * scale
    fun dp(px: Float): Dp = (px / density).dp

    companion object {
        fun of(context: Context, widthDp: Float, heightDp: Float, designWidth: Float, designHeight: Float): WidgetFrame {
            val density = context.resources.displayMetrics.density
            return WidgetFrame(
                max(1, (widthDp * density).roundToInt()),
                max(1, (heightDp * density).roundToInt()),
                designWidth,
                designHeight,
                density,
            )
        }
    }
}

/**
 * The bundled widget fonts (OFL; licences in app-v2/licenses). Bricolage Grotesque is a
 * variable font: weight and optical size are set per text, as a browser does for the designs.
 * Inter ships at Medium only for now and stands in for the 600 and 700 weights.
 */
class WidgetFonts(context: Context) : SvgFonts {
    private val app = context.applicationContext
    private val bricolage: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_bricolage) }
    private val inter: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_inter_medium) }
    private val serif: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_instrument_serif) }
    private val mono: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_dm_mono_medium) }
    private val binaryDot: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_binary_dot) }
    private val binaryHalo: Typeface? by lazy { ResourcesCompat.getFont(app, R.font.v2w_binary_halo) }

    override fun apply(paint: Paint, family: String, weight: Int, italic: Boolean, size: Float) {
        when (family) {
            "Bricolage Grotesque" -> {
                paint.typeface = bricolage
                paint.fontVariationSettings = bricolageSettings(weight, size)
            }
            // Unbounded isn't bundled yet: Bricolage ExtraBold stands in (docs/V2.md).
            "Unbounded" -> {
                paint.typeface = bricolage
                paint.fontVariationSettings = bricolageSettings(weight, size)
            }
            "Inter" -> paint.typeface = inter
            "Instrument Serif" -> paint.typeface = if (italic) Typeface.create(serif, Typeface.ITALIC) else serif
            "DM Mono" -> paint.typeface = mono
            BINARY_DOT -> paint.typeface = binaryDot
            BINARY_HALO -> paint.typeface = binaryHalo
            else -> paint.typeface = Typeface.create(
                when (family) {
                    "DM Mono" -> Typeface.MONOSPACE
                    "Instrument Serif" -> Typeface.SERIF
                    else -> Typeface.SANS_SERIF
                },
                when {
                    weight >= 600 && italic -> Typeface.BOLD_ITALIC
                    weight >= 600 -> Typeface.BOLD
                    italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                },
            )
        }
    }

    companion object {
        /** The Binary clock's generated dot fonts (tools/v2/make_binary_font.py). */
        const val BINARY_DOT = "V2 Binary Dot"
        const val BINARY_HALO = "V2 Binary Halo"

        /** Optical size follows the text size, clamped to the font's 12–96 range. */
        fun bricolageSettings(weight: Int, size: Float): String =
            "'wght' ${weight.coerceIn(500, 800)}, 'opsz' ${size.coerceIn(12f, 96f)}"

        // Holds only the application context, which lives as long as the process anyway.
        @SuppressLint("StaticFieldLeak")
        @Volatile private var shared: WidgetFonts? = null

        fun get(context: Context): WidgetFonts = shared ?: synchronized(this) {
            shared ?: WidgetFonts(context).also { shared = it }
        }
    }
}

/** Parses each template once per process (they're a few KB each). */
object WidgetTemplates {
    private val cache = ConcurrentHashMap<String, SvgDocument>()

    fun get(context: Context, name: String): SvgDocument = cache.getOrPut(name) {
        context.assets.open("widgets/$name.svg").bufferedReader().use { SvgParser.parse(it.readText()) }
    }
}

object WidgetPainter {

    /** The whole widget face: black, rounded at the widget's edges, the design centred in it. */
    fun face(context: Context, template: String, frame: WidgetFrame, overrides: SvgOverrides): Bitmap {
        val doc = WidgetTemplates.get(context, template)
        val bitmap = createBitmap(frame.widthPx, frame.heightPx)
        val canvas = Canvas(bitmap)
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        canvas.drawRoundRect(RectF(0f, 0f, frame.widthPx.toFloat(), frame.heightPx.toFloat()), frame.radiusPx, frame.radiusPx, base)
        // Content lands only where the rounded face is, with smooth corners.
        val layer = canvas.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) })
        canvas.translate(frame.left, frame.top)
        canvas.scale(frame.scale, frame.scale)
        SvgRenderer(doc, WidgetFonts.get(context), overrides).draw(canvas)
        canvas.restoreToCount(layer)
        return bitmap
    }

    /**
     * Only some elements, cropped to a design-space rectangle: one frame of a looping part
     * (a pulsing bolt, flowing sand) that a ViewFlipper plays on the home screen.
     */
    fun part(
        context: Context,
        template: String,
        frame: WidgetFrame,
        region: RectF,
        overrides: SvgOverrides,
        resolution: Float = 1f,
    ): Bitmap {
        val doc = WidgetTemplates.get(context, template)
        val w = max(1, ceil(region.width() * frame.scale * resolution).toInt())
        val h = max(1, ceil(region.height() * frame.scale * resolution).toInt())
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        // Big loops render below full resolution (the launcher scales them up) to stay under
        // the RemoteViews bitmap budget; blurry or soft subjects don't show the difference.
        canvas.scale(resolution, resolution)
        // The widget's rounded face, in this crop's coordinates, so parts near a corner stay inside it.
        val ox = frame.x(region.left)
        val oy = frame.y(region.top)
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        canvas.drawRoundRect(RectF(-ox, -oy, frame.widthPx - ox, frame.heightPx - oy), frame.radiusPx, frame.radiusPx, mask)
        val layer = canvas.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) })
        canvas.scale(frame.scale, frame.scale)
        canvas.translate(-region.left, -region.top)
        SvgRenderer(doc, WidgetFonts.get(context), overrides).draw(canvas)
        canvas.restoreToCount(layer)
        return bitmap
    }
}
