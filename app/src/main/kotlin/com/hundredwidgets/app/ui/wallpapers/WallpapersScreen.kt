package com.hundredwidgets.app.ui.wallpapers

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.app.R
import com.hundredwidgets.app.navigation.HideTabBar
import com.hundredwidgets.app.navigation.LocalBottomSpace
import com.hundredwidgets.app.ui.components.BundledImage
import com.hundredwidgets.app.ui.components.ScreenTitle
import com.hundredwidgets.app.ui.components.WallpaperImage
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.enterOnce
import com.hundredwidgets.app.ui.motion.pressable
import com.hundredwidgets.app.ui.preview.PhonePreviews
import com.hundredwidgets.app.ui.preview.PreviewPhone
import com.hundredwidgets.app.ui.theme.ButtonHeight
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.app.wallpaper.WallpaperTarget
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.Shape
import java.time.Duration
import java.time.temporal.ChronoUnit

/**
 * Every wallpaper in one two-column grid, mixed across collections so neighbours differ. Tapping
 * one grows it into a full-screen preview with a sample lock-screen clock, where the user sets it
 * and sees progress and success in place.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WallpapersScreen(viewModel: WallpapersViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    WallpapersContent(
        status = status,
        onSetWallpaper = viewModel::setWallpaper,
        onStatusShown = viewModel::statusShown,
    )
}

/**
 * The grid and the full-screen preview without the view model, for previews and screenshot
 * tests. [initialPreviewId] opens a wallpaper's preview straight away.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WallpapersContent(
    status: WallpaperStatus?,
    onSetWallpaper: (Wallpaper, WallpaperTarget) -> Unit,
    onStatusShown: () -> Unit,
    initialPreviewId: String? = null,
) {
    var previewingId by rememberSaveable { mutableStateOf(initialPreviewId) }
    val haptics = LocalHapticFeedback.current
    val seen = remember { mutableSetOf<Any>() }
    // Hoisted so closing a preview returns to the same scroll position.
    val gridState = rememberLazyGridState()

    BackHandler(enabled = previewingId != null) { previewingId = null }

    LaunchedEffect(status) {
        when (status) {
            WallpaperStatus.DONE -> {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                delay(1_200)
                onStatusShown()
                previewingId = null
            }
            WallpaperStatus.FAILED -> {
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                delay(2_500)
                onStatusShown()
            }
            WallpaperStatus.APPLYING, null -> Unit
        }
    }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = previewingId?.let(WallpaperCatalog::find),
            transitionSpec = { fadeIn(tween(Motion.MEDIUM)) togetherWith fadeOut(tween(Motion.MEDIUM)) },
            label = "wallpaperPreview",
        ) { wallpaper ->
            if (wallpaper == null) {
                Column(Modifier.fillMaxSize()) {
                    ScreenTitle(
                        text = stringResource(R.string.tab_wallpapers),
                        subtitle = stringResource(R.string.wallpapers_preview_hint),
                    )
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(
                            start = Spacing.lg,
                            end = Spacing.lg,
                            bottom = LocalBottomSpace.current + Spacing.lg,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        itemsIndexed(WallpaperCatalog.all, key = { _, it -> it.id }) { index, item ->
                            WallpaperTile(
                                wallpaper = item,
                                onClick = { previewingId = item.id },
                                modifier = Modifier.enterOnce(index = index, key = item.id, seen = seen),
                                imageModifier = Modifier.wallpaperHero(
                                    item,
                                    this@SharedTransitionLayout,
                                    this@AnimatedContent,
                                    RoundedCornerShape(Radius.card),
                                ),
                            )
                        }
                    }
                }
            } else {
                // Full screen: the tab bar steps aside so the wallpaper and its buttons own the screen.
                HideTabBar()
                val reduced = LocalReducedMotion.current
                WallpaperPreview(
                    wallpaper = wallpaper,
                    status = status,
                    imageModifier = Modifier.wallpaperHero(
                        wallpaper,
                        this@SharedTransitionLayout,
                        this@AnimatedContent,
                        RoundedCornerShape(Radius.hero),
                    ),
                    // The morphing picture flies above everything, so the controls would sit
                    // hidden under it and pop in when it lands. They fade in once it has landed.
                    controlsModifier = if (reduced) {
                        Modifier
                    } else {
                        with(this@AnimatedContent) {
                            Modifier.animateEnterExit(
                                enter = fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.LONG)),
                                exit = fadeOut(tween(Motion.SHORT)),
                            )
                        }
                    },
                    onSet = { target -> onSetWallpaper(wallpaper, target) },
                    onClose = { previewingId = null },
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.wallpaperHero(
    wallpaper: Wallpaper,
    shared: SharedTransitionScope,
    scope: AnimatedVisibilityScope,
    // Rounds the picture while it flies (it moves on a layer above both screens, outside their clips).
    clip: Shape,
): Modifier {
    if (LocalReducedMotion.current) return this
    return with(shared) {
        this@wallpaperHero.sharedElement(
            sharedContentState = rememberSharedContentState("wallpaper-${wallpaper.id}"),
            animatedVisibilityScope = scope,
            boundsTransform = { _, _ -> tween(Motion.LONG, easing = Motion.Emphasized) },
            clipInOverlayDuringTransition = OverlayClip(clip),
        )
    }
}

/** A tall rounded thumbnail with no caption: the picture is the label (its title is read out). */
@Composable
private fun WallpaperTile(
    wallpaper: Wallpaper,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(9f / 18f)
            .clip(RoundedCornerShape(Radius.card))
            .pressable(onClickLabel = stringResource(R.string.action_open), onClick = onClick),
    ) {
        BundledImage(res = wallpaper.thumb, contentDescription = wallpaper.title(), modifier = imageModifier.fillMaxSize())
    }
}

