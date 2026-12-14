package com.example.kadai.ui.screens.login

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val error: String? = null,
    val loggedIn: Boolean = false,
    /** Pista con la cuenta de prueba cuando la app funciona sin backend. */
    val demoHint: String? = null
) {
    val isBusy: Boolean get() = isLoading || isGoogleLoading
}
