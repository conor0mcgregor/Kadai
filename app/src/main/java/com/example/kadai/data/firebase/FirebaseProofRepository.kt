package com.example.kadai.data.firebase

import com.example.kadai.domain.model.Favorite
import com.example.kadai.domain.model.GroupValidation
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.Reaction
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.ValidationStatus
import com.example.kadai.domain.model.Vote
import com.example.kadai.domain.repository.ProofRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Pruebas, votos, reacciones y favoritos.
 *
 * Privacidad (D-09): la prueba canónica `proofs/{dailyId}_{uid}` solo la lee su autor.
 * Al entregarla se replica, en el mismo lote, en `groups/{groupId}/proofs/{proofId}` de
 * cada grupo activo del autor; los miembros de un grupo solo leen esa copia. Las reglas
 * exigen que la copia sea idéntica a la canónica y que el reto siga abierto.
 *
 * Los votos (`groups/{g}/votes/{proofId}_{uid}`) y reacciones
 * (`groups/{g}/proofs/{p}/reactions/{uid}_{TIPO}`) son por grupo, porque cada grupo
 * valida y reacciona de forma independiente (doc §5.2).
 */
class FirebaseProofRepository(
    private val firestore: FirebaseFirestore,
    private val media: FirebaseMediaStorage
) : ProofRepository {

    private val canonical get() = firestore.collection(Fs.PROOFS)
    private fun group(groupId: String) = firestore.collection(Fs.GROUPS).document(groupId)
    private fun groupProofs(groupId: String) = group(groupId).collection(Fs.PROOFS)
    private fun votes(groupId: String) = group(groupId).collection(Fs.VOTES)
    private fun reactions(groupId: String, proofId: String) =
        groupProofs(groupId).document(proofId).collection(Fs.REACTIONS)
    private fun favorites(userId: String) =
        firestore.collection(Fs.USERS).document(userId).collection(Fs.FAVORITES)

    override fun observeMyProof(userId: String, dailyChallengeId: String): Flow<Proof?> =
        canonical.document(Fs.proofId(dailyChallengeId, userId)).snapshotFlow().map { it.toProof() }

    override fun observeGroupProofs(groupId: String, dailyChallengeId: String): Flow<List<Proof>> =
        groupProofs(groupId).whereEqualTo("dailyChallengeId", dailyChallengeId).snapshotFlow()
            .map { snapshot -> snapshot.documents.mapNotNull { it.toProof() } }

    override fun observeProofsByUser(userId: String): Flow<List<Proof>> =
        canonical.whereEqualTo("userId", userId).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { it.toProof() }.sortedByDescending { it.updatedAt }
        }

    override suspend fun getUserProofsInGroup(userId: String, groupId: String): List<Proof> =
        groupProofs(groupId).whereEqualTo("userId", userId).get().await()
            .documents.mapNotNull { it.toProof() }
            .sortedByDescending { it.updatedAt }

    override suspend fun getProof(proofId: String, groupId: String?): Proof? {
        val reference = if (groupId.isNullOrBlank()) canonical.document(proofId)
        else groupProofs(groupId).document(proofId)
        return try {
            reference.get().await().toProof()
        } catch (error: Exception) {
            // Sin permiso equivale a "no visible" (p. ej. ya no se comparte el grupo).
            if (error.isPermissionDenied()) null else throw error
        }
    }

    override suspend fun submitProof(
        userId: String,
        dailyChallengeId: String,
        mediaType: MediaType,
        localLocation: String,
        groupIds: List<String>
    ): Proof {
        val proofId = Fs.proofId(dailyChallengeId, userId)
        val previous = canonical.document(proofId).get().await()
        val uploaded = media.uploadProof(dailyChallengeId, userId, mediaType, localLocation)

        val data = mapOf(
            "dailyChallengeId" to dailyChallengeId,
            "userId" to userId,
            "mediaType" to mediaType.name,
            "storagePath" to uploaded.storagePath,
            "mediaUrl" to uploaded.downloadUrl,
            // La primera entrega fija submittedAt; las sustituciones solo cambian updatedAt,
            // que es la hora que cuenta para la posición (D-02).
            "submittedAt" to (previous.getTimestamp("submittedAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            firestore.batch().apply {
                set(canonical.document(proofId), data)
                groupIds.distinct().forEach { groupId -> set(groupProofs(groupId).document(proofId), data) }
            }.commit().await()
        } catch (error: Exception) {
            media.deleteQuietly(uploaded.storagePath)
            throw error
        }
        previous.getString("storagePath")?.takeIf { it != uploaded.storagePath }?.let { media.deleteQuietly(it) }

        val now = System.currentTimeMillis()
        return Proof(
            proofId = proofId,
            dailyChallengeId = dailyChallengeId,
            userId = userId,
            mediaType = mediaType,
            storagePath = uploaded.storagePath,
            submittedAt = previous.millis("submittedAt") ?: now,
            updatedAt = now,
            mediaUrl = uploaded.downloadUrl
        )
    }

    override fun observeVotesForGroup(groupId: String): Flow<List<Vote>> =
        votes(groupId).snapshotFlow().map { snapshot -> snapshot.documents.mapNotNull { it.toVote(groupId) } }

    override fun observeVotesForProof(proofId: String, groupId: String): Flow<List<Vote>> =
        votes(groupId).whereEqualTo("proofId", proofId).snapshotFlow()
            .map { snapshot -> snapshot.documents.mapNotNull { it.toVote(groupId) } }

    override suspend fun castVote(vote: Vote) {
        val reference = votes(vote.groupId).document("${vote.proofId}_${vote.userId}")
        val existing = reference.get().await()
        reference.set(
            mapOf(
                "proofId" to vote.proofId,
                "userId" to vote.userId,
                "isPositive" to vote.isPositive,
                "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override fun observeReactionsForProof(proofId: String, groupId: String): Flow<List<Reaction>> =
        reactions(groupId, proofId).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                if (!doc.exists()) return@mapNotNull null
                Reaction(
                    reactionId = doc.id,
                    proofId = proofId,
                    userId = doc.getString("userId").orEmpty(),
                    type = doc.getString("type").toEnum(ReactionType.FIRE),
                    createdAt = doc.millis("createdAt") ?: 0L
                )
            }
        }

    override suspend fun toggleReaction(userId: String, proofId: String, groupId: String, type: ReactionType) {
        val reference = reactions(groupId, proofId).document("${userId}_${type.name}")
        if (reference.get().await().exists()) {
            reference.delete().await()
        } else {
            reference.set(
                mapOf(
                    "userId" to userId,
                    "type" to type.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override fun observeFavorites(userId: String): Flow<List<Favorite>> =
        favorites(userId).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                if (!doc.exists()) return@mapNotNull null
                Favorite(
                    userId = userId,
                    proofId = doc.id,
                    savedAt = doc.millis("savedAt") ?: 0L,
                    groupId = doc.getString("groupId").orEmpty()
                )
            }.sortedByDescending { it.savedAt }
        }

    override fun observeFavoriteProofIds(userId: String): Flow<Set<String>> =
        observeFavorites(userId).map { list -> list.map { it.proofId }.toSet() }

    override suspend fun toggleFavorite(userId: String, proofId: String, groupId: String) {
        val reference = favorites(userId).document(proofId)
        if (reference.get().await().exists()) {
            reference.delete().await()
        } else {
            reference.set(mapOf("groupId" to groupId, "savedAt" to FieldValue.serverTimestamp())).await()
        }
    }

    override suspend fun getValidationForGroup(proofId: String, groupId: String): GroupValidation? {
        val doc = group(groupId).collection(Fs.VALIDATIONS).document(proofId).get().await()
        if (!doc.exists()) return null
        return GroupValidation(
            proofId = proofId,
            groupId = groupId,
            status = doc.getString("status").toEnum(ValidationStatus.CLOSED),
            positiveVotes = doc.getLong("positiveVotes")?.toInt() ?: 0,
            negativeVotes = doc.getLong("negativeVotes")?.toInt() ?: 0,
            isValid = doc.getBoolean("isValid") ?: false,
            closedAt = doc.millis("closedAt")
        )
    }

    private fun DocumentSnapshot.toProof(): Proof? {
        if (!exists()) return null
        return Proof(
            proofId = id,
            dailyChallengeId = getString("dailyChallengeId").orEmpty(),
            userId = getString("userId").orEmpty(),
            mediaType = getString("mediaType").toEnum(MediaType.PHOTO),
            storagePath = getString("storagePath").orEmpty(),
            submittedAt = millis("submittedAt") ?: 0L,
            updatedAt = millis("updatedAt") ?: 0L,
            mediaUrl = getString("mediaUrl").orEmpty()
        )
    }

    private fun DocumentSnapshot.toVote(groupId: String): Vote? {
        if (!exists()) return null
        return Vote(
            voteId = id,
            proofId = getString("proofId").orEmpty(),
            groupId = groupId,
            userId = getString("userId").orEmpty(),
            isPositive = getBoolean("isPositive") ?: false,
            createdAt = millis("createdAt") ?: 0L,
            updatedAt = millis("updatedAt") ?: 0L
        )
    }
}
