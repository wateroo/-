package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DefaultOpenMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.enshanDataStore: DataStore<Preferences> by preferencesDataStore(name = "enshan_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE_PERCENT = intPreferencesKey("font_size_percent")
        val LINE_HEIGHT_SCALE = floatPreferencesKey("line_height_scale")
        val DEFAULT_OPEN_MODE = stringPreferencesKey("default_open_mode")
        val ENHANCE_WEB_CSS = booleanPreferencesKey("enhance_web_css")
    }

    val preferences: Flow<UserPreferences> = context.enshanDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM
        val openMode = prefs[Keys.DEFAULT_OPEN_MODE]?.let { name ->
            DefaultOpenMode.entries.firstOrNull { it.name == name }
        } ?: DefaultOpenMode.NATIVE
        UserPreferences(
            themeMode = theme,
            fontSizePercent = (prefs[Keys.FONT_SIZE_PERCENT] ?: 100).coerceIn(80, 150),
            lineHeightScale = (prefs[Keys.LINE_HEIGHT_SCALE] ?: 1.6f).coerceIn(1.3f, 2.0f),
            defaultOpenMode = openMode,
            enhanceWebCss = prefs[Keys.ENHANCE_WEB_CSS] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.enshanDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontSizePercent(percent: Int) {
        context.enshanDataStore.edit { it[Keys.FONT_SIZE_PERCENT] = percent.coerceIn(80, 150) }
    }

    suspend fun setLineHeightScale(scale: Float) {
        context.enshanDataStore.edit { it[Keys.LINE_HEIGHT_SCALE] = scale.coerceIn(1.3f, 2.0f) }
    }

    suspend fun setDefaultOpenMode(mode: DefaultOpenMode) {
        context.enshanDataStore.edit { it[Keys.DEFAULT_OPEN_MODE] = mode.name }
    }

    suspend fun setEnhanceWebCss(enabled: Boolean) {
        context.enshanDataStore.edit { it[Keys.ENHANCE_WEB_CSS] = enabled }
    }
}
