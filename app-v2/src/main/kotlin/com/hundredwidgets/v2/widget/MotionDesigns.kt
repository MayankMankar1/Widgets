package com.hundredwidgets.v2.widget

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Matrix
import android.graphics.RectF
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.hundredwidgets.core.model.CellSize
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import java.text.DecimalFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * A motion widget that works on the home screen. [id] is permanent (stored in each placed
 * widget's state): never rename or reuse one. [widgetId] links it to the in-app catalogue
 * (MotionWidgets).
 */
class MotionDesign(
    val id: String,
    val widgetId: String,
    val wide: Boolean,
    /** Redrawn on the refresh interval (battery level). */
    val periodic: Boolean = false,
    /** Redrawn at midnight (daily counters). */
    val daily: Boolean = false,
    /** Shows whether music is playing; redrawn after a play/pause tap. */
    val media: Boolean = false,
    /** Reads the step counter before each redraw. */
    val steps: Boolean = false,
    val content: @Composable (MotionRenderContext) -> Unit,
) {
    val size: CellSize get() = if (wide) CellSize.S4x2 else CellSize.S2x2
    val receiver: Class<out MotionWidgetReceiver>
        get() = if (wide) MotionWideReceiver::class.java else MotionSmallReceiver::class.java
}

object MotionDesigns {
    val all: List<MotionDesign> = listOf(
        MotionDesign("motion.odometer_clock", "11", wide = true) { Odometer(it) },
        MotionDesign("motion.orbit_clock", "12", wide = false) { Orbit(it) },
        MotionDesign("motion.hourglass", "13", wide = false, daily = true) { Hourglass(it) },
        MotionDesign("motion.hydration", "23", wide = false, daily = true) { Hydration(it) },
        MotionDesign("motion.battery", "42", wide = false, periodic = true) { Battery(it) },
        MotionDesign("motion.torch", "47", wide = false) { Torch(it) },
        // Batch 2 (2026-12-10)
        MotionDesign("motion.aurora", "06", wide = false) { Aurora(it) },
        MotionDesign("motion.night_sky", "09", wide = false, daily = true) { NightSky(it) },
        MotionDesign("motion.pendulum", "14", wide = false) { Pendulum(it) },
        MotionDesign("motion.breathe", "16", wide = false) { Breathe(it) },
        MotionDesign("motion.binary_clock", "17", wide = false) { BinaryClock(it) },
        MotionDesign("motion.kinetic_clock", "18", wide = false) { KineticClock(it) },
        MotionDesign("motion.countdown", "19", wide = false, daily = true) { Countdown(it) },
        MotionDesign("motion.sunrise_alarm", "20", wide = true, daily = true) { SunriseAlarm(it) },
        MotionDesign("motion.steps", "22", wide = false, periodic = true, daily = true, steps = true) { Steps(it) },
        MotionDesign("motion.streak_flame", "25", wide = false, daily = true) { StreakFlame(it) },
        MotionDesign("motion.mood", "26", wide = false, daily = true) { Mood(it) },
        MotionDesign("motion.plant_care", "27", wide = false, daily = true) { PlantCare(it) },
        MotionDesign("motion.caffeine", "28", wide = false, daily = true) { Caffeine(it) },
        MotionDesign("motion.pill_reminder", "29", wide = false, daily = true) { PillReminder(it) },
        MotionDesign("motion.equalizer", "31", wide = true, media = true) { Equalizer(it) },
        MotionDesign("motion.turntable", "32", wide = false, media = true) { Turntable(it) },
        MotionDesign("motion.cassette", "33", wide = false, media = true) { Cassette(it) },
        MotionDesign("motion.lava_lamp", "35", wide = false) { LavaLamp(it) },
        MotionDesign("motion.pixel_pet", "36", wide = false, periodic = true) { PixelPet(it) },
        MotionDesign("motion.daily_card", "37", wide = false, daily = true) { DailyCard(it) },
        MotionDesign("motion.bounce_clock", "38", wide = false) { BounceClock(it) },
        MotionDesign("motion.snake", "39", wide = false) { Snake(it) },
        MotionDesign("motion.compass", "44", wide = false) { Compass(it) },
        MotionDesign("motion.word_of_the_day", "48", wide = false, daily = true) { WordOfTheDay(it) },
        MotionDesign("motion.koi_pond", "49", wide = false, daily = true) { KoiPond(it) },
    )

    fun find(id: String): MotionDesign? = all.firstOrNull { it.id == id }

    fun forWidget(widgetId: String): MotionDesign? = all.firstOrNull { it.widgetId == widgetId }
}

internal fun today(): String = LocalDate.now().toString()

internal fun translate(dx: Float, dy: Float) = Matrix().apply { setTranslate(dx, dy) }

internal fun is24(context: Context, format: ClockFormat) = when (format) {
    ClockFormat.SYSTEM -> DateFormat.is24HourFormat(context)
    ClockFormat.H12 -> false
    ClockFormat.H24 -> true
}

internal fun openClock() = actionStartActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS))

