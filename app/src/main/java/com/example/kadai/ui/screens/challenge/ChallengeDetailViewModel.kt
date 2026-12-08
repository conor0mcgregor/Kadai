package com.example.kadai.ui.screens.challenge

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.Vote
import com.example.kadai.domain.usecase.formatRelativeTime
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    private val userRepository = container.userRepository

    private val _state = MutableStateFlow(ChallengeDetailUiState())
    val state = _state.asStateFlow()

    private val selectedGroupId = MutableStateFlow<String?>(null)
    private var job: Job? = null
    private var pendingErrorJob: Job? = null

    init {
        load()
    }

    fun retry() {
        pendingErrorJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    fun selectGroup(groupId: String) {
        if (_state.value.groups.none { it.groupId == groupId }) return
        if (selectedGroupId.value == groupId) return
        _state.update { it.copy(primaryGroupId = groupId, proofs = emptyList(), participantsCount = 0) }
        selectedGroupId.value = groupId
    }

    fun vote(item: ChallengeProofItem, positive: Boolean) {
        val groupId = _state.value.primaryGroupId ?: return
        if (item.isOwn || !_state.value.isOpen) return
        viewModelScope.launch {
            runCatching {
                val existing = proofRepository.observeVotesForProof(item.proofId, groupId)
                    .first()
                    .firstOrNull { it.userId == currentUserId }
                val now = System.currentTimeMillis()
                proofRepository.castVote(
                    Vote(
                        voteId = existing?.voteId ?: "vote_${item.proofId}_${groupId}_$currentUserId",
                        proofId = item.proofId,
                        groupId = groupId,
                        userId = currentUserId,
                        isPositive = positive,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
            }.onFailure(::showActionError)
        }
    }

    fun toggleReaction(proofId: String, type: ReactionType) {
        val groupId = _state.value.primaryGroupId ?: return
        viewModelScope.launch {
            runCatching {
                proofRepository.toggleReaction(currentUserId, proofId, groupId, type)
            }.onSuccess {
                load()
            }.onFailure(::showActionError)
        }
    }

    fun clearActionError() {
        _state.update { it.copy(actionError = null) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            combine(
                challengeRepository.observeActiveChallenge(),
                groupRepository.observeGroupsForUser(currentUserId),
                selectedGroupId
            ) { active, groups, selected ->
                val groupId = groups.firstOrNull { it.groupId == selected }?.groupId
                    ?: groups.firstOrNull()?.groupId
                ChallengeSource(active, groups, groupId)
            }.flatMapLatest { source ->
                val groupProofs = source.groupId?.let { groupId ->
                    proofRepository.observeGroupProofs(groupId, dailyChallengeId)
                } ?: flowOf(emptyList())
                val votes = source.groupId?.let(proofRepository::observeVotesForGroup)
                    ?: flowOf(emptyList())
                combine(
                    proofRepository.observeMyProof(currentUserId, dailyChallengeId),
                    groupProofs,
                    votes
                ) { mine, proofs, groupVotes ->
                    Snapshot(source.active, source.groups, source.groupId, mine, proofs, groupVotes)
                }
            }.catch { error ->
                showLoadError(error)
            }.collect { snapshot ->
                try {
                    val built = buildState(snapshot)
                    pendingErrorJob?.cancel()
                    _state.update { built.copy(actionError = it.actionError) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    showLoadError(error)
                }
            }
        }
    }

    private suspend fun buildState(snapshot: Snapshot): ChallengeDetailUiState {
        val daily = snapshot.active?.takeIf { it.dailyChallengeId == dailyChallengeId }
            ?: challengeRepository.getDailyChallenge(dailyChallengeId)
            ?: error("El reto solicitado ya no está disponible.")
        val content = challengeRepository.getChallenge(daily.challengeId)
            ?: error("No se encontró el contenido del reto.")
        val selectedGroup = snapshot.groups.firstOrNull { it.groupId == snapshot.groupId }
        val memberIds = selectedGroup?.let { group ->
            groupRepository.getMembershipsForGroup(group.groupId).map { it.userId }.toSet()
        }.orEmpty()
        val now = System.currentTimeMillis()
        val relevantProofs = snapshot.groupProofs
            .filter { it.userId in memberIds }
            .sortedByDescending { it.submittedAt }
        val proofItems = relevantProofs.map { proof ->
            proof.toChallengeProofItem(snapshot.votes, snapshot.groupId, now)
        }

        return ChallengeDetailUiState(
            isLoading = false,
            dailyChallengeId = daily.dailyChallengeId,
            title = content.title,
            description = content.description,
            category = content.category,
            publishedAt = daily.publishedAt,
            closesAt = daily.closesAt,
            isOpen = daily.status == DailyChallengeStatus.OPEN && daily.closesAt > now,
            alreadySubmitted = snapshot.myProof != null,
            myProofId = snapshot.myProof?.proofId,
            groups = snapshot.groups.map { ChallengeGroupOption(it.groupId, it.name) },
            primaryGroupId = snapshot.groupId,
            participantsCount = relevantProofs.size,
            memberCount = selectedGroup?.memberCount ?: 0,
            proofs = proofItems
        )
    }

    private suspend fun Proof.toChallengeProofItem(
        votes: List<Vote>,
        groupId: String?,
        now: Long
    ): ChallengeProofItem {
        val proofVotes = votes.filter { it.proofId == proofId }
        val validation = groupId?.let {
            proofRepository.getValidationForGroup(proofId, groupId)
        }
        val reactions = groupId?.let {
            proofRepository.observeReactionsForProof(proofId, groupId).first()
        }.orEmpty()
        val author = userRepository.getUser(userId)
        val counts = ReactionType.entries.associateWith { type -> reactions.count { it.type == type } }
        val isPending = validation == null || validation.closedAt == null

        return ChallengeProofItem(
            proofId = proofId,
            authorName = author?.username ?: "Miembro del grupo",
            authorPhotoUrl = author?.photoUrl,
            mediaType = mediaType,
            mediaLocation = displayLocation,
            submittedAtText = formatRelativeTime(submittedAt, now),
            positiveVotes = proofVotes.count { it.isPositive },
            negativeVotes = proofVotes.count { !it.isPositive },
            userVote = proofVotes.firstOrNull { it.userId == currentUserId }?.isPositive,
            isOwn = userId == currentUserId,
            isPending = isPending,
            isValid = validation?.isValid == true,
            reactions = counts,
            myReactions = reactions.filter { it.userId == currentUserId }.map { it.type }.toSet()
        )
    }

    private fun showLoadError(error: Throwable) {
        if (error is CancellationException) throw error
        pendingErrorJob?.cancel()
        val message = error.userMessage("No se pudo cargar el reto.")
        pendingErrorJob = viewModelScope.launch {
            delay(700L)
            _state.update { it.copy(isLoading = false, error = message) }
        }
    }

    private fun showActionError(error: Throwable) {
        if (error is CancellationException) throw error
        _state.update { it.copy(actionError = error.userMessage("No se pudo guardar el cambio.")) }
    }

    private data class ChallengeSource(
        val active: DailyChallenge?,
        val groups: List<Group>,
        val groupId: String?
    )

    private data class Snapshot(
        val active: DailyChallenge?,
        val groups: List<Group>,
        val groupId: String?,
        val myProof: Proof?,
        val groupProofs: List<Proof>,
        val votes: List<Vote>
    )
}
