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
) {
    val context = LocalContext.current
    val font = LiveFont.TIMER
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

/**
 * A looping part: [frames] of the elements inside [region] (design px), which a ViewFlipper on
 * the home screen cross-fades through every [intervalMs]. The face should hide those elements.
 */
@Composable
internal fun Loop(
    frame: WidgetFrame,
    template: String,
    region: RectF,
    frames: List<SvgOverrides>,
    intervalMs: Int,
    quick: Boolean = false,
) {
    val context = LocalContext.current
    val bitmaps = remember(frame.widthPx, frame.heightPx, region, frames) {
        frames.map { WidgetPainter.part(context, template, frame, region, it) }
    }
    val views = RemoteViews(context.packageName, if (quick) R.layout.v2w_loop_quick else R.layout.v2w_loop).apply {
        setInt(R.id.v2w_flipper, "setFlipInterval", intervalMs)
        bitmaps.forEach { bitmap ->
            addView(R.id.v2w_flipper, RemoteViews(context.packageName, R.layout.v2w_loop_frame).apply { setImageViewBitmap(R.id.v2w_frame, bitmap) })
        }
    }
    val first = bitmaps.first()
    Placed(frame, frame.x(region.left), frame.y(region.top), first.width.toFloat(), first.height.toFloat()) {
        AndroidRemoteViews(views, GlanceModifier.fillMaxSize())
    }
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
