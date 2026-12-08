package com.example.kadai.domain.usecase

import com.example.kadai.domain.model.MediaType

/**
 * Reglas de validación comunitaria de una prueba (documento §5.4).
 *
 * Una prueba es válida si al menos el 50 % de los votos emitidos son positivos.
 * Si no se ha emitido ningún voto, se considera válida automáticamente.
 */
const val APPROVAL_THRESHOLD = 0.5

fun isProofValid(positiveVotes: Int, negativeVotes: Int): Boolean {
    val positive = positiveVotes.coerceAtLeast(0)
    val negative = negativeVotes.coerceAtLeast(0)
    val emitted = positive + negative
    if (emitted == 0) return true
    return positive.toDouble() / emitted >= APPROVAL_THRESHOLD
}

/** Porcentaje entero de votos positivos sobre los emitidos, o `null` si no hay votos. */
fun approvalPercentage(positiveVotes: Int, negativeVotes: Int): Int? {
    val positive = positiveVotes.coerceAtLeast(0)
    val negative = negativeVotes.coerceAtLeast(0)
    val emitted = positive + negative
    if (emitted == 0) return null
    return (positive * 100) / emitted
}

/** Límites de los archivos de prueba (decisión D-08). */
const val MAX_PHOTO_BYTES = 10L * 1024 * 1024
const val MAX_VIDEO_BYTES = 50L * 1024 * 1024
const val MAX_VIDEO_DURATION_MS = 30_000L

/**
 * Comprueba que el archivo elegido respeta los límites de D-08. Devuelve el motivo del
 * rechazo o `null` si es válido. Un tamaño o duración desconocidos (`null`) no bloquean:
 * Storage vuelve a aplicar el límite de tamaño en sus reglas.
 */
fun proofMediaError(
    mediaType: MediaType,
    sizeBytes: Long?,
    durationMs: Long?
): String? = when (mediaType) {
    MediaType.PHOTO ->
        if (sizeBytes != null && sizeBytes > MAX_PHOTO_BYTES) "La foto supera el máximo de 10 MB." else null
    MediaType.VIDEO -> when {
        sizeBytes != null && sizeBytes > MAX_VIDEO_BYTES -> "El vídeo supera el máximo de 50 MB."
        durationMs != null && durationMs > MAX_VIDEO_DURATION_MS -> "El vídeo no puede durar más de 30 segundos."
        else -> null
    }
}
