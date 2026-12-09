package com.hundredwidgets.v2.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidget
import com.hundredwidgets.v2.ui.motion.HeroKeys
import com.hundredwidgets.v2.ui.motion.hero
import com.hundredwidgets.v2.ui.motion.pressable
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type

/**
 * Every motion widget sits on the same black (#000000) with a hairline edge. The corner is 72 of
 * 340 design px, which is 21 % of the short side for both small and wide widgets.
 */
val WidgetShape = RoundedCornerShape(percent = 21)

/** The widget itself on its black, as on a home screen. Shared with Customize's stage. */
@Composable
fun WidgetArt(widget: MotionWidget, contentDescription: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(widget.aspect)
            .hero(HeroKeys.widget(widget.id), WidgetShape)
            .clip(WidgetShape)
            .background(Color.Black)
            .border(1.dp, V2Colors.WidgetLine, WidgetShape),
    ) {
        V2Image(widget.image, contentDescription, Modifier.fillMaxSize(), ContentScale.Fit)
    }
}

/** A gallery card: the widget, its name, and the heart. Tapping the widget opens Customize. */
@Composable
fun WidgetCard(widget: MotionWidget, saved: Boolean, onToggleSave: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(widget.title)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WidgetArt(widget, title, Modifier.fillMaxWidth().pressable(stringResource(R.string.customize_title), onClick = onOpen))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Text(
                title, style = V2Type.Label, color = V2Colors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            HeartButton(
                saved = saved,
                label = stringResource(if (saved) R.string.fav_remove else R.string.fav_add, title),
                onToggle = onToggleSave,
            )
        }
    }
}
