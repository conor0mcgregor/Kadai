package com.example.kadai.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colores que cambian entre el tema oscuro y el claro. Las pantallas no la usan
 * directamente: leen los accesos de abajo (`Background`, `TextPrimary`…), que devuelven
 * el valor de la paleta activa, así ningún componente necesita saber qué tema hay.
 */
@Immutable
data class KadaiPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val purpleSoft: Color,
    val purpleContainer: Color,
    val onPurpleContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDisabled: Color,
    val textGhost: Color,
    val textInvisible: Color,
    val successContainer: Color,
    val warningContainer: Color,
    val errorContainer: Color
)

val KadaiDarkPalette = KadaiPalette(
    isDark            = true,
    background        = Color(0xFF0F0F12), // Negro carbón profundo
    surface           = Color(0xFF17171F), // Tarjetas, campos
    surfaceElevated   = Color(0xFF1E1E28), // Hover states, chips
    border            = Color(0xFF2A2A35), // Separadores y bordes
    borderStrong      = Color(0xFF3A3A4A), // Bordes con hover activo
    purpleSoft        = Color(0xFFA855F7), // Texto de acento, iconos activos
    purpleContainer   = Color(0xFF3B1F7A), // Container de MD3
    onPurpleContainer = Color(0xFFE9D5FF), // Texto sobre container
    textPrimary       = Color(0xFFFFFFFF), // Títulos, contenido principal
    textSecondary     = Color(0xFFCCCCDD), // Subtítulos
    textMuted         = Color(0xFF9090A8), // Labels, placeholders activos
    textDisabled      = Color(0xFF6B6B80), // Descripciones secundarias
    textGhost         = Color(0xFF4A4A5C), // Iconos inactivos, timestamps
    textInvisible     = Color(0xFF3E3E50), // Placeholders vacíos
    successContainer  = Color(0xFF052E16),
    warningContainer  = Color(0xFF431407),
    errorContainer    = Color(0xFF450A0A)
)

/** Tema claro: mismos roles con contraste suficiente sobre fondos casi blancos. */
val KadaiLightPalette = KadaiPalette(
    isDark            = false,
    background        = Color(0xFFF6F5FA),
    surface           = Color(0xFFFFFFFF),
    surfaceElevated   = Color(0xFFEEECF5),
    border            = Color(0xFFE1DEEC),
    borderStrong      = Color(0xFFC9C4DA),
    purpleSoft        = Color(0xFF7C3AED),
    purpleContainer   = Color(0xFFEDE4FF),
    onPurpleContainer = Color(0xFF3B1F7A),
    textPrimary       = Color(0xFF16141F),
    textSecondary     = Color(0xFF3B3849),
    textMuted         = Color(0xFF5C586E),
    textDisabled      = Color(0xFF6E6A82),
    textGhost         = Color(0xFF9A96AC),
    textInvisible     = Color(0xFFB8B4C7),
    successContainer  = Color(0xFFDCFCE7),
    warningContainer  = Color(0xFFFFEDD5),
    errorContainer    = Color(0xFFFEE2E2)
)

val LocalKadaiPalette = staticCompositionLocalOf { KadaiDarkPalette }

// ─── FONDOS Y SUPERFICIES ─────────────────────────────────────────────────────
val Background: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.background
val Surface: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.surface
val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.surfaceElevated
val Border: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.border
val BorderStrong: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.borderStrong

// ─── ACENTO MORADO ────────────────────────────────────────────────────────────
val PurplePrimary      = Color(0xFF7C3AED) // Acciones principales
val PurpleLight        = Color(0xFF9333EA) // Fin de gradientes
val PurpleSoft: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.purpleSoft
val PurpleContainer: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.purpleContainer
val OnPurpleContainer: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.onPurpleContainer

// ─── TEXTO ────────────────────────────────────────────────────────────────────
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textPrimary
val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textSecondary
val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textMuted
val TextDisabled: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textDisabled
val TextGhost: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textGhost
val TextInvisible: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.textInvisible

// ─── SEMÁNTICOS ───────────────────────────────────────────────────────────────
val Success            = Color(0xFF22C55E) // Puntos ganados, validación
val SuccessContainer: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.successContainer
val Warning            = Color(0xFFFB923C) // Rachas, urgencia temporal
val WarningContainer: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.warningContainer
val ErrorColor         = Color(0xFFEF4444)
val ErrorContainer: Color @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.errorContainer
val Info               = Color(0xFF3B82F6)

/** `true` si el tema activo es el oscuro. */
val isKadaiDark: Boolean @Composable @ReadOnlyComposable get() = LocalKadaiPalette.current.isDark
