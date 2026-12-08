package com.example.kadai.ui.screens.admin

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminChallengesUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /** `false` si el usuario no es administrador de la aplicación. */
    val isAdmin: Boolean = false,
    val filter: ChallengeStatus = ChallengeStatus.PENDING,
    val challenges: List<Challenge> = emptyList(),
    val authorNames: Map<String, String> = emptyMap(),
    val updatingId: String? = null,
    val isPublishing: Boolean = false,
    val message: String? = null
) {
    val visible: List<Challenge> get() = challenges.filter { it.status == filter }
    fun countOf(status: ChallengeStatus) = challenges.count { it.status == status }
}

/**
 * Moderación del catálogo (P-24, RF-09/RF-10). Solo los administradores de la app
 * pueden aprobar o rechazar propuestas; las reglas de Firestore lo imponen también.
 */
class AdminChallengesViewModel(application: Application) : KadaiViewModel(application) {

    private val challengeRepository = container.challengeRepository
    private val userRepository = container.userRepository

    private val _state = MutableStateFlow(AdminChallengesUiState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    fun selectFilter(status: ChallengeStatus) = _state.update { it.copy(filter = status) }

    fun approve(challengeId: String) = setStatus(challengeId, ChallengeStatus.APPROVED)

    fun reject(challengeId: String) = setStatus(challengeId, ChallengeStatus.REJECTED)

    fun publishNow() {
        if (_state.value.isPublishing) return
        _state.update { it.copy(isPublishing = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching { challengeRepository.publishChallengeNow() }
                .onSuccess { _state.update { it.copy(isPublishing = false, message = "Reto publicado. El anterior se ha cerrado.") } }
                .onFailure { failure ->
                    _state.update {
                        it.copy(isPublishing = false, error = failure.userMessage("No se pudo publicar el reto."))
                    }
                }
        }
    }

    private fun setStatus(challengeId: String, status: ChallengeStatus) {
        if (_state.value.updatingId != null) return
        _state.update { it.copy(updatingId = challengeId, error = null) }
        viewModelScope.launch {
            runCatching { challengeRepository.updateChallengeStatus(challengeId, status) }
                .onSuccess { _state.update { it.copy(updatingId = null) } }
                .onFailure { failure ->
                    _state.update {
                        it.copy(updatingId = null, error = failure.userMessage("No se pudo actualizar el reto."))
                    }
                }
        }
    }

    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            val isAdmin = runCatching { userRepository.isAppAdmin(currentUserId) }.getOrDefault(false)
            if (!isAdmin) {
                _state.update { it.copy(isLoading = false, isAdmin = false) }
                return@launch
            }
            challengeRepository.observeCatalog()
                .catch { failure ->
                    _state.update {
                        it.copy(isLoading = false, error = failure.userMessage("No se pudo cargar el catálogo."))
                    }
                }
                .collect { challenges ->
                    val names = _state.value.authorNames.toMutableMap()
                    challenges.map { it.createdBy }.distinct()
                        .filter { it.isNotBlank() && it !in names }
                        .forEach { uid ->
                            names[uid] = runCatching { userRepository.getUser(uid)?.username }
                                .getOrNull() ?: "KADAI"
                        }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isAdmin = true,
                            challenges = challenges,
                            authorNames = names
                        )
                    }
                }
        }
    }
}
