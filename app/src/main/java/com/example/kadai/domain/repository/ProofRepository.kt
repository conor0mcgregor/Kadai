package com.example.kadai.domain.repository

import com.example.kadai.domain.model.Favorite
import com.example.kadai.domain.model.GroupValidation
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.Reaction
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.Vote
import kotlinx.coroutines.flow.Flow

/**
 * Pruebas, votos, reacciones y favoritos.
 *
 * La prueba es única por usuario y reto, pero se comparte con cada grupo del autor y
 * se valora de forma independiente en cada uno (doc §5.2). Por privacidad, las pruebas
 * de otros usuarios solo se leen a través de un grupo compartido.
 */
interface ProofRepository {
    /** Prueba propia del usuario para una publicación diaria. */
    fun observeMyProof(userId: String, dailyChallengeId: String): Flow<Proof?>

    /** Pruebas de los miembros de un grupo para una publicación diaria. */
    fun observeGroupProofs(groupId: String, dailyChallengeId: String): Flow<List<Proof>>

    /** Todas las pruebas del propio usuario (galería personal). */
    fun observeProofsByUser(userId: String): Flow<List<Proof>>

    /** Pruebas de un usuario visibles dentro de un grupo compartido. */
    suspend fun getUserProofsInGroup(userId: String, groupId: String): List<Proof>

    /** Lee una prueba desde un grupo; sin grupo solo funciona para las propias. */
    suspend fun getProof(proofId: String, groupId: String?): Proof?

    /**
     * Entrega o sustituye la prueba del usuario. La hora oficial la fija el servidor y
     * la prueba se comparte con [groupIds]. [localLocation] es la URI elegida en el
     * dispositivo; la implementación sube el archivo.
     */
    suspend fun submitProof(
        userId: String,
        dailyChallengeId: String,
        mediaType: MediaType,
        localLocation: String,
        groupIds: List<String>
    ): Proof

    fun observeVotesForGroup(groupId: String): Flow<List<Vote>>
    fun observeVotesForProof(proofId: String, groupId: String): Flow<List<Vote>>
    /** Un voto vigente por usuario, prueba y grupo; votar de nuevo lo sustituye. */
    suspend fun castVote(vote: Vote)

    fun observeReactionsForProof(proofId: String, groupId: String): Flow<List<Reaction>>
    suspend fun toggleReaction(userId: String, proofId: String, groupId: String, type: ReactionType)

    fun observeFavorites(userId: String): Flow<List<Favorite>>
    fun observeFavoriteProofIds(userId: String): Flow<Set<String>>
    suspend fun toggleFavorite(userId: String, proofId: String, groupId: String)

    /** Resultado calculado por el backend al cerrar el reto. */
    suspend fun getValidationForGroup(proofId: String, groupId: String): GroupValidation?
}
