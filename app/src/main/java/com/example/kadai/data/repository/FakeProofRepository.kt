package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Favorite
import com.example.kadai.domain.model.GroupValidation
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.Reaction
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.Vote
import com.example.kadai.domain.repository.ProofRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Pruebas en memoria. Una prueba se considera compartida con un grupo cuando su autor
 * es miembro activo de él (en Firebase se replica explícitamente al entregarla).
 */
class FakeProofRepository(
    private val memberIdsOf: suspend (groupId: String) -> Set<String> = { groupId ->
        MockData.memberships
            .filter { it.groupId == groupId && it.status == MembershipStatus.ACTIVE }
            .map { it.userId }
            .toSet()
    }
) : ProofRepository {

    private val proofsState = MutableStateFlow(MockData.proofs)
    private val votesState = MutableStateFlow(MockData.votes)
    private val validationsState = MutableStateFlow(MockData.groupValidations)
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
            val members = memberIdsOf(groupId)
            list.filter { it.dailyChallengeId == dailyChallengeId && it.userId in members }
        }

    override fun observeProofsByUser(userId: String): Flow<List<Proof>> =
        proofsState.map { list ->
            list.filter { it.userId == userId }.sortedByDescending { it.updatedAt }
        }

    override suspend fun getUserProofsInGroup(userId: String, groupId: String): List<Proof> {
        if (userId !in memberIdsOf(groupId)) return emptyList()
        return proofsState.value.filter { it.userId == userId }.sortedByDescending { it.updatedAt }
    }

    override suspend fun getProof(proofId: String, groupId: String?): Proof? {
        val proof = proofsState.value.find { it.proofId == proofId } ?: return null
        if (groupId.isNullOrBlank()) return proof
        return proof.takeIf { it.userId in memberIdsOf(groupId) }
    }

    override suspend fun submitProof(
        userId: String,
        dailyChallengeId: String,
        mediaType: MediaType,
        localLocation: String,
        groupIds: List<String>
    ): Proof {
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
        proofsState.value = proofsState.value.filterNot { it.proofId == proof.proofId } + proof
        return proof
    }

    override fun observeVotesForGroup(groupId: String): Flow<List<Vote>> =
        votesState.map { list -> list.filter { it.groupId == groupId } }

    override fun observeVotesForProof(proofId: String, groupId: String): Flow<List<Vote>> =
        votesState.map { list -> list.filter { it.proofId == proofId && it.groupId == groupId } }

    override suspend fun castVote(vote: Vote) {
        val proof = proofsState.value.find { it.proofId == vote.proofId }
        require(proof?.userId != vote.userId) { "No puedes votar tu propia prueba." }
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
        validationsState.value.find { it.proofId == proofId && it.groupId == groupId }
}
