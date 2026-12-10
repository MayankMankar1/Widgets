package com.hundredwidgets.v2.ui.settings

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hundredwidgets.core.data.REFRESH_INTERVAL_OPTIONS
import com.hundredwidgets.core.data.SettingsRepository
import com.hundredwidgets.core.model.ClockFormat
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.V2Prefs
import com.hundredwidgets.v2.ui.components.NavClearance
import com.hundredwidgets.v2.ui.components.Segmented
import com.hundredwidgets.v2.ui.components.V2Icon
import com.hundredwidgets.v2.ui.components.V2Toggle
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.theme.Accent
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import com.hundredwidgets.v2.widget.WidgetUpdates
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val prefs: V2Prefs,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val accent = prefs.accent.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Accent.LIME)
    val haptics = prefs.haptics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val reduceMotion = prefs.reduceMotion.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val clockFormat = settings.clockFormat.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClockFormat.SYSTEM)
    val refresh = settings.refreshIntervalMinutes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 30)

    fun setAccent(a: Accent) = viewModelScope.launch { prefs.setAccent(a) }
    fun setHaptics(on: Boolean) = viewModelScope.launch { prefs.setHaptics(on) }
    fun setReduceMotion(on: Boolean) = viewModelScope.launch { prefs.setReduceMotion(on) }
    fun setClockFormat(f: ClockFormat) = viewModelScope.launch {
        settings.setClockFormat(f)
        WidgetUpdates.refresh(context) // placed clocks switch format right away
    }
    fun setRefresh(minutes: Int) = viewModelScope.launch {
        settings.setRefreshIntervalMinutes(minutes)
        WidgetUpdates.ensureScheduled(context)
    }
}

/** Grouped, minimal settings. The accent choice re-colours the whole app at once. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val haptics by viewModel.haptics.collectAsStateWithLifecycle()
    val reduce by viewModel.reduceMotion.collectAsStateWithLifecycle()
    val clock by viewModel.clockFormat.collectAsStateWithLifecycle()
    val refresh by viewModel.refresh.collectAsStateWithLifecycle()

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(V2Colors.Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = NavClearance),
    ) {
        Text(stringResource(R.string.settings_title), style = V2Type.HeadingMain, color = V2Colors.Text)
        ProCard()

        Group(stringResource(R.string.settings_appearance)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Well(R.drawable.ic_v2_palette)
                Text(stringResource(R.string.settings_accent), style = V2Type.Body, color = V2Colors.Text, modifier = Modifier.weight(1f).padding(start = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Accent.entries.forEach { a -> Swatch(a, a == accent) { viewModel.setAccent(a) } }
                }
            }
        }

        Group(stringResource(R.string.settings_widgets)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Well(R.drawable.ic_v2_clock)
                    Text(stringResource(R.string.settings_clock), style = V2Type.Body, color = V2Colors.Text, modifier = Modifier.padding(start = 14.dp))
                }
                Segmented(
                    listOf(
                        ClockFormat.SYSTEM to stringResource(R.string.settings_clock_system),
                        ClockFormat.H12 to stringResource(R.string.settings_clock_12),
                        ClockFormat.H24 to stringResource(R.string.settings_clock_24),
                    ),
                    clock, viewModel::setClockFormat, Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Well(R.drawable.ic_v2_refresh)
                    Text(stringResource(R.string.settings_refresh), style = V2Type.Body, color = V2Colors.Text, modifier = Modifier.padding(start = 14.dp))
                }
                Segmented(
                    REFRESH_INTERVAL_OPTIONS.map { it to stringResource(R.string.settings_refresh_value, it) },
                    refresh, viewModel::setRefresh, Modifier.fillMaxWidth(),
                )
            }
        }

        Group(stringResource(R.string.settings_app)) {
            ToggleRow(R.drawable.ic_v2_vibrate, stringResource(R.string.settings_haptics), haptics, viewModel::setHaptics)
            Divider()
            ToggleRow(R.drawable.ic_v2_motion, stringResource(R.string.settings_reduce_motion), reduce, viewModel::setReduceMotion)
        }

        Group(stringResource(R.string.settings_about)) {
            InfoRow(R.drawable.ic_v2_info, stringResource(R.string.settings_version), stringResource(R.string.settings_version_value))
            Divider()
            InfoRow(R.drawable.ic_v2_sparkle, stringResource(R.string.settings_v1), null)
        }
    }
}

@Composable
private fun ProCard() {
    val accent = LocalAccent.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.xl))
            .background(V2Colors.Surface)
            .border(1.dp, accent, RoundedCornerShape(Radii.xl))
            .padding(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(accent)) {
            V2Icon(R.drawable.ic_v2_star, V2Colors.OnAccent)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.settings_pro), style = V2Type.CardTitle, color = V2Colors.Text)
            Text(stringResource(R.string.settings_pro_body), style = V2Type.Meta, color = V2Colors.Text2)
        }
        Text(
            stringResource(R.string.settings_soon).uppercase(), style = V2Type.Overline, color = accent,
            modifier = Modifier.clip(CircleShape).background(V2Colors.Surface3).padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        Text(title.uppercase(), style = V2Type.Overline, color = V2Colors.Text3, modifier = Modifier.padding(start = 4.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.l)).background(V2Colors.Surface)) { content() }
    }
}

@Composable
private fun Well(@DrawableRes icon: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(V2Colors.Surface2)) {
        V2Icon(icon, V2Colors.Text, size = 18.dp)
    }
}

@Composable
private fun ToggleRow(@DrawableRes icon: Int, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Well(icon)
        Text(label, style = V2Type.Body, color = V2Colors.Text, modifier = Modifier.weight(1f).padding(start = 14.dp))
        V2Toggle(checked, onChange, label)
    }
}

@Composable
private fun InfoRow(@DrawableRes icon: Int, label: String, value: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Well(icon)
        Text(label, style = V2Type.Body, color = V2Colors.Text, modifier = Modifier.weight(1f).padding(start = 14.dp))
        if (value != null) Text(value, style = V2Type.Label, color = V2Colors.Text2)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.padding(start = 64.dp).fillMaxWidth().height(1.dp).background(V2Colors.Border))
}

@Composable
private fun Swatch(accent: Accent, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 2.dp else 0.dp, V2Motion.touch(), label = "ring")
    val name = stringResource(accent.label)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(ring, V2Colors.Text, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(accent.color))
    }
}
