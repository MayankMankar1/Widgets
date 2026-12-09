package com.hundredwidgets.v2.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.hundredwidgets.v2.ui.theme.LocalHapticsOn
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion

/**
 * V2's motion tokens, from the Figma "Motion & interactions" page. Every duration, easing and
 * spring in V2 comes from here.
 */
object V2Motion {
    /** Button and press feedback. */
    const val INSTANT = 120

    /** Small changes: icons, toggles, colour. */
    const val QUICK = 180

    /** Card selection and borders. */
    const val CARD = 200

    /** Tab switch and the nav indicator. */
    const val NAV = 280

    /** Screen transitions. */
    const val SCREEN = 320

    /** Bottom sheets in (out is 250 ms). */
    const val SHEET = 360

    /** Card → customize, thumbnail → full screen. */
    const val HERO = 420

    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** For anything the finger touches: settles with no visible bounce. */
    fun <T> touch(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 500f)

    /** Hearts and success marks only: a small, quick overshoot. */
    fun <T> pop(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 700f)
}

/** A click target that shrinks to 0.97 while pressed and springs back. */
fun Modifier.pressable(label: String? = null, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(if (pressed && !reduced) 0.97f else 1f, V2Motion.touch(), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = ripple(), onClickLabel = label, role = role, onClick = onClick)
}

/** Haptics that respect the Settings switch. No haptics on tab switches (DECISIONS.md). */
@Composable
fun rememberHaptic(): (HapticFeedbackType) -> Unit {
    val haptics = LocalHapticFeedback.current
    val on = LocalHapticsOn.current
    return remember(haptics, on) { { type -> if (on) haptics.performHapticFeedback(type) } }
}
