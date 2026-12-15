package com.example.kadai.data.local

import android.content.Context
import com.example.kadai.domain.model.ThemeMode
import com.example.kadai.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferencias guardadas en `SharedPreferences`. Se usan igual con Firebase y en el modo
 * demo: son ajustes del dispositivo, no datos de la cuenta.
 */
class SharedPreferencesRepository(context: Context) : PreferencesRepository {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        prefs.getString(KEY_THEME, null)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.SYSTEM
    )
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    private companion object {
        const val FILE = "kadai_preferences"
        const val KEY_THEME = "theme_mode"
    }
}
