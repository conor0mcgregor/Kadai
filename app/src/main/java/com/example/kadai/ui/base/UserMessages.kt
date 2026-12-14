package com.example.kadai.ui.base

import com.example.kadai.domain.model.AuthException
import com.example.kadai.ui.screens.login.toAuthMessage
import java.io.IOException

/**
 * Mensaje de error apto para mostrar al usuario.
 *
 * Solo se muestran tal cual los mensajes del dominio (reglas de negocio lanzadas con
 * `require`/`error`, siempre en español). Los fallos técnicos del backend (permisos,
 * red, servidor…) se sustituyen por [fallback] para no enseñar trazas internas.
 */
fun Throwable.userMessage(fallback: String): String = when (this) {
    is AuthException -> toAuthMessage()
    is IllegalArgumentException, is IllegalStateException -> message?.takeIf { it.isNotBlank() } ?: fallback
    is IOException -> "Sin conexión. Comprueba tu red e inténtalo de nuevo."
    else -> fallback
}
