package com.hundredwidgets.app.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.app.R
import com.hundredwidgets.app.ui.components.DesignBackdrop
import com.hundredwidgets.app.ui.components.WidgetPreview
import com.hundredwidgets.app.ui.components.isWide
import com.hundredwidgets.app.ui.motion.HeroKeys
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.enterOnce
import com.hundredwidgets.app.ui.motion.sharedHeroScaled
import com.hundredwidgets.app.ui.preview.PhonePreviews
import com.hundredwidgets.app.ui.preview.PreviewPhone
import com.hundredwidgets.app.ui.theme.ButtonHeight
import com.hundredwidgets.app.ui.theme.IconSize
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.core.model.AppPermission
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.core.model.DataSource
import com.hundredwidgets.widget.designs.WidgetDesign
import com.hundredwidgets.widget.designs.WidgetRegistry
import kotlinx.coroutines.launch

@Composable
fun DesignDetailScreen(
    onBack: () -> Unit,
    viewModel: DesignDetailViewModel = hiltViewModel(),
) {
    val design = viewModel.design
    if (design == null) {
        Column(Modifier.padding(Spacing.screen)) {
            Text(stringResource(R.string.detail_not_found))
            TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
        }
        return
    }
    val clockFormat by viewModel.clockFormat.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    DesignDetailContent(
        design = design,
        clockFormat = clockFormat,
        isFavorite = isFavorite,
        onBack = onBack,
        onToggleFavorite = viewModel::toggleFavorite,
        onAdd = viewModel::addToHomeScreen,
    )
}

/** The detail page without its view model, for previews and screenshot tests. */
@Composable
fun DesignDetailContent(
    design: WidgetDesign,
    clockFormat: ClockFormat,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAdd: () -> PinOutcome,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val seen = remember { mutableSetOf<Any>() }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = Spacing.xs, end = Spacing.md, top = Spacing.xs),
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                }
                Spacer(Modifier.weight(1f))
                FavoriteButton(
                    isFavorite = isFavorite,
                    onToggle = {
                        haptics.performHapticFeedback(
                            if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                        )
                        onToggleFavorite()
                    },
                )
            }
            DesignBackdrop(
                design = design,
                modifier = Modifier
                    .padding(horizontal = Spacing.lg)
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(Radius.hero)),
            ) {
                WidgetPreview(
                    design = design,
                    clockFormat = clockFormat,
                    scale = if (design.isWide) 0.85f else 1f,
                    // Flies with the wallpaper from the card, above it.
                    modifier = Modifier.sharedHeroScaled(HeroKeys.designWidget(design.id.value), zIndex = 1f),
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    stringResource(design.title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.sharedHeroScaled(HeroKeys.designTitle(design.id.value)),
                )
                Text(
                    stringResource(updateNote(design)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Steps 6 and 7 of the stagger (~270 ms): the text rises in as the title lands,
                    // instead of under it while it's still flying in from the card.
                    modifier = Modifier.enterOnce(index = 6, key = "note", seen = seen),
                )
            }
            DesignFacts(
                design = design,
                modifier = Modifier
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xl)
                    .enterOnce(index = 7, key = "facts", seen = seen),
            )
        }
        // The one action on this page stays at the bottom, in thumb reach, however far it scrolls.
        Button(
            onClick = { showAddSheet = true },
            modifier = Modifier
                .padding(horizontal = Spacing.lg)
                // This page never shows the tab bar, so it leaves room for the system navigation
                // bar only. (LocalBottomSpace grows the moment you go back, as the bar returns,
                // which made the button jump up while the page was leaving.)
                .navigationBarsPadding()
                .padding(top = Spacing.sm, bottom = Spacing.md)
                .fillMaxWidth()
                .height(ButtonHeight.large),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(IconSize.md))
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.detail_add), style = MaterialTheme.typography.titleSmall)
        }
    }

    if (showAddSheet) {
        AddWidgetSheet(
            design = design,
            clockFormat = clockFormat,
            onAdd = onAdd,
            onDismiss = { showAddSheet = false },
        )
    }
}

