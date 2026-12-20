package com.example.kadai.ui.screens.login

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import com.example.kadai.domain.usecase.emailError
import com.example.kadai.domain.usecase.passwordError
import com.example.kadai.ui.base.KadaiViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : KadaiViewModel(application) {

    private val authRepository = container.authRepository

    private val _state = MutableStateFlow(
        LoginUiState(
            demoAccounts = container.demoAccounts.associate { it.email to it.username.substringBefore(' ') }
        )
    )
    val state = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value.trim(), emailError = null, error = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, passwordError = null, error = null) }
    }

    fun signInDemo(email: String) {
        if (email !in state.value.demoAccounts || state.value.isBusy) return
        onEmailChange(email)
        onPasswordChange(container.demoPassword)
        signIn()
    }

    fun signIn() {
        val current = _state.value
        if (current.isBusy) return
        val emailError = emailError(current.email)
        val passwordError = if (current.password.isEmpty()) passwordError("") else null
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { authRepository.signIn(current.email, current.password) }
                .onSuccess { _state.update { it.copy(isLoading = false, loggedIn = true) } }
                .onFailure { error ->
                    _state.update { it.copy(isLoading = false, error = error.toAuthMessage()) }
                }
        }
    }

    fun onGoogleStarted() {
        _state.update { it.copy(isGoogleLoading = true, error = null) }
    }

    fun onGoogleToken(idToken: String) {
        viewModelScope.launch {
            runCatching { authRepository.signInWithGoogle(idToken) }
                .onSuccess { _state.update { it.copy(isGoogleLoading = false, loggedIn = true) } }
                .onFailure { onGoogleFailed(it) }
        }
    }

    fun onGoogleFailed(error: Throwable) {
        val cancelled = (error as? AuthException)?.reason == AuthError.CANCELLED
        _state.update {
            it.copy(
                isGoogleLoading = false,
                error = if (cancelled) null else error.toAuthMessage()
            )
        }
    }
}
