package com.hundredwidgets.v2.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.ui.collection.CollectionScreen
import com.hundredwidgets.v2.ui.customize.CustomizeScreen
import com.hundredwidgets.v2.ui.motion.LocalSharedScope
import com.hundredwidgets.v2.ui.motion.ProvideNavScope
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.settings.SettingsScreen
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.wallpapers.WallpaperPreviewScreen
import com.hundredwidgets.v2.ui.wallpapers.WallpapersScreen
import com.hundredwidgets.v2.ui.widgets.WidgetsScreen
import kotlin.math.roundToInt
import kotlin.reflect.KClass

private data class Tab(val route: Any, val routeClass: KClass<*>, val nav: NavTab)

private val tabs = listOf(
    Tab(WidgetsRoute, WidgetsRoute::class, NavTab(R.string.tab_widgets, R.drawable.ic_v2_grid)),
    Tab(WallpapersRoute, WallpapersRoute::class, NavTab(R.string.tab_wallpapers, R.drawable.ic_v2_image)),
    Tab(CollectionRoute, CollectionRoute::class, NavTab(R.string.tab_collection, R.drawable.ic_v2_bookmark)),
    Tab(SettingsRoute, SettingsRoute::class, NavTab(R.string.tab_settings, R.drawable.ic_v2_tune)),
)

/**
 * V2's frame: four tabs under the floating bar, plus Customize and the wallpaper preview, which
 * hide the bar. Tabs fade in and rise 2 % of the screen (nav, enter easing); detail pages fade
 * while their hero morphs. The back swipe plays the same animations (no default shrink).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun V2Root() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = tabs.indexOfFirst { entry?.destination.isIn(it.routeClass) }
    var lastTab by rememberSaveable { mutableIntStateOf(0) }
    SideEffect { if (current >= 0) lastTab = current }
    val reduced = LocalReducedMotion.current

    Box(Modifier.fillMaxSize().background(V2Colors.Bg)) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSharedScope provides this) {
                NavHost(
                    navController = nav,
                    startDestination = WidgetsRoute,
                    enterTransition = { enter(reduced) },
                    exitTransition = { exit(reduced) },
                    popEnterTransition = { enter(reduced) },
                    popExitTransition = { exit(reduced) },
                    predictivePopEnterTransition = { _ -> enter(reduced) },
                    predictivePopExitTransition = { _ -> exit(reduced) },
                ) {
                    composable<WidgetsRoute> {
                        ProvideNavScope(this) {
                            WidgetsScreen(
                                onOpen = { id -> nav.navigate(CustomizeRoute(id)) },
                                onOpenSaved = { nav.toTab(CollectionRoute) },
                            )
                        }
                    }
                    composable<WallpapersRoute> {
                        ProvideNavScope(this) {
                            WallpapersScreen(onOpen = { id, collection -> nav.navigate(WallpaperRoute(id, collection)) })
                        }
                    }
                    composable<CollectionRoute> {
                        ProvideNavScope(this) {
                            CollectionScreen(
                                onOpenWidget = { id -> nav.navigate(CustomizeRoute(id)) },
                                onOpenWallpaper = { id -> nav.navigate(WallpaperRoute(id)) },
                                onBrowse = { nav.toTab(WidgetsRoute) },
                            )
                        }
                    }
                    composable<SettingsRoute> {
                        ProvideNavScope(this) { SettingsScreen() }
                    }
                    composable<CustomizeRoute> {
                        ProvideNavScope(this) { CustomizeScreen(onBack = { nav.popBackStack() }) }
                    }
                    composable<WallpaperRoute> {
                        ProvideNavScope(this) { WallpaperPreviewScreen(onClose = { nav.popBackStack() }) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = current >= 0,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reduced) EnterTransition.None else slideInVertically(V2Motion.touch()) { it } + fadeIn(tween(V2Motion.QUICK)),
            exit = if (reduced) ExitTransition.None else slideOutVertically(tween(V2Motion.NAV, easing = V2Motion.Exit)) { it } + fadeOut(tween(V2Motion.NAV)),
        ) {
            FloatingNav(
                tabs = tabs.map { it.nav },
                selected = if (current >= 0) current else lastTab,
                onSelect = { index -> nav.toTab(tabs[index].route) },
                modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
    }
}

private fun NavBackStackEntry.isTab() = tabs.any { destination.isIn(it.routeClass) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(reduced: Boolean): EnterTransition {
    if (reduced) return EnterTransition.None
    return if (initialState.isTab() && targetState.isTab()) {
        fadeIn(tween(V2Motion.NAV, delayMillis = 60, easing = V2Motion.Enter)) +
            slideInVertically(tween(V2Motion.NAV + 80, delayMillis = 60, easing = V2Motion.Enter)) { (it * 0.02f).roundToInt() }
    } else {
        fadeIn(tween(V2Motion.SCREEN, easing = V2Motion.Standard))
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(reduced: Boolean): ExitTransition {
    if (reduced) return ExitTransition.None
    return if (initialState.isTab() && targetState.isTab()) {
        fadeOut(tween(V2Motion.QUICK, easing = V2Motion.Exit))
    } else {
        fadeOut(tween(V2Motion.SCREEN, easing = V2Motion.Standard))
    }
}

private fun NavDestination?.isIn(route: KClass<*>): Boolean = this?.hierarchy?.any { it.hasRoute(route) } == true

private fun NavController.toTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
