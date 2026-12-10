package com.hundredwidgets.v2.ui.customize

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hundredwidgets.core.data.FavoritesRepository
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidget
import com.hundredwidgets.v2.data.MotionWidgets
import com.hundredwidgets.v2.data.Wallpapers
import com.hundredwidgets.v2.data.title
import com.hundredwidgets.v2.nav.CustomizeRoute
import com.hundredwidgets.v2.ui.components.Chip
import com.hundredwidgets.v2.ui.components.HeartButton
import com.hundredwidgets.v2.ui.components.PrimaryButton
import com.hundredwidgets.v2.ui.components.RoundIconButton
import com.hundredwidgets.v2.ui.components.SecondaryButton
import com.hundredwidgets.v2.ui.components.V2Image
import com.hundredwidgets.v2.ui.components.WidgetArt
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import com.hundredwidgets.v2.widget.MotionDesigns
import com.hundredwidgets.v2.widget.WidgetPinning
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CustomizeViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val favorites: FavoritesRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val widget: MotionWidget? = MotionWidgets.find(savedState.toRoute<CustomizeRoute>().widgetId)

    val saved: StateFlow<Boolean> = favorites.favorites
        .map { set -> widget != null && set.any { it.value == widget.favoriteKey } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun toggleSaved() {
        val w = widget ?: return
        viewModelScope.launch { favorites.toggle(DesignId(w.favoriteKey)) }
    }

    /** Whether this widget already works on the home screen (MotionDesigns). */
    val live: Boolean = widget?.let { MotionDesigns.forWidget(it.id) } != null

    /** Asks the launcher to place it; reports when a sheet should explain instead. */
    fun addToHome(onSheet: (AddSheet) -> Unit) {
        val design = widget?.let { MotionDesigns.forWidget(it.id) }
        if (design == null) {
            onSheet(AddSheet.NOT_READY)
            return
        }
        viewModelScope.launch { if (!WidgetPinning.pin(context, design)) onSheet(AddSheet.MANUAL) }
    }
}

/** Why "Add to home screen" shows a sheet instead of Android's add dialog. */
enum class AddSheet { NOT_READY, MANUAL }

/** A size the widget can be previewed at, and how wide it draws on the 361 dp stage. */
private data class SizeOption(val label: String, val width: Dp)

private fun sizesFor(widget: MotionWidget) =
    if (widget.wide) listOf(SizeOption("4×2", 320.dp), SizeOption("4×1", 250.dp))
    else listOf(SizeOption("2×2", 176.dp), SizeOption("1×1", 104.dp))

private enum class Tab(val label: Int) { BACKGROUND(R.string.customize_tab_background), DETAILS(R.string.customize_tab_details) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(onBack: () -> Unit, viewModel: CustomizeViewModel = hiltViewModel()) {
    val widget = viewModel.widget
    if (widget == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val title = stringResource(widget.title)
    val sizes = sizesFor(widget)
    var sizeIndex by rememberSaveable { mutableIntStateOf(0) }
    var backdrop by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableStateOf(Tab.BACKGROUND) }
    var sheet by rememberSaveable { mutableStateOf<AddSheet?>(null) }
    val reduced = LocalReducedMotion.current
    val width by animateDpAsState(sizes[sizeIndex].width, if (reduced) tween(0) else V2Motion.touch(), label = "widgetSize")

