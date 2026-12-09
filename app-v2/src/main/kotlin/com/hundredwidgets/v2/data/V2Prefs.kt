package com.hundredwidgets.v2.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hundredwidgets.v2.ui.theme.Accent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.v2Store by preferencesDataStore(name = "v2_prefs")

/**
 * V2-only preferences. Clock format and refresh interval stay in the shared
 * [com.hundredwidgets.core.data.SettingsRepository]; these are new in V2.
 */
@Singleton
class V2Prefs @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.v2Store

    val accent: Flow<Accent> = store.data.map { p ->
        p[ACCENT]?.let { name -> Accent.entries.firstOrNull { it.name == name } } ?: Accent.LIME
    }
    val haptics: Flow<Boolean> = store.data.map { it[HAPTICS] ?: true }
    val reduceMotion: Flow<Boolean> = store.data.map { it[REDUCE_MOTION] ?: false }

    suspend fun setAccent(accent: Accent) = store.edit { it[ACCENT] = accent.name }
    suspend fun setHaptics(on: Boolean) = store.edit { it[HAPTICS] = on }
    suspend fun setReduceMotion(on: Boolean) = store.edit { it[REDUCE_MOTION] = on }

    private companion object {
        val ACCENT = stringPreferencesKey("accent")
        val HAPTICS = booleanPreferencesKey("haptics")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    }
}
