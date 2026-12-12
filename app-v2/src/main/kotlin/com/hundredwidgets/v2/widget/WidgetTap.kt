package com.hundredwidgets.v2.widget

import android.content.Context
import android.graphics.Matrix
import android.text.format.DateFormat
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.hundredwidgets.core.model.ClockFormat
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/** A tap on a batch-2 widget; [kind] says which. One callback class keeps ProGuard and Glance simple. */
internal fun tap(kind: String): Action = actionRunCallback<WidgetTap>(actionParametersOf(WidgetTap.KIND to kind))

class WidgetTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val kind = parameters[KIND] ?: return
        val now = System.currentTimeMillis()
        val today = today()
        val yesterday = LocalDate.now().minusDays(1).toString()
        when (kind) {
            "media" -> {
                MediaControl.playPause(context)
                delay(900) // the player needs a moment before isMusicActive changes
                WidgetUpdates.refresh(context) { it.media }
                return
            }
            "steps" -> {
                WidgetUpdates.refresh(context) { it.steps }
                return
            }
            "compass" -> {
                val heading = CompassReader.read(context) ?: return
                updateAppWidgetState(context, glanceId) { it[WidgetKeys.COMPASS_HEADING] = heading }
            }
            else -> updateAppWidgetState(context, glanceId) { p ->
                when (kind) {
                    "streak" -> {
                        val last = p[WidgetKeys.STREAK_LAST]
                        if (last != today) {
                            val count = if (last == yesterday) (p[WidgetKeys.STREAK_COUNT] ?: 0) + 1 else 1
                            p[WidgetKeys.STREAK_COUNT] = count
                            p[WidgetKeys.STREAK_BEST] = maxOf(p[WidgetKeys.STREAK_BEST] ?: 0, count)
                            p[WidgetKeys.STREAK_LAST] = today
                        }
                    }
                    "mood" -> {
                        p[WidgetKeys.MOOD] = ((p[WidgetKeys.MOOD] ?: 0) + 1) % MOOD_COUNT
                        val last = p[WidgetKeys.MOOD_LAST]
                        if (last != today) {
                            p[WidgetKeys.MOOD_DAYS] = if (last == yesterday) (p[WidgetKeys.MOOD_DAYS] ?: 0) + 1 else 1
                            p[WidgetKeys.MOOD_LAST] = today
                        }
                    }
                    "plant" -> p[WidgetKeys.PLANT_WATERED] = now
                    "coffee" -> {
                        val cups = if (p[WidgetKeys.COFFEE_DAY] == today) p[WidgetKeys.COFFEE_CUPS] ?: 0 else 0
                        p[WidgetKeys.COFFEE_CUPS] = cups + 1
                        p[WidgetKeys.COFFEE_DAY] = today
                        p[WidgetKeys.COFFEE_LAST] = now
                    }
                    "pill" -> if (p[WidgetKeys.PILL_DAY] == today) {
                        p.remove(WidgetKeys.PILL_DAY) // tapped by mistake: undo
                    } else {
                        p[WidgetKeys.PILL_DAY] = today
                        p[WidgetKeys.PILL_AT] = now
                    }
                    "lava" -> p[WidgetKeys.LAVA_PALETTE] = ((p[WidgetKeys.LAVA_PALETTE] ?: 0) + 1) % LAVA_PALETTE_COUNT
                    "pet" -> {
                        p[WidgetKeys.PET_FED] = now
                        p[WidgetKeys.PET_FEEDS] = (p[WidgetKeys.PET_FEEDS] ?: 0) + 1
                    }
                    "card" -> if (p[WidgetKeys.CARD_DAY] != today) {
                        p[WidgetKeys.CARD_DAY] = today
                        p[WidgetKeys.CARD_INDEX] = Random.nextInt(DailyContent.cardCount(context))
                    }
                    "koi" -> p[WidgetKeys.KOI_FED] = now
                }
            }
        }
        MotionWidget().update(context, glanceId)
        WidgetUpdates.scheduleMidnight(context)
    }

    companion object {
        val KIND = ActionParameters.Key<String>("kind")
    }
}

// --- small helpers the batch-2 designs share ----------------------------------------------------

internal fun rotateAbout(degrees: Float, x: Float, y: Float) = Matrix().apply { setRotate(degrees, x, y) }

internal fun scaleAbout(sx: Float, sy: Float, x: Float, y: Float) = Matrix().apply { setScale(sx, sy, x, y) }

/** A time of day in the user's format ("2:10 PM" or "14:10"). */
internal fun timeOfDay(context: Context, epochMs: Long, format: ClockFormat): String {
    val skeleton = if (is24(context, format)) "HHmm" else "hmma"
    val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
    return Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))
}

internal fun dayOf(epochMs: Long): String = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
