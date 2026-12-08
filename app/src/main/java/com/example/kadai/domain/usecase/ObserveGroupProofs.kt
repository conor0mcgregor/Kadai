package com.example.kadai.domain.usecase

import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.repository.ProofRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Combina las pruebas de varios grupos para una publicación diaria.
 * Devuelve un mapa `groupId → pruebas`; con una lista vacía emite un mapa vacío.
 */
fun ProofRepository.observeProofsInGroups(
    groupIds: List<String>,
    dailyChallengeId: String
): Flow<Map<String, List<Proof>>> {
    if (groupIds.isEmpty()) return flowOf(emptyMap())
    val flows = groupIds.distinct().map { groupId ->
        observeGroupProofs(groupId, dailyChallengeId).map { proofs -> groupId to proofs }
    }
    return combine(flows) { pairs -> pairs.toMap() }
}
