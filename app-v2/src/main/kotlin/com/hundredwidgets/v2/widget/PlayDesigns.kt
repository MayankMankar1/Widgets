package com.hundredwidgets.v2.widget

import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.LocalContext
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.widget.svg.SvgOverrides
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Music and play, batch 2 (2026-12-10). The music widgets play or pause whatever is playing (a
 * media key, no permission); without notification access they can't show the song, so they say
 * "Now playing" or "Paused" instead of a made-up title.
 */

// --- 32 Turntable -----------------------------------------------------------------------------

private const val TURNTABLE = "32-turntable"

/** The label turns while music plays (the grooves look the same at any angle). */
private val LABEL_FRAMES = (0 until 8).map { k ->
    SvgOverrides(only = setOf("label"), transforms = mapOf("label" to rotateAbout(k * 45f, 150f, 146f)))
}

@Composable
internal fun Turntable(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val playing = remember(ctx.tick) { MediaControl.isPlaying(context) }
    val title = context.getString(if (playing) R.string.v2w_media_playing else R.string.v2w_media_paused)
    val overrides = SvgOverrides(
        texts = mapOf("title" to title, "sub" to context.getString(R.string.v2w_media_tap)),
        hidden = if (playing) setOf("playIcon", "label") else setOf("pauseIcon"),
    )
    Face(TURNTABLE, 340f, 340f, overrides, title, tap("media")) { frame ->
        if (playing) Loop(frame, TURNTABLE, RectF(98f, 94f, 202f, 198f), LABEL_FRAMES, intervalMs = 130, style = LoopStyle.QUICK)
    }
}

// --- 33 Cassette ------------------------------------------------------------------------------

private const val CASSETTE = "33-cassette"

/** Six spokes repeat every 60°, so three 20° steps spin seamlessly. */
private val REEL_FRAMES = listOf(0f, 20f, 40f).map { a ->
    SvgOverrides(
        only = setOf("reelL", "reelR"),
        transforms = mapOf("reelL" to rotateAbout(a, 128f, 130f), "reelR" to rotateAbout(a, 212f, 130f)),
    )
}

@Composable
internal fun Cassette(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val playing = remember(ctx.tick) { MediaControl.isPlaying(context) }
    val sub = context.getString(if (playing) R.string.v2w_cassette_playing else R.string.v2w_cassette_paused)
    val overrides = SvgOverrides(
        texts = mapOf(
            "title" to context.getString(R.string.v2w_cassette_title),
            "label" to context.getString(R.string.v2w_cassette_label),
            "sub" to sub,
        ),
        hidden = if (playing) setOf("reelL", "reelR") else emptySet(),
    )
    Face(CASSETTE, 340f, 340f, overrides, sub, tap("media")) { frame ->
        if (playing) Loop(frame, CASSETTE, RectF(96f, 98f, 244f, 162f), REEL_FRAMES, intervalMs = 140, style = LoopStyle.QUICK)
    }
}

// --- 31 Equalizer (wide) ------------------------------------------------------------------------

private const val EQUALIZER = "31-equalizer"
private const val BARS = 40
private val BAR_IDS = (0 until BARS).flatMap { listOf("bar$it", "refl$it") }.toSet()

/** Bars scale from their base (y 210); reflections from their top (y 216). */
private fun barHeights(height: (Int) -> Float): Map<String, android.graphics.Matrix> =
    (0 until BARS).flatMap { i ->
        val s = height(i)
        listOf("bar$i" to scaleAbout(1f, s, 0f, 210f), "refl$i" to scaleAbout(1f, s, 0f, 216f))
    }.toMap()

private val EQ_FRAMES = (0 until 4).map { k ->
    SvgOverrides(only = BAR_IDS, transforms = barHeights { i -> 0.22f + 0.78f * abs(sin(i * 0.9f + k * 1.7f) * cos(i * 0.37f + k * 0.6f)) })
}
private val EQ_FLAT = barHeights { 0.1f }

@Composable
internal fun Equalizer(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val playing = remember(ctx.tick) { MediaControl.isPlaying(context) }
    val title = context.getString(if (playing) R.string.v2w_media_playing else R.string.v2w_media_paused)
    val overrides = SvgOverrides(
        texts = mapOf("title" to title, "sub" to context.getString(R.string.v2w_media_tap)),
        hidden = if (playing) BAR_IDS else emptySet(),
        transforms = if (playing) emptyMap() else EQ_FLAT,
    )
    Face(EQUALIZER, 760f, 340f, overrides, title, tap("media")) { frame ->
        if (playing) Loop(frame, EQUALIZER, RectF(296f, 56f, 716f, 270f), EQ_FRAMES, intervalMs = 260, style = LoopStyle.QUICK, resolution = 0.6f)
    }
}

// --- 35 Lava lamp: tap for another colour -------------------------------------------------------

private const val LAVA = "35-lava-lamp"
internal const val LAVA_PALETTE_COUNT = 4
private val LAVA_PALETTES = listOf(
    0xFF40208A.toInt() to 0xFFFF7A3D.toInt(),
    0xFF0E4D5C.toInt() to 0xFF5EF2C8.toInt(),
    0xFF3A0E2E.toInt() to 0xFFFF5CA8.toInt(),
    0xFF14240A.toInt() to 0xFFD7FF57.toInt(),
)
private val MOVING = (0 until 5).map { "move$it" }.toSet()

