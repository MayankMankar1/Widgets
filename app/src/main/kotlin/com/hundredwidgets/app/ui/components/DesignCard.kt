package com.hundredwidgets.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hundredwidgets.app.R
import com.hundredwidgets.app.ui.motion.HeroKeys
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.motion.Motion
import com.hundredwidgets.app.ui.motion.pressable
import com.hundredwidgets.app.ui.motion.sharedHeroScaled
import com.hundredwidgets.app.ui.theme.IconSize
import com.hundredwidgets.app.ui.theme.Radius
import com.hundredwidgets.app.ui.theme.Spacing
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.widget.designs.WidgetDesign

/** Wide (4-column) designs take a whole grid row; the rest sit two to a row. */
val WidgetDesign.isWide: Boolean get() = size.columns == 4

/** Grid span for a design in a two-column grid of [DesignCard]s. */
fun WidgetDesign.gridSpan(): GridItemSpan = GridItemSpan(if (isWide) 2 else 1)

/**
 * Keeps a two-column grid free of holes: a wide design that would start while a row is half
 * full waits until the next small design completes that row. Order otherwise stays the same.
 */
fun List<WidgetDesign>.packedForGrid(): List<WidgetDesign> {
    val result = ArrayList<WidgetDesign>(size)
    val waiting = ArrayList<WidgetDesign>()
    var halfRowOpen = false
    for (design in this) {
        if (design.isWide) {
            if (halfRowOpen) waiting += design else result += design
        } else {
            result += design
            halfRowOpen = !halfRowOpen
            if (!halfRowOpen) {
                result += waiting
                waiting.clear()
            }
        }
    }
    return result + waiting
}

private const val COMPACT_SCALE = 0.8f
private const val WIDE_SCALE = 0.75f

/**
 * A design on its theme's wallpaper with its name below. One card for the Widgets tab and the
 * widget chooser, so both look and respond the same. Small designs get a square tile at one
 * scale (so 1×1 and 2×2 keep their true proportions); wide designs a full-width band.
 *
 * [selected] draws an accent ring and springs in a check mark: the chooser's confirmation.
 * [badge] labels the card in the wallpaper's corner (for example "Current"). [hero] lets the
 * wallpaper and title morph into the detail page; the chooser, which has no detail page, turns
 * it off.
 */
@Composable
fun DesignCard(
    design: WidgetDesign,
    clockFormat: ClockFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    badge: String? = null,
    hero: Boolean = true,
) {
    val shape = RoundedCornerShape(Radius.card)
    val scale = if (design.isWide) WIDE_SCALE else COMPACT_SCALE
    val ring by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        tween(Motion.MEDIUM),
        label = "cardRing",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(2.dp, ring, shape)
            .pressable(onClickLabel = stringResource(R.string.action_open), onClick = onClick),
    ) {
        DesignBackdrop(
            design = design,
            hero = hero,
            // The card's wallpaper is rounded only on top; the title sits below it.
            heroShape = RoundedCornerShape(topStart = Radius.card, topEnd = Radius.card),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (design.isWide) {
                        Modifier.height(design.size.previewSize().height * scale + Spacing.section + Spacing.lg)
                    } else {
                        Modifier.aspectRatio(1f)
                    },
                ),
        ) {
            WidgetPreview(
                design = design,
                clockFormat = clockFormat,
                scale = scale,
                modifier = if (hero) Modifier.sharedHeroScaled(HeroKeys.designWidget(design.id.value), zIndex = 1f) else Modifier,
            )
            if (badge != null) {
                Badge(
                    badge,
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(Spacing.md),
                )
            }
            SelectionMark(
                selected = selected,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(Spacing.md),
            )
        }
        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Text(
                stringResource(design.title),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (hero) Modifier.sharedHeroScaled(HeroKeys.designTitle(design.id.value)) else Modifier,
            )
            Text(
                "${design.theme.displayName} · ${design.size.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** A small accent label, such as "Current" on the chooser's card for the widget's design. */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(Radius.chip))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}

/** The check that confirms a choice: springs in with a slight overshoot, fades out quickly. */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = when {
            reduced -> snap()
            selected -> Motion.bouncy()
            else -> tween(Motion.SHORT)
        },
        label = "selectionMark",
    )
    if (progress == 0f) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = progress
                scaleY = progress
                alpha = progress.coerceIn(0f, 1f)
            }
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(IconSize.sm),
        )
    }
}
