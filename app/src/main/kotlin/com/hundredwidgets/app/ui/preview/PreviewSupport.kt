package com.hundredwidgets.app.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.hundredwidgets.app.navigation.AppShell
import com.hundredwidgets.app.ui.motion.LocalReducedMotion
import com.hundredwidgets.app.ui.theme.HundredWidgetsTheme

/**
 * Previews a whole phone screen in light and dark, at the design canvas's board size
 * (412×892 dp, close to the Nothing Phone's 412×915). Used by Android Studio's Split view and
 * by the Roborazzi screenshot tests, which call the same preview functions.
 */
@Preview(
    name = "Light",
    group = "Phone",
    device = "spec:width=412dp,height=892dp,dpi=420",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "Dark",
    group = "Phone",
    device = "spec:width=412dp,height=892dp,dpi=420",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
annotation class PhonePreviews

/**
 * The real app frame around a screen in previews ([AppShell]: theme for the preview's light/dark
 * mode, floating tab bar when [selectedTab] is set), so a preview reads like the phone.
 */
@Composable
fun PreviewPhone(selectedTab: Int? = null, content: @Composable () -> Unit) {
    HundredWidgetsTheme(darkTheme = isSystemInDarkTheme()) {
        // Reduced motion shows every screen in its settled state: no entrance fades or shimmer.
        CompositionLocalProvider(LocalReducedMotion provides true) {
            AppShell(selectedTab = selectedTab ?: 0, tabBarAllowed = selectedTab != null, onSelectTab = {}) {
                content()
            }
        }
    }
}
