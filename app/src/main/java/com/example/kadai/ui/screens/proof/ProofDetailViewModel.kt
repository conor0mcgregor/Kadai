package com.example.kadai.ui.screens.proof

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.Vote
import com.example.kadai.domain.usecase.formatRelativeTime
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProofDetailViewModel(
    application: Application,
    private val proofId: String,
    private val requestedGroupId: String
) : KadaiViewModel(application) {

    private val proofRepository = container.proofRepository
    private val groupRepository = container.groupRepository
    private val userRepository = container.userRepository
    private val challengeRepository = container.challengeRepository

    private val _state = MutableStateFlow(ProofDetailUiState(proofId = proofId))
    val state = _state.asStateFlow()

    private var resolvedGroupId: String = requestedGroupId

    init {
        load()
    }

    fun retry() = load()

    fun vote(positive: Boolean) {
        val current = _state.value
        if (!current.isOpen || current.isOwn || resolvedGroupId.isBlank()) return
        runAction("No se pudo registrar tu voto.") {
            val now = System.currentTimeMillis()
            val existing = proofRepository
                .observeVotesForProof(proofId, resolvedGroupId)
                .first()
                .firstOrNull { it.userId == currentUserId }
            proofRepository.castVote(
                Vote(
                    voteId = existing?.voteId ?: "vote_${proofId}_${resolvedGroupId}_$currentUserId",
                    proofId = proofId,
                    groupId = resolvedGroupId,
                    userId = currentUserId,
                    isPositive = positive,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            load()
        }
    }

    fun toggleReaction(type: ReactionType) {
        if (resolvedGroupId.isBlank()) return
        runAction("No se pudo guardar tu reacción.") {
            proofRepository.toggleReaction(currentUserId, proofId, resolvedGroupId, type)
            load()
        }
    }

    fun toggleFavorite() {
        if (state.value.isOwn || resolvedGroupId.isBlank()) return
        runAction("No se pudo actualizar tus favoritos.") {
            proofRepository.toggleFavorite(currentUserId, proofId, resolvedGroupId)
            load()
        }
    }

    fun clearActionError() {
        _state.update { it.copy(actionError = null) }
    }

    private fun runAction(fallback: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { action() }
                .onFailure { error -> _state.update { it.copy(actionError = error.userMessage(fallback)) } }
        }
    }

    private fun load() {
        viewModelScope.launch {
            runCatching { buildState() }
                .onSuccess { built -> _state.update { built.copy(actionError = it.actionError) } }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.userMessage("No se pudo cargar la prueba.")
                        )
                    }
                }
        }
    }

    private suspend fun buildState(): ProofDetailUiState {
        val groups = groupRepository.observeGroupsForUser(currentUserId).first()
        val group = resolveGroup(groups)
        val proof = proofRepository.getProof(proofId, group?.groupId)
            ?: error("La prueba ya no está disponible o no compartes grupo con su autor.")
        val daily = challengeRepository.getDailyChallenge(proof.dailyChallengeId)
            ?: error("No se encontró el reto de esta prueba.")
        val challenge = challengeRepository.getChallenge(daily.challengeId)
        resolvedGroupId = group?.groupId.orEmpty()

        val votes = group?.let { proofRepository.observeVotesForProof(proofId, it.groupId).first() }
            .orEmpty()
        val validation = group?.let { proofRepository.getValidationForGroup(proofId, it.groupId) }
        val author = userRepository.getUser(proof.userId)
        val reactions = group?.let { proofRepository.observeReactionsForProof(proofId, it.groupId).first() }
            .orEmpty()
        val favorites = proofRepository.observeFavoriteProofIds(currentUserId).first()

        return ProofDetailUiState(
            isLoading = false,
            proofId = proof.proofId,
            groupId = group?.groupId.orEmpty(),
            groupName = group?.name.orEmpty(),
            challengeTitle = challenge?.title ?: "Reto del día",
            authorName = author?.username ?: "Miembro del grupo",
            authorInitial = author?.username?.firstOrNull()?.uppercase() ?: "?",
            mediaType = proof.mediaType,
            storagePath = proof.displayLocation,
            submittedAtText = formatRelativeTime(proof.updatedAt),
            isOwn = proof.userId == currentUserId,
            isOpen = daily.status == DailyChallengeStatus.OPEN &&
                daily.closesAt > System.currentTimeMillis(),
            positiveVotes = votes.count { it.isPositive },
            negativeVotes = votes.count { !it.isPositive },
            userVote = votes.firstOrNull { it.userId == currentUserId }?.isPositive,
            isPending = validation == null || validation.closedAt == null,
            isValid = validation?.isValid == true,
            reactions = ReactionType.entries.associateWith { type ->
                reactions.count { it.type == type }
            },
            myReactions = reactions
                .filter { it.userId == currentUserId }
                .map { it.type }
                .toSet(),
            isFavorite = proofId in favorites
        )
    }

    /**
     * Grupo desde el que se ve la prueba: el pedido por la navegación o, si no se indicó,
     * el primer grupo del usuario en el que la prueba está compartida.
     */
    private suspend fun resolveGroup(groups: List<Group>): Group? {
        if (requestedGroupId.isNotBlank()) {
            return groups.firstOrNull { it.groupId == requestedGroupId }
                ?: error("Ya no perteneces a este grupo.")
        }
        return groups.firstOrNull { group ->
            proofRepository.getProof(proofId, group.groupId) != null
        }
    }
}