@Composable
private fun WallpaperPreview(
    wallpaper: Wallpaper,
    status: WallpaperStatus?,
    onSet: (WallpaperTarget) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    controlsModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val title = wallpaper.title()
    // The sample clock ticks over on the minute, like the real lock screen.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(Duration.between(LocalDateTime.now(), nextMinute).toMillis().coerceAtLeast(0) + 50)
            now = LocalDateTime.now()
        }
    }
    val time = remember(now) {
        now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"))
    }
    val date = remember(now) { now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }

    Box(
        modifier
            .fillMaxSize()
            // The preview hides the tab bar, so it leaves room for the system navigation bar only.
            // (LocalBottomSpace changes as the bar hides and returns, which moved the bottom edge
            // while the picture was morphing in and out.)
            .navigationBarsPadding()
            .padding(Spacing.md)
            .clip(RoundedCornerShape(Radius.hero)),
    ) {
        WallpaperImage(
            thumb = wallpaper.thumb,
            full = wallpaper.image,
            contentDescription = title,
            modifier = imageModifier.fillMaxSize(),
        )
        IconButton(
            onClick = onClose,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x66000000), contentColor = Color.White),
            modifier = controlsModifier
                .align(Alignment.TopStart)
                .padding(Spacing.md),
        ) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
        }
        // Sample lock-screen clock, so the wallpaper is judged with something on top of it.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = controlsModifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp),
        ) {
            Text(time, color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light)
            Text(date, color = Color(0xE6FFFFFF), style = MaterialTheme.typography.titleMedium)
        }
        Column(
            modifier = controlsModifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = Spacing.lg, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn(tween(Motion.MEDIUM)) togetherWith fadeOut(tween(Motion.SHORT)) },
                label = "wallpaperStatus",
            ) { current ->
                when (current) {
                    null, WallpaperStatus.FAILED -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (current == WallpaperStatus.FAILED) {
                                stringResource(R.string.wallpapers_failed)
                            } else {
                                stringResource(R.string.wallpapers_set_title, title)
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TargetButton(R.string.wallpapers_target_home, primary = false, Modifier.weight(1f)) {
                                onSet(WallpaperTarget.HOME)
                            }
                            TargetButton(R.string.wallpapers_target_lock, primary = false, Modifier.weight(1f)) {
                                onSet(WallpaperTarget.LOCK)
                            }
                            TargetButton(R.string.wallpapers_target_both, primary = true, Modifier.weight(1f)) {
                                onSet(WallpaperTarget.BOTH)
                            }
                        }
                    }
                    WallpaperStatus.APPLYING -> StatusRow(text = stringResource(R.string.wallpapers_applying)) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                    WallpaperStatus.DONE -> StatusRow(text = stringResource(R.string.wallpapers_done)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A "Set as" choice. These sit on the wallpaper, not on the app's surface, so they look the same
 * in light and dark: Both (what most people want) is solid white, the other two are quieter.
 */
@Composable
private fun TargetButton(label: Int, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(ButtonHeight.small)
            .clip(CircleShape)
            .background(if (primary) Color.White else Color(0x29FFFFFF))
            .border(1.dp, if (primary) Color.Transparent else Color(0x4DFFFFFF), CircleShape)
            .pressable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.sm),
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) Color(0xFF111113) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusRow(text: String, icon: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(88.dp)) {
        icon()
        Spacer(Modifier.width(Spacing.md))
        Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

@PhonePreviews
@Composable
internal fun WallpapersPreview() {
    PreviewPhone(selectedTab = 2) {
        WallpapersContent(status = null, onSetWallpaper = { _, _ -> }, onStatusShown = {})
    }
}

@PhonePreviews
@Composable
internal fun WallpaperDetailPreview() {
    PreviewPhone {
        WallpapersContent(
            status = null,
            onSetWallpaper = { _, _ -> },
            onStatusShown = {},
            initialPreviewId = WallpaperCatalog.all.first().id,
        )
    }
}
