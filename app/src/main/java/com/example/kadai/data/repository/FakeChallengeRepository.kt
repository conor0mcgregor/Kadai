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

class FakeChallengeRepository : ChallengeRepository {

    private val activeChallengeState = MutableStateFlow<DailyChallenge?>(MockData.activeChallenge)
    private val challengesState = MutableStateFlow(MockData.challenges.toMutableList())

    override fun observeActiveChallenge(): Flow<DailyChallenge?> =
        activeChallengeState.asStateFlow()

    override suspend fun getActiveChallenge(): DailyChallenge? =
        activeChallengeState.value

    override suspend fun getChallenge(challengeId: String): Challenge? =
        challengesState.value.find { it.challengeId == challengeId }

    override suspend fun getDailyChallenge(dailyChallengeId: String): DailyChallenge? =
        activeChallengeState.value?.takeIf { it.dailyChallengeId == dailyChallengeId }
            ?: MockData.challengeHistory.find { it.dailyChallengeId == dailyChallengeId }

    override suspend fun getChallengeHistory(): List<DailyChallenge> =
        (MockData.challengeHistory + closedByDemo).sortedByDescending { it.publishedAt }

    /** Retos cerrados al publicar manualmente uno nuevo en modo demo. */
    private val closedByDemo = mutableListOf<DailyChallenge>()

    override suspend fun publishChallengeNow() {
        val now = System.currentTimeMillis()
        activeChallengeState.value?.let { closedByDemo += it.copy(status = DailyChallengeStatus.CLOSED, closesAt = now) }
        val challenge = challengesState.value.filter { it.status == ChallengeStatus.APPROVED }.randomOrNull()
            ?: error("No hay retos aprobados.")
        activeChallengeState.value = DailyChallenge(
            dailyChallengeId = "daily_$now",
            challengeId = challenge.challengeId,
            publishedAt = now,
            closesAt = now + 24 * 3_600_000L
        )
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
