package com.example.kadai.domain.model

/** Motivos de fallo de autenticación, independientes del proveedor. */
enum class AuthError {
    INVALID_CREDENTIALS,
    EMAIL_IN_USE,
    WEAK_PASSWORD,
    INVALID_EMAIL,
    USER_NOT_FOUND,
    NETWORK,
    CANCELLED,
    REQUIRES_RECENT_LOGIN,
    UNKNOWN
}

/** Excepción de dominio que los adaptadores lanzan para que la UI no dependa de Firebase. */
class AuthException(val reason: AuthError, cause: Throwable? = null) :
    Exception(reason.name, cause)
