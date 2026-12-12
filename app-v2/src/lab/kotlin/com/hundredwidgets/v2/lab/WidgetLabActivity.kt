package com.hundredwidgets.v2.lab

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.edit
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.hundredwidgets.v2.widget.MotionDesign
import com.hundredwidgets.v2.widget.MotionDesigns
import com.hundredwidgets.v2.widget.MotionWidget
import com.hundredwidgets.v2.widget.WidgetKeys
import kotlinx.coroutines.launch

/**
 * The widget lab (Debug and Staging builds only): every motion widget, live, at a real launcher
 * size, in one scrolling page. It is its own widget host, so TextClocks tick, loops play and taps
 * work as on a home screen. Android asks once ("Allow … to create widgets") the first time.
 *
 * adb shell am start -n com.hundredwidgets.v2.staging/com.hundredwidgets.v2.lab.WidgetLabActivity
 */
class WidgetLabActivity : Activity() {

    private lateinit var host: AppWidgetHost
    private val manager by lazy { AppWidgetManager.getInstance(this) }
    private val prefs by lazy { getSharedPreferences("v2_widget_lab", MODE_PRIVATE) }
    private val dp get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = AppWidgetHost(this, HOST_ID)
        bindAll()
    }

    override fun onStart() {
        super.onStart()
        active++
        host.startListening()
    }

    // Reopening the lab starts the new copy before the old one stops; the shared host must
    // keep listening, or the new copy never sees widgets redraw after a tap.
    override fun onStop() {
        super.onStop()
        if (--active == 0) host.stopListening()
    }

    @Deprecated("Activity result for the one-time bind permission")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == BIND_REQUEST) bindAll()
    }

    /** Binds a host widget per design (reusing ids across runs), then shows them all. */
    private fun bindAll() {
        for (design in MotionDesigns.all) {
            val key = "id_${design.id}"
            var id = prefs.getInt(key, -1)
            if (id == -1 || manager.getAppWidgetInfo(id) == null) {
                if (id != -1) host.deleteAppWidgetId(id)
                id = host.allocateAppWidgetId()
                if (!manager.bindAppWidgetIdIfAllowed(id, ComponentName(this, design.receiver))) {
                    host.deleteAppWidgetId(id)
                    // Android's one-time consent; tick "Always allow" and the rest bind silently.
                    val newId = host.allocateAppWidgetId()
                    prefs.edit { putInt(key, newId) }
                    @Suppress("DEPRECATION")
                    startActivityForResult(
                        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName(this, design.receiver)),
                        BIND_REQUEST,
                    )
                    return
                }
                prefs.edit { putInt(key, id) }
            }
        }
        show()
    }

    /**
     * Sizes that fit this screen (a launcher reports what it really draws; the lab must too,
     * or live parts placed in dp drift off the face).
     */
    private fun sizes(): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        val screenDp = (resources.displayMetrics.widthPixels / dp).toInt()
        val wide = minOf(360, screenDp - 40)
        val small = minOf(176, (screenDp - 40) / 2 - 8)
        return (small to small) to (wide to wide / 2)
    }

    private fun show() {
        intent?.getStringExtra(EXTRA_ONLY)?.let { only -> MotionDesigns.find(only)?.let { showOne(it); return } }
        val (smallSize, wideSize) = sizes()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 10, 11))
            setPadding((16 * dp).toInt(), (48 * dp).toInt(), (16 * dp).toInt(), (48 * dp).toInt())
        }
        var row: LinearLayout? = null
        for (design in MotionDesigns.all) {
            val id = prefs.getInt("id_${design.id}", -1).takeIf { it != -1 } ?: continue
            val info = manager.getAppWidgetInfo(id) ?: continue
            val (w, h) = if (design.wide) wideSize else smallSize
            setSize(id, w, h)
            assign(id, design)
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt())
                addView(TextView(context).apply {
                    text = design.id.removePrefix("motion.")
                    setTextColor(Color.rgb(156, 156, 163))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                })
                addView(hostView(id, info), LinearLayout.LayoutParams((w * dp).toInt(), (h * dp).toInt()))
            }
            if (design.wide) {
                column.addView(cell)
                row = null
            } else {
                val current = row ?: LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.START }.also {
                    column.addView(it)
                    row = it
                }
                current.addView(cell)
                if (current.childCount == 2) row = null
            }
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(column) })
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    /**
     * One widget, centred on the screen, for tests driven over adb:
     * am start -n …/com.hundredwidgets.v2.lab.WidgetLabActivity --es only motion.mood
     */
    private fun showOne(design: MotionDesign) {
        val id = prefs.getInt("id_${design.id}", -1).takeIf { it != -1 } ?: return
        val info = manager.getAppWidgetInfo(id) ?: return
        val (smallSize, wideSize) = sizes()
        val (w, h) = if (design.wide) wideSize else smallSize
        setSize(id, w, h)
        assign(id, design)
        val frame = android.widget.FrameLayout(this).apply { setBackgroundColor(Color.rgb(10, 10, 11)) }
        frame.addView(hostView(id, info), android.widget.FrameLayout.LayoutParams((w * dp).toInt(), (h * dp).toInt(), Gravity.CENTER))
        setContentView(frame)
    }

    /**
     * A host view without Android's default 8 dp widget padding: launchers remove it and report
     * the size inside it, and so must the lab, or the face and its live parts disagree on size.
     */
    private fun hostView(id: Int, info: android.appwidget.AppWidgetProviderInfo): View =
        host.createView(this, id, info).apply { setPadding(0, 0, 0, 0) }

    /** Tells the widget its size, as a launcher does, so it draws for exactly that size. */
    private fun setSize(id: Int, w: Int, h: Int) {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(w.toFloat(), h.toFloat())))
            }
        }
        manager.updateAppWidgetOptions(id, options)
    }

    private fun assign(id: Int, design: MotionDesign) {
        lifecycleScopeLaunch {
            val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(id)
            updateAppWidgetState(this, glanceId) { it[WidgetKeys.DESIGN] = design.id }
            MotionWidget().update(this, glanceId)
        }
    }

    private fun lifecycleScopeLaunch(block: suspend () -> Unit) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { block() }
    }

    private companion object {
        const val HOST_ID = 4_210
        var active = 0
        const val EXTRA_ONLY = "only"
        const val BIND_REQUEST = 7
    }
}
