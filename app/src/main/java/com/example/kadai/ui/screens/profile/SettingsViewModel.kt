package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.ThemeMode
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.screens.login.toAuthMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val email: String = "",
    val isWorking: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val error: String? = null,
    /** La sesión se ha cerrado (por cierre o borrado de cuenta): hay que volver al login. */
    val signedOut: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

/** Ajustes de la cuenta (P-25): apariencia, cerrar sesión y eliminar cuenta (RF-04). */
class SettingsViewModel(application: Application) : KadaiViewModel(application) {

    private val authRepository = container.authRepository
    private val preferencesRepository = container.preferencesRepository

    private val _state = MutableStateFlow(SettingsUiState(themeMode = preferencesRepository.themeMode.value))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val email = runCatching { container.userRepository.getUser(currentUserId)?.email }.getOrNull()
            _state.update { it.copy(email = email.orEmpty()) }
        }
        viewModelScope.launch {
            preferencesRepository.themeMode.collect { mode -> _state.update { it.copy(themeMode = mode) } }
        }
    }

    fun setThemeMode(mode: ThemeMode) = preferencesRepository.setThemeMode(mode)

    fun signOut() = runAccountAction { authRepository.signOut() }

    fun askDelete() = _state.update { it.copy(showDeleteDialog = true, error = null) }

    fun dismissDelete() = _state.update { it.copy(showDeleteDialog = false) }

    fun confirmDelete() {
        _state.update { it.copy(showDeleteDialog = false) }
        runAccountAction { authRepository.deleteAccount() }
    }

    private fun runAccountAction(action: suspend () -> Unit) {
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { _state.update { it.copy(isWorking = false, signedOut = true) } }
                .onFailure { failure ->
                    _state.update { it.copy(isWorking = false, error = failure.toAuthMessage()) }
                }
        }
    }
}
