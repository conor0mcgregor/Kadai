package com.example.kadai.domain.usecase

/**
 * Reglas de puntuación del documento (§5.5) y del cierre de un reto (§11.2).
 *
 * El cálculo oficial lo hace el backend (Cloud Functions, `functions/scoring.py`) para
 * que un cliente no pueda manipular sus puntos. Esta versión en Kotlin es la misma
 * especificación: se usa para explicar los puntos en la app y se cubre con tests.
 */

const val COMPLETION_POINTS = 100
const val POSITION_POINTS_STEP = 10
const val MAX_SPEED_POINTS = 100

private const val MINUTE_MS = 60_000L

/** `P_posicion = 10 × (N − R)`, nunca negativo. [position] empieza en 1. */
fun positionPoints(activeMembers: Int, position: Int): Int {
    require(position >= 1) { "La posición empieza en 1" }
    return (POSITION_POINTS_STEP * (activeMembers - position)).coerceAtLeast(0)
}

/** `P_tiempo = max(100 − minutos, 0)` con minutos completos redondeados hacia abajo. */
fun speedPoints(publishedAt: Long, deliveredAt: Long): Int {
    val minutes = ((deliveredAt - publishedAt).coerceAtLeast(0L)) / MINUTE_MS
    return (MAX_SPEED_POINTS - minutes).coerceAtLeast(0L).toInt()
}

/** Entrega de un miembro tal y como llega al cierre del reto en un grupo. */
data class ClosingProof(
    val proofId: String,
    val userId: String,
    val deliveredAt: Long,
    val positiveVotes: Int,
    val negativeVotes: Int
)

/** Resultado de una entrega en un grupo, con el desglose de puntos. */
data class ProofResult(
    val proofId: String,
    val userId: String,
    val isValid: Boolean,
    val position: Int?,
    val completionPoints: Int,
    val positionPoints: Int,
    val speedPoints: Int
) {
    val totalPoints: Int get() = completionPoints + positionPoints + speedPoints
}

/**
 * Calcula el resultado de todas las entregas de un grupo al cerrar un reto.
 *
 * - Valida cada prueba con la regla del 50 % (sin votos ⇒ válida).
 * - Ordena solo las válidas por hora de entrega; desempata por identificador (estable).
 * - [activeMembers] son los miembros activos que podían participar (D-01).
 * - Es una función pura: ejecutarla dos veces da el mismo resultado (idempotencia).
 */
fun calculateGroupResults(
    proofs: List<ClosingProof>,
    activeMembers: Int,
    publishedAt: Long
): List<ProofResult> {
    val (valid, rejected) = proofs.partition { isProofValid(it.positiveVotes, it.negativeVotes) }
    val ranked = valid
        .sortedWith(compareBy<ClosingProof> { it.deliveredAt }.thenBy { it.proofId })
        .mapIndexed { index, proof ->
            val position = index + 1
            ProofResult(
                proofId = proof.proofId,
                userId = proof.userId,
                isValid = true,
                position = position,
                completionPoints = COMPLETION_POINTS,
                positionPoints = positionPoints(maxOf(activeMembers, valid.size), position),
                speedPoints = speedPoints(publishedAt, proof.deliveredAt)
            )
        }
    val failed = rejected.map {
        ProofResult(it.proofId, it.userId, false, null, 0, 0, 0)
    }
    return ranked + failed
}
