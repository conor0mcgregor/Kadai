package com.example.kadai.domain.repository

import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.domain.model.DailyChallenge
import kotlinx.coroutines.flow.Flow

interface ChallengeRepository {
    /** Publicación diaria abierta (la publica el backend, nunca el cliente). */
    fun observeActiveChallenge(): Flow<DailyChallenge?>
    suspend fun getActiveChallenge(): DailyChallenge?

    /** Publicación diaria concreta, abierta o cerrada. */
    suspend fun getDailyChallenge(dailyChallengeId: String): DailyChallenge?
    suspend fun getChallenge(challengeId: String): Challenge?

    /** Publicaciones ya cerradas, de la más reciente a la más antigua. */
    suspend fun getChallengeHistory(): List<DailyChallenge>

    /** Envía una propuesta: siempre queda pendiente de revisión (doc §5.9). */
    suspend fun proposeChallenge(challenge: Challenge)

    /** Catálogo completo con propuestas, solo para el administrador de la app. */
    fun observeCatalog(): Flow<List<Challenge>>
    suspend fun updateChallengeStatus(challengeId: String, status: ChallengeStatus)

    /**
     * Publica un reto ahora mismo, cerrando el anterior (solo administradores). Existe
     * para la demostración; en uso normal la publicación es automática.
     */
    suspend fun publishChallengeNow()
}
