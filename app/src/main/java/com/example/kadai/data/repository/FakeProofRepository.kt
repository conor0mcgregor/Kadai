package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.Favorite
import com.example.kadai.domain.model.GroupValidation
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.Reaction
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.Score
import com.example.kadai.domain.model.ValidationStatus
import com.example.kadai.domain.model.Vote
import com.example.kadai.domain.usecase.ClosingProof
import com.example.kadai.domain.usecase.calculateGroupResults
import com.example.kadai.domain.repository.ProofRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Conserva los grupos de cada entrega, igual que las copias de Firestore. */
class FakeProofRepository : ProofRepository {
    private val proofsState = MutableStateFlow(MockData.proofs)
    private val votesState = MutableStateFlow(MockData.votes)
    private val sharedWith = MockData.proofs.associate { proof ->
        proof.proofId to MockData.memberships.filter { it.userId == proof.userId }.map { it.groupId }
    }.toMutableMap()
    private val validations = mutableMapOf<Pair<String, String>, GroupValidation>()
    private var openDailyId = MockData.activeChallenge.dailyChallengeId

    private fun Proof.isSharedWith(groupId: String) = groupId in sharedWith[proofId].orEmpty()

    /** Reacciones indexadas por grupo, porque cada grupo reacciona por separado. */
    private val reactionsState = MutableStateFlow(
        MockData.reactions.map { "group_pandilla" to it }
    )
    private val favoritesState = MutableStateFlow(MockData.favorites)

    override fun observeMyProof(userId: String, dailyChallengeId: String): Flow<Proof?> =
        proofsState.map { list ->
            list.firstOrNull { it.userId == userId && it.dailyChallengeId == dailyChallengeId }
        }

    override fun observeGroupProofs(groupId: String, dailyChallengeId: String): Flow<List<Proof>> =
        proofsState.map { list ->
            list.filter { it.dailyChallengeId == dailyChallengeId && it.isSharedWith(groupId) }
        }

    override fun observeProofsByUser(userId: String): Flow<List<Proof>> =
        proofsState.map { list ->
            list.filter { it.userId == userId }.sortedByDescending { it.updatedAt }
        }

    override suspend fun getUserProofsInGroup(userId: String, groupId: String): List<Proof> {
        return proofsState.value.filter { it.userId == userId && it.isSharedWith(groupId) }.sortedByDescending { it.updatedAt }
    }

    override suspend fun getProof(proofId: String, groupId: String?): Proof? {
        val proof = proofsState.value.find { it.proofId == proofId } ?: return null
        if (groupId.isNullOrBlank()) return proof
        return proof.takeIf { it.isSharedWith(groupId) }
    }

    override suspend fun submitProof(
        userId: String,
        dailyChallengeId: String,
        mediaType: MediaType,
        localLocation: String,
        groupIds: List<String>
    ): Proof {
        require(dailyChallengeId == openDailyId) { "El reto ya se ha cerrado." }
        val now = System.currentTimeMillis()
        val proofId = "${dailyChallengeId}_$userId"
        val existing = proofsState.value.find {
            it.userId == userId && it.dailyChallengeId == dailyChallengeId
        }
        val proof = Proof(
            proofId = existing?.proofId ?: proofId,
            dailyChallengeId = dailyChallengeId,
            userId = userId,
            mediaType = mediaType,
            storagePath = localLocation,
            submittedAt = existing?.submittedAt ?: now,
            updatedAt = now,
            mediaUrl = localLocation
        )
        sharedWith[proof.proofId] = groupIds.toList()
        proofsState.value = proofsState.value.filterNot { it.proofId == proof.proofId } + proof
        return proof
    }

    override fun observeVotesForGroup(groupId: String): Flow<List<Vote>> =
        votesState.map { list -> list.filter { it.groupId == groupId } }

    override fun observeVotesForProof(proofId: String, groupId: String): Flow<List<Vote>> =
        votesState.map { list -> list.filter { it.proofId == proofId && it.groupId == groupId } }

    override suspend fun castVote(vote: Vote) {
        val proof = proofsState.value.find { it.proofId == vote.proofId }
            ?: error("No se encontró la prueba.")
        require(proof.dailyChallengeId == openDailyId) { "La votación ya se ha cerrado." }
        require(proof.userId != vote.userId) { "No puedes votar tu propia prueba." }
        require(proof.isSharedWith(vote.groupId)) { "La prueba no está en este grupo." }
        votesState.value = votesState.value.filterNot {
            it.proofId == vote.proofId && it.groupId == vote.groupId && it.userId == vote.userId
        } + vote
    }

    override fun observeReactionsForProof(proofId: String, groupId: String): Flow<List<Reaction>> =
        reactionsState.map { list ->
            list.filter { (group, reaction) -> group == groupId && reaction.proofId == proofId }
                .map { it.second }
        }

    override suspend fun toggleReaction(
        userId: String,
        proofId: String,
        groupId: String,
        type: ReactionType
    ) {
        val current = reactionsState.value
        val existing = current.firstOrNull { (group, reaction) ->
            group == groupId && reaction.userId == userId &&
                reaction.proofId == proofId && reaction.type == type
        }
        reactionsState.value = if (existing != null) {
            current - existing
        } else {
            current + (groupId to Reaction(
                reactionId = "${userId}_${type.name}",
                proofId = proofId,
                userId = userId,
                type = type,
                createdAt = System.currentTimeMillis()
            ))
        }
    }

    override fun observeFavorites(userId: String): Flow<List<Favorite>> =
        favoritesState.map { list ->
            list.filter { it.userId == userId }.sortedByDescending { it.savedAt }
        }

    override fun observeFavoriteProofIds(userId: String): Flow<Set<String>> =
        observeFavorites(userId).map { list -> list.map { it.proofId }.toSet() }

    override suspend fun toggleFavorite(userId: String, proofId: String, groupId: String) {
        val current = favoritesState.value
        val existing = current.firstOrNull { it.userId == userId && it.proofId == proofId }
        favoritesState.value = if (existing != null) {
            current - existing
        } else {
            current + Favorite(userId, proofId, System.currentTimeMillis(), groupId)
        }
    }

    override suspend fun getValidationForGroup(proofId: String, groupId: String): GroupValidation? =
        validations[proofId to groupId]

    internal fun openChallenge(id: String) {
        openDailyId = id
    }

    internal fun closeForGroup(daily: DailyChallenge, groupId: String, members: Set<String>): List<Score> {
        val votes = votesState.value.filter { it.groupId == groupId }.groupBy { it.proofId }
        val submissions = proofsState.value.filter {
            it.dailyChallengeId == daily.dailyChallengeId && it.userId in members && it.isSharedWith(groupId)
        }.map { proof ->
            val received = votes[proof.proofId].orEmpty()
            val positive = received.count { it.isPositive }
            ClosingProof(proof.proofId, proof.userId, proof.updatedAt, positive, received.size - positive)
        }
        val results = calculateGroupResults(submissions, members.size, daily.publishedAt)
        val byId = submissions.associateBy { it.proofId }
        return results.map { result ->
            val proof = byId.getValue(result.proofId)
            validations[proof.proofId to groupId] = GroupValidation(
                proof.proofId, groupId, ValidationStatus.CLOSED, proof.positiveVotes,
                proof.negativeVotes, result.isValid, daily.closesAt
            )
            Score(
                groupId, result.userId, daily.dailyChallengeId, result.completionPoints,
                result.positionPoints, result.speedPoints, result.totalPoints, daily.closesAt
            )
        }
    }
}
