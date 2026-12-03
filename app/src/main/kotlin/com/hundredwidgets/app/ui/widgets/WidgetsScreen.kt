package com.hundredwidgets.app.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.app.R
import com.hundredwidgets.app.navigation.LocalBottomSpace
import com.hundredwidgets.app.ui.components.DesignCard
import com.hundredwidgets.app.ui.components.ScreenTitle
import com.hundredwidgets.app.ui.components.gridSpan
import com.hundredwidgets.app.ui.components.packedForGrid
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.enterOnce
import com.hundredwidgets.app.ui.preview.PhonePreviews
import com.hundredwidgets.app.ui.preview.PreviewPhone
import com.hundredwidgets.app.ui.theme.IconSize
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.core.model.Theme
import com.hundredwidgets.widget.designs.WidgetRegistry

@Composable
fun WidgetsScreen(
    initialThemeId: String?,
    onOpenDesign: (DesignId) -> Unit,
    viewModel: WidgetsViewModel = hiltViewModel(),
) {
    val clockFormat by viewModel.clockFormat.collectAsStateWithLifecycle()
    WidgetsContent(initialThemeId = initialThemeId, clockFormat = clockFormat, onOpenDesign = onOpenDesign)
}

/** The catalogue without its view model, for previews and screenshot tests. */
@Composable
fun WidgetsContent(
    initialThemeId: String?,
    clockFormat: ClockFormat,
    onOpenDesign: (DesignId) -> Unit,
) {
    var selectedThemeId by rememberSaveable(initialThemeId) { mutableStateOf(initialThemeId) }
    val designs = remember(selectedThemeId) {
        (selectedThemeId?.let { Theme.fromId(it) }?.let(WidgetRegistry::forTheme) ?: WidgetRegistry.all).packedForGrid()
    }
    val haptics = LocalHapticFeedback.current
    val seen = remember { mutableSetOf<Any>() }
    val select: (String?) -> Unit = { id ->
        if (id != selectedThemeId) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selectedThemeId = id
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(text = stringResource(R.string.tab_widgets))
        // The count rolls to its new value when a filter changes.
        AnimatedContent(
            targetState = designs.size,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically { if (up) it else -it } + fadeIn()) togetherWith
                    (slideOutVertically { if (up) -it else it } + fadeOut())
            },
            label = "designCount",
            modifier = Modifier.padding(start = Spacing.screen, bottom = Spacing.sm),
        ) { count ->
            Text(
                pluralStringResource(R.plurals.home_design_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Opening a scene preselects its theme; keep that chip in view instead of off-screen.
        val chipState = rememberLazyListState()
        val selectedChip = selectedThemeId?.let { id -> Theme.entries.indexOfFirst { it.id == id } + 1 } ?: 0
        LaunchedEffect(selectedChip) { chipState.animateScrollToItem(selectedChip) }
        LazyRow(
            state = chipState,
            contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "all") {
                ThemeChip(
                    label = stringResource(R.string.widgets_filter_all),
                    selected = selectedThemeId == null,
                    onClick = { select(null) },
                )
            }
            items(Theme.entries, key = { it.id }) { theme ->
                ThemeChip(
                    label = theme.displayName,
                    selected = selectedThemeId == theme.id,
                    onClick = { select(theme.id) },
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.lg,
                bottom = LocalBottomSpace.current + Spacing.lg,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(designs, key = { it.id.value }, span = { it.gridSpan() }) { design ->
                DesignCard(
                    design = design,
                    clockFormat = clockFormat,
                    onClick = { onOpenDesign(design.id) },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(Motion.MEDIUM),
                            placementSpec = Motion.gentle(),
                            fadeOutSpec = tween(Motion.SHORT),
                        )
                        .enterOnce(index = designs.indexOf(design), key = design.id.value, seen = seen),
                )
            }
        }
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(IconSize.sm)) }
        } else {
            null
        },
        shape = RoundedCornerShape(Radius.chip),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        modifier = Modifier.animateContentSize(Motion.gentle()),
    )
}


@PhonePreviews
@Composable
internal fun WidgetsPreview() {
    PreviewPhone(selectedTab = 1) {
        WidgetsContent(initialThemeId = null, clockFormat = ClockFormat.H24, onOpenDesign = {})
    }
}
