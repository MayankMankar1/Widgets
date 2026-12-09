package com.hundredwidgets.v2.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion

/**
 * Shared-element plumbing (V1's lessons, docs/ux-guide.md): a hero flies on a layer above both
 * screens, outside every parent clip, so it carries its own rounded [Shape] while it moves.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun ProvideNavScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavScope provides scope, content = content)
}

object HeroKeys {
    fun widget(id: String) = "mw-$id"
    fun wallpaper(id: String) = "wp-$id"
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val heroBounds = BoundsTransform { _, _ -> tween(V2Motion.HERO, easing = V2Motion.Standard) }

/** Morphs this element into the one with the same [key] on the next screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.hero(key: String, shape: Shape): Modifier = composed {
    val shared = LocalSharedScope.current
    val scope = LocalNavScope.current
    if (shared == null || scope == null || LocalReducedMotion.current) {
        Modifier
    } else {
        with(shared) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = scope,
                boundsTransform = heroBounds,
                clipInOverlayDuringTransition = OverlayClip(shape),
            )
        }
    }
}
