package com.example.kadai.ui.screens.groups

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.usecase.allocateInviteCode
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class InviteViewModel(
    application: Application,
    private val groupId: String
) : KadaiViewModel(application) {

    private val groupRepository = container.groupRepository

    private val _state = MutableStateFlow(InviteUiState(groupId = groupId))
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    /**
     * Sustituye el código por uno nuevo; el anterior deja de servir para unirse.
     * Solo el administrador ve la opción (y las reglas de Firestore lo exigen).
     */
    fun regenerateCode() {
        val current = _state.value
        if (!current.isAdmin || current.isRegenerating) return
        _state.update { it.copy(isRegenerating = true, notice = null) }
        viewModelScope.launch {
            runCatching {
                val group = groupRepository.getGroup(groupId) ?: error("El grupo ya no está disponible.")
                val newCode = allocateInviteCode { code -> groupRepository.isInviteCodeAvailable(code) }
                groupRepository.updateGroup(group.copy(inviteCode = newCode))
                newCode
            }.onSuccess { code ->
                _state.update {
                    it.copy(
                        isRegenerating = false,
                        inviteCode = code,
                        notice = "Código nuevo generado. El anterior ya no sirve."
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isRegenerating = false,
                        notice = error.userMessage("No se pudo generar un código nuevo.")
                    )
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            runCatching {
                val group = groupRepository.getGroup(groupId)
                    ?: error("El grupo ya no está disponible.")
                InviteUiState(
                    isLoading = false,
                    groupId = group.groupId,
                    groupName = group.name,
                    photoUrl = group.photoUrl,
                    inviteCode = group.inviteCode,
                    isAdmin = group.adminId == currentUserId
                )
            }.onSuccess { _state.value = it }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.userMessage("No se pudo preparar la invitación.")
                        )
                    }
                }
        }
    }
}
