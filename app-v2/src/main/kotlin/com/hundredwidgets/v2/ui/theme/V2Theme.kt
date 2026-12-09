package com.hundredwidgets.v2.ui.theme

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.ui.motion.V2Motion

/**
 * V2's design system, mirroring the Figma "100Widgets — Redesign" file: a near-black foundation,
 * one accent (Electric Lime by default; the person can pick another in Settings), Manrope for the
 * interface and Doto (dot matrix) for big numerals and the wordmark.
 */
object V2Colors {
    val Bg = Color(0xFF0A0A0B)
    val Surface = Color(0xFF141416)
    val Surface2 = Color(0xFF1C1C1F)
    val Surface3 = Color(0xFF26262A)
    val Border = Color(0xFF232326)
    val WidgetLine = Color(0xFF2A2A2E)
    val Text = Color(0xFFF5F5F2)
    val Text2 = Color(0xFF9C9CA3)

    /** Tertiary text; 4.6:1 on [Bg], so it stays readable at 11 sp. */
    val Text3 = Color(0xFF7A7A82)
    val OnAccent = Color(0xFF0A0A0B)
    val Danger = Color(0xFFFF6B5E)
}

/** The four accents explored in Figma. Only one is used at a time. */
enum class Accent(val color: Color, @StringRes val label: Int) {
    LIME(Color(0xFFD7FF57), R.string.accent_lime),
    VIOLET(Color(0xFFA98BFF), R.string.accent_violet),
    AMBER(Color(0xFFFFC95C), R.string.accent_amber),
    TEAL(Color(0xFF69D9D0), R.string.accent_teal),
}

/** The current accent colour; changes cross-fade over [V2Motion.NAV]. */
val LocalAccent = compositionLocalOf { Accent.LIME.color }

/** True when animations should be skipped (the phone's setting or V2's own switch). */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** False when the person turned haptics off in Settings. */
val LocalHapticsOn = staticCompositionLocalOf { true }

// Manrope is a variable font: each weight is the same file at a different "wght".
val Manrope = FontFamily(
    Font(R.font.v2_manrope, FontWeight.Normal),
    Font(R.font.v2_manrope, FontWeight.Medium),
    Font(R.font.v2_manrope, FontWeight.SemiBold),
    Font(R.font.v2_manrope, FontWeight.Bold),
    Font(R.font.v2_manrope, FontWeight.ExtraBold),
)
val Doto = FontFamily(Font(R.font.v2_doto, FontWeight.ExtraBold))

object V2Type {
    val HeadingMain = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.9).sp)
    val Section = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.4).sp)
    val CardTitle = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp)
    val Body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp)
    val Label = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp)
    val Meta = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp)
    val Overline = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.4.sp)
    val DotDisplay = TextStyle(fontFamily = Doto, fontWeight = FontWeight.ExtraBold, fontSize = 56.sp, lineHeight = 56.sp, letterSpacing = (-1).sp)
    val DotLabel = TextStyle(fontFamily = Doto, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 18.sp, letterSpacing = 0.5.sp)
}

/** 8-point spacing (with 4 and 12) and the four radii from the brief. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Radii {
    val s = 12.dp
    val m = 16.dp
    val l = 20.dp
    val xl = 24.dp
    val hero = 28.dp
}

@Composable
fun V2Theme(accent: Accent, reducedMotion: Boolean, hapticsOn: Boolean, content: @Composable () -> Unit) {
    val accentColor by animateColorAsState(accent.color, tween(V2Motion.NAV, easing = V2Motion.Standard), label = "accent")
    val scheme = darkColorScheme(
        primary = accentColor,
        onPrimary = V2Colors.OnAccent,
        background = V2Colors.Bg,
        onBackground = V2Colors.Text,
        surface = V2Colors.Surface,
        onSurface = V2Colors.Text,
        surfaceContainer = V2Colors.Surface,
        surfaceContainerHigh = V2Colors.Surface2,
        surfaceContainerLow = V2Colors.Surface,
        onSurfaceVariant = V2Colors.Text2,
        outline = V2Colors.Border,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalAccent provides accentColor,
            LocalReducedMotion provides reducedMotion,
            LocalHapticsOn provides hapticsOn,
            content = content,
        )
    }
}
