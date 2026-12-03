package com.hundredwidgets.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.app.R
import com.hundredwidgets.app.navigation.LocalBottomSpace
import com.hundredwidgets.app.ui.components.BundledImage
import com.hundredwidgets.app.ui.components.ScreenTitle
import com.hundredwidgets.app.ui.components.SectionCard
import com.hundredwidgets.app.ui.components.SectionTitle
import com.hundredwidgets.app.ui.info
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.enterOnce
import com.hundredwidgets.app.ui.motion.pressable
import com.hundredwidgets.app.ui.preview.PhonePreviews
import com.hundredwidgets.app.ui.preview.PreviewPhone
import com.hundredwidgets.app.ui.theme.ButtonHeight
import com.hundredwidgets.app.ui.theme.IconSize
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.core.model.Theme
import com.hundredwidgets.widget.designs.WidgetRegistry
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

@Composable
fun HomeScreen(
    onOpenTheme: (Theme) -> Unit,
    onOpenDesign: (DesignId) -> Unit,
    onBrowseWidgets: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val placed by viewModel.placed.collectAsStateWithLifecycle()
    HomeContent(placed = placed, onOpenTheme = onOpenTheme, onOpenDesign = onOpenDesign, onBrowseWidgets = onBrowseWidgets)
}

/** Home without its view model, so previews and screenshot tests can show it with sample data. */
@Composable
fun HomeContent(
    placed: List<PlacedWidget>,
    onOpenTheme: (Theme) -> Unit,
    onOpenDesign: (DesignId) -> Unit,
    onBrowseWidgets: () -> Unit,
) {
    val pagerState = rememberPagerState { Theme.entries.size }
    val haptics = LocalHapticFeedback.current
    val seen = remember { mutableSetOf<Any>() }

    // A light tick each time the carousel settles on a new scene.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomSpace.current + Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            ScreenTitle(
                text = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.home_subtitle),
            )
        }
        item { SectionTitle(stringResource(R.string.home_scenes)) }
        item {
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 48.dp),
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                val theme = Theme.entries[page]
                SceneCard(
                    theme = theme,
                    pageOffset = { (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction },
                    onClick = { onOpenTheme(theme) },
                )
            }
        }
        item { PagerDots(pagerState) }
        item { SectionTitle(stringResource(R.string.home_your_widgets)) }
        if (placed.isEmpty()) {
            item {
                EmptyWidgets(
                    onBrowseWidgets = onBrowseWidgets,
                    modifier = Modifier.enterOnce(index = 0, key = "empty", seen = seen),
                )
            }
        } else {
            items(placed, key = { it.appWidgetId }) { widget ->
                PlacedWidgetRow(
                    widget = widget,
                    onClick = { onOpenDesign(widget.design.id) },
                    modifier = Modifier.enterOnce(index = placed.indexOf(widget), key = widget.appWidgetId, seen = seen),
                )
            }
        }
        item {
            SectionCard(Modifier.enterOnce(index = 1, key = "tip", seen = seen)) {
                Text(stringResource(R.string.home_tip_title), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    stringResource(R.string.home_tip_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Nothing placed yet: say so in one line and offer the way forward, not just a dead end. */
@Composable
private fun EmptyWidgets(onBrowseWidgets: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(stringResource(R.string.home_no_widgets_title), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            stringResource(R.string.home_no_widgets),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.lg))
        FilledTonalButton(onClick = onBrowseWidgets, modifier = Modifier.height(ButtonHeight.small)) {
            Text(stringResource(R.string.home_browse_widgets), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(Spacing.xs))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(IconSize.sm),
            )
        }
    }
}

/**
 * One scene per theme. Cards beside the centred one shrink slightly and dim, so the active
 * scene stands out without any decorative motion.
 */
@Composable
private fun SceneCard(theme: Theme, pageOffset: () -> Float, onClick: () -> Unit) {
    val designCount = WidgetRegistry.forTheme(theme).size
    val shape = RoundedCornerShape(Radius.hero)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(400.dp)
            .graphicsLayer {
                val distance = abs(pageOffset()).coerceIn(0f, 1f)
                val scale = lerp(1f, 0.92f, distance)
                scaleX = scale
                scaleY = scale
                alpha = lerp(1f, 0.6f, distance)
            }
            .clip(shape)
            .pressable(onClickLabel = stringResource(R.string.action_open), role = Role.Button, onClick = onClick),
    ) {
        BundledImage(res = theme.info.backdrop, contentDescription = null, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))))
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(theme.displayName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                stringResource(theme.info.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xD9FFFFFF),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                pluralStringResource(R.plurals.home_design_count, designCount, designCount),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xB3FFFFFF),
            )
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

/** The current page's dot stretches into a pill; the others stay small. */
@Composable
private fun PagerDots(state: PagerState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth(),
    ) {
        repeat(state.pageCount) { index ->
            val selected = state.currentPage == index
            val width by animateDpAsState(if (selected) 22.dp else 8.dp, Motion.gentle(), label = "dotWidth")
            val color by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                label = "dotColor",
            )
            Box(
                Modifier
                    .size(width = width, height = 8.dp)
                    .background(color, CircleShape),
            )
        }
    }
}

/** A widget already on the home screen: theme thumbnail, name, theme and size, and a chevron. */
@Composable
private fun PlacedWidgetRow(widget: PlacedWidget, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.row)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = Spacing.lg)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pressable(onClickLabel = stringResource(R.string.action_open), onClick = onClick)
            .padding(Spacing.md),
    ) {
        BundledImage(
            res = widget.design.theme.info.backdrop,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(Radius.chip)),
        )
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(stringResource(widget.design.title), style = MaterialTheme.typography.titleSmall)
            Text(
                "${widget.design.theme.displayName} · ${widget.design.size.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@PhonePreviews
@Composable
internal fun HomePreview() {
    PreviewPhone(selectedTab = 0) {
        HomeContent(
            placed = WidgetRegistry.all.take(2).mapIndexed { index, design -> PlacedWidget(index, design) },
            onOpenTheme = {},
            onOpenDesign = {},
            onBrowseWidgets = {},
        )
    }
}

@PhonePreviews
@Composable
internal fun HomeEmptyPreview() {
    PreviewPhone(selectedTab = 0) {
        HomeContent(placed = emptyList(), onOpenTheme = {}, onOpenDesign = {}, onBrowseWidgets = {})
    }
}
