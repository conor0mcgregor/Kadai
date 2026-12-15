package com.example.kadai.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// KADAI tiene tema oscuro (el original) y claro, sin dynamic color: la marca manda.
private fun KadaiPalette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary                = PurplePrimary,
        onPrimary              = Color.White,
        primaryContainer       = purpleContainer,
        onPrimaryContainer     = onPurpleContainer,
        secondary              = purpleSoft,
        onSecondary            = Color.White,
        secondaryContainer     = if (isDark) Color(0xFF2D1B6B) else Color(0xFFE4DAFE),
        onSecondaryContainer   = if (isDark) Color(0xFFDDD6FE) else Color(0xFF2D1B6B),
        tertiary               = Warning,
        onTertiary             = Color.White,
        tertiaryContainer      = warningContainer,
        onTertiaryContainer    = if (isDark) Color(0xFFFEF3C7) else Color(0xFF7C2D12),
        background             = background,
        onBackground           = textPrimary,
        surface                = surface,
        onSurface              = textPrimary,
        surfaceVariant         = surfaceElevated,
        onSurfaceVariant       = textMuted,
        surfaceContainer       = surface,
        surfaceContainerHigh   = surfaceElevated,
        surfaceContainerHighest = surfaceElevated,
        outline                = border,
        outlineVariant         = borderStrong,
        error                  = ErrorColor,
        onError                = Color.White,
        errorContainer         = errorContainer,
        onErrorContainer       = if (isDark) Color(0xFFFECACA) else Color(0xFF7F1D1D),
        scrim                  = Color(0xFF000000),
    )
}

/**
 * Tema de KADAI. [darkTheme] sale de la preferencia del usuario (claro, oscuro o la del
 * sistema); por defecto sigue al sistema.
 */
@Composable
fun KadaiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) KadaiDarkPalette else KadaiLightPalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.background.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = palette.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalKadaiPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography  = KadaiTypography,
            shapes      = KadaiShapes,
            content     = content
        )
    }
}
