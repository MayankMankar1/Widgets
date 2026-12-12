package com.hundredwidgets.v2.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.hundredwidgets.v2.R
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor

/*
 * What the batch-2 widgets read. Everything stays on the phone: no network, no location.
 */

/** Music: play or pause whatever is playing, and whether something is. No permission needed. */
object MediaControl {
    fun isPlaying(context: Context): Boolean =
        context.getSystemService(AudioManager::class.java)?.isMusicActive == true

    fun playPause(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0))
    }
}

/**
 * The phone's heading, read once when the compass widget is tapped (a widget can't follow a
 * sensor live). Uses the rotation-vector sensor, which needs no permission.
 */
object CompassReader {
    suspend fun read(context: Context): Float? {
        val sensors = context.getSystemService(SensorManager::class.java) ?: return null
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return null
        return withTimeoutOrNull(2_000) {
            suspendCancellableCoroutine { cont ->
                var samples = 0
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        // The first readings settle; take the sixth.
                        if (++samples < 6 || !cont.isActive) return
                        val matrix = FloatArray(9)
                        val angles = FloatArray(3)
                        SensorManager.getRotationMatrixFromVector(matrix, event.values)
                        SensorManager.getOrientation(matrix, angles)
                        sensors.unregisterListener(this)
                        cont.resume(((Math.toDegrees(angles[0].toDouble()) + 360) % 360).toFloat())
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                cont.invokeOnCancellation { sensors.unregisterListener(listener) }
            }
        }
    }

    /** "north-west" for 312°. */
    fun direction(context: Context, degrees: Float): String {
        val names = intArrayOf(
            R.string.v2w_dir_n, R.string.v2w_dir_ne, R.string.v2w_dir_e, R.string.v2w_dir_se,
            R.string.v2w_dir_s, R.string.v2w_dir_sw, R.string.v2w_dir_w, R.string.v2w_dir_nw,
        )
        return context.getString(names[((degrees + 22.5f) / 45f).toInt() % 8])
    }
}

/**
 * Today's steps from the phone's step counter (counts since boot). The count at the day's first
 * reading is the baseline; the midnight redraw takes that reading just after midnight. A reboot
 * resets the counter, so the steps already counted today carry over. Needs ACTIVITY_RECOGNITION
 * (Android 10+), asked for in StepsPermissionActivity.
 */
object StepCounter {
    private const val PREFS = "v2_steps"

    fun allowed(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun hasSensor(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    /** The last known count for today, or null if there is none yet. */
    fun today(context: Context): Int? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.getString("day", null) == LocalDate.now().toString()) prefs.getInt("steps", 0) else null
    }

    /** Reads the counter (waiting up to two seconds) and updates today's steps. */
    suspend fun update(context: Context) {
        if (!allowed(context)) return
        val counter = readCounter(context) ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        var baseline = prefs.getLong("baseline", counter)
        val last = prefs.getLong("last", counter)
        val stepsSoFar = prefs.getInt("steps", 0)
        when {
            prefs.getString("day", null) != today -> baseline = counter
            counter < last -> baseline = counter - stepsSoFar // rebooted: keep today's count
        }
        prefs.edit {
            putString("day", today)
            putLong("baseline", baseline)
            putLong("last", counter)
            putInt("steps", (counter - baseline).toInt().coerceAtLeast(0))
        }
    }

    private suspend fun readCounter(context: Context): Long? {
        val sensors = context.getSystemService(SensorManager::class.java) ?: return null
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
        return withTimeoutOrNull(2_000) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        sensors.unregisterListener(this)
                        if (cont.isActive) cont.resume(event.values[0].toLong())
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sensors.unregisterListener(listener) }
            }
        }
    }
}

/** The moon's phase from the date alone (mean synodic month from a known new moon). */
object MoonPhase {
    private const val SYNODIC = 29.530588853
    private const val NEW_MOON_2000 = 947_182_440_000L // 6 Jan 2000, 18:14 UTC

    class State(
        /** 0 = new, 0.5 = full. */
        val cycle: Double,
        /** Lit fraction of the disc, 0..1. */
        val illumination: Double,
        val waxing: Boolean,
        /** 0 new, 1 waxing crescent … 7 waning crescent. */
        val phase: Int,
        /** The next of new / first quarter / full / last quarter: its phase index and days away. */
        val nextPhase: Int,
        val nextInDays: Double,
    )

    fun at(epochMs: Long): State {
        val days = (epochMs - NEW_MOON_2000) / 86_400_000.0
        val age = ((days % SYNODIC) + SYNODIC) % SYNODIC
        val cycle = age / SYNODIC
        val (nextPhase, nextIn) = listOf(0.0 to 0, 0.25 to 2, 0.5 to 4, 0.75 to 6)
            .map { (at, index) -> index to ((at - cycle + 1.0) % 1.0) * SYNODIC }
            .filter { it.second > 0.3 }
            .minBy { it.second }
        return State(
            cycle = cycle,
            illumination = (1 - cos(2 * PI * cycle)) / 2,
            waxing = cycle < 0.5,
            phase = floor(cycle * 8 + 0.5).toInt() % 8,
            nextPhase = nextPhase,
            nextInDays = nextIn,
        )
    }

    val names = intArrayOf(
        R.string.v2w_moon_0, R.string.v2w_moon_1, R.string.v2w_moon_2, R.string.v2w_moon_3,
        R.string.v2w_moon_4, R.string.v2w_moon_5, R.string.v2w_moon_6, R.string.v2w_moon_7,
    )
}

/** Bundled daily content (strings.xml arrays, "a|b|c" per item), picked by date. */
object DailyContent {
    fun word(context: Context, date: LocalDate): List<String> =
        pick(context, R.array.v2w_words, date.toEpochDay())

    fun card(context: Context, index: Int): List<String> =
        context.resources.getStringArray(R.array.v2w_cards).let { it[index.mod(it.size)] }.split('|')

    fun cardCount(context: Context): Int = context.resources.getStringArray(R.array.v2w_cards).size

    private fun pick(context: Context, array: Int, n: Long): List<String> =
        context.resources.getStringArray(array).let { it[n.mod(it.size)] }.split('|')
}
