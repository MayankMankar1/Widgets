package com.hundredwidgets.v2.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import kotlin.math.max
import kotlin.math.min

/*
 * Building blocks for the motion widgets. A widget is its face (one bitmap drawn from its SVG
 * template at the exact widget size) plus live parts the launcher animates by itself: TextClock,
 * Chronometer, AnalogClock hands, and ViewFlipper loops of small frames. None of them needs an
 * update from the app to keep moving, so motion costs no wake-ups.
 */

/** The widget face, with [content] layered on top in the same coordinates. */
@Composable
internal fun Face(
    template: String,
    designWidth: Float,
    designHeight: Float,
    overrides: SvgOverrides,
    description: String,
    onClick: Action?,
    content: @Composable (WidgetFrame) -> Unit = {},
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val frame = remember(size) { WidgetFrame.of(context, size.width.value, size.height.value, designWidth, designHeight) }
    val face = remember(frame.widthPx, frame.heightPx, overrides) { WidgetPainter.face(context, template, frame, overrides) }
    val root = GlanceModifier.fillMaxSize()
    Box(modifier = if (onClick == null) root else root.clickable(onClick)) {
        Image(
            provider = ImageProvider(face),
            contentDescription = description,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        content(frame)
    }
}

/** Places [content] at a rectangle given in widget px. */
@Composable
internal fun Placed(frame: WidgetFrame, left: Float, top: Float, width: Float, height: Float, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxSize().padding(start = frame.dp(max(0f, left)), top = frame.dp(max(0f, top)))) {
        Box(GlanceModifier.width(frame.dp(width)).height(frame.dp(height))) { content() }
    }
}

/**
 * Fonts for live text. Each is an XML layout (RemoteViews can't set a font at runtime) whose
 * font, optical size and letter spacing match the design; size and colour are set per use.
 */
internal enum class LiveFont(@LayoutRes val layout: Int, val family: String, val weight: Int) {
    /** Odometer digits: tabular, spaced so a two-digit clock lands one digit per tile. */
    ODOMETER(R.layout.v2w_clock_odometer, "Bricolage Grotesque", 800),
    ORBIT(R.layout.v2w_clock_orbit, "Bricolage Grotesque", 800),
    INTER(R.layout.v2w_clock_inter, "Inter", 500),
    INTER_CAPS(R.layout.v2w_clock_inter_caps, "Inter", 500),
    TIMER(R.layout.v2w_timer, "Bricolage Grotesque", 700),
    TIMER_MONO(R.layout.v2w_timer_mono, "DM Mono", 500),
    SERIF(R.layout.v2w_clock_serif, "Instrument Serif", 400),
    MONO(R.layout.v2w_clock_mono, "DM Mono", 500),
    /** Kinetic clock digits (Unbounded in the design; Bricolage stands in). */
    KINETIC(R.layout.v2w_clock_kinetic, "Bricolage Grotesque", 800),
    BINARY_DOT(R.layout.v2w_clock_binary_dot, WidgetFonts.BINARY_DOT, 400),
    BINARY_HALO(R.layout.v2w_clock_binary_halo, WidgetFonts.BINARY_HALO, 400),
    ;

    /** Ascent (negative) and line height in px, for placing the baseline exactly. */
    fun metrics(context: Context, sizePx: Float, designSize: Float): Pair<Float, Float> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        WidgetFonts.get(context).apply(paint, family, weight, false, designSize)
        paint.textSize = sizePx
        val fm = paint.fontMetricsInt
        return fm.ascent.toFloat() to (fm.descent - fm.ascent).toFloat()
    }
}

/** Where a line of live text goes: centred on [x] or starting at it, baseline at [baseline]. */
private data class TextBox(val left: Float, val top: Float, val width: Float, val height: Float)

private fun textBox(context: Context, frame: WidgetFrame, font: LiveFont, x: Float, baseline: Float, size: Float, centered: Boolean): TextBox {
    val (ascent, height) = font.metrics(context, frame.px(size), size)
    val px = frame.x(x)
    val half = min(px, frame.widthPx - px)
    return TextBox(
        left = if (centered) px - half else px,
        top = frame.y(baseline) + ascent,
        width = if (centered) 2 * half else frame.widthPx - px,
        height = height + 2f,
    )
}

