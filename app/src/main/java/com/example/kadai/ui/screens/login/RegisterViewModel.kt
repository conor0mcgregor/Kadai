package com.example.kadai.ui.screens.login

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.usecase.confirmPasswordError
import com.example.kadai.domain.usecase.emailError
import com.example.kadai.domain.usecase.passwordError
import com.example.kadai.domain.usecase.usernameError
import com.example.kadai.ui.base.KadaiViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val usernameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmationError: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val registered: Boolean = false
)

class RegisterViewModel(application: Application) : KadaiViewModel(application) {

    private val authRepository = container.authRepository

    private val _state = MutableStateFlow(RegisterUiState())
    val state = _state.asStateFlow()

    fun onUsernameChange(value: String) =
        _state.update { it.copy(username = value, usernameError = null, error = null) }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value.trim(), emailError = null, error = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, passwordError = null, error = null) }

    fun onConfirmationChange(value: String) =
        _state.update { it.copy(confirmation = value, confirmationError = null, error = null) }

    fun register() {
        val current = _state.value
        if (current.isLoading) return
        val errors = current.copy(
            usernameError = usernameError(current.username),
            emailError = emailError(current.email),
            passwordError = passwordError(current.password),
            confirmationError = confirmPasswordError(current.password, current.confirmation)
        )
        if (listOf(errors.usernameError, errors.emailError, errors.passwordError, errors.confirmationError)
                .any { it != null }
        ) {
            _state.value = errors
            return
        }
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                authRepository.signUp(current.username.trim(), current.email, current.password)
            }.onSuccess {
                _state.update { it.copy(isLoading = false, registered = true) }
            }.onFailure { error ->
                _state.update { it.copy(isLoading = false, error = error.toAuthMessage()) }
            }
        }
    }
}