// --- 11 Odometer clock ------------------------------------------------------------------------

private const val ODOMETER = "11-odometer-clock"

@Composable
private fun Odometer(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val next = remember(ctx.tick, ctx.clockFormat) { nextAlarm(context, ctx.clockFormat) }
    val overrides = if (next == null) SvgOverrides(hidden = setOf("next")) else SvgOverrides(texts = mapOf("next" to next))
    val date = remember { DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM") }
    Face(ODOMETER, 760f, 340f, overrides, context.getString(R.string.mw_11_odometer_clock), openClock()) { frame ->
        Box(GlanceModifier.fillMaxSize()) {
            // One TextClock per pair of tiles; its letter spacing puts one digit on each tile.
            LiveClock(frame, LiveFont.ODOMETER, "hh", "HH", ctx.clockFormat, 148f, 191f, 108f, BLACK, centered = true)
            LiveClock(frame, LiveFont.ODOMETER, "mm", "mm", ctx.clockFormat, 380f, 191f, 108f, BLACK, centered = true)
            LiveClock(frame, LiveFont.ODOMETER, "ss", "ss", ctx.clockFormat, 612f, 191f, 108f, BLACK, centered = true)
            LiveClock(frame, LiveFont.INTER, date, date, ctx.clockFormat, 54f, 53f, 18f, 0xFFD6EADC.toInt(), centered = false)
        }
        Box(GlanceModifier.fillMaxSize()) {
            // The split line across each tile sits above the digits, as on a flip clock.
            for (x in listOf(52f, 152f, 284f, 384f, 516f, 616f)) {
                Placed(frame, frame.x(x), frame.y(151f), frame.px(92f), max(1f, frame.px(2f))) {
                    Box(GlanceModifier.fillMaxSize().background(Color(0x33000000))) {}
                }
            }
        }
    }
}

private const val BLACK = 0xFF000000.toInt()

/** "Next alarm, 7:00 AM" (or with the day when it's more than a day away); null with no alarm. */
private fun nextAlarm(context: Context, format: ClockFormat): String? {
    val info = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
    val at = Instant.ofEpochMilli(info.triggerTime).atZone(ZoneId.systemDefault())
    val soon = Duration.between(Instant.now(), at.toInstant()) < Duration.ofHours(20)
    val skeleton = (if (soon) "" else "EEE") + (if (is24(context, format)) "HHmm" else "hmma")
    val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
    return context.getString(R.string.v2w_next_alarm, at.format(DateTimeFormatter.ofPattern(pattern)))
}

// --- 12 Orbit clock ---------------------------------------------------------------------------

@Composable
private fun Orbit(ctx: MotionRenderContext) {
    val context = LocalContext.current
    Face("12-orbit-clock", 340f, 340f, SvgOverrides(), context.getString(R.string.mw_12_orbit_clock), openClock()) { frame ->
        // The three dots are the clock's hands: hour, minute and (Android 12+) second, exactly
        // the design's 12 h, 1 h and 1 min orbits.
        AnalogParts(frame, R.layout.v2w_orbit_hands, 340f)
        LiveClock(frame, LiveFont.ORBIT, "h:mm", "H:mm", ctx.clockFormat, 170f, 185f, 50f, 0xFFD8D4EB.toInt(), centered = true)
        LiveClock(frame, LiveFont.INTER_CAPS, "a", "", ctx.clockFormat, 170f, 208f, 14f, 0xFFEDEDEA.toInt(), centered = true)
    }
}

// --- 42 Battery -------------------------------------------------------------------------------

private const val BATTERY = "42-battery"

@Composable
private fun Battery(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val b = remember(ctx.tick) { readBattery(context) }
    val f = b.level / 100f
    val low = !b.charging && b.level <= 15
    val state = context.getString(
        when {
            b.charging && b.level >= 100 -> R.string.v2w_battery_full
            b.charging -> R.string.v2w_battery_charging
            low -> R.string.v2w_battery_low
            else -> R.string.v2w_battery_on
        },
    )
    val overrides = SvgOverrides(
        texts = mapOf(
            "pct" to context.getString(R.string.v2w_percent, b.level),
            "state" to state,
            "detail" to (b.fullBy?.let { context.getString(R.string.v2w_battery_full_by, it) } ?: ""),
        ),
        // The liquid's surface follows the level inside the 198 px tall cell.
        transforms = mapOf("level" to translate(0f, (266f - 198f * f) - 136f)),
        fills = buildMap {
            put("state", if (b.charging) 0xFF39E58C.toInt() else if (low) 0xFFFF6B5E.toInt() else 0xFFA6ADB8.toInt())
            if (low) {
                put("wave1", 0xFFB8463B.toInt())
                put("wave2", 0xFFFF6B5E.toInt())
            }
        },
        hidden = setOf("bolt"),
    )
    val description = context.getString(R.string.v2w_battery_description, b.level, state)
    Face(BATTERY, 340f, 340f, overrides, description, actionStartActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))) { frame ->
        if (b.charging) {
            // The bolt breathes while charging, as in the design (1.4 s).
            Loop(frame, BATTERY, RectF(100f, 172f, 142f, 248f), BOLT_FRAMES, intervalMs = 700)
        }
    }
}

