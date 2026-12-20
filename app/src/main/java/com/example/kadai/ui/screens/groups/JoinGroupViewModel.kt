package com.example.kadai.ui.screens.groups

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.MemberRole
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.usecase.normalizeInviteCode
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class JoinGroupViewModel(application: Application) : KadaiViewModel(application) {

    private val groupRepository = container.groupRepository

    private val _state = MutableStateFlow(JoinGroupUiState())
    val state = _state.asStateFlow()

    private var searchJob: Job? = null

    /**
     * Se guarda el texto tal cual: transformarlo mientras se escribe (p. ej. a mayúsculas)
     * desincroniza el teclado y se pierden caracteres. La normalización se hace al buscar.
     */
    fun onCodeChange(value: String) {
        if (_state.value.isJoining) return
        searchJob?.cancel()
        _state.update {
            it.copy(
                code = value,
                isSearching = false,
                codeError = null,
                found = null,
                joinError = null
            )
        }
    }

    fun search() {
        if (_state.value.isSearching || _state.value.isJoining) return
        val normalized = normalizeInviteCode(_state.value.code)
        if (normalized.length > 16) {
            _state.update { it.copy(codeError = "Comprueba el código de invitación.") }
            return
        }
        if (normalized.isBlank()) {
            _state.update { it.copy(codeError = "Escribe un código de invitación.") }
            return
        }
        _state.update { it.copy(found = null, isSearching = true, codeError = null, joinError = null) }
        searchJob = viewModelScope.launch {
            runCatching {
                val group = groupRepository.getGroupByInviteCode(normalized)
                    ?: error("No existe ningún grupo con el código $normalized.")
                if (isMember(group.groupId)) {
                    error("Ya perteneces a este grupo.")
                }
                group
            }.onSuccess { group ->
                if (!isActive) return@launch
                _state.update {
                    it.copy(
                        isSearching = false,
                        code = group.inviteCode,
                        found = JoinGroupFound(
                            groupId = group.groupId,
                            name = group.name,
                            description = group.description,
                            photoUrl = group.photoUrl,
                            memberCount = group.memberCount
                        )
                    )
                }
            }.onFailure { error ->
                if (!isActive) return@launch
                _state.update {
                    it.copy(
                        isSearching = false,
                        found = null,
                        codeError = error.userMessage("No se pudo buscar el grupo.")
                    )
                }
            }
        }
    }

    fun join() {
        val current = _state.value
        val group = current.found ?: return
        if (current.isJoining || current.isSearching || current.joinedGroupId != null) return
        _state.update { it.copy(isJoining = true, joinError = null) }
        viewModelScope.launch {
            runCatching {
                groupRepository.addMember(
                    Membership(
                        groupId = group.groupId,
                        userId = currentUserId,
                        role = MemberRole.MEMBER,
                        status = MembershipStatus.ACTIVE,
                        joinedAt = System.currentTimeMillis()
                    ),
                    inviteCode = current.code
                )
                group.groupId
            }.onSuccess { groupId ->
                _state.update { it.copy(isJoining = false, joinedGroupId = groupId) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isJoining = false,
                        joinError = error.userMessage("No se pudo unir al grupo.")
                    )
                }
            }
        }
    }

    private suspend fun isMember(groupId: String): Boolean =
        groupRepository.getMembershipsForUser(currentUserId)
            .any { it.groupId == groupId }
}
