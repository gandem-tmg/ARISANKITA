package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "arisankita_preferences"
)

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("system", "Ikuti Sistem"),
    LIGHT("light", "Tema Terang"),
    DARK("dark", "Tema Gelap");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class FontScaleMode(val storageKey: String, val label: String, val scale: Float) {
    STANDARD("standard", "Teks Nyaman", 1.0f),
    LARGE("large", "Teks Besar", 1.12f),
    EXTRA_LARGE("extra_large", "Teks Ekstra Besar", 1.22f);

    companion object {
        fun fromKey(key: String?): FontScaleMode =
            entries.firstOrNull { it.storageKey == key } ?: STANDARD
    }
}

object ThemePreferences {
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_FONT_SCALE_MODE = stringPreferencesKey("font_scale_mode")

    fun observeThemeMode(context: Context): Flow<ThemeMode> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            ThemeMode.fromKey(prefs[KEY_THEME_MODE])
        }

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.storageKey
        }
    }

    fun observeFontScaleMode(context: Context): Flow<FontScaleMode> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            FontScaleMode.fromKey(prefs[KEY_FONT_SCALE_MODE])
        }

    suspend fun setFontScaleMode(context: Context, mode: FontScaleMode) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[KEY_FONT_SCALE_MODE] = mode.storageKey
        }
    }
}
