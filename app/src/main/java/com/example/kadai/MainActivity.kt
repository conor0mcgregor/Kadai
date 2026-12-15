package com.example.kadai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kadai.app.KadaiApp
import com.example.kadai.app.KadaiApplication
import com.example.kadai.domain.model.ThemeMode
import com.example.kadai.ui.theme.KadaiTheme

/**
 * Punto de entrada de la aplicación.
 * Configura edge-to-edge, aplica el tema elegido en Ajustes y delega la interfaz en KadaiApp.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = (application as KadaiApplication).container.preferencesRepository
        setContent {
            val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            KadaiTheme(darkTheme = darkTheme) {
                KadaiApp()
            }
        }
    }
}
