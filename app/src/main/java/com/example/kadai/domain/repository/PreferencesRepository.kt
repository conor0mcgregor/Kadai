package com.example.kadai.domain.repository

import com.example.kadai.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/** Preferencias locales del dispositivo (no se sincronizan entre móviles). */
interface PreferencesRepository {
    val themeMode: StateFlow<ThemeMode>
    fun setThemeMode(mode: ThemeMode)
}
