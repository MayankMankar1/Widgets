package com.hundredwidgets.v2.widget

import android.content.Intent
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.LocalContext
import androidx.glance.appwidget.action.actionStartActivity
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/*
 * Habits, batch 2 (2026-12-10). Each keeps its own small state (Glance state per widget) and
 * changes on a tap; daily counters start again at midnight.
 */

private fun yesterday(): String = LocalDate.now().minusDays(1).toString()

// --- 25 Streak flame: tap once a day to keep the flame alive ------------------------------------

private const val STREAK = "25-streak-flame"

private val FLAME_FRAMES = listOf(1f to 1f, 0.97f to 1.05f, 1.02f to 0.97f, 0.98f to 1.03f).map { (sx, sy) ->
    SvgOverrides(only = setOf("flame"), transforms = mapOf("flame" to scaleAbout(sx, sy, 206f, 300f)))
}

@Composable
internal fun StreakFlame(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val last = ctx.state[WidgetKeys.STREAK_LAST]
    val alive = last == today() || last == yesterday()
    val count = if (alive) ctx.state[WidgetKeys.STREAK_COUNT] ?: 0 else 0
    val best = maxOf(ctx.state[WidgetKeys.STREAK_BEST] ?: 0, count)
    val label = when {
        last == today() -> R.string.v2w_streak_done
        count > 0 -> R.string.v2w_streak_due
        else -> R.string.v2w_streak_start
    }
    val overrides = SvgOverrides(
        texts = mapOf("count" to "$count", "label" to context.getString(label), "best" to context.getString(R.string.v2w_streak_best, best)),
        // Lit while the streak lives (and flickering); dim and still once it's out.
        hidden = if (count > 0) setOf("flame") else emptySet(),
        opacity = if (count > 0) emptyMap() else mapOf("flame" to 0.3f),
    )
    Face(STREAK, 340f, 340f, overrides, "$count ${context.getString(label)}", tap("streak")) { frame ->
        if (count > 0) Loop(frame, STREAK, RectF(118f, 70f, 300f, 312f), FLAME_FRAMES, intervalMs = 180, style = LoopStyle.QUICK, resolution = 0.8f)
    }
}

// --- 26 Mood: tap to say how you feel; a check-in streak counts the days -------------------------

private const val MOOD = "26-mood"
internal const val MOOD_COUNT = 5

private class MoodLook(val label: Int, val colors: IntArray, val smileY: Float)

private val MOODS = listOf(
    MoodLook(R.string.v2w_mood_calm, intArrayOf(0xFFF472B6.toInt(), 0xFF8B5CF6.toInt()), 166f),
    MoodLook(R.string.v2w_mood_happy, intArrayOf(0xFFFDE047.toInt(), 0xFFFB923C.toInt()), 175f),
    MoodLook(R.string.v2w_mood_tired, intArrayOf(0xFF93C5FD.toInt(), 0xFF6366F1.toInt()), 155f),
    MoodLook(R.string.v2w_mood_low, intArrayOf(0xFF94A3B8.toInt(), 0xFF475569.toInt()), 141f),
    MoodLook(R.string.v2w_mood_energised, intArrayOf(0xFF86EFAC.toInt(), 0xFF10B981.toInt()), 178f),
)

