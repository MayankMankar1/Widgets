package com.hundredwidgets.v2.widget

import android.graphics.RectF
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.LocalContext
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import java.time.LocalDate
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Tools and sky, batch 2 (2026-12-10). No network and no location: the moon is computed from
 * the date, the heading is read on a tap, the word comes from a bundled list.
 */

// --- 48 Word of the day ------------------------------------------------------------------------

private const val WORD = "48-word-of-the-day"
private const val MONO_ADVANCE = 28.8f // DM Mono: 0.6 em at 48 px

@Composable
internal fun WordOfTheDay(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val parts = remember(today) { DailyContent.word(context, today) }
    val (word, pron, def0, def1) = parts
    val def2 = parts[4]
    val origin = parts[5]
    // The typing cursor sits right after the word and blinks.
    val dx = 30f + MONO_ADVANCE * word.length + 0.7f - 232.3f
    val overrides = SvgOverrides(
        texts = mapOf("word" to word, "pron" to pron, "def0" to def0, "def1" to def1, "def2" to def2, "origin" to origin),
        hidden = setOf("cursor"),
    )
    val blink = remember(dx) {
        listOf(1f, 0f).map { SvgOverrides(only = setOf("cursor"), transforms = mapOf("cursor" to translate(dx, 0f)), opacity = mapOf("cursor" to it)) }
    }
    Face(WORD, 340f, 340f, overrides, "$word, $pron. $def0 $def1 $def2", null) { frame ->
        Loop(frame, WORD, RectF(229f + dx, 74f, 239f + dx, 138f), blink, intervalMs = 530, style = LoopStyle.INSTANT)
    }
}

// --- 49 Koi pond: two koi circle the pond; tap to feed them -------------------------------------

private const val KOI = "49-koi-pond"

private val KOI_FRAMES = (0 until 12).map { k ->
    SvgOverrides(
        only = setOf("fish0", "fish1"),
        pre = mapOf("fish0" to rotateAbout(k * 30f, 170f, 176f), "fish1" to rotateAbout(k * 30f, 170f, 176f)),
    )
}

@Composable
internal fun KoiPond(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val fed = ctx.state[WidgetKeys.KOI_FED] ?: 0L
    val status = if (fed != 0L && dayOf(fed) == today()) {
        context.getString(R.string.v2w_koi_fed, timeOfDay(context, fed, ctx.clockFormat))
    } else {
        context.getString(R.string.v2w_koi_tap)
    }
    val overrides = SvgOverrides(texts = mapOf("status" to status), hidden = setOf("fish0", "fish1"))
    Face(KOI, 340f, 340f, overrides, status, tap("koi")) { frame ->
        Loop(frame, KOI, RectF(0f, 0f, 340f, 340f), KOI_FRAMES, intervalMs = 300, style = LoopStyle.QUICK, resolution = 0.45f)
    }
}

// --- 44 Compass: tap to read your heading -------------------------------------------------------

@Composable
internal fun Compass(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val heading = ctx.state[WidgetKeys.COMPASS_HEADING]
    val overrides = if (heading == null) {
        SvgOverrides(texts = mapOf("heading" to "--°", "direction" to context.getString(R.string.v2w_compass_tap)))
    } else {
        SvgOverrides(
            texts = mapOf(
                "heading" to context.getString(R.string.v2w_compass_deg, heading.roundToInt() % 360),
                "direction" to CompassReader.direction(context, heading),
            ),
            // The rose turns so N points north; the orange marker at the top is the phone's heading.
            transforms = mapOf("rose" to rotateAbout(-heading, 170f, 170f)),
        )
    }
    Face("44-compass", 340f, 340f, overrides, overrides.texts.values.joinToString(", "), tap("compass"))
}

// --- 09 Night sky: tonight's moon phase and the next one ---------------------------------------

private const val NIGHT = "09-night-sky"
private val STARS = (0 until 80).map { "star$it" }.toSet()

private val TWINKLE_FRAMES = (0 until 3).map { k ->
    SvgOverrides(only = STARS, opacity = (0 until 80).associate { i -> "star$i" to listOf(0.3f, 0.7f, 1f)[(i + k) % 3] })
}

@Composable
internal fun NightSky(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val moon = remember(today()) { MoonPhase.at(System.currentTimeMillis()) }
    val nextName = context.getString(MoonPhase.names[moon.nextPhase])
    val days = moon.nextInDays.roundToInt()
    val sub = when {
        moon.nextInDays < 1 -> context.getString(R.string.v2w_moon_tonight, nextName)
        days <= 1 -> context.getString(R.string.v2w_moon_tomorrow, nextName)
        else -> context.resources.getQuantityString(R.plurals.v2w_moon_in, days, nextName, days)
    }
    val title = context.getString(MoonPhase.names[moon.phase])
    // A dark disc slides off the moon as it waxes (to the left) and back over it as it wanes.
    val k = moon.illumination.toFloat()
    val overrides = SvgOverrides(
        texts = mapOf("title" to title, "sub" to sub),
        hidden = STARS + if (k > 0.97f) setOf("shadow") else emptySet(),
        transforms = mapOf("shadow" to translate((if (moon.waxing) -1f else 1f) * 49.2f * k, 0f)),
    )
    Face(NIGHT, 340f, 340f, overrides, "$title. $sub", null) { frame ->
        Loop(frame, NIGHT, RectF(0f, 0f, 340f, 250f), TWINKLE_FRAMES, intervalMs = 1_200, resolution = 0.5f)
    }
}

// --- 06 Aurora: drifting curtains of light, with the day and time --------------------------------

private const val AURORA = "06-aurora"

private val AURORA_FRAMES = (0 until 4).map { k ->
    val t = k * (Math.PI.toFloat() / 2f)
    SvgOverrides(
        only = setOf("curtains"),
        transforms = (0 until 5).associate { i -> "curtain$i" to translate(10f * sin(t + i), 6f * cos(t + i * 0.7f)) },
        opacity = (0 until 5).associate { i -> "curtain$i" to 0.7f + 0.3f * sin(t + i * 1.3f) },
    )
}

@Composable
internal fun Aurora(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val title = SvgOverrides(texts = mapOf("title" to context.getString(R.string.v2w_aurora_title)))
    val overrides = title.copy(hidden = setOf("curtains", "title"))
    val pattern = remember(ctx.clockFormat) {
        DateFormat.getBestDateTimePattern(Locale.getDefault(), if (is24(context, ctx.clockFormat)) "EEEEHHmm" else "EEEEhmma")
    }
    Face(AURORA, 340f, 340f, overrides, context.getString(R.string.v2w_aurora_title), null) { frame ->
        Loop(frame, AURORA, RectF(0f, 0f, 340f, 300f), AURORA_FRAMES, intervalMs = 2_600, style = LoopStyle.BREATH, resolution = 0.4f)
        Part(frame, AURORA, RectF(24f, 24f, 330f, 56f), title.copy(only = setOf("title"))) // stays above the light
        LiveClock(frame, LiveFont.INTER, pattern, pattern, ctx.clockFormat, 30f, 72f, 14f, 0xFFA9E6CF.toInt(), centered = false)
    }
}
