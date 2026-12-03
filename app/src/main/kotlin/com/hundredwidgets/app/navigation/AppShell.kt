package com.hundredwidgets.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion

/**
 * Space a screen leaves free at its bottom so the last item can scroll clear of the floating
 * tab bar (or of the system navigation bar when the tab bar is hidden). Lists add it to their
 * content padding instead of stopping above the bar, so content passes behind the floating pill.
 */
val LocalBottomSpace = compositionLocalOf { 0.dp }

/** Screens that show something full-screen (the wallpaper preview) hide the tab bar with [HideTabBar]. */
class TabBarVisibility {
    private val hiders = mutableStateListOf<Any>()

    val hidden: Boolean get() = hiders.isNotEmpty()

    fun hide(token: Any) {
        hiders += token
    }

    fun show(token: Any) {
        hiders -= token
    }
}

val LocalTabBarVisibility = staticCompositionLocalOf { TabBarVisibility() }

/** Hides the tab bar for as long as the caller is on screen. */
@Composable
fun HideTabBar() {
    val visibility = LocalTabBarVisibility.current
    DisposableEffect(visibility) {
        val token = Any()
        visibility.hide(token)
        onDispose { visibility.show(token) }
    }
}

/**
 * The app frame shared by the real app and the previews: the screen fills the window under the
 * status bar, and the floating tab bar sits on top of it. The bar slides down out of the way on
 * pages that aren't tabs ([tabBarAllowed] false) and while a screen asks with [HideTabBar].
 */
@Composable
fun AppShell(
    selectedTab: Int,
    tabBarAllowed: Boolean,
    onSelectTab: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    val visibility = remember { TabBarVisibility() }
    val showBar = tabBarAllowed && !visibility.hidden
    val reduced = LocalReducedMotion.current
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomSpace: Dp = navigationBar + if (showBar) TabBarHeight else 0.dp

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalTabBarVisibility provides visibility,
                LocalBottomSpace provides bottomSpace,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                ) {
                    content()
                }
            }
            AnimatedVisibility(
                visible = showBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = if (reduced) {
                    EnterTransition.None
                } else {
                    slideInVertically(Motion.gentle()) { it } + fadeIn(tween(Motion.SHORT))
                },
                exit = if (reduced) {
                    ExitTransition.None
                } else {
                    slideOutVertically(tween(Motion.MEDIUM, easing = Motion.EmphasizedAccelerate)) { it } +
                        fadeOut(tween(Motion.MEDIUM))
                },
            ) {
                TabBar(items = tabBarItems, selected = selectedTab, onSelect = onSelectTab)
            }
        }
    }
}
