package com.hundredwidgets.v2.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidgets
import com.hundredwidgets.v2.data.V2Prefs
import com.hundredwidgets.v2.ui.components.WidgetArt
import com.hundredwidgets.v2.ui.motion.pressable
import com.hundredwidgets.v2.ui.theme.Accent
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Theme
import com.hundredwidgets.v2.ui.theme.V2Type
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Opens when a V2 widget is added from the launcher's widget list (or reconfigured): pick
 * which motion widget it shows. Only widgets that fit the chosen size are listed.
 */
@AndroidEntryPoint
class WidgetChooserActivity : ComponentActivity() {

    @Inject lateinit var prefs: V2Prefs

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        val wide = provider == MotionWideReceiver::class.java.name
        val designs = MotionDesigns.all.filter { it.wide == wide }

        enableEdgeToEdge()
        setContent {
            val accent by prefs.accent.collectAsStateWithLifecycle(initialValue = Accent.LIME)
            V2Theme(accent = accent, reducedMotion = false, hapticsOn = true) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().background(V2Colors.Bg).safeDrawingPadding(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            Text(stringResource(R.string.v2w_choose_title), style = V2Type.HeadingMain, color = V2Colors.Text)
                            Text(stringResource(R.string.v2w_choose_body), style = V2Type.Body, color = V2Colors.Text2)
                        }
                    }
                    items(designs, key = { it.id }, span = { GridItemSpan(if (it.wide) maxLineSpan else 1) }) { design ->
                        val widget = MotionWidgets.find(design.widgetId) ?: return@items
                        val title = stringResource(widget.title)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            WidgetArt(widget, title, Modifier.fillMaxWidth().pressable(title) { choose(design) })
                            Text(title, style = V2Type.Label, color = V2Colors.Text, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }
    }

    private fun choose(design: MotionDesign) {
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@WidgetChooserActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetChooserActivity, glanceId) { it[WidgetKeys.DESIGN] = design.id }
            MotionWidget().update(this@WidgetChooserActivity, glanceId)
            WidgetUpdates.ensureScheduled(this@WidgetChooserActivity)
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