@Composable
internal fun Mood(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val mood = MOODS[(ctx.state[WidgetKeys.MOOD] ?: 0).mod(MOODS.size)]
    val last = ctx.state[WidgetKeys.MOOD_LAST]
    val days = if (last == today() || last == yesterday()) ctx.state[WidgetKeys.MOOD_DAYS] ?: 0 else 0
    val streak = if (last == today()) {
        context.resources.getQuantityString(R.plurals.v2w_mood_days, days, days)
    } else {
        context.getString(R.string.v2w_mood_tap)
    }
    val base = SvgOverrides(
        texts = mapOf("mood" to context.getString(mood.label), "streak" to streak),
        paths = mapOf("smile" to "M152 150 Q 170 ${mood.smileY} 188 150"),
        gradients = mapOf("w26g0" to mood.colors),
    )
    // The blob breathes; its smile goes with it.
    val frames = remember(base) {
        listOf(1f to 1f, 1.03f to 0.98f, 0.98f to 1.03f).map { (sx, sy) ->
            base.copy(only = setOf("blob", "smile"), transforms = mapOf("blob" to scaleAbout(sx, sy, 170f, 134f)))
        }
    }
    Face(MOOD, 340f, 340f, base.copy(hidden = setOf("blob", "smile")), "${context.getString(mood.label)}. $streak", tap("mood")) { frame ->
        Loop(frame, MOOD, RectF(70f, 14f, 270f, 258f), frames, intervalMs = 900, resolution = 0.75f)
    }
}

// --- 27 Plant care: tap when you water it; it tells you when it's next due ----------------------

private const val PLANT = "27-plant-care"
private const val WATER_EVERY_DAYS = 3

/** The sun's rays turning: rays repeat every 45°, so three 15° steps loop seamlessly. */
private val RAY_FRAMES = listOf(0f, 15f, 30f).map {
    SvgOverrides(only = setOf("rays"), transforms = mapOf("rays" to rotateAbout(it, 276f, 64f)))
}

@Composable
internal fun PlantCare(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val watered = ctx.state[WidgetKeys.PLANT_WATERED] ?: 0L
    val due = if (watered == 0L) null else WATER_EVERY_DAYS - ChronoUnit.DAYS.between(LocalDate.parse(dayOf(watered)), LocalDate.now()).toInt()
    val status = when {
        due == null -> context.getString(R.string.v2w_plant_first)
        due >= 2 -> context.resources.getQuantityString(R.plurals.v2w_plant_in, due, due)
        due == 1 -> context.getString(R.string.v2w_plant_tomorrow)
        due == 0 -> context.getString(R.string.v2w_plant_today)
        else -> context.resources.getQuantityString(R.plurals.v2w_plant_thirsty, -due, -due)
    }
    val overrides = SvgOverrides(
        texts = mapOf("name" to context.getString(R.string.v2w_plant_name), "status" to status),
        fills = if (due != null && due < 0) mapOf("status" to 0xFFFF8A65.toInt()) else emptyMap(),
        hidden = setOf("rays"),
    )
    Face(PLANT, 340f, 340f, overrides, "${context.getString(R.string.v2w_plant_name)}. $status", tap("plant")) { frame ->
        Loop(frame, PLANT, RectF(224f, 12f, 328f, 116f), RAY_FRAMES, intervalMs = 500, style = LoopStyle.QUICK)
    }
}

// --- 28 Caffeine: cups today, the last one, and the afternoon cut-off ----------------------------

private const val CAFFEINE = "28-caffeine"
private val STEAM = setOf("steam0", "steam1", "steam2")

/** Each wisp rises and fades, a quarter-cycle apart from the next. */
private val STEAM_FRAMES = (0 until 4).map { k ->
    SvgOverrides(
        only = STEAM,
        transforms = (0..2).associate { i -> "steam$i" to translate(0f, -6f * ((k + i) % 4)) },
        opacity = (0..2).associate { i -> "steam$i" to listOf(0.15f, 0.55f, 0.8f, 0.4f)[(k + i) % 4] },
    )
}

@Composable
internal fun Caffeine(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val cups = if (ctx.state[WidgetKeys.COFFEE_DAY] == today()) ctx.state[WidgetKeys.COFFEE_CUPS] ?: 0 else 0
    val cutoff = LocalTime.of(16, 0).atDate(LocalDate.now()).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val cutoffText = timeOfDay(context, cutoff, ctx.clockFormat)
    val last = if (cups > 0) {
        context.getString(R.string.v2w_coffee_last, timeOfDay(context, ctx.state[WidgetKeys.COFFEE_LAST] ?: 0L, ctx.clockFormat), cutoffText)
    } else {
        context.getString(R.string.v2w_coffee_none, cutoffText)
    }
    val cupsText = context.resources.getQuantityString(R.plurals.v2w_coffee_cups, cups, cups)
    val overrides = SvgOverrides(texts = mapOf("cups" to cupsText, "last" to last), hidden = STEAM)
    Face(CAFFEINE, 340f, 340f, overrides, "$cupsText. $last", tap("coffee")) { frame ->
        if (cups > 0) Loop(frame, CAFFEINE, RectF(112f, 118f, 228f, 186f), STEAM_FRAMES, intervalMs = 380)
    }
}

