package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.User
import com.example.kadai.domain.usecase.usernameError
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditProfileUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val username: String = "",
    val photoUrl: String? = null,
    val usernameError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saved: Boolean = false
)

class EditProfileViewModel(application: Application) : KadaiViewModel(application) {

    private val userRepository = container.userRepository

    private val _state = MutableStateFlow(EditProfileUiState())
    val state = _state.asStateFlow()

    private var original: User? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        load()
    }

    fun onUsernameChange(value: String) =
        _state.update { it.copy(username = value, usernameError = null, saveError = null) }

    fun onPhotoPicked(uri: String) = _state.update { it.copy(photoUrl = uri, saveError = null) }

    fun save() {
        val current = _state.value
        val user = original ?: return
        if (current.isSaving) return
        val error = usernameError(current.username)
        if (error != null) {
            _state.update { it.copy(usernameError = error) }
            return
        }
        _state.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            runCatching {
                userRepository.saveUser(
                    user.copy(username = current.username.trim(), photoUrl = current.photoUrl)
                )
            }.onSuccess {
                _state.update { it.copy(isSaving = false, saved = true) }
            }.onFailure { failure ->
                _state.update {
                    it.copy(isSaving = false, saveError = failure.userMessage("No se pudo guardar el perfil."))
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            runCatching { requireNotNull(userRepository.getUser(currentUserId)) { "No se encontró tu perfil." } }
                .onSuccess { user ->
                    original = user
                    _state.value = EditProfileUiState(
                        isLoading = false,
                        username = user.username,
                        photoUrl = user.photoUrl
                    )
                }
                .onFailure { failure ->
                    _state.update {
                        it.copy(isLoading = false, loadError = failure.userMessage("No se pudo cargar tu perfil."))
                    }
                }
        }
    }
}