/** Live time or date; the launcher ticks it (every second if the pattern has seconds). */
@Composable
internal fun LiveClock(
    frame: WidgetFrame,
    font: LiveFont,
    pattern12: String,
    pattern24: String,
    format: ClockFormat,
    x: Float,
    baseline: Float,
    size: Float,
    color: Int,
    centered: Boolean,
) {
    val context = LocalContext.current
    val box = remember(frame.widthPx, frame.heightPx, font, x, baseline, size) { textBox(context, frame, font, x, baseline, size, centered) }
    val (f12, f24) = when (format) {
        ClockFormat.SYSTEM -> pattern12 to pattern24
        ClockFormat.H12 -> pattern12 to pattern12
        ClockFormat.H24 -> pattern24 to pattern24
    }
    val views = RemoteViews(context.packageName, font.layout).apply {
        setCharSequence(R.id.v2w_text, "setFormat12Hour", f12)
        setCharSequence(R.id.v2w_text, "setFormat24Hour", f24)
        setTextViewTextSize(R.id.v2w_text, TypedValue.COMPLEX_UNIT_PX, frame.px(size))
        setTextColor(R.id.v2w_text, color)
        setInt(R.id.v2w_text, "setGravity", if (centered) Gravity.CENTER_HORIZONTAL else Gravity.START)
    }
    Placed(frame, box.left, box.top, box.width, box.height) { AndroidRemoteViews(views, GlanceModifier.fillMaxSize()) }
}

/** A countdown to [endEpochMs] that the launcher ticks every second ("12:34 left"). */
@Composable
internal fun LiveCountdown(
    frame: WidgetFrame,
    endEpochMs: Long,
    format: String,
    x: Float,
    baseline: Float,
    size: Float,
    color: Int,
    font: LiveFont = LiveFont.TIMER,
) {
    val context = LocalContext.current
    val box = remember(frame.widthPx, frame.heightPx, x, baseline, size) { textBox(context, frame, font, x, baseline, size, true) }
    val base = SystemClock.elapsedRealtime() + (endEpochMs - System.currentTimeMillis())
    val views = RemoteViews(context.packageName, font.layout).apply {
        setChronometer(R.id.v2w_text, base, format, true)
        setChronometerCountDown(R.id.v2w_text, true)
        setTextViewTextSize(R.id.v2w_text, TypedValue.COMPLEX_UNIT_PX, frame.px(size))
        setTextColor(R.id.v2w_text, color)
    }
    Placed(frame, box.left, box.top, box.width, box.height) { AndroidRemoteViews(views, GlanceModifier.fillMaxSize()) }
}

/** An AnalogClock whose drawables are the design's orbiting dots, over a design-sized square. */
@Composable
internal fun AnalogParts(frame: WidgetFrame, @LayoutRes layout: Int, designSize: Float) {
    val context = LocalContext.current
    Placed(frame, frame.x(0f), frame.y(0f), frame.px(designSize), frame.px(designSize)) {
        AndroidRemoteViews(RemoteViews(context.packageName, layout), GlanceModifier.fillMaxSize())
    }
}

/** How a loop moves between frames (each is a ViewFlipper layout with its own fades). */
internal enum class LoopStyle(@LayoutRes val layout: Int) {
    /** 0.5 s cross-fades: a bolt breathing, water, dust, lava. */
    SLOW(R.layout.v2w_loop),
    /** 0.11 s: falling sand, spinning reels, a swinging pendulum. */
    QUICK(R.layout.v2w_loop_quick),
    /** Hard cuts: pixel games and a blinking cursor. */
    INSTANT(R.layout.v2w_loop_instant),
    /** 2.5 s cross-fades: breathing guides, drifting aurora. */
    BREATH(R.layout.v2w_loop_breath),
}

/**
 * A looping part: [frames] of the elements inside [region] (design px), which a ViewFlipper on
 * the home screen plays every [intervalMs]. The face should hide those elements (or keep a
 * still copy underneath when a fade must never show black). [resolution] below 1 keeps big
 * loops inside the RemoteViews bitmap budget.
 */
@Composable
internal fun Loop(
    frame: WidgetFrame,
    template: String,
    region: RectF,
    frames: List<SvgOverrides>,
    intervalMs: Int,
    style: LoopStyle = LoopStyle.SLOW,
    resolution: Float = 1f,
) {
    val context = LocalContext.current
    val bitmaps = remember(frame.widthPx, frame.heightPx, region, frames, resolution) {
        frames.map { WidgetPainter.part(context, template, frame, region, it, resolution) }
    }
    val views = RemoteViews(context.packageName, style.layout).apply {
        setInt(R.id.v2w_flipper, "setFlipInterval", intervalMs)
        bitmaps.forEach { bitmap ->
            addView(R.id.v2w_flipper, RemoteViews(context.packageName, R.layout.v2w_loop_frame).apply { setImageViewBitmap(R.id.v2w_frame, bitmap) })
        }
    }
    Placed(frame, frame.x(region.left), frame.y(region.top), frame.px(region.width()), frame.px(region.height())) {
        AndroidRemoteViews(views, GlanceModifier.fillMaxSize())
    }
}

