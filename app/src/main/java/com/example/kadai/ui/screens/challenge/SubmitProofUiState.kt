package com.example.kadai.ui.screens.challenge

import com.example.kadai.domain.model.MediaType

/** Paso de la entrega: formulario, cámara de la app o revisión de lo capturado. */
enum class ProofCaptureStage { FORM, CAMERA, REVIEW }

data class SubmitProofUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val dailyChallengeId: String = "",
    val challengeTitle: String = "",
    val isOpen: Boolean = false,
    /** Tipo de la prueba lista para enviar ([pickedLocation]). */
    val mediaType: MediaType = MediaType.PHOTO,
    val pickedLocation: String? = null,
    val pickedName: String? = null,
    val isReplacing: Boolean = false,
    val validationError: String? = null,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val submitted: Boolean = false,
    val captureStage: ProofCaptureStage = ProofCaptureStage.FORM,
    /** Modo de la cámara; no cambia la prueba ya preparada hasta confirmar una nueva. */
    val cameraMediaType: MediaType = MediaType.PHOTO,
    /** Captura pendiente de revisar (archivo local de la caché de la app). */
    val reviewLocation: String? = null,
    val isProcessingCapture: Boolean = false,
    val reviewError: String? = null
)
