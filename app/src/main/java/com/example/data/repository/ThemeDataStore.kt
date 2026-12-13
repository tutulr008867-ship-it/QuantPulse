package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quantThemeDataStore by preferencesDataStore(name = "quantpulse_theme")

class ThemeDataStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = context.quantThemeDataStore.data.map { prefs ->
        ThemeMode.fromRaw(prefs[themeKey])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.quantThemeDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }
}
