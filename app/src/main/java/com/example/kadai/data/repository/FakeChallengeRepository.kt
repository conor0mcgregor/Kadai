package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.repository.ChallengeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class FakeChallengeRepository(
    private val groups: FakeGroupRepository,
    private val proofs: FakeProofRepository,
    private val ranking: FakeRankingRepository,
    private val users: FakeUserRepository,
    private val notifications: FakeNotificationRepository
) : ChallengeRepository {

    private val activeChallengeState = MutableStateFlow<DailyChallenge?>(MockData.activeChallenge)
    private val challengesState = MutableStateFlow(MockData.challenges.toMutableList())

    private val history = MockData.challengeHistory.toMutableList()

    init {
        history.forEach { daily ->
            val scores = MockData.groups.flatMap { group ->
                val ids = MockData.memberships.filter { it.groupId == group.groupId }.map { it.userId }.toSet()
                proofs.closeForGroup(daily, group.groupId, ids)
            }
            ranking.recordResults(daily.dailyChallengeId, scores)
        }
    }

    override fun observeActiveChallenge(): Flow<DailyChallenge?> =
        activeChallengeState.asStateFlow()

    override suspend fun getActiveChallenge(): DailyChallenge? =
        activeChallengeState.value

    override suspend fun getChallenge(challengeId: String): Challenge? =
        challengesState.value.find { it.challengeId == challengeId }

    override suspend fun getDailyChallenge(dailyChallengeId: String): DailyChallenge? =
        activeChallengeState.value?.takeIf { it.dailyChallengeId == dailyChallengeId }
            ?: history.find { it.dailyChallengeId == dailyChallengeId }

    override suspend fun getChallengeHistory(): List<DailyChallenge> = history.toList()

    override suspend fun publishChallengeNow() {
        val previous = activeChallengeState.value
        val approved = challengesState.value.filter { it.status == ChallengeStatus.APPROVED }
        val challenge = approved.filterNot { it.challengeId == previous?.challengeId }.randomOrNull()
            ?: approved.singleOrNull() ?: error("No hay retos aprobados.")
        val now = maxOf(System.currentTimeMillis(), (previous?.publishedAt ?: 0L) + 1)
        if (previous != null) {
            val closed = previous.copy(status = DailyChallengeStatus.CLOSED, closesAt = now)
            val scores = groups.activeGroups().flatMap { group ->
                val ids = groups.getMembershipsForGroup(group.groupId).map { it.userId }.toSet()
                proofs.closeForGroup(closed, group.groupId, ids)
            }
            ranking.recordResults(closed.dailyChallengeId, scores)
            history.add(0, closed)
            val participants = scores.filter { it.completionPoints > 0 }.map { it.userId }.toSet()
            users.finishDay(participants)
        }
        val next = DailyChallenge("daily_$now", challenge.challengeId, now, now + 24 * 3_600_000L)
        proofs.openChallenge(next.dailyChallengeId)
        activeChallengeState.value = next
        notifications.announce(next, challenge.title, users.userIds())
    }

    override fun observeCatalog(): Flow<List<Challenge>> =
        challengesState.map { list -> list.sortedByDescending { it.createdAt } }

    override suspend fun updateChallengeStatus(challengeId: String, status: ChallengeStatus) {
        challengesState.value = challengesState.value
            .map { if (it.challengeId == challengeId) it.copy(status = status) else it }
            .toMutableList()
    }

    override suspend fun proposeChallenge(challenge: Challenge) {
        challengesState.value = (challengesState.value + challenge).toMutableList()
    }
}
