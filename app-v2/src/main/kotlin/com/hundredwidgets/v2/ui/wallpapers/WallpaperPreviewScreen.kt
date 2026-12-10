package com.hundredwidgets.v2.ui.wallpapers

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hundredwidgets.core.data.FavoritesRepository
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.Wallpaper
import com.hundredwidgets.v2.data.WallpaperCollection
import com.hundredwidgets.v2.data.Wallpapers
import com.hundredwidgets.v2.data.title
import com.hundredwidgets.v2.nav.WallpaperRoute
import com.hundredwidgets.v2.ui.components.HeartButton
import com.hundredwidgets.v2.ui.components.PrimaryButton
import com.hundredwidgets.v2.ui.components.RoundIconButton
import com.hundredwidgets.v2.ui.components.Segmented
import com.hundredwidgets.v2.ui.components.V2Icon
import com.hundredwidgets.v2.ui.components.V2Image
import com.hundredwidgets.v2.ui.components.V2Images
import com.hundredwidgets.v2.ui.motion.HeroKeys
import com.hundredwidgets.v2.ui.motion.LocalNavScope
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.motion.hero
import com.hundredwidgets.v2.ui.motion.rememberHaptic
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ApplyStatus { IDLE, APPLYING, DONE, FAILED }

@HiltViewModel
class WallpaperPreviewViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val favorites: FavoritesRepository,
    private val applier: WallpaperApplier,
) : ViewModel() {
    private val route = savedState.toRoute<WallpaperRoute>()
    val list: List<Wallpaper> = Wallpapers.inCollection(WallpaperCollection.entries.firstOrNull { it.name == route.collection })
    val startIndex: Int = list.indexOfFirst { it.id == route.wallpaperId }.coerceAtLeast(0)

    val saved: StateFlow<Set<String>> = favorites.favorites
        .map { set -> set.map { it.value }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _status = MutableStateFlow(ApplyStatus.IDLE)
    val status: StateFlow<ApplyStatus> = _status.asStateFlow()

    fun toggle(key: String) {
        viewModelScope.launch { favorites.toggle(DesignId(key)) }
    }

    fun apply(wp: Wallpaper, target: WallpaperTarget) {
        if (_status.value == ApplyStatus.APPLYING) return
        viewModelScope.launch {
            _status.value = ApplyStatus.APPLYING
            _status.value = runCatching { applier.apply(wp.image, target) }.fold({ ApplyStatus.DONE }, { ApplyStatus.FAILED })
        }
    }

    fun reset() {
        _status.value = ApplyStatus.IDLE
    }
}

/**
 * Full-screen preview: swipe sideways between wallpapers, tap the picture to hide or show the
 * controls, set it as home, lock or both. The controls fade in after the picture has landed, so
 * they never pop in under the flying hero (V1's lesson).
 */
@Composable
fun WallpaperPreviewScreen(onClose: () -> Unit, viewModel: WallpaperPreviewViewModel = hiltViewModel()) {
    val list = viewModel.list
    val pager = rememberPagerState(initialPage = viewModel.startIndex) { list.size }
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    var controls by rememberSaveable { mutableStateOf(true) }
    var target by rememberSaveable { mutableStateOf(WallpaperTarget.BOTH) }
    val haptic = rememberHaptic()
    val reduced = LocalReducedMotion.current
    val navScope = LocalNavScope.current
    // Visible only once the picture has landed, and gone as soon as it starts flying back.
    val landed = navScope == null || reduced ||
        (navScope.transition.currentState == EnterExitState.Visible && navScope.transition.targetState == EnterExitState.Visible)

    LaunchedEffect(status) {
        when (status) {
            ApplyStatus.DONE -> {
                haptic(HapticFeedbackType.Confirm)
                delay(1_200)
                viewModel.reset()
                onClose()
            }
            ApplyStatus.FAILED -> {
                haptic(HapticFeedbackType.Reject)
                delay(2_500)
                viewModel.reset()
            }
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, key = { list[it].id }, modifier = Modifier.fillMaxSize()) { page ->
            val wp = list[page]
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (page == viewModel.startIndex) Modifier.hero(HeroKeys.wallpaper(wp.id), RectangleShape) else Modifier)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controls = !controls },
            ) {
                V2Image(wp.thumb, null, Modifier.fillMaxSize())
                V2Image(wp.image, wp.title(), Modifier.fillMaxSize(), fullSize = true)
            }
        }

        val current = list[pager.currentPage]
        AnimatedVisibility(
            visible = controls && landed,
            enter = fadeIn(tween(V2Motion.QUICK)),
            exit = fadeOut(tween(V2Motion.QUICK)),
        ) {
            Box(Modifier.fillMaxSize()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    RoundIconButton(R.drawable.ic_v2_close, stringResource(R.string.action_close), onClose, size = 44.dp, background = Color(0x730A0A0B))
                    Box(Modifier.weight(1f))
                    val title = current.title()
                    HeartButton(
                        current.favoriteKey in saved, stringResource(if (current.favoriteKey in saved) R.string.fav_remove else R.string.fav_add, title),
                        { viewModel.toggle(current.favoriteKey) }, size = 44.dp, iconSize = 22.dp, background = Color(0x730A0A0B), idleTint = V2Colors.Text,
                    )
                }
                LockClock(current.thumb, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 88.dp))
                Controls(
                    wp = current,
                    page = pager.currentPage,
                    count = list.size,
                    target = target,
                    onTarget = { target = it },
                    status = status,
                    onApply = { viewModel.apply(current, target) },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
                )
            }
        }
    }
}

