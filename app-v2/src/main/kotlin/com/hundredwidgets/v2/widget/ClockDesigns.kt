package com.hundredwidgets.v2.widget

import android.app.AlarmManager
import android.content.Context
import android.graphics.RectF
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Clocks and timers, batch 2 (2026-12-10). Time is always a live TextClock or Chronometer, so
 * these tick without updates; the motion around them is ViewFlipper loops.
 */

private val NONE = SvgOverrides()

// --- 14 Pendulum: serif time over a swinging pendulum ------------------------------------------

private const val PENDULUM = "14-pendulum"

/** One 1.2 s swing in eight frames, sampled on a sine so it eases at both ends. */
private val PENDULUM_FRAMES = listOf(0f, 11.3f, 16f, 11.3f, 0f, -11.3f, -16f, -11.3f).map {
    SvgOverrides(only = setOf("pendulum"), transforms = mapOf("pendulum" to rotateAbout(it, 170f, 146f)))
}

@Composable
internal fun Pendulum(ctx: MotionRenderContext) {
    val context = LocalContext.current
    Face(PENDULUM, 340f, 340f, SvgOverrides(hidden = setOf("pendulum")), context.getString(R.string.mw_14_pendulum), openClock()) { frame ->
        Loop(frame, PENDULUM, RectF(100f, 138f, 240f, 310f), PENDULUM_FRAMES, intervalMs = 150, style = LoopStyle.QUICK)
        LiveClock(frame, LiveFont.SERIF, "h:mm", "H:mm", ctx.clockFormat, 170f, 116f, 104f, 0xFFF4EFE3.toInt(), centered = true)
        LiveClock(frame, LiveFont.INTER_CAPS, "a", "", ctx.clockFormat, 283.9f, 56f, 14f, 0xFFB9B2D9.toInt(), centered = false)
    }
}

// --- 16 Breathe: a box-breathing guide that runs by itself --------------------------------------

private const val BREATHE = "16-breathe"

@Composable
internal fun Breathe(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val overrides = remember {
        SvgOverrides(texts = mapOf("title" to context.getString(R.string.v2w_breathe_title)), hidden = setOf("petals", "core", "phase"))
    }
    // Four 4-second phases; the flower grows and shrinks over the 2.5 s fades.
    val petals = remember {
        listOf(1f, 1f, 0.5f, 0.5f).map { s ->
            SvgOverrides(only = setOf("petals", "core"), transforms = mapOf("petals" to scaleAbout(s, s, 170f, 146f)))
        }
    }
    val labels = remember {
        listOf(R.string.v2w_breathe_in, R.string.v2w_breathe_hold, R.string.v2w_breathe_out, R.string.v2w_breathe_hold).map {
            SvgOverrides(only = setOf("phase"), texts = mapOf("phase" to context.getString(it)))
        }
    }
    Face(BREATHE, 340f, 340f, overrides, context.getString(R.string.mw_16_breathe), null) { frame ->
        Loop(frame, BREATHE, RectF(60f, 26f, 280f, 266f), petals, intervalMs = 4_000, style = LoopStyle.BREATH, resolution = 0.8f)
        Loop(frame, BREATHE, RectF(30f, 268f, 310f, 318f), labels, intervalMs = 4_000, style = LoopStyle.BREATH)
    }
}

// --- 17 Binary clock: live dots from a generated font --------------------------------------------

private val BINARY_COLUMNS = listOf(Triple(69f, "hh", "HH"), Triple(170f, "mm", "mm"), Triple(271f, "ss", "ss"))

@Composable
internal fun BinaryClock(ctx: MotionRenderContext) {
    val context = LocalContext.current
    Face("17-binary-clock", 340f, 340f, NONE, context.getString(R.string.mw_17_binary_clock), openClock()) { frame ->
        Box(GlanceModifier.fillMaxSize()) {
            for ((x, p12, p24) in BINARY_COLUMNS) {
                LiveClock(frame, LiveFont.BINARY_HALO, p12, p24, ctx.clockFormat, x, 243f, 46f, 0x33FFB21A, centered = true)
                LiveClock(frame, LiveFont.BINARY_DOT, p12, p24, ctx.clockFormat, x, 243f, 46f, 0xFFFFB21A.toInt(), centered = true)
            }
            LiveClock(frame, LiveFont.MONO, "h:mm", "HH:mm", ctx.clockFormat, 44f, 309f, 20f, 0xFFFFB21A.toInt(), centered = false)
        }
    }
}

// --- 18 Kinetic clock -------------------------------------------------------------------------

private const val KINETIC_LIME = 0xFFD7FF3E.toInt()

