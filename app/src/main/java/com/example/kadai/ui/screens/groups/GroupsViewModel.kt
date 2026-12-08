package com.example.kadai.ui.screens.groups

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.Group
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

class GroupsViewModel(application: Application) : KadaiViewModel(application) {

    private val groupRepository = container.groupRepository
    private val rankingRepository = container.rankingRepository

    private val _state = MutableStateFlow(GroupsUiState())
    val state = _state.asStateFlow()

    private var observationJob: Job? = null
    private var pendingErrorJob: Job? = null

    init {
        observe()
    }

    fun retry() {
        pendingErrorJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        observe()
    }

    private fun observe() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            groupRepository.observeGroupsForUser(currentUserId)
                .catch { error ->
                    showLoadError(error)
                }
                .collect { groups ->
                    runCatching { buildState(groups) }
                        .onSuccess {
                            pendingErrorJob?.cancel()
                            _state.value = it
                        }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            showLoadError(error)
                        }
                }
        }
    }

    private fun showLoadError(error: Throwable) {
        if (error is CancellationException) throw error
        pendingErrorJob?.cancel()
        val message = error.userMessage("No se pudieron cargar tus grupos.")
        pendingErrorJob = viewModelScope.launch {
            delay(700L)
            _state.update { current -> current.copy(isLoading = false, error = message) }
        }
    }

    private suspend fun buildState(groups: List<Group>): GroupsUiState {
        val entries = groups.map { group ->
            GroupListEntry(
                groupId = group.groupId,
                name = group.name,
                description = group.description,
                photoUrl = group.photoUrl,
                memberCount = groupRepository.getMembershipsForGroup(group.groupId).size,
                userPoints = rankingRepository.getTotalPointsForUser(currentUserId, group.groupId)
            )
        }
        return GroupsUiState(isLoading = false, error = null, groups = entries)
    }
}
