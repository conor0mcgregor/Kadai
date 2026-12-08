package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.User
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Perfil del usuario (doc §5.10): estadísticas, grupos y puntos por grupo. */
class ProfileViewModel(application: Application) : KadaiViewModel(application) {

    private val userRepository = container.userRepository
    private val groupRepository = container.groupRepository
    private val proofRepository = container.proofRepository
    private val rankingRepository = container.rankingRepository
    private val challengeRepository = container.challengeRepository

    private val _state = MutableStateFlow(ProfileUiState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            combine(
                userRepository.observeUser(currentUserId),
                groupRepository.observeGroupsForUser(currentUserId),
                proofRepository.observeProofsByUser(currentUserId)
            ) { user, groups, proofs -> Triple(user, groups, proofs) }
                .catch { error ->
                    _state.update {
                        it.copy(isLoading = false, error = error.userMessage("No se pudo cargar tu perfil."))
                    }
                }
                .collect { (user, groups, proofs) ->
                    runCatching { buildState(user, groups, proofs) }
                        .onSuccess { _state.value = it }
                        .onFailure { error ->
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    error = error.userMessage("No se pudo cargar tu perfil.")
                                )
                            }
                        }
                }
        }
    }

    private suspend fun buildState(
        user: User?,
        groups: List<Group>,
        proofs: List<Proof>
    ): ProfileUiState {
        requireNotNull(user) { "No se encontró tu perfil." }
        val groupItems = groups.map { group ->
            ProfileGroupItem(
                groupId = group.groupId,
                name = group.name,
                photoUrl = group.photoUrl,
                points = rankingRepository.getTotalPointsForUser(currentUserId, group.groupId)
            )
        }
        val completed = proofs.map { it.dailyChallengeId }.distinct().size
        val published = challengeRepository.getChallengeHistory()
            .count { it.publishedAt >= user.createdAt } +
            (challengeRepository.getActiveChallenge()?.let { 1 } ?: 0)
        return ProfileUiState(
            isLoading = false,
            username = user.username,
            email = user.email,
            photoUrl = user.photoUrl,
            streak = user.streak,
            completedChallenges = completed,
            completionRate = if (published > 0) (completed * 100 / published).coerceAtMost(100) else null,
            totalPoints = groupItems.sumOf { it.points },
            groups = groupItems,
            isAppAdmin = userRepository.isAppAdmin(currentUserId)
        )
    }
}
