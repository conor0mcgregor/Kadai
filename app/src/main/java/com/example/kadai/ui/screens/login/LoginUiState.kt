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
    val demoAccounts: Map<String, String> = emptyMap()
) {
    val isBusy: Boolean get() = isLoading || isGoogleLoading
}
