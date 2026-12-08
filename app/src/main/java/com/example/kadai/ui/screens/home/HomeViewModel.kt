package com.example.kadai.ui.screens.home

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.User
import com.example.kadai.domain.usecase.buildGroupRanking
import com.example.kadai.domain.usecase.formatRelativeTime
import com.example.kadai.domain.usecase.observeProofsInGroups
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : KadaiViewModel(application) {

    private val userRepository = container.userRepository
    private val groupRepository = container.groupRepository
    private val challengeRepository = container.challengeRepository
    private val proofRepository = container.proofRepository
    private val rankingRepository = container.rankingRepository
    private val notificationRepository = container.notificationRepository

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    private var loadJob: Job? = null
    private var pendingErrorJob: Job? = null

    init {
        load()
    }

    fun retry() {
        pendingErrorJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun load() {
        loadJob?.cancel()
        val groupsFlow = groupRepository.observeGroupsForUser(currentUserId)
        val activeFlow = challengeRepository.observeActiveChallenge()
        val proofsFlow = combine(groupsFlow, activeFlow) { groups, daily -> groups to daily }
            .flatMapLatest { (groups, daily) ->
                if (daily == null) {
                    flowOf(ProofsSnapshot(emptyMap(), null))
                } else {
                    combine(
                        proofRepository.observeProofsInGroups(
                            groups.map { it.groupId },
                            daily.dailyChallengeId
                        ),
                        proofRepository.observeMyProof(currentUserId, daily.dailyChallengeId)
                    ) { byGroup, mine -> ProofsSnapshot(byGroup, mine) }
                }
            }

        loadJob = viewModelScope.launch {
            try {
                combine(
                    groupsFlow,
                    activeFlow,
                    proofsFlow,
                    notificationRepository.observeNotifications(currentUserId),
                    userRepository.observeUser(currentUserId)
                ) { groups, daily, proofs, notifications, user ->
                    Snapshot(groups, daily, proofs, notifications, user)
                }.collect { snapshot ->
                    runCatching { buildState(snapshot) }
                        .onSuccess {
                            pendingErrorJob?.cancel()
                            _state.value = it
                        }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            showLoadError(error)
                        }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                showLoadError(error)
            }
        }
    }

    private fun showLoadError(error: Throwable) {
        if (error is CancellationException) throw error
        pendingErrorJob?.cancel()
        val message = error.userMessage("No se pudieron cargar los datos.")
        pendingErrorJob = viewModelScope.launch {
            delay(700L)
            _state.update { it.copy(isLoading = false, error = message) }
        }
    }

    private suspend fun buildState(snapshot: Snapshot): HomeUiState {
        val groups = snapshot.groups
        val memberships = groups.associate { group ->
            group.groupId to groupRepository.getMembershipsForGroup(group.groupId)
        }
        val groupStats = groups.map { group ->
            buildGroupStat(group, memberships[group.groupId].orEmpty())
        }
        val primaryGroup = groupStats.firstOrNull()
        val now = System.currentTimeMillis()
        val activeChallenge = snapshot.dailyChallenge
        val challengeContent = activeChallenge?.let { challengeRepository.getChallenge(it.challengeId) }
        val participants = primaryGroup?.let { stat ->
            snapshot.proofs.byGroup[stat.group.groupId].orEmpty().size
        } ?: 0
        val activity = buildActivity(snapshot, memberships, groups, now)
        val user = snapshot.user

        return HomeUiState(
            isLoading = false,
            error = null,
            userName = user?.username.orEmpty(),
            photoUrl = user?.photoUrl,
            groups = groupStats.map { stat ->
                HomeGroupItem(
                    id = stat.group.groupId,
                    name = stat.group.name,
                    photoUrl = stat.group.photoUrl,
                    description = stat.group.description,
                    memberCount = stat.memberCount,
                    topRanking = stat.topRanking
                )
            },
            challenge = activeChallenge?.let { daily ->
                HomeChallengeItem(
                    dailyChallengeId = daily.dailyChallengeId,
                    title = challengeContent?.title ?: "Reto del día",
                    description = challengeContent?.description.orEmpty(),
                    category = challengeContent?.category.orEmpty(),
                    closesAt = daily.closesAt,
                    participantsText = if (primaryGroup == null) {
                        "Únete a un grupo para participar"
                    } else {
                        "$participants de ${primaryGroup.memberCount} han participado"
                    },
                    alreadySubmitted = snapshot.proofs.mine != null,
                    isOpen = daily.status == DailyChallengeStatus.OPEN && daily.closesAt > now,
                    participation = primaryGroup
                        ?.takeIf { it.memberCount > 0 }
                        ?.let { (participants.toFloat() / it.memberCount).coerceIn(0f, 1f) }
                )
            },
            activity = activity,
            unreadNotifications = snapshot.notifications.count { it.readAt == null }
        )
    }

    private suspend fun buildGroupStat(group: Group, memberships: List<Membership>): GroupStat {
        val memberIds = memberships.map { it.userId }
        val activeMemberCount = memberships.count { it.status == MembershipStatus.ACTIVE }
        val pointsByUser = memberIds.associateWith { userId ->
            rankingRepository.getTotalPointsForUser(userId, group.groupId)
        }
        val namesByUser = memberIds.associateWith { userId ->
            userRepository.getUser(userId)?.username ?: "Miembro"
        }
        val orderedIds = memberIds.sortedBy { namesByUser[it].orEmpty().lowercase() }
        val topRanking = buildGroupRanking(orderedIds, pointsByUser)
            .take(3)
            .map { position ->
                val name = namesByUser[position.userId] ?: "Miembro"
                HomeRankingItem(
                    userId = position.userId,
                    displayName = name,
                    initial = name.firstOrNull()?.uppercase() ?: "?",
                    points = position.points
                )
            }

        return GroupStat(
            group = group,
            memberIds = memberIds,
            memberCount = activeMemberCount,
            topRanking = topRanking
        )
    }

    private suspend fun buildActivity(
        snapshot: Snapshot,
        memberships: Map<String, List<Membership>>,
        groups: List<Group>,
        now: Long
    ): List<HomeActivityItem> {
        val groupNameById = groups.associate { it.groupId to it.name }
        val groupIdByMember = buildMap {
            memberships.forEach { (groupId, groupMembers) ->
                groupMembers.forEach { member ->
                    if (member.userId !in keys) put(member.userId, groupId)
                }
            }
        }
        return snapshot.proofs.byGroup.values
            .flatten()
            .distinctBy { it.proofId }
            .filter { it.userId != currentUserId }
            .sortedByDescending { it.updatedAt }
            .take(6)
            .map { proof ->
                val author = userRepository.getUser(proof.userId)
                val groupName = groupIdByMember[proof.userId]
                    ?.let { groupId -> groupNameById[groupId] }
                    .orEmpty()
                HomeActivityItem(
                    id = proof.proofId,
                    userName = author?.username ?: "Miembro del grupo",
                    userInitial = author?.username?.firstOrNull()?.uppercase() ?: "?",
                    action = "Subió su prueba diaria",
                    groupName = groupName,
                    timestamp = formatRelativeTime(proof.updatedAt, now),
                    mediaType = proof.mediaType
                )
            }
            .toList()
    }

    private data class Snapshot(
        val groups: List<Group>,
        val dailyChallenge: DailyChallenge?,
        val proofs: ProofsSnapshot,
        val notifications: List<Notification>,
        val user: User?
    )

    private data class ProofsSnapshot(
        val byGroup: Map<String, List<Proof>>,
        val mine: Proof?
    )

    private data class GroupStat(
        val group: Group,
        val memberIds: List<String>,
        val memberCount: Int,
        val topRanking: List<HomeRankingItem>
    )
}
