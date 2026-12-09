package com.hundredwidgets.v2.ui.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.ui.theme.Doto
import com.hundredwidgets.v2.ui.theme.Manrope
import com.hundredwidgets.v2.ui.theme.V2Type

private val Lime = Color(0xFFD7FF57)
private val Ink = Color(0xFF0A0A0B)

/**
 * The brand moment from the showcase: lime, a dot grid, concentric rounded squares that echo
 * widget shapes, and the "100 widgets" wordmark. Always lime, whatever accent is picked, as the
 * launcher icon and the system splash are.
 */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Lime)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 16.dp.toPx()
            val dot = 1.2.dp.toPx()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) {
                    drawCircle(Ink.copy(alpha = 0.10f), dot, Offset(x, y)); x += step
                }
                y += step
            }
            val c = Offset(size.width / 2, size.height / 2)
            var s = 150.dp.toPx()
            var i = 0
            while (s < size.height * 1.4f) {
                drawRoundRect(
                    color = Ink.copy(alpha = (0.12f - i * 0.008f).coerceAtLeast(0.02f)),
                    topLeft = Offset(c.x - s / 2, c.y - s / 2),
                    size = Size(s, s),
                    cornerRadius = CornerRadius(s * 0.212f),
                    style = Stroke(1.2.dp.toPx()),
                )
                s += 90.dp.toPx(); i++
            }
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.align(Alignment.Center).semantics { heading() }) {
            Text("100", fontFamily = Doto, fontWeight = FontWeight.ExtraBold, fontSize = 66.sp, lineHeight = 66.sp, letterSpacing = (-2).sp, color = Ink)
            Text("widgets", fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 50.sp, lineHeight = 58.sp, letterSpacing = (-2).sp, color = Ink, modifier = Modifier.padding(start = 10.dp))
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Text(stringResource(R.string.splash_tagline), style = V2Type.Meta.copy(letterSpacing = 1.sp), color = Ink, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.splash_version), style = V2Type.Meta.copy(letterSpacing = 1.sp), color = Ink)
        }
    }
}