/** Size, how the widget updates, and what it needs: the questions people ask before adding one. */
@Composable
private fun DesignFacts(design: WidgetDesign, modifier: Modifier = Modifier) {
    val permissions = design.permissions.map { stringResource(it.label()) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    ) {
        FactRow(stringResource(R.string.detail_fact_size), stringResource(R.string.detail_fact_size_value, design.size.label))
        FactDivider()
        FactRow(stringResource(R.string.detail_fact_theme), design.theme.displayName)
        FactDivider()
        FactRow(stringResource(R.string.detail_fact_updates), stringResource(updateShort(design)))
        FactDivider()
        FactRow(
            stringResource(R.string.detail_fact_permissions),
            if (permissions.isEmpty()) stringResource(R.string.detail_fact_permissions_none) else permissions.joinToString(),
        )
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.md),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FactDivider() {
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

/** Heart that pops when toggled on; its label tells screen readers what a tap will do. */
@Composable
private fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !reduced && pop.value == 1f) {
            pop.snapTo(0.7f)
            pop.animateTo(1f, Motion.bouncy())
        }
    }
    FilledTonalIconToggleButton(checked = isFavorite, onCheckedChange = { onToggle() }) {
        Icon(
            painterResource(if (isFavorite) R.drawable.ic_heart else R.drawable.ic_heart_outline),
            contentDescription = stringResource(
                if (isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add,
            ),
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        )
    }
}

/**
 * Explains what happens before handing off to the launcher, then confirms with a check mark,
 * so adding a widget never feels like it silently did nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWidgetSheet(
    design: WidgetDesign,
    clockFormat: ClockFormat,
    onAdd: () -> PinOutcome,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var outcome by remember { mutableStateOf<PinOutcome?>(null) }
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        AnimatedContent(
            targetState = outcome,
            transitionSpec = {
                (fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT / 2)) +
                    scaleIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT / 2), initialScale = 0.92f)) togetherWith
                    fadeOut(tween(Motion.SHORT))
            },
            label = "addSheetStep",
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.xxl)
                .padding(bottom = Spacing.xxl),
        ) { step ->
            when (step) {
                null -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    Text(stringResource(R.string.detail_sheet_title), style = MaterialTheme.typography.titleLarge)
                    DesignBackdrop(
                        design = design,
                        hero = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(Radius.card)),
                    ) {
                        WidgetPreview(design = design, clockFormat = clockFormat, scale = 0.6f)
                    }
                    SheetStep(number = 1, text = stringResource(R.string.detail_sheet_step_confirm))
                    SheetStep(number = 2, text = stringResource(R.string.detail_sheet_step_place))
                    Button(
                        onClick = {
                            val result = onAdd()
                            if (result == PinOutcome.REQUESTED) {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            }
                            outcome = result
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ButtonHeight.large),
                    ) {
                        Text(stringResource(R.string.detail_sheet_add), style = MaterialTheme.typography.titleSmall)
                    }
                }
                PinOutcome.REQUESTED -> SheetResult(
                    success = true,
                    title = stringResource(R.string.detail_pin_requested_title),
                    body = stringResource(R.string.detail_pin_requested_body),
                    onDone = close,
                )
                PinOutcome.UNSUPPORTED -> SheetResult(
                    success = false,
                    title = stringResource(R.string.detail_pin_manual_title),
                    body = stringResource(R.string.detail_pin_manual_body),
                    onDone = close,
                )
            }
        }
    }
}

@Composable
private fun SheetStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
        ) {
            Text(number.toString(), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(Spacing.md))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SheetResult(success: Boolean, title: String, body: String, onDone: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val mark = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { mark.animateTo(1f, Motion.bouncy()) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (success) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        scaleX = mark.value
                        scaleY = mark.value
                    }
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonHeight.large),
        ) {
            Text(stringResource(R.string.action_done))
        }
    }
}

private fun updateShort(design: WidgetDesign): Int = when {
    DataSource.BATTERY in design.needs -> R.string.detail_fact_updates_battery
    design.needs.isEmpty() -> R.string.detail_fact_updates_live
    else -> R.string.detail_fact_updates_daily
}

private fun AppPermission.label(): Int = when (this) {
    AppPermission.READ_CALENDAR -> R.string.permission_calendar
    AppPermission.ACTIVITY_RECOGNITION -> R.string.permission_activity
    AppPermission.NOTIFICATION_POLICY -> R.string.permission_dnd
}

private fun updateNote(design: WidgetDesign): Int = when {
    DataSource.BATTERY in design.needs -> R.string.detail_note_battery
    design.needs.isEmpty() -> R.string.detail_note_live
    else -> R.string.detail_note_daily
}

@PhonePreviews
@Composable
internal fun DesignDetailPreview() {
    // No tab bar: the app hides it on detail pages.
    PreviewPhone {
        DesignDetailContent(
            design = WidgetRegistry.all.first(),
            clockFormat = ClockFormat.H24,
            isFavorite = true,
            onBack = {},
            onToggleFavorite = {},
            onAdd = { PinOutcome.REQUESTED },
        )
    }
}
