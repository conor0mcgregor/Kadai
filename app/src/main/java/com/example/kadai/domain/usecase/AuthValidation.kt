package com.example.kadai.domain.usecase

/** Reglas de validación de los formularios de cuenta (registro, login, recuperación). */

const val MIN_PASSWORD_LENGTH = 6
const val MIN_USERNAME_LENGTH = 3
const val MAX_USERNAME_LENGTH = 20

private val EMAIL_REGEX = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

/** Devuelve el mensaje de error del correo o `null` si es válido. */
fun emailError(email: String): String? = when {
    email.isBlank() -> "Escribe tu correo electrónico."
    !isValidEmail(email) -> "El correo no tiene un formato válido."
    else -> null
}

fun passwordError(password: String): String? = when {
    password.isEmpty() -> "Escribe tu contraseña."
    password.length < MIN_PASSWORD_LENGTH ->
        "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."
    else -> null
}

fun confirmPasswordError(password: String, confirmation: String): String? =
    if (password != confirmation) "Las contraseñas no coinciden." else null

fun usernameError(username: String): String? {
    val trimmed = username.trim()
    return when {
        trimmed.length < MIN_USERNAME_LENGTH ->
            "El nombre debe tener al menos $MIN_USERNAME_LENGTH caracteres."
        trimmed.length > MAX_USERNAME_LENGTH ->
            "El nombre no puede superar los $MAX_USERNAME_LENGTH caracteres."
        else -> null
    }
}
