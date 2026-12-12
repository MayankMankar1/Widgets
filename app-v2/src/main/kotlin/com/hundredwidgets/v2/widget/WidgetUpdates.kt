package com.hundredwidgets.v2.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Redraws placed motion widgets when their data changes. Nothing here runs per minute: clocks
 * and countdowns tick on their own in the launcher. Redraws happen on the user's refresh
 * interval (battery), at midnight (daily counters), when a focus round ends, on taps, and on
 * system changes such as a new next alarm.
 */
object WidgetUpdates {
    /** Bumped on each refresh so open sessions re-read live values (battery, next alarm). */
    val ticks = MutableStateFlow(0L)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Placed widgets with their designs. */
    suspend fun placed(context: Context): List<Pair<GlanceId, MotionDesign>> {
        val manager = GlanceAppWidgetManager(context)
        return manager.getGlanceIds(MotionWidget::class.java).mapNotNull { id ->
            val design = getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, id)[WidgetKeys.DESIGN]
                ?.let(MotionDesigns::find)
            design?.let { id to it }
        }
    }

    suspend fun refresh(context: Context, which: (MotionDesign) -> Boolean = { true }) {
        val targets = placed(context).filter { which(it.second) }
        if (targets.any { it.second.steps }) StepCounter.update(context)
        ticks.value = System.currentTimeMillis()
        val widget = MotionWidget()
        targets.forEach { (id, _) -> widget.update(context, id) }
    }

    fun refreshAsync(context: Context, which: (MotionDesign) -> Boolean = { true }) {
        val app = context.applicationContext
        scope.launch { runCatching { refresh(app, which) } }
    }

    /** The periodic redraw (battery level), on the interval chosen in Settings. */
    fun ensureScheduled(context: Context) {
        val app = context.applicationContext
        scope.launch {
            if (placed(app).none { it.second.periodic }) return@launch
            val settings = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java).settings()
            schedulePeriodic(app, settings.refreshIntervalMinutes.first())
        }
    }

    fun schedulePeriodic(context: Context, minutes: Int) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(minutes.toLong().coerceAtLeast(15), TimeUnit.MINUTES)
            .setInputData(workDataOf(KIND to KIND_PERIODIC))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelIfNoWidgets(context: Context) {
        val app = context.applicationContext
        scope.launch {
            if (GlanceAppWidgetManager(app).getGlanceIds(MotionWidget::class.java).isEmpty()) {
                WorkManager.getInstance(app).cancelUniqueWork(PERIODIC)
                WorkManager.getInstance(app).cancelUniqueWork(MIDNIGHT)
            }
        }
    }

    /** One redraw just after midnight, so daily counters start again; it re-arms itself. */
    fun scheduleMidnight(context: Context) {
        val now = ZonedDateTime.now()
        val next = LocalDate.now().plusDays(1).atStartOfDay(now.zone).plusMinutes(1)
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KIND to KIND_MIDNIGHT))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(MIDNIGHT, ExistingWorkPolicy.KEEP, request)
    }

    /** Redraws a focus timer when its round ends (or cancels that if it was stopped). */
    suspend fun scheduleFocusEnd(context: Context, glanceId: GlanceId, endEpochMs: Long) {
        val name = "$FOCUS_END-${GlanceAppWidgetManager(context).getAppWidgetId(glanceId)}"
        val work = WorkManager.getInstance(context)
        if (endEpochMs <= 0L) {
            work.cancelUniqueWork(name)
            return
        }
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInitialDelay((endEpochMs - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KIND to KIND_FOCUS))
            .build()
        work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    internal const val KIND = "kind"
    internal const val KIND_PERIODIC = "periodic"
    internal const val KIND_MIDNIGHT = "midnight"
    internal const val KIND_FOCUS = "focus"
    private const val PERIODIC = "v2_widgets_periodic"
    private const val MIDNIGHT = "v2_widgets_midnight"
    private const val FOCUS_END = "v2_widgets_focus_end"
}

class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        when (inputData.getString(WidgetUpdates.KIND)) {
            WidgetUpdates.KIND_PERIODIC -> WidgetUpdates.refresh(applicationContext) { it.periodic }
            WidgetUpdates.KIND_FOCUS -> WidgetUpdates.refresh(applicationContext) { it.id == "motion.hourglass" }
            WidgetUpdates.KIND_MIDNIGHT -> {
                WidgetUpdates.refresh(applicationContext) { it.daily }
                if (WidgetUpdates.placed(applicationContext).any { it.second.daily }) WidgetUpdates.scheduleMidnight(applicationContext)
            }
        }
        return Result.success()
    }
}

/**
 * System changes that alter what widgets show. These broadcasts are exempt from Android 8's
 * background limits, so a manifest receiver gets them without the app running.
 */
class WidgetSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                WidgetUpdates.refresh(context.applicationContext)
                if (intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    WidgetUpdates.scheduleMidnight(context.applicationContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * The phone's flashlight. While the app's process is alive it also follows changes made
 * elsewhere (Quick Settings, another app), so a torch widget doesn't show "On" when it isn't.
 */
object TorchControl {
    @Volatile private var watching = false

    fun set(context: Context, on: Boolean): Boolean = runCatching {
        val cameras = context.getSystemService(CameraManager::class.java) ?: return false
        val id = flashCamera(cameras) ?: return false
        cameras.setTorchMode(id, on)
        watch(context.applicationContext, cameras, id)
        true
    }.getOrDefault(false)

    private fun flashCamera(cameras: CameraManager): String? = cameras.cameraIdList.firstOrNull { id ->
        cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    private fun watch(app: Context, cameras: CameraManager, flashId: String) {
        if (watching) return
        watching = true
        cameras.registerTorchCallback(
            object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId != flashId) return
                    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                        val widget = MotionWidget()
                        WidgetUpdates.placed(app).filter { it.second.id == "motion.torch" }.forEach { (id, _) ->
                            val shown = getAppWidgetState<Preferences>(app, PreferencesGlanceStateDefinition, id)[WidgetKeys.TORCH_ON] == true
                            if (shown != enabled) {
                                updateAppWidgetState(app, id) { it[WidgetKeys.TORCH_ON] = enabled }
                                widget.update(app, id)
                            }
                        }
                    }
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }
}
