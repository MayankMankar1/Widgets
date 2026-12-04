package com.hundredwidgets.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.hundredwidgets.app.ui.info
import com.hundredwidgets.app.ui.motion.HeroKeys
import com.hundredwidgets.app.ui.motion.sharedHero
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.widget.designs.WidgetDesign

/**
 * A design shown on its theme's wallpaper, the way it will look on a home screen. The
 * wallpaper (with its scrim) is the hero that morphs between the catalogue card and the detail
 * page, clipped to [heroShape] while it flies; callers give the widget inside its own hero
 * ([com.hundredwidgets.app.ui.motion.sharedHeroScaled]) so it travels with the wallpaper.
 */
@Composable
fun DesignBackdrop(
    design: WidgetDesign,
    modifier: Modifier = Modifier,
    hero: Boolean = true,
    heroShape: Shape = RoundedCornerShape(Radius.hero),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        // Wallpaper and scrim move as one, so the wallpaper doesn't darken with a jump on landing.
        Box(
            Modifier
                .matchParentSize()
                .then(if (hero) Modifier.sharedHero(HeroKeys.designBackdrop(design.id.value), heroShape) else Modifier),
        ) {
            BundledImage(
                res = design.theme.info.backdrop,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
            )
            // A light scrim keeps busy wallpapers from competing with the widget.
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color(0x14000000), Color(0x52000000)))),
            )
        }
        content()
    }
}
