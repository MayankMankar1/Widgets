package com.hundredwidgets.v2.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.hundredwidgets.core.data.SettingsRepository
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidgets
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

/**
 * The one GlanceAppWidget behind both V2 receivers. Which motion widget a placed widget shows
 * lives in that widget's own Glance state, not in Room as in V1: drawing a widget needs no
 * database, which keeps the first frame after adding (and after a cold start) quick.
 */
class MotionWidget : GlanceAppWidget(errorUiLayout = R.layout.v2w_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).settings()
        val initialFormat = settings.clockFormat.first()
        // Null when composing the preview shown in Android's "Add widget" dialog: Glance gives that
        // preview a negative stand-in id, and real widget ids are always positive.
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrNull()?.takeIf { it > 0 }
        if (appWidgetId != null) PendingPins.adopt(context, id, appWidgetId)

        provideContent {
            val clockFormat by settings.clockFormat.collectAsState(initialFormat)
            val tick by WidgetUpdates.ticks.collectAsState()
            val state = currentState<Preferences>()
            val design = state[WidgetKeys.DESIGN]?.let(MotionDesigns::find)
            if (design == null) {
                Unconfigured(appWidgetId)
            } else if (appWidgetId == null) {
                DialogPreview(design)
            } else {
                design.content(MotionRenderContext(clockFormat, tick, state, appWidgetId))
            }
        }
    }
}

/** What a design reads while drawing. [tick] changes on every refresh, so live values re-read. */
class MotionRenderContext(
    val clockFormat: ClockFormat,
    val tick: Long,
    val state: Preferences,
    val appWidgetId: Int?,
)

/** Keys in each placed widget's own Glance state (a small DataStore file per widget). */
object WidgetKeys {
    val DESIGN = stringPreferencesKey("design")
    val WATER_ML = intPreferencesKey("water_ml")
    val WATER_DAY = stringPreferencesKey("water_day")
    val TORCH_ON = booleanPreferencesKey("torch_on")
    val FOCUS_END = longPreferencesKey("focus_end")
    val FOCUS_ROUND = intPreferencesKey("focus_round")
    val FOCUS_DAY = stringPreferencesKey("focus_day")
    val STREAK_COUNT = intPreferencesKey("streak_count")
    val STREAK_BEST = intPreferencesKey("streak_best")
    val STREAK_LAST = stringPreferencesKey("streak_last")
    val MOOD = intPreferencesKey("mood")
    val MOOD_DAYS = intPreferencesKey("mood_days")
    val MOOD_LAST = stringPreferencesKey("mood_last")
    val PLANT_WATERED = longPreferencesKey("plant_watered")
    val COFFEE_CUPS = intPreferencesKey("coffee_cups")
    val COFFEE_DAY = stringPreferencesKey("coffee_day")
    val COFFEE_LAST = longPreferencesKey("coffee_last")
    val PILL_DAY = stringPreferencesKey("pill_day")
    val PILL_AT = longPreferencesKey("pill_at")
    val LAVA_PALETTE = intPreferencesKey("lava_palette")
    val PET_FED = longPreferencesKey("pet_fed")
    val PET_FEEDS = intPreferencesKey("pet_feeds")
    val CARD_DAY = stringPreferencesKey("card_day")
    val CARD_INDEX = intPreferencesKey("card_index")
    val KOI_FED = longPreferencesKey("koi_fed")
    val COMPASS_HEADING = floatPreferencesKey("compass_heading")
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun settings(): SettingsRepository
}

/** Until a design is chosen. Added from the launcher's list, the chooser opens first anyway. */
@Composable
private fun Unconfigured(appWidgetId: Int?) {
    val context = LocalContext.current
    val modifier = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.v2w_bg_face)).padding(16.dp)
    Box(
        modifier = if (appWidgetId == null) modifier else modifier.clickable(actionStartActivity(chooserIntent(context, appWidgetId))),
        contentAlignment = Alignment.Center,
    ) {
        if (appWidgetId != null) {
            Text(
                text = context.getString(R.string.v2w_tap_to_choose),
                style = TextStyle(color = ColorProvider(Color(0xFFF5F5F2)), fontSize = 14.sp, textAlign = TextAlign.Center),
            )
        }
    }
}

/**
 * The preview in Android's "Add widget" dialog. The dialog draws it at one size and shows it at
 * another, so live parts placed in dp would drift off the face; the design picture scales cleanly.
 */
@Composable
private fun DialogPreview(design: MotionDesign) {
    val image = MotionWidgets.find(design.widgetId)?.image ?: return
    Image(
        provider = ImageProvider(image),
        contentDescription = null,
        modifier = GlanceModifier.fillMaxSize(),
        contentScale = ContentScale.Fit,
    )
}

internal fun chooserIntent(context: Context, appWidgetId: Int): Intent =
    Intent(context, WidgetChooserActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** One receiver per launcher size (2 × 2 and 4 × 2), each listed once in the widget picker. */
abstract class MotionWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MotionWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdates.ensureScheduled(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdates.cancelIfNoWidgets(context)
    }
}

class MotionSmallReceiver : MotionWidgetReceiver()

class MotionWideReceiver : MotionWidgetReceiver()