    Column(Modifier.fillMaxSize().background(V2Colors.Bg).statusBarsPadding()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(R.drawable.ic_v2_back, stringResource(R.string.action_back), onBack)
                Text(stringResource(R.string.customize_title), style = V2Type.CardTitle, color = V2Colors.Text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                HeartButton(
                    saved = saved, label = stringResource(if (saved) R.string.fav_remove else R.string.fav_add, title),
                    onToggle = viewModel::toggleSaved, size = 40.dp, iconSize = 22.dp, background = V2Colors.Surface2, idleTint = V2Colors.Text,
                )
            }

            // Stage: the widget on dots or on a wallpaper, at the chosen size.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(Radii.hero)).background(Color(0xFF111113)),
            ) {
                AnimatedContent(
                    targetState = backdrop,
                    transitionSpec = { fadeIn(tween(V2Motion.SCREEN)) togetherWith fadeOut(tween(V2Motion.SCREEN)) },
                    label = "backdrop",
                    modifier = Modifier.fillMaxSize(),
                ) { id ->
                    val wp = id?.let(Wallpapers::find)
                    if (wp == null) DotGrid(Modifier.fillMaxSize()) else V2Image(wp.thumb, null, Modifier.fillMaxSize())
                }
                LivePill(Modifier.align(Alignment.TopStart).padding(14.dp))
                WidgetArt(widget, title, Modifier.width(width))
                Text(
                    sizes[sizeIndex].label, style = V2Type.Meta, color = V2Colors.Text,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp).clip(CircleShape).background(Color(0xB30A0A0B)).padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            Text(title, style = V2Type.Section, color = V2Colors.Text)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.customize_size), style = V2Type.Label, color = V2Colors.Text2, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 4.dp))
                sizes.forEachIndexed { i, s -> Chip(s.label, i == sizeIndex, { sizeIndex = i }) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Tab.entries.forEach { t -> TabLabel(stringResource(t.label), t == tab) { tab = t } }
            }

            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(V2Motion.QUICK, delayMillis = 60)) togetherWith fadeOut(tween(V2Motion.INSTANT)) },
                label = "tab",
            ) { current ->
                when (current) {
                    Tab.BACKGROUND -> BackdropPicker(backdrop) { backdrop = it }
                    Tab.DETAILS -> Details(widget, viewModel.live)
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        ) {
            SecondaryButton(
                stringResource(if (saved) R.string.action_saved else R.string.action_save),
                viewModel::toggleSaved,
                icon = if (saved) R.drawable.ic_v2_check else R.drawable.ic_v2_heart,
                iconTint = if (saved) LocalAccent.current else V2Colors.Text,
            )
            PrimaryButton(stringResource(R.string.customize_add), { viewModel.addToHome { sheet = it } }, Modifier.weight(1f), icon = R.drawable.ic_v2_plus)
        }
    }

    sheet?.let { reason ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = sheetState, containerColor = V2Colors.Surface) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            ) {
                val notReady = reason == AddSheet.NOT_READY
                Text(stringResource(if (notReady) R.string.sheet_add_title else R.string.customize_add_manual_title), style = V2Type.Section, color = V2Colors.Text)
                Text(stringResource(if (notReady) R.string.sheet_add_body else R.string.customize_add_manual_body), style = V2Type.Body, color = V2Colors.Text2)
                Spacer(Modifier.height(4.dp))
                PrimaryButton(stringResource(R.string.action_done), {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { sheet = null }
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun LivePill(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.clip(CircleShape).background(Color(0xB30A0A0B)).padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(LocalAccent.current))
        Text(stringResource(R.string.customize_live), style = V2Type.Meta, color = V2Colors.Text)
    }
}

/** A quiet dot grid, the default stage (Nothing-style dot matrix). */
@Composable
private fun DotGrid(modifier: Modifier) {
    // One cached drawPoints call instead of ~500 drawCircle calls: the stage is drawn while the
    // widget flies in, and the old version cost up to 20 ms on the first frame (phone, 10 Dec).
    Spacer(
        modifier.drawWithCache {
            val step = 14.dp.toPx()
            val w = size.width
            val h = size.height
            val dots = buildList {
                var y = step / 2
                while (y < h) {
                    var x = step / 2
                    while (x < w) {
                        add(Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            val diameter = 2.6.dp.toPx()
            onDrawBehind { drawPoints(dots, PointMode.Points, Color(0xFF2A2A2E), strokeWidth = diameter, cap = StrokeCap.Round) }
        },
    )
}

@Composable
private fun TabLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val bar by animateColorAsState(if (selected) accent else Color.Transparent, tween(V2Motion.CARD), label = "tabBar")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(vertical = 4.dp),
    ) {
        Text(text, style = V2Type.Label, color = if (selected) V2Colors.Text else V2Colors.Text2)
        Box(Modifier.size(20.dp, 3.dp).clip(CircleShape).background(bar))
    }
}

/** Dots, or any wallpaper, behind the widget: how it will look on that home screen. */
@Composable
private fun BackdropPicker(selected: String?, onSelect: (String?) -> Unit) {
    val accent = LocalAccent.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
        item(key = "dots") {
            val on = selected == null
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp, 112.dp)
                    .clip(RoundedCornerShape(Radii.s))
                    .border(if (on) 2.dp else 1.dp, if (on) accent else V2Colors.Border, RoundedCornerShape(Radii.s))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(null) },
            ) {
                DotGrid(Modifier.fillMaxSize().background(Color(0xFF111113)))
                Text(stringResource(R.string.customize_dots), style = V2Type.Meta, color = V2Colors.Text2)
            }
        }
        items(Wallpapers.all, key = { it.id }) { wp ->
            val on = selected == wp.id
            V2Image(
                wp.thumb, wp.title(),
                Modifier
                    .size(64.dp, 112.dp)
                    .clip(RoundedCornerShape(Radii.s))
                    .border(if (on) 2.dp else 0.dp, if (on) accent else Color.Transparent, RoundedCornerShape(Radii.s))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(wp.id) },
            )
        }
    }
}

@Composable
private fun Details(widget: MotionWidget, live: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.xl)).background(V2Colors.Surface).border(1.dp, V2Colors.Border, RoundedCornerShape(Radii.xl)).padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        val rows = listOf(
            R.string.customize_category to stringResource(widget.category.title),
            R.string.customize_shape to stringResource(if (widget.wide) R.string.customize_shape_wide else R.string.customize_shape_small),
            R.string.customize_tap to stringResource(if (widget.interactive) R.string.customize_tap_yes else R.string.customize_tap_no),
            R.string.customize_motion to stringResource(if (live) R.string.customize_motion_live else R.string.customize_motion_value),
        )
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(V2Colors.Border))
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(label), style = V2Type.Body, color = V2Colors.Text2, modifier = Modifier.weight(1f))
                Text(value, style = V2Type.Body, color = V2Colors.Text)
            }
        }
    }
}