/**
 * A sample lock-screen clock that ticks over on the minute, in Doto. Like Android's own lock
 * screen it turns dark over a light wallpaper (white was hard to read on the Clay ones).
 */
@Composable
private fun LockClock(@DrawableRes thumb: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val light by produceState<Boolean?>(null, thumb) { value = V2Images.isLightBehindClock(context, thumb) }
    val ink by animateColorAsState(if (light == true) V2Colors.Bg else Color.White, tween(V2Motion.QUICK), label = "clockInk")
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val next = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(java.time.Duration.between(LocalDateTime.now(), next).toMillis().coerceAtLeast(0) + 50)
            now = LocalDateTime.now()
        }
    }
    val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"))
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(time, style = V2Type.DotDisplay.copy(fontSize = 76.sp, lineHeight = 76.sp), color = ink)
        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = V2Type.CardTitle, color = ink)
    }
}

@Composable
private fun Controls(
    wp: Wallpaper,
    page: Int,
    count: Int,
    target: WallpaperTarget,
    onTarget: (WallpaperTarget) -> Unit,
    status: ApplyStatus,
    onApply: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier) {
        PageDots(page, count)
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xC70A0A0B)).padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(wp.title(), style = V2Type.Section, color = V2Colors.Text)
                Text(stringResource(wp.collection.title), style = V2Type.Meta, color = V2Colors.Text2)
            }
            Segmented(
                options = listOf(
                    WallpaperTarget.HOME to stringResource(R.string.wallpapers_home),
                    WallpaperTarget.LOCK to stringResource(R.string.wallpapers_lock),
                    WallpaperTarget.BOTH to stringResource(R.string.wallpapers_both),
                ),
                selected = target,
                onSelect = onTarget,
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedContent(
                targetState = status,
                transitionSpec = { (fadeIn(tween(V2Motion.QUICK)) + scaleIn(V2Motion.pop(), initialScale = 0.92f)) togetherWith fadeOut(tween(V2Motion.INSTANT)) },
                label = "apply",
            ) { s ->
                when (s) {
                    ApplyStatus.IDLE -> PrimaryButton(stringResource(R.string.wallpapers_apply_wallpaper), onApply, Modifier.fillMaxWidth())
                    ApplyStatus.APPLYING -> StatusRow(stringResource(R.string.wallpapers_applying)) {
                        CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                    ApplyStatus.DONE -> StatusRow(stringResource(R.string.wallpapers_done)) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp).clip(CircleShape).background(accent)) {
                            V2Icon(R.drawable.ic_v2_check, V2Colors.OnAccent, size = 18.dp)
                        }
                    }
                    ApplyStatus.FAILED -> Text(
                        stringResource(R.string.wallpapers_failed), style = V2Type.Body, color = V2Colors.Danger,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusRow(text: String, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    ) {
        icon()
        Text(text, style = V2Type.CardTitle, color = V2Colors.Text)
    }
}

@Composable
private fun PageDots(page: Int, count: Int) {
    val accent = LocalAccent.current
    val window = 7
    val start = (page - window / 2).coerceIn(0, (count - window).coerceAtLeast(0))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in start until minOf(count, start + window)) {
            val on = i == page
            Box(Modifier.size(if (on) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (on) accent else Color(0x80F5F5F2)))
        }
    }
}