/**
 * The day name written down the side (Kinetic clock): a TextClock rotated 90° in its layout.
 * [top] is where the first letter starts; [x] the baseline's column, in design px.
 */
@Composable
internal fun LiveDayColumn(frame: WidgetFrame, x: Float, top: Float, length: Float, size: Float, color: Int) {
    val context = LocalContext.current
    val (ascent, height) = remember(frame.scale, size) { LiveFont.INTER.metrics(context, frame.px(size), size) }
    val w = frame.px(length)
    // Rotated 90° clockwise about its centre: the text's start goes to the top, and its glyphs
    // stand to the right of the baseline column.
    val cx = frame.x(x) + (-ascent - (height + ascent)) / 2f
    val cy = frame.y(top) + w / 2f
    val views = RemoteViews(context.packageName, R.layout.v2w_clock_day_rotated).apply {
        setTextViewTextSize(R.id.v2w_text, TypedValue.COMPLEX_UNIT_PX, frame.px(size))
        setTextColor(R.id.v2w_text, color)
    }
    // A w × w square, so the rotated text (h wide, w tall) isn't clipped by its own box.
    Placed(frame, cx - w / 2f, cy - w / 2f, w, w) { AndroidRemoteViews(views, GlanceModifier.fillMaxSize()) }
}

/**
 * The Bounce clock's pill: a ViewFlipper whose frames each hold the pill and a live TextClock
 * at one point of the bounce, so the time rides along with it.
 */
@Composable
internal fun BouncingClock(
    frame: WidgetFrame,
    positions: List<Pair<Float, Float>>,
    pillWidth: Float,
    pillHeight: Float,
    pillColor: Int,
    textSize: Float,
    pattern12: String,
    pattern24: String,
    format: ClockFormat,
    intervalMs: Int,
) {
    val context = LocalContext.current
    val pill = remember(frame.widthPx, frame.heightPx, pillColor) {
        val w = max(1, frame.px(pillWidth).toInt())
        val h = max(1, frame.px(pillHeight).toInt())
        androidx.core.graphics.createBitmap(w, h).also { b ->
            android.graphics.Canvas(b).drawRoundRect(
                RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor },
            )
        }
    }
    val (f12, f24) = when (format) {
        ClockFormat.SYSTEM -> pattern12 to pattern24
        ClockFormat.H12 -> pattern12 to pattern12
        ClockFormat.H24 -> pattern24 to pattern24
    }
    val views = RemoteViews(context.packageName, LoopStyle.QUICK.layout).apply {
        setInt(R.id.v2w_flipper, "setFlipInterval", intervalMs)
        positions.forEach { (x, y) ->
            addView(
                R.id.v2w_flipper,
                RemoteViews(context.packageName, R.layout.v2w_bounce_frame).apply {
                    setViewPadding(R.id.v2w_bounce_root, frame.x(x).toInt(), frame.y(y).toInt(), 0, 0)
                    setImageViewBitmap(R.id.v2w_bounce_pill, pill)
                    setCharSequence(R.id.v2w_text, "setFormat12Hour", f12)
                    setCharSequence(R.id.v2w_text, "setFormat24Hour", f24)
                    setTextViewTextSize(R.id.v2w_text, TypedValue.COMPLEX_UNIT_PX, frame.px(textSize))
                },
            )
        }
    }
    AndroidRemoteViews(views, GlanceModifier.fillMaxSize())
}

/** A still part drawn above loops (a button that water flows behind). */
@Composable
internal fun Part(frame: WidgetFrame, template: String, region: RectF, overrides: SvgOverrides) {
    val context = LocalContext.current
    val bitmap = remember(frame.widthPx, frame.heightPx, region, overrides) { WidgetPainter.part(context, template, frame, region, overrides) }
    Placed(frame, frame.x(region.left), frame.y(region.top), bitmap.width.toFloat(), bitmap.height.toFloat()) {
        Image(ImageProvider(bitmap), contentDescription = null, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
    }
}