private val BOLT_FRAMES = listOf(1f, 0.45f).map { SvgOverrides(only = setOf("bolt"), opacity = mapOf("bolt" to it)) }

private class BatteryState(val level: Int, val charging: Boolean, val fullBy: String?)

private fun readBattery(context: Context): BatteryState {
    val manager = context.getSystemService(BatteryManager::class.java)
    val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
    // The sticky status broadcast says "charging" as soon as power is in; BatteryManager.isCharging
    // waits until the system sees the level rise, which on a slow USB charge can take minutes.
    val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL ||
        manager?.isCharging == true
    val fullBy = if (charging && level < 100 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        manager?.computeChargeTimeRemaining()?.takeIf { it > 0 }?.let { remaining ->
            val at = Instant.now().plusMillis(remaining).atZone(ZoneId.systemDefault())
            val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), if (DateFormat.is24HourFormat(context)) "HHmm" else "hmma")
            at.format(DateTimeFormatter.ofPattern(pattern))
        }
    } else {
        null
    }
    return BatteryState(level, charging, fullBy)
}

// --- 13 Hourglass (focus timer) ---------------------------------------------------------------

private const val HOURGLASS = "13-hourglass"
internal const val FOCUS_MINUTES = 25L
private const val FOCUS_ROUNDS = 4

