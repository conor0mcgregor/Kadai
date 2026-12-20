package com.example.kadai.ui.screens.login

import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import kotlinx.coroutines.CancellationException

/** Traduce un fallo de autenticación a un mensaje comprensible para el usuario. */
fun Throwable.toAuthMessage(): String = when ((this as? AuthException)?.reason) {
    AuthError.INVALID_CREDENTIALS -> "El correo o la contraseña no son correctos."
    AuthError.EMAIL_IN_USE -> "Ya existe una cuenta con este correo."
    AuthError.WEAK_PASSWORD -> "La contraseña es demasiado débil."
    AuthError.INVALID_EMAIL -> "El correo no tiene un formato válido."
    AuthError.USER_NOT_FOUND -> "No hay ninguna cuenta con este correo."
    AuthError.NETWORK -> "Sin conexión. Comprueba tu red e inténtalo de nuevo."
    AuthError.CANCELLED -> "Has cancelado el inicio de sesión."
    AuthError.REQUIRES_RECENT_LOGIN -> "Por seguridad, vuelve a iniciar sesión e inténtalo de nuevo."
    AuthError.UNKNOWN, null -> "No se pudo completar la operación. Inténtalo de nuevo."
}

internal fun Throwable.toGoogleSignInMessage(): String? {
    if (this is CancellationException) return null
    return when ((this as? AuthException)?.reason) {
        AuthError.CANCELLED -> null
        AuthError.USER_NOT_FOUND -> "No hay una cuenta de Google disponible. Añade una en los ajustes del móvil."
        AuthError.EMAIL_IN_USE, AuthError.NETWORK -> toAuthMessage()
        else -> "No se pudo iniciar sesión con Google. Vuelve a intentarlo o usa tu correo."
    }
}
