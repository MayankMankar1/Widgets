package com.hundredwidgets.v2.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.motion.pressable
import com.hundredwidgets.v2.ui.motion.rememberHaptic
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type

@Composable
fun V2Icon(@DrawableRes icon: Int, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp, contentDescription: String? = null) {
    Icon(painterResource(icon), contentDescription, tint = tint, modifier = modifier.size(size))
}

/** A 40-48 dp round icon button on a raised surface. */
@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = V2Colors.Text,
    background: Color = V2Colors.Surface2,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .pressable(contentDescription, onClick = onClick),
    ) { V2Icon(icon, tint, contentDescription = contentDescription) }
}

/** The heart: fills with the accent and pops when saved, with one light haptic. */
@Composable
fun HeartButton(
    saved: Boolean,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    background: Color = Color.Transparent,
    idleTint: Color = V2Colors.Text3,
) {
    val accent = LocalAccent.current
    val haptic = rememberHaptic()
    val reduced = LocalReducedMotion.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(saved) {
        if (saved && !reduced && pop.value == 1f) {
            pop.snapTo(0.7f)
            pop.animateTo(1f, V2Motion.pop())
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .toggleable(value = saved, role = Role.Checkbox) {
                haptic(if (saved) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onToggle()
            },
    ) {
        V2Icon(
            if (saved) R.drawable.ic_v2_heart_filled else R.drawable.ic_v2_heart,
            if (saved) accent else idleTint,
            Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            size = iconSize,
            contentDescription = label,
        )
    }
}

/** A pill chip; selected ones take the accent. */
@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    val accent = LocalAccent.current
    val bg by animateColorAsState(if (selected) accent else V2Colors.Surface2, tween(V2Motion.CARD), label = "chipBg")
    val fg by animateColorAsState(if (selected) V2Colors.OnAccent else V2Colors.Text, tween(V2Motion.CARD), label = "chipFg")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        if (icon != null) V2Icon(icon, fg, size = 16.dp)
        Text(label, style = V2Type.Label, color = fg)
    }
}

/** A segmented control: the selected segment is a raised pill. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, accentSelected: Boolean = false) {
    val accent = LocalAccent.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(Radii.m))
            .background(V2Colors.Surface2)
            .padding(4.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val bg by animateColorAsState(
                if (!on) Color.Transparent else if (accentSelected) accent else V2Colors.Surface3,
                tween(V2Motion.CARD), label = "segBg",
            )
            val fg by animateColorAsState(
                if (!on) V2Colors.Text2 else if (accentSelected) V2Colors.OnAccent else V2Colors.Text,
                tween(V2Motion.CARD), label = "segFg",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(Radii.s))
                    .background(bg)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) },
            ) { Text(label, style = V2Type.Label, color = fg) }
        }
    }
}

/** A 52 × 32 switch: the thumb slides on the touch spring, the track takes the accent. */
@Composable
fun V2Toggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    val track by animateColorAsState(if (checked) accent else V2Colors.Surface3, tween(V2Motion.QUICK), label = "track")
    val thumb by animateColorAsState(if (checked) V2Colors.OnAccent else V2Colors.Text2, tween(V2Motion.QUICK), label = "thumb")
    val x by animateDpAsState(if (checked) 24.dp else 4.dp, V2Motion.touch(), label = "thumbX")
    val haptic = rememberHaptic()
    Box(
        modifier = modifier
            .size(52.dp, 32.dp)
            .clip(CircleShape)
            .background(track)
            .toggleable(value = checked, role = Role.Switch) {
                haptic(HapticFeedbackType.ToggleOn)
                onCheckedChange(it)
            },
    ) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), 4.dp.roundToPx()) }
                .size(24.dp)
                .clip(CircleShape)
                .background(thumb),
        )
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true) {
    val accent = LocalAccent.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(Radii.m))
            .background(if (enabled) accent else V2Colors.Surface3)
            .pressable(text) { if (enabled) onClick() }
            .padding(horizontal = 20.dp),
    ) {
        if (icon != null) V2Icon(icon, V2Colors.OnAccent, size = 20.dp)
        Text(text, style = V2Type.CardTitle, color = if (enabled) V2Colors.OnAccent else V2Colors.Text2)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, iconTint: Color = V2Colors.Text) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(Radii.m))
            .background(V2Colors.Surface2)
            .border(1.dp, V2Colors.Border, RoundedCornerShape(Radii.m))
            .pressable(text, onClick = onClick)
            .padding(horizontal = 20.dp),
    ) {
        if (icon != null) V2Icon(icon, iconTint, size = 20.dp)
        Text(text, style = V2Type.CardTitle, color = V2Colors.Text)
    }
}

/** A section title, with an optional accent action on the right. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Text(title, style = V2Type.Section, color = V2Colors.Text, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action, style = V2Type.Label, color = LocalAccent.current,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(8.dp),
            )
        }
    }
}

/** A dashed-border empty state: icon well, title, one line of help. */
@Composable
fun EmptyState(title: String, body: String, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.xl))
            .background(V2Colors.Surface)
            .border(1.dp, V2Colors.Border, RoundedCornerShape(Radii.xl))
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(Radii.l)).background(V2Colors.Surface2),
        ) { V2Icon(icon, LocalAccent.current, size = 24.dp) }
        Spacer(Modifier.height(2.dp))
        Text(title, style = V2Type.CardTitle, color = V2Colors.Text)
        Text(body, style = V2Type.Body, color = V2Colors.Text2)
    }
}

/** Space at the bottom of tab screens so the last item can scroll clear of the floating nav. */
val NavClearance: Dp = 120.dp