// --- 29 Pill reminder: mark today's pill as taken -------------------------------------------------

private const val PILL = "29-pill-reminder"

/** A little wiggle while the pill is still due. */
private val WIGGLE_FRAMES = listOf(0f, 5f, 0f, -5f).map {
    SvgOverrides(only = setOf("capsule"), transforms = mapOf("capsule" to rotateAbout(it, 170f, 108f)))
}

@Composable
internal fun PillReminder(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val taken = ctx.state[WidgetKeys.PILL_DAY] == today()
    val dueAt = LocalTime.of(9, 0).atDate(LocalDate.now()).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val due = if (taken) {
        context.getString(R.string.v2w_pill_taken_at, timeOfDay(context, ctx.state[WidgetKeys.PILL_AT] ?: 0L, ctx.clockFormat))
    } else {
        context.getString(R.string.v2w_pill_due, timeOfDay(context, dueAt, ctx.clockFormat))
    }
    val overrides = SvgOverrides(
        texts = mapOf(
            "name" to context.getString(R.string.v2w_pill_name),
            "due" to due,
            "button" to context.getString(if (taken) R.string.v2w_pill_taken else R.string.v2w_pill_mark),
        ),
        fills = mapOf(
            "buttonBg" to if (taken) 0xFF2F6BFF.toInt() else 0xFFCCD6E9.toInt(),
            "button" to if (taken) 0xFFFFFFFF.toInt() else 0xFF0A0A0B.toInt(),
            "due" to 0xFF8E98AE.toInt(),
        ),
        hidden = if (taken) emptySet() else setOf("capsule"),
    )
    Face(PILL, 340f, 340f, overrides, "${context.getString(R.string.v2w_pill_name)}. $due", tap("pill")) { frame ->
        if (!taken) Loop(frame, PILL, RectF(78f, 36f, 262f, 180f), WIGGLE_FRAMES, intervalMs = 320, style = LoopStyle.QUICK)
    }
}

// --- 22 Steps: today's steps from the phone's step counter ---------------------------------------

private const val STEP_GOAL = 8_000
private const val FOOTPRINTS = 9

@Composable
internal fun Steps(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val allowed = StepCounter.allowed(context)
    val sensor = remember { StepCounter.hasSensor(context) }
    val steps = remember(ctx.tick) { StepCounter.today(context) }
    val progress = ((steps ?: 0) / STEP_GOAL.toFloat()).coerceIn(0f, 1f)
    val (number, label) = when {
        !sensor -> "--" to context.getString(R.string.v2w_steps_no_sensor)
        !allowed -> "--" to context.getString(R.string.v2w_steps_ask)
        else -> NumberFormat.getIntegerInstance().format(steps ?: 0) to
            context.getString(R.string.v2w_steps_label, (progress * 100).toInt())
    }
    // The trail of footprints grows with the day's progress.
    val lit = if (allowed && sensor) ceil(progress * FOOTPRINTS).toInt() else 0
    val overrides = SvgOverrides(
        texts = mapOf("steps" to number, "label" to label),
        opacity = (lit until FOOTPRINTS).associate { "foot$it" to 0.18f },
    )
    val onClick = if (allowed || !sensor) tap("steps") else actionStartActivity(Intent(context, StepsPermissionActivity::class.java))
    Face("22-steps", 340f, 340f, overrides, "$number $label", onClick)
}
