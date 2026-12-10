package com.hundredwidgets.v2.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** "Add to home screen": asks the launcher to place a motion widget. */
object WidgetPinning {

    fun isSupported(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /**
     * Returns false when the launcher can't pin (show manual steps then). Android's add dialog
     * shows the real widget, drawn by [MotionWidget], not a generic picture.
     */
    suspend fun pin(context: Context, design: MotionDesign): Boolean {
        if (!isSupported(context)) return false
        PendingPins.remember(context, design)
        val callback = Intent(context, PinResultReceiver::class.java).putExtra(EXTRA_DESIGN, design.id)
        // Must be mutable: the system adds EXTRA_APPWIDGET_ID before sending it.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pending = PendingIntent.getBroadcast(context, design.id.hashCode(), callback, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        val preview = mutablePreferencesOf(WidgetKeys.DESIGN to design.id)
        val manager = GlanceAppWidgetManager(context)
        return if (design.wide) {
            manager.requestPinGlanceAppWidget(MotionWideReceiver::class.java, MotionWidget(), preview, pending)
        } else {
            manager.requestPinGlanceAppWidget(MotionSmallReceiver::class.java, MotionWidget(), preview, pending)
        }
    }

    internal const val EXTRA_DESIGN = "com.hundredwidgets.v2.extra.DESIGN"
}

/** Records the design on the new widget once the launcher reports its id. */
class PinResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val design = intent.getStringExtra(WidgetPinning.EXTRA_DESIGN)?.takeIf { MotionDesigns.find(it) != null }
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || design == null) return
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val glanceId = GlanceAppWidgetManager(app).getGlanceIdBy(appWidgetId)
                updateAppWidgetState(app, glanceId) { it[WidgetKeys.DESIGN] = design }
                MotionWidget().update(app, glanceId)
                PendingPins.clear(app)
                WidgetUpdates.ensureScheduled(app)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * The design of a pin request in flight. Launchers often draw the new widget before the
 * success callback arrives; V1 showed "Tap to choose" in that gap. A V2 widget that appears
 * within a minute, at the same size, adopts the pending design straight away.
 */
internal object PendingPins {
    private const val PREFS = "v2_widget_pins"
    private const val DESIGN = "design"
    private const val RECEIVER = "receiver"
    private const val AT = "at"
    private const val WINDOW_MS = 60_000L

    fun remember(context: Context, design: MotionDesign) {
        prefs(context).edit {
            putString(DESIGN, design.id)
            putString(RECEIVER, design.receiver.name)
            putLong(AT, System.currentTimeMillis())
        }
    }

    fun clear(context: Context) = prefs(context).edit { clear() }

    suspend fun adopt(context: Context, glanceId: GlanceId, appWidgetId: Int) {
        val prefs = prefs(context)
        val design = prefs.getString(DESIGN, null) ?: return
        if (System.currentTimeMillis() - prefs.getLong(AT, 0L) > WINDOW_MS) return
        if (getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, glanceId)[WidgetKeys.DESIGN] != null) return
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className
        if (provider != prefs.getString(RECEIVER, null)) return
        updateAppWidgetState(context, glanceId) { it[WidgetKeys.DESIGN] = design }
        clear(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
