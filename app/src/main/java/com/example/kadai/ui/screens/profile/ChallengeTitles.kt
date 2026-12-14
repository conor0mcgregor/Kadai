package com.example.kadai.ui.screens.profile

import com.example.kadai.domain.repository.ChallengeRepository

/**
 * Resuelve y memoriza el título del reto de cada publicación diaria, para no repetir
 * lecturas al construir galerías con muchas pruebas del mismo reto.
 */
class ChallengeTitles(private val challengeRepository: ChallengeRepository) {
    private val cache = mutableMapOf<String, String>()

    suspend fun titleOf(dailyChallengeId: String): String = cache.getOrPut(dailyChallengeId) {
        val daily = challengeRepository.getDailyChallenge(dailyChallengeId)
        daily?.let { challengeRepository.getChallenge(it.challengeId)?.title } ?: "Reto del día"
    }
}
