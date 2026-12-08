package com.example.kadai.domain.model

/**
 * Prueba entregada por un usuario para una publicación diaria.
 *
 * - [storagePath]: ruta del archivo en el almacenamiento remoto (o URI local mientras
 *   se trabaja sin backend).
 * - [mediaUrl]: URL descargable del archivo. Vacía si todavía no existe.
 * - [submittedAt]/[updatedAt]: marcas temporales del servidor en milisegundos. La
 *   posición en el ranking usa [updatedAt] (última entrega antes del cierre, D-02).
 */
data class Proof(
    val proofId: String,
    val dailyChallengeId: String,
    val userId: String,
    val mediaType: MediaType,
    val storagePath: String,
    val submittedAt: Long,
    val updatedAt: Long,
    val mediaUrl: String = ""
) {
    /** Ubicación que la UI debe usar para mostrar el contenido. */
    val displayLocation: String get() = mediaUrl.ifBlank { storagePath }
}

enum class MediaType { PHOTO, VIDEO }