@Composable
internal fun KineticClock(ctx: MotionRenderContext) {
    val context = LocalContext.current
    Face("18-kinetic-clock", 340f, 340f, NONE, context.getString(R.string.mw_18_kinetic_clock), openClock()) { frame ->
        LiveClock(frame, LiveFont.KINETIC, "hh", "HH", ctx.clockFormat, 24f, 143f, 136f, KINETIC_LIME, centered = false)
        LiveClock(frame, LiveFont.KINETIC, "mm", "mm", ctx.clockFormat, 24f, 287f, 136f, KINETIC_LIME, centered = false)
        LiveDayColumn(frame, 297f, 33f, 240f, 15f, KINETIC_LIME)
    }
}

// --- 19 Countdown to the new year -------------------------------------------------------------

@Composable
internal fun Countdown(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val next = LocalDate.of(today.year + 1, 1, 1)
    val days = ChronoUnit.DAYS.between(today, next).toInt()
    val overrides = SvgOverrides(
        texts = mapOf(
            "days" to "$days",
            "daysLabel" to context.resources.getQuantityString(R.plurals.v2w_countdown_label, days, next.year),
        ),
        // The ring fills as the year goes by.
        paths = mapOf("ring" to ringArc((today.dayOfYear - 1f) / today.lengthOfYear())),
    )
    val midnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val description = context.resources.getQuantityString(R.plurals.v2w_countdown_label, days, next.year).let { "$days $it" }
    Face("19-countdown", 340f, 340f, overrides, description, null) { frame ->
        // Hours, minutes and seconds left today; the day count above changes at midnight.
        LiveCountdown(frame, midnight, "%s", 170f, 301f, 18f, 0xFFC9D4EE.toInt(), LiveFont.TIMER_MONO)
    }
}

/** An arc of the 104 px ring from its start, [fraction] of the way round. */
private fun ringArc(fraction: Float): String {
    val f = fraction.coerceIn(0.002f, 0.998f)
    val angle = 2 * PI * f
    val x = 170 + 104 * cos(angle)
    val y = 146 + 104 * sin(angle)
    return String.format(Locale.US, "M274 146A104 104 0 %d 1 %.2f %.2f", if (f > 0.5f) 1 else 0, x, y)
}

// --- 20 Sunrise alarm: the next alarm, with its wake-up light half an hour before ---------------

@Composable
internal fun SunriseAlarm(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val alarm = remember(ctx.tick, ctx.clockFormat) { nextAlarmParts(context, ctx.clockFormat) }
    val overrides = if (alarm != null) {
        SvgOverrides(texts = mapOf("time" to alarm.time, "light" to context.getString(R.string.v2w_sunrise_light, alarm.light), "day" to alarm.day))
    } else {
        SvgOverrides(
            texts = mapOf("time" to context.getString(R.string.v2w_sunrise_off), "light" to context.getString(R.string.v2w_sunrise_none), "day" to context.getString(R.string.v2w_sunrise_open)),
            fills = mapOf("track" to 0xFF3A3A3C.toInt(), "knob" to 0xFF8E8E93.toInt()),
            transforms = mapOf("knob" to translate(-32f, 0f)),
        )
    }
    val description = alarm?.let { "${it.time}, ${it.day}" } ?: context.getString(R.string.v2w_sunrise_none)
    Face("20-sunrise-alarm", 760f, 340f, overrides, description, openClock())
}

private class AlarmParts(val time: String, val light: String, val day: String)

private fun nextAlarmParts(context: Context, format: ClockFormat): AlarmParts? {
    val info = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
    val at = Instant.ofEpochMilli(info.triggerTime).atZone(ZoneId.systemDefault())
    val h24 = is24(context, format)
    val locale = Locale.getDefault()
    val time = at.format(DateTimeFormatter.ofPattern(if (h24) "H:mm" else "h:mm"))
    val light = timeOfDay(context, info.triggerTime - 30 * 60_000, format)
    val weekday = at.format(DateTimeFormatter.ofPattern("EEEE", locale))
    val day = when (ChronoUnit.DAYS.between(LocalDate.now(), at.toLocalDate())) {
        0L -> context.getString(R.string.v2w_today)
        1L -> context.getString(R.string.v2w_tomorrow, weekday)
        else -> at.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMM")))
    }
    return AlarmParts(time, light, day)
}

// --- 38 Bounce clock: the time rides a bouncing pill ---------------------------------------------

/** Two hops right, two hops back; the pill's top-left corner in design px. */
private val BOUNCE_PATH = listOf(
    34f to 270f, 64f to 190f, 94f to 150f, 124f to 190f, 154f to 270f,
    184f to 190f, 154f to 150f, 124f to 190f, 94f to 270f, 64f to 190f,
)

@Composable
internal fun BounceClock(ctx: MotionRenderContext) {
    val context = LocalContext.current
    Face("38-bounce-clock", 340f, 340f, NONE, context.getString(R.string.mw_38_bounce_clock), openClock()) { frame ->
        BouncingClock(frame, BOUNCE_PATH, 136f, 58f, 0xFF928CFF.toInt(), 24f, "h:mm", "HH:mm", ctx.clockFormat, intervalMs = 240)
    }
}
