package com.hundredwidgets.v2

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.v2.data.V2Prefs
import com.hundredwidgets.v2.nav.V2Root
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.splash.SplashScreen
import com.hundredwidgets.v2.ui.theme.Accent
import com.hundredwidgets.v2.ui.theme.V2Theme
import com.hundredwidgets.v2.widget.WidgetUpdates
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay

/** Shows the lime splash briefly, then V2's dark app with the person's chosen accent. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var prefs: V2Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Opening the app is a good moment to bring battery widgets up to date.
        WidgetUpdates.refreshAsync(this) { it.periodic }
        WidgetUpdates.ensureScheduled(this)
        setContent {
            val accent by prefs.accent.collectAsStateWithLifecycle(initialValue = Accent.LIME)
            val haptics by prefs.haptics.collectAsStateWithLifecycle(initialValue = true)
            val reduceSetting by prefs.reduceMotion.collectAsStateWithLifecycle(initialValue = false)
            val systemReduced = remember {
                Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }
            var splash by rememberSaveable { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(900)
                splash = false
            }
            // Dark icons on the lime splash, light icons on the dark app.
            DisposableEffect(splash) {
                val style = if (splash) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            V2Theme(accent = accent, reducedMotion = reduceSetting || systemReduced, hapticsOn = haptics) {
                Box(Modifier.fillMaxSize()) {
                    V2Root()
                    AnimatedVisibility(visible = splash, enter = EnterTransition.None, exit = fadeOut(tween(V2Motion.SCREEN, easing = V2Motion.Standard))) {
                        SplashScreen()
                    }
                }
            }
        }
    }
}