@Composable
private fun Hourglass(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val end = ctx.state[WidgetKeys.FOCUS_END] ?: 0L
    val round = if (ctx.state[WidgetKeys.FOCUS_DAY] == today()) ctx.state[WidgetKeys.FOCUS_ROUND] ?: 1 else 1
    val running = end > now
    val finished = end in 1..now
    val total = FOCUS_MINUTES * 60_000f
    val progress = when {
        running -> (1f - (end - now) / total).coerceIn(0f, 1f)
        finished -> 1f
        else -> 0f
    }
    val title = when {
        running -> ""
        finished && round >= FOCUS_ROUNDS -> context.resources.getQuantityString(R.plurals.v2w_focus_all_done, FOCUS_ROUNDS, FOCUS_ROUNDS)
        finished -> context.getString(R.string.v2w_focus_done, round)
        else -> context.getString(R.string.v2w_focus_idle, FOCUS_MINUTES)
    }
    val sub = when {
        running -> context.getString(R.string.v2w_focus_round, round, FOCUS_ROUNDS)
        finished && round >= FOCUS_ROUNDS -> context.getString(R.string.v2w_focus_again)
        finished -> context.getString(R.string.v2w_focus_next, round + 1)
        else -> context.getString(R.string.v2w_focus_start, round, FOCUS_ROUNDS)
    }
    val overrides = SvgOverrides(
        texts = mapOf("title" to title, "sub" to sub),
        // Sand drains from the top chamber into the bottom one; a snapshot at each redraw.
        transforms = mapOf(
            "sandTop" to Matrix().apply { setScale(1f, 1f - progress, 170f, 146f) },
            "sandBottom" to Matrix().apply { setScale(1f, progress, 170f, 240f) },
        ),
        hidden = setOf("stream"),
    )
    val description = if (running) context.getString(R.string.v2w_focus_round, round, FOCUS_ROUNDS) else "$title. $sub"
    Face(HOURGLASS, 340f, 340f, overrides, description, actionRunCallback<FocusTap>()) { frame ->
        if (running) {
            LiveCountdown(frame, end, context.getString(R.string.v2w_focus_left), 170f, 290f, 24f, 0xFFF3E9D2.toInt())
            Loop(frame, HOURGLASS, RectF(166f, 144f, 174f, 240f), STREAM_FRAMES, intervalMs = 180, style = LoopStyle.QUICK)
        }
    }
}

private val STREAM_FRAMES = listOf(0f, -2.5f, -5f, -7.5f).map { SvgOverrides(only = setOf("stream"), dashOffsets = mapOf("stream" to it)) }

/** Tap: start a 25-minute round, stop a running one, or start the next round after one ends. */
class FocusTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val now = System.currentTimeMillis()
        var newEnd = 0L
        updateAppWidgetState(context, glanceId) { p ->
            val day = today()
            if (p[WidgetKeys.FOCUS_DAY] != day) {
                p[WidgetKeys.FOCUS_DAY] = day
                p[WidgetKeys.FOCUS_ROUND] = 1
                if ((p[WidgetKeys.FOCUS_END] ?: 0L) <= now) p[WidgetKeys.FOCUS_END] = 0L
            }
            val end = p[WidgetKeys.FOCUS_END] ?: 0L
            val round = p[WidgetKeys.FOCUS_ROUND] ?: 1
            newEnd = when {
                end > now -> 0L
                end != 0L -> {
                    p[WidgetKeys.FOCUS_ROUND] = if (round >= FOCUS_ROUNDS) 1 else round + 1
                    now + FOCUS_MINUTES * 60_000
                }
                else -> now + FOCUS_MINUTES * 60_000
            }
            p[WidgetKeys.FOCUS_END] = newEnd
        }
        MotionWidget().update(context, glanceId)
        WidgetUpdates.scheduleFocusEnd(context, glanceId, newEnd)
        WidgetUpdates.scheduleMidnight(context)
    }
}

// --- 23 Hydration -----------------------------------------------------------------------------

private const val HYDRATION = "23-hydration"
private const val WATER_GOAL_ML = 2500
private const val WATER_STEP_ML = 250

