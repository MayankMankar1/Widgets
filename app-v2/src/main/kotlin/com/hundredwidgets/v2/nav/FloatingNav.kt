package com.hundredwidgets.v2.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hundredwidgets.v2.ui.components.V2Icon
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type

data class NavTab(@StringRes val label: Int, @DrawableRes val icon: Int)

/**
 * The floating pill bar. The selected tab widens to show its label on the accent pill; the old
 * one shrinks back to an icon (touch spring). No haptic on tab switches (DECISIONS.md).
 */
@Composable
fun FloatingNav(tabs: List<NavTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(32.dp)
    val accent = LocalAccent.current
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(64.dp)
            .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(V2Colors.Surface2)
            .border(1.dp, V2Colors.Surface3, shape)
            .padding(horizontal = 8.dp)
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { index, tab ->
            val on = index == selected
            val label = stringResource(tab.label)
            val bg by animateColorAsState(if (on) accent else Color.Transparent, tween(V2Motion.NAV, easing = V2Motion.Standard), label = "tabBg")
            val fg by animateColorAsState(if (on) V2Colors.OnAccent else V2Colors.Text2, tween(V2Motion.NAV), label = "tabFg")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(bg)
                    .selectable(selected = on, role = Role.Tab) { onSelect(index) }
                    .animateContentSize(V2Motion.touch())
                    .padding(horizontal = if (on) 16.dp else 14.dp),
            ) {
                V2Icon(tab.icon, fg, contentDescription = if (on) null else label)
                AnimatedVisibility(
                    visible = on,
                    enter = fadeIn(tween(V2Motion.QUICK, delayMillis = 60)) + expandHorizontally(V2Motion.touch()),
                    exit = fadeOut(tween(V2Motion.INSTANT)) + shrinkHorizontally(V2Motion.touch()),
                ) {
                    Text(label, style = V2Type.Label, color = fg, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
