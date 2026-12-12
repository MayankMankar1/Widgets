package com.hundredwidgets.v2.widget

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.V2Prefs
import com.hundredwidgets.v2.ui.components.PrimaryButton
import com.hundredwidgets.v2.ui.components.SecondaryButton
import com.hundredwidgets.v2.ui.theme.Accent
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Theme
import com.hundredwidgets.v2.ui.theme.V2Type
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Opened from the Steps widget: says why the app wants activity recognition (to read the step
 * counter), then asks Android. Asked only here, when a Steps widget needs it (README §14).
 */
@AndroidEntryPoint
class StepsPermissionActivity : ComponentActivity() {

    @Inject lateinit var prefs: V2Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (StepCounter.allowed(this)) {
            done()
            return
        }
        enableEdgeToEdge()
        setContent {
            val accent by prefs.accent.collectAsStateWithLifecycle(initialValue = Accent.LIME)
            var denied by remember { mutableStateOf(false) }
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) done() else denied = true
            }
            V2Theme(accent = accent, reducedMotion = false, hapticsOn = true) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().background(V2Colors.Bg).safeDrawingPadding().padding(24.dp),
                ) {
                    Spacer(Modifier.height(48.dp))
                    Text(stringResource(R.string.v2w_steps_title), style = V2Type.HeadingMain, color = V2Colors.Text)
                    Text(
                        stringResource(if (denied) R.string.v2w_steps_denied else R.string.v2w_steps_body),
                        style = V2Type.Body,
                        color = V2Colors.Text2,
                    )
                    Spacer(Modifier.weight(1f))
                    if (denied) {
                        PrimaryButton(stringResource(R.string.v2w_steps_settings), {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                            finish()
                        }, Modifier.fillMaxWidth())
                    } else {
                        PrimaryButton(stringResource(R.string.v2w_steps_allow), { ask.launch(Manifest.permission.ACTIVITY_RECOGNITION) }, Modifier.fillMaxWidth())
                    }
                    SecondaryButton(stringResource(R.string.v2w_steps_not_now), { finish() }, Modifier.fillMaxWidth())
                }
            }
        }
    }

    /** Reads the counter and redraws Steps widgets, then closes. */
    private fun done() {
        lifecycleScope.launch {
            WidgetUpdates.refresh(applicationContext) { it.steps }
            WidgetUpdates.ensureScheduled(applicationContext)
            finish()
        }
    }
}
