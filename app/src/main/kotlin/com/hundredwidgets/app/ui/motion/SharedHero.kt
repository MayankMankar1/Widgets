package com.hundredwidgets.app.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale

/**
 * Shared-element plumbing between navigation destinations. The app root provides the
 * [SharedTransitionScope]; each destination provides its own [AnimatedVisibilityScope].
 * Screens only call [sharedHero], so they still work (without the morph) in previews.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalNavAnimatedScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun ProvideNavAnimatedScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedScope provides scope, content = content)
}

/** Hero keys, so both ends of a morph use the same one. */
object HeroKeys {
    fun designBackdrop(designId: String) = "design-backdrop-$designId"
    fun designWidget(designId: String) = "design-widget-$designId"
    fun designTitle(designId: String) = "design-title-$designId"
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val heroBounds = BoundsTransform { _, _ -> tween(Motion.LONG, easing = Motion.Emphasized) }

/**
 * Morphs this element into the element with the same [key] on the next screen. It flies on a
 * layer above both screens, so [clip] gives it its rounded corners while it moves (without it,
 * a rounded card flies square and snaps round when it lands).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedHero(key: String, clip: Shape? = null): Modifier = composed {
    val shared = LocalSharedTransitionScope.current
    val scope = LocalNavAnimatedScope.current
    if (shared == null || scope == null || LocalReducedMotion.current) {
        Modifier
    } else {
        with(shared) {
            if (clip == null) {
                Modifier.sharedElement(
                    sharedContentState = rememberSharedContentState(key),
                    animatedVisibilityScope = scope,
                    boundsTransform = heroBounds,
                )
            } else {
                Modifier.sharedElement(
                    sharedContentState = rememberSharedContentState(key),
                    animatedVisibilityScope = scope,
                    boundsTransform = heroBounds,
                    clipInOverlayDuringTransition = OverlayClip(clip),
                )
            }
        }
    }
}

/**
 * Like [sharedHero], for things whose two ends differ in size: a title in two text styles, or a
 * widget preview at two scales. Each end keeps its own layout and is scaled to the moving bounds
 * while they cross-fade, so text never re-wraps mid-flight. [zIndex] stacks it above other heroes
 * (a widget above its wallpaper), since every hero flies on the same layer above the screens.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedHeroScaled(key: String, zIndex: Float = 0f): Modifier = composed {
    val shared = LocalSharedTransitionScope.current
    val scope = LocalNavAnimatedScope.current
    if (shared == null || scope == null || LocalReducedMotion.current) {
        Modifier
    } else {
        with(shared) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = scope,
                enter = fadeIn(tween(Motion.MEDIUM)),
                exit = fadeOut(tween(Motion.MEDIUM)),
                boundsTransform = heroBounds,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center),
                zIndexInOverlay = zIndex,
            )
        }
    }
}