@Composable
private fun Hydration(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val ml = if (ctx.state[WidgetKeys.WATER_DAY] == today()) ctx.state[WidgetKeys.WATER_ML] ?: 0 else 0
    val f = (ml / WATER_GOAL_ML.toFloat()).coerceIn(0f, 1f)
    val surface = 320f - 185f * f
    val dy = surface - 158f
    val overrides = SvgOverrides(
        texts = mapOf(
            "amount" to context.getString(R.string.v2w_water_amount, litres(ml)),
            "goal" to if (ml >= WATER_GOAL_ML) context.getString(R.string.v2w_water_reached) else context.getString(R.string.v2w_water_goal, litres(WATER_GOAL_ML)),
            "button" to context.getString(R.string.v2w_water_add, WATER_STEP_ML),
        ),
        // The face keeps a still copy of the water (frame 0), so the loop's cross-fades never
        // dip to black; the button is drawn again above the loop.
        transforms = mapOf("water" to translate(0f, dy), "wave2" to translate(-85f, 0f)),
        hidden = setOf("buttonBg", "button"),
    )
    val waves = remember(dy) {
        (0 until 4).map { i ->
            SvgOverrides(
                only = setOf("water"),
                transforms = mapOf(
                    "water" to translate(0f, dy),
                    "wave1" to translate(-21.25f * i, 0f),
                    // Rightward, one 85 px period early so the path's left end never shows.
                    "wave2" to translate(21.25f * i - 85f, 0f),
                ),
            )
        }
    }
    val button = remember(overrides) { overrides.copy(hidden = emptySet(), only = setOf("buttonBg", "button")) }
    val description = context.getString(R.string.v2w_water_description, litres(ml), litres(WATER_GOAL_ML))
    Face(HYDRATION, 340f, 340f, overrides, description, actionRunCallback<AddWater>()) { frame ->
        Loop(frame, HYDRATION, RectF(0f, max(0f, surface - 18f), 340f, 340f), waves, intervalMs = 650)
        Part(frame, HYDRATION, RectF(26f, 258f, 168f, 314f), button)
    }
}

/** 250 → "0.25", 1500 → "1.5", 2000 → "2", in the phone's number format. */
private fun litres(ml: Int): String = DecimalFormat("0.##").format(ml / 1000.0)

/** Tap: add a glass (250 ml) to today's total; a new day starts from zero. */
class AddWater : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { p ->
            val day = today()
            val current = if (p[WidgetKeys.WATER_DAY] == day) p[WidgetKeys.WATER_ML] ?: 0 else 0
            p[WidgetKeys.WATER_ML] = current + WATER_STEP_ML
            p[WidgetKeys.WATER_DAY] = day
        }
        MotionWidget().update(context, glanceId)
        WidgetUpdates.scheduleMidnight(context)
    }
}

// --- 47 Torch ---------------------------------------------------------------------------------

private const val TORCH = "47-torch"

@Composable
private fun Torch(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val on = ctx.state[WidgetKeys.TORCH_ON] == true
    val overrides = SvgOverrides(
        texts = mapOf("state" to context.getString(if (on) R.string.v2w_torch_on else R.string.v2w_torch_off)),
        hidden = if (on) SPARKS else setOf("beam"),
        fills = if (on) emptyMap() else mapOf("state" to 0xFF8E8E93.toInt(), "lamp" to 0xFF3A3A3C.toInt(), "lens" to 0xFF9A9A9E.toInt()),
    )
    val description = context.getString(R.string.v2w_torch_description, context.getString(if (on) R.string.v2w_torch_on else R.string.v2w_torch_off))
    Face(TORCH, 340f, 340f, overrides, description, actionRunCallback<ToggleTorch>()) { frame ->
        if (on) Loop(frame, TORCH, RectF(70f, 0f, 270f, 210f), SPARKLE_FRAMES, intervalMs = 650)
    }
}

private val SPARKS = (0 until 12).map { "spark$it" }.toSet()

/** The beam's dust twinkling: each frame dims a different third of the specks. */
private val SPARKLE_FRAMES = (0 until 3).map { k ->
    SvgOverrides(
        only = SPARKS,
        opacity = (0 until 12).associate { i -> "spark$i" to listOf(0.25f, 0.65f, 1f)[(i + k) % 3] },
    )
}

/** Tap: torch on or off. Uses CameraManager.setTorchMode, which needs no camera permission. */
class ToggleTorch : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val on = getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, glanceId)[WidgetKeys.TORCH_ON] == true
        if (!TorchControl.set(context, !on)) return
        updateAppWidgetState(context, glanceId) { it[WidgetKeys.TORCH_ON] = !on }
        MotionWidget().update(context, glanceId)
    }
}
