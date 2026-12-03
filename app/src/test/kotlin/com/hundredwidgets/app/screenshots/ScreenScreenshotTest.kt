package com.hundredwidgets.app.screenshots

import android.app.Application
import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import com.hundredwidgets.app.configure.ConfigurePreview
import com.hundredwidgets.app.ui.home.HomeEmptyPreview
import com.hundredwidgets.app.ui.home.HomePreview
import com.hundredwidgets.app.ui.settings.SettingsPreview
import com.hundredwidgets.app.ui.wallpapers.WallpaperDetailPreview
import com.hundredwidgets.app.ui.wallpapers.WallpapersPreview
import com.hundredwidgets.app.ui.widgets.DesignDetailPreview
import com.hundredwidgets.app.ui.widgets.WidgetsPreview
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

/**
 * Draws every app screen preview (the same `@PhonePreviews` functions Android Studio shows) to a
 * PNG, in light and dark, without an emulator. Run `./gradlew recordRoborazziDebug`; images land
 * in `app/screenshots/`. A plain Application keeps Hilt, WorkManager and widgets out of the way.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [36], qualifiers = "w412dp-h892dp-xxhdpi")
class ScreenScreenshotTest(private val screen: Screen, private val dark: Boolean) {

    class Screen(val name: String, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fixClock() {
        // Robolectric's clock starts at 1 Jan 1970; show a believable time on the clocks instead.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        SystemClock.setCurrentTimeMillis(Instant.parse("2026-12-02T09:41:00Z").toEpochMilli())
    }

    @Test
    fun capture() {
        compose.setContent {
            val base = LocalConfiguration.current
            val mode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val configuration = Configuration(base).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
            }
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalInspectionMode provides true,
            ) {
                screen.content()
            }
        }
        val file = "${screen.name}_${if (dark) "dark" else "light"}.png"
        compose.onRoot().captureRoboImage("${roborazziSystemPropertyOutputDirectory()}/$file")
    }

    companion object {
        private val screens = listOf(
            Screen("01_home") { HomePreview() },
            Screen("02_home_empty") { HomeEmptyPreview() },
            Screen("03_widgets") { WidgetsPreview() },
            Screen("04_design_detail") { DesignDetailPreview() },
            Screen("05_wallpapers") { WallpapersPreview() },
            Screen("06_wallpaper_detail") { WallpaperDetailPreview() },
            Screen("07_settings") { SettingsPreview() },
            Screen("08_widget_chooser") { ConfigurePreview() },
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1}")
        fun parameters(): List<Array<Any>> = screens.flatMap { listOf(arrayOf<Any>(it, false), arrayOf<Any>(it, true)) }
    }
}