@Composable
internal fun LavaLamp(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val (glass, blob) = LAVA_PALETTES[(ctx.state[WidgetKeys.LAVA_PALETTE] ?: 0).mod(LAVA_PALETTES.size)]
    val colours = remember(glass, blob) {
        SvgOverrides(
            fills = (MOVING + setOf("pool0", "pool1")).associateWith { blob } + ("glass" to glass),
            gradients = mapOf("w35i1" to intArrayOf((blob and 0x00FFFFFF) or 0x59000000, blob and 0x00FFFFFF)),
        )
    }
    // Blobs drift up and down out of step with each other.
    val frames = remember(colours) {
        (0 until 5).map { k ->
            colours.copy(only = MOVING, transforms = (0 until 5).associate { i -> "move$i" to translate(0f, -36f * sin(2 * PI.toFloat() * (k + i) / 5f)) })
        }
    }
    val overrides = colours.copy(texts = mapOf("sub" to context.getString(R.string.v2w_lava_tap)), hidden = MOVING)
    Face(LAVA, 340f, 340f, overrides, context.getString(R.string.mw_35_lava_lamp), tap("lava")) { frame ->
        Loop(frame, LAVA, RectF(150f, 30f, 280f, 276f), frames, intervalMs = 1_000, resolution = 0.75f)
    }
}

// --- 36 Pixel pet: feed Mochi; it gets hungry over the day -------------------------------------

private const val PET = "36-pixel-pet"

private val HOP_FRAMES = listOf(0f, -8f).map { SvgOverrides(only = setOf("pet"), transforms = mapOf("pet" to translate(0f, it))) }

@Composable
internal fun PixelPet(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val fed = ctx.state[WidgetKeys.PET_FED] ?: 0L
    val feeds = ctx.state[WidgetKeys.PET_FEEDS] ?: 0
    val minutes = if (fed == 0L) Long.MAX_VALUE else (System.currentTimeMillis() - fed) / 60_000
    // A heart every four hours since the last meal is gone.
    val hearts = if (fed == 0L) 0 else (3 - (minutes / 240).toInt()).coerceIn(0, 3)
    val ago = if (minutes < 60) context.getString(R.string.v2w_minutes_short, minutes.toInt()) else context.getString(R.string.v2w_hours_short, (minutes / 60).toInt())
    val status = when {
        hearts == 0 -> context.getString(R.string.v2w_pet_hungry)
        minutes < 5 -> context.getString(R.string.v2w_pet_just_now)
        hearts == 3 -> context.getString(R.string.v2w_pet_happy, ago)
        hearts == 2 -> context.getString(R.string.v2w_pet_content, ago)
        else -> context.getString(R.string.v2w_pet_peckish, ago)
    }
    val overrides = SvgOverrides(
        texts = mapOf("status" to status, "level" to context.getString(R.string.v2w_pet_level, 1 + feeds / 5)),
        opacity = (hearts until 3).associate { "heart$it" to 0.2f },
        hidden = buildSet {
            if (hearts < 3) add("love")
            if (hearts > 0) add("pet") // hops while it's fed; sits still when hungry
        },
    )
    Face(PET, 340f, 340f, overrides, status, tap("pet")) { frame ->
        if (hearts > 0) Loop(frame, PET, RectF(100f, 96f, 244f, 274f), HOP_FRAMES, intervalMs = 700, style = LoopStyle.INSTANT)
    }
}

// --- 37 Daily card: draw one card a day ---------------------------------------------------------

@Composable
internal fun DailyCard(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val drawn = ctx.state[WidgetKeys.CARD_DAY] == today()
    val overrides = if (drawn) {
        val (symbol, title, line0, line1) = DailyContent.card(context, ctx.state[WidgetKeys.CARD_INDEX] ?: 0)
        SvgOverrides(
            texts = mapOf("cardSymbol" to symbol, "cardTitle" to title, "cardLine0" to line0, "cardLine1" to line1, "hint" to context.getString(R.string.v2w_card_drawn)),
            hidden = setOf("cardBack"),
        )
    } else {
        SvgOverrides(texts = mapOf("hint" to context.getString(R.string.v2w_card_hint)), hidden = setOf("cardFront"))
    }
    Face("37-daily-card", 340f, 340f, overrides, overrides.texts["cardTitle"] ?: context.getString(R.string.v2w_card_hint), tap("card"))
}

// --- 39 Snake: a little game of snake that plays itself -----------------------------------------

private const val SNAKE = "39-snake"
private const val SNAKE_LENGTH = 8

/** A loop of 18 cells round a 6 × 5 block of the dot grid (dots every 20 px from 30, 56). */
private val SNAKE_PATH: List<Pair<Int, Int>> =
    (5..10).map { it to 3 } + (4..7).map { 10 to it } + (9 downTo 5).map { it to 7 } + (6 downTo 4).map { 5 to it }

private val SNAKE_FRAMES = SNAKE_PATH.indices.map { k ->
    SvgOverrides(
        only = (0 until SNAKE_LENGTH).map { "seg$it" }.toSet(),
        transforms = (0 until SNAKE_LENGTH).associate { s ->
            val (col, row) = SNAKE_PATH[(k - s).mod(SNAKE_PATH.size)]
            "seg$s" to translate(30f + 20f * col - 8.5f, 56f + 20f * row - 8.5f)
        },
    )
}

@Composable
internal fun Snake(ctx: MotionRenderContext) {
    val context = LocalContext.current
    val overrides = SvgOverrides(hidden = (0 until 12).map { "seg$it" }.toSet() + "best")
    Face(SNAKE, 340f, 340f, overrides, context.getString(R.string.mw_39_snake), null) { frame ->
        Loop(frame, SNAKE, RectF(118f, 104f, 242f, 208f), SNAKE_FRAMES, intervalMs = 170, style = LoopStyle.INSTANT)
    }
}
