package com.example.kadai.ui.screens.challenge

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.Proof
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChallengeDetailViewModel(
    application: Application,
    private val dailyChallengeId: String
) : KadaiViewModel(application) {

    private val challengeRepository = container.challengeRepository
    private val proofRepository = container.proofRepository
    private val groupRepository = container.groupRepository

    private val _state = MutableStateFlow(ChallengeDetailUiState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun load() {
        job?.cancel()
        val groupsFlow = groupRepository.observeGroupsForUser(currentUserId)
        job = viewModelScope.launch {
            combine(challengeRepository.observeActiveChallenge(), groupsFlow) { active, groups ->
                active to groups
            }.flatMapLatest { (active, groups) ->
                val primaryGroupId = groups.firstOrNull()?.groupId
                val primaryProofs = if (primaryGroupId == null) flowOf(emptyList())
                else proofRepository.observeGroupProofs(primaryGroupId, dailyChallengeId)
                combine(
                    proofRepository.observeMyProof(currentUserId, dailyChallengeId),
                    primaryProofs
                ) { mine, groupProofs -> Snapshot(active, groups, mine, groupProofs) }
            }.catch { error ->
                _state.update {
                    it.copy(isLoading = false, error = error.userMessage("No se pudo cargar el reto."))
                }
            }.collect { snapshot ->
                runCatching { buildState(snapshot) }
                    .onSuccess { _state.value = it }
                    .onFailure { error ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = error.userMessage("No se pudo cargar el reto.")
                            )
                        }
                    }
            }
        }
    }

    private suspend fun buildState(snapshot: Snapshot): ChallengeDetailUiState {
        val active = snapshot.active
        val groups = snapshot.groups
        val daily = active?.takeIf { it.dailyChallengeId == dailyChallengeId }
            ?: challengeRepository.getDailyChallenge(dailyChallengeId)
            ?: error("El reto solicitado ya no está disponible.")

        val content = challengeRepository.getChallenge(daily.challengeId)
            ?: error("No se encontró el contenido del reto.")
        val primaryGroup = groups.firstOrNull()
        val myProof = snapshot.myProof
        val participants = snapshot.primaryGroupProofs.size

        return ChallengeDetailUiState(
            isLoading = false,
            dailyChallengeId = daily.dailyChallengeId,
            title = content.title,
            description = content.description,
            category = content.category,
            publishedAt = daily.publishedAt,
            closesAt = daily.closesAt,
            isOpen = daily.status == DailyChallengeStatus.OPEN &&
                daily.closesAt > System.currentTimeMillis(),
            alreadySubmitted = myProof != null,
            myProofId = myProof?.proofId,
            groups = groups.map {
                ChallengeGroupOption(it.groupId, it.name)
            },
            primaryGroupId = primaryGroup?.groupId,
            participantsCount = participants,
            memberCount = primaryGroup?.memberCount ?: 0
        )
    }

    private data class Snapshot(
        val active: DailyChallenge?,
        val groups: List<Group>,
        val myProof: Proof?,
        val primaryGroupProofs: List<Proof>
    )
}
