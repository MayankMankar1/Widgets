package com.hundredwidgets.app.configure

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.hundredwidgets.app.R
import com.hundredwidgets.app.ui.components.DesignCard
import com.hundredwidgets.app.ui.components.ScreenTitle
import com.hundredwidgets.app.ui.components.SectionCard
import com.hundredwidgets.app.ui.components.gridSpan
import com.hundredwidgets.app.ui.components.packedForGrid
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.enterOnce
import com.hundredwidgets.app.ui.motion.rememberReducedMotion
import com.hundredwidgets.app.ui.preview.PhonePreviews
import com.hundredwidgets.app.ui.preview.PreviewPhone
import com.hundredwidgets.app.ui.theme.HundredWidgetsTheme
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.core.data.SettingsRepository
import com.hundredwidgets.core.data.WidgetInstanceRepository
import com.hundredwidgets.core.model.AppTheme
import com.hundredwidgets.core.model.CellSize
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.core.model.InstanceConfig
import com.hundredwidgets.widget.designs.WidgetDesign
import com.hundredwidgets.widget.designs.WidgetRegistry
import com.hundredwidgets.widget.engine.WidgetReceivers
import com.hundredwidgets.widget.engine.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Design chooser for one placed widget. The launcher opens it when a widget is added from
 * the system picker (or reconfigured); an unconfigured widget opens it on tap.
 * Its class name is referenced by EngineContract.CONFIGURE_ACTIVITY and the widget info XML.
 */
@AndroidEntryPoint
class ConfigureActivity : ComponentActivity() {

    @Inject
    lateinit var instances: WidgetInstanceRepository

    @Inject
    lateinit var updater: WidgetUpdater

    @Inject
    lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Until a design is picked, backing out tells the launcher to remove the new widget.
        setResult(RESULT_CANCELED, resultIntent(appWidgetId))

        val providerClass = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        val size = providerClass?.let(WidgetReceivers::sizeOf)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || size == null) {
            finish()
            return
        }

        setContent {
            val theme by settings.appTheme.collectAsStateWithLifecycle(AppTheme.SYSTEM)
            val dark = when (theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            HundredWidgetsTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalReducedMotion provides rememberReducedMotion()) {
                    val clockFormat by settings.clockFormat.collectAsStateWithLifecycle(ClockFormat.SYSTEM)
                    // Null for a new widget; set when reconfiguring one that already shows a design.
                    val current by instances.observe(appWidgetId).collectAsStateWithLifecycle(null)
                    ConfigureContent(
                        size = size,
                        designs = WidgetRegistry.forSize(size),
                        clockFormat = clockFormat,
                        currentId = current?.designId,
                        onPick = { design -> choose(appWidgetId, size, design, current?.config) },
                        onClose = ::finish,
                    )
                }
            }
        }
    }

    private fun choose(appWidgetId: Int, size: CellSize, design: WidgetDesign, config: InstanceConfig?) {
        lifecycleScope.launch {
            // Keep the widget's own options (like a clock-format override) when only its design changes.
            instances.save(appWidgetId, design.id, size, config ?: InstanceConfig())
            updater.update(appWidgetId)
            setResult(RESULT_OK, resultIntent(appWidgetId))
            finish()
        }
    }

    private fun resultIntent(appWidgetId: Int): Intent =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}

/**
 * The chooser without the activity, for previews and screenshot tests. Picking a design marks it
 * (ring and check, confirm haptic) and hands it on after a beat, so the choice is seen to land
 * before the screen closes. Further taps are ignored meanwhile.
 */
@Composable
fun ConfigureContent(
    size: CellSize,
    designs: List<WidgetDesign>,
    clockFormat: ClockFormat,
    currentId: DesignId?,
    onPick: (WidgetDesign) -> Unit,
    onClose: () -> Unit,
) {
    var picked by remember { mutableStateOf<WidgetDesign?>(null) }
    val haptics = LocalHapticFeedback.current
    val seen = remember { mutableSetOf<Any>() }
    // Order stays fixed (the current design is only badged), so nothing jumps once it loads.
    val ordered = remember(designs) { designs.packedForGrid() }

    LaunchedEffect(picked) {
        val design = picked ?: return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(Motion.LONG.toLong())
        onPick(design)
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            IconButton(onClick = onClose, modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xs)) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_cancel))
            }
            ScreenTitle(
                text = stringResource(R.string.configure_title),
                subtitle = stringResource(R.string.configure_subtitle, size.label),
            )
            if (designs.isEmpty()) {
                SectionCard {
                    Text(
                        stringResource(R.string.configure_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = Spacing.lg,
                    end = Spacing.lg,
                    top = Spacing.sm,
                    bottom = navigationBar + Spacing.lg,
                ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(ordered, key = { _, it -> it.id.value }, span = { _, it -> it.gridSpan() }) { index, design ->
                    DesignCard(
                        design = design,
                        clockFormat = clockFormat,
                        selected = picked == design,
                        badge = if (design.id == currentId) stringResource(R.string.configure_current) else null,
                        hero = false,
                        onClick = { if (picked == null) picked = design },
                        modifier = Modifier.enterOnce(index = index, key = design.id.value, seen = seen),
                    )
                }
            }
        }
    }
}

@PhonePreviews
@Composable
internal fun ConfigurePreview() {
    val designs = WidgetRegistry.forSize(CellSize.S2x2)
    PreviewPhone {
        ConfigureContent(
            size = CellSize.S2x2,
            designs = designs,
            clockFormat = ClockFormat.H24,
            currentId = designs[1].id,
            onPick = {},
            onClose = {},
        )
    }
}
