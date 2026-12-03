package com.hundredwidgets.app.ui.components

import android.content.Context
import android.util.LruCache
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.shimmer
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.core.model.CellSize
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.core.model.DeviceSnapshot
import com.hundredwidgets.core.model.InstanceConfig
import com.hundredwidgets.widget.designs.WidgetDesign
import com.hundredwidgets.widget.designs.WidgetRenderContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private const val CELL_DP = 80
private const val GAP_DP = 16

/** Size of a design on the canvas's 4-column grid, used for in-app previews. */
fun CellSize.previewSize(): DpSize = DpSize(
    width = (columns * CELL_DP + (columns - 1) * GAP_DP).dp,
    height = (rows * CELL_DP + (rows - 1) * GAP_DP).dp,
)

/**
 * Renders the real widget: the design's Glance code is composed into RemoteViews and
 * inflated here, so the catalogue shows exactly what lands on the home screen. Composing runs
 * off the main thread and the result is cached, so a card scrolled back into view shows its
 * widget at once instead of shimmering and fading in again.
 */
@Composable
fun WidgetPreview(
    design: WidgetDesign,
    clockFormat: ClockFormat,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    val context = LocalContext.current
    val size = design.size.previewSize()
    val inspection = LocalInspectionMode.current
    val reduced = LocalReducedMotion.current
    val key = WidgetPreviews.key(design, clockFormat)
    val wasCached = remember(key) { WidgetPreviews.cached(key) != null }
    var views by remember(key) {
        // Android Studio previews and screenshot tests draw one frame, so compose right away.
        mutableStateOf(
            WidgetPreviews.cached(key)
                ?: if (inspection) runBlocking { WidgetPreviews.load(context, design, clockFormat, size) } else null,
        )
    }

    LaunchedEffect(key) {
        if (views == null) views = WidgetPreviews.load(context, design, clockFormat, size)
    }

    val revealed by animateFloatAsState(
        targetValue = if (views != null) 1f else 0f,
        animationSpec = if (wasCached || reduced) snap() else tween(Motion.MEDIUM, easing = Motion.EmphasizedDecelerate),
        label = "previewReveal",
    )

    Box(
        modifier = modifier.size(size.width * scale, size.height * scale),
        contentAlignment = Alignment.Center,
    ) {
        val current = views
        if (current == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .shimmer(RoundedCornerShape(Radius.card)),
            )
        } else {
            AndroidView(
                factory = { FrameLayout(it) },
                update = { frame ->
                    frame.removeAllViews()
                    frame.addView(current.apply(frame.context, frame))
                },
                modifier = Modifier
                    .requiredSize(size.width, size.height)
                    .graphicsLayer {
                        val grow = 0.94f + 0.06f * revealed
                        scaleX = scale * grow
                        scaleY = scale * grow
                        alpha = revealed
                    },
            )
        }
    }
}

/** Composed previews, keyed by design and clock format. RemoteViews hold no bitmaps here, so 32 is small. */
private object WidgetPreviews {
    private val cache = LruCache<String, RemoteViews>(32)

    fun key(design: WidgetDesign, clockFormat: ClockFormat) = "${design.id.value}|${clockFormat.name}"

    fun cached(key: String): RemoteViews? = cache.get(key)

    suspend fun load(context: Context, design: WidgetDesign, clockFormat: ClockFormat, size: DpSize): RemoteViews? {
        val key = key(design, clockFormat)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) { compose(context.applicationContext, design, clockFormat, size) }
            ?.also { cache.put(key, it) }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private suspend fun compose(
        context: Context,
        design: WidgetDesign,
        clockFormat: ClockFormat,
        size: DpSize,
    ): RemoteViews? = runCatching {
        GlanceRemoteViews().compose(context, size) {
            design.content(
                WidgetRenderContext(
                    config = InstanceConfig(),
                    clockFormat = clockFormat,
                    snapshot = DeviceSnapshot(),
                    isPreview = true,
                ),
            )
        }.remoteViews
    }.getOrNull()
}
