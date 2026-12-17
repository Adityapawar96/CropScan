package com.example.cropscan.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    BLACK
}

enum class ThemePalette {
    BOTANICAL,
    CRIMSON,
    OCEAN,
    AMBER
}

data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val palette: ThemePalette = ThemePalette.BOTANICAL
)

object UiSettings {
    private const val PREFS_NAME = "cropscan_ui_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_PALETTE = "theme_palette"

    private val _settings = MutableStateFlow(ThemeSettings())
    val settings: StateFlow<ThemeSettings> = _settings.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val mode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)
            val dynamic = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
            val palette = runCatching {
                ThemePalette.valueOf(prefs.getString(KEY_PALETTE, ThemePalette.BOTANICAL.name) ?: ThemePalette.BOTANICAL.name)
            }.getOrDefault(ThemePalette.BOTANICAL)
            _settings.value = ThemeSettings(mode, dynamic, palette)
            initialized = true
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        init(context)
        _settings.value = _settings.value.copy(themeMode = mode)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.name)
            .apply()
    }

    fun setDynamicColor(context: Context, enabled: Boolean) {
        init(context)
        _settings.value = _settings.value.copy(dynamicColor = enabled)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DYNAMIC_COLOR, enabled)
            .apply()
    }

    fun setPalette(context: Context, palette: ThemePalette) {
        init(context)
        _settings.value = _settings.value.copy(palette = palette)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PALETTE, palette.name)
            .apply()
    }
}
