package com.example.kadai.ui.screens.challenge

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.usecase.proofMediaError
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import com.example.kadai.ui.components.PickedMedia
import com.example.kadai.ui.media.CropRect
import com.example.kadai.ui.media.ProofMediaEditor
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SubmitProofViewModel(application: Application) : KadaiViewModel(application) {

    private val challengeRepository = container.challengeRepository
    private val proofRepository = container.proofRepository
    private val groupRepository = container.groupRepository

    private val editor = ProofMediaEditor(application)

    private val _state = MutableStateFlow(SubmitProofUiState())
    val state = _state.asStateFlow()

    /** Prueba ya enviada que se está sustituyendo; su archivo nunca se borra desde aquí. */
    private var existingLocation: String? = null

    init {
        load()
        viewModelScope.launch { editor.pruneOldCaptures() }
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        load()
    }

    // ---- Captura con la cámara de la app (no se admiten archivos de la galería) ----

    fun openCamera(type: MediaType) {
        val current = _state.value
        if (current.isSubmitting || !current.isOpen) return
        _state.update {
            it.copy(
                captureStage = ProofCaptureStage.CAMERA,
                cameraMediaType = type,
                validationError = null,
                reviewError = null
            )
        }
    }

    fun onCameraModeChange(type: MediaType) {
        _state.update { it.copy(cameraMediaType = type) }
    }

    fun newCaptureFile(type: MediaType): File = editor.newCaptureFile(type)

    fun onCaptured(file: File, type: MediaType) {
        _state.update {
            it.copy(
                captureStage = ProofCaptureStage.REVIEW,
                cameraMediaType = type,
                reviewLocation = editor.toLocation(file),
                reviewError = null
            )
        }
    }

    /** Descarta lo capturado y vuelve a la cámara. */
    fun retake() {
        val current = _state.value
        if (current.isProcessingCapture) return
        editor.discard(current.reviewLocation)
        _state.update {
            it.copy(captureStage = ProofCaptureStage.CAMERA, reviewLocation = null, reviewError = null)
        }
    }

    /** Sale de la cámara o de la revisión sin cambiar la prueba que ya estuviera preparada. */
    fun closeCapture() {
        val current = _state.value
        if (current.isProcessingCapture) return
        editor.discard(current.reviewLocation)
        _state.update {
            it.copy(captureStage = ProofCaptureStage.FORM, reviewLocation = null, reviewError = null)
        }
    }

    suspend fun loadPhotoPreview(location: String): Bitmap = editor.loadPreview(location)

    suspend fun loadVideoDuration(location: String): Long? = editor.durationMs(location)

    fun confirmPhoto(crop: CropRect) =
        finishReview(MediaType.PHOTO) { location -> editor.cropPhoto(location, crop) }

    fun confirmVideo(startMs: Long, endMs: Long, durationMs: Long) =
        finishReview(MediaType.VIDEO) { location -> editor.trimVideo(location, startMs, endMs, durationMs) }

    private fun finishReview(type: MediaType, process: suspend (String) -> String) {
        val current = _state.value
        val captured = current.reviewLocation ?: return
        if (current.isProcessingCapture) return
        _state.update { it.copy(isProcessingCapture = true, reviewError = null) }

        viewModelScope.launch {
            runCatching {
                val output = process(captured)
                val media = PickedMedia(
                    location = output,
                    mediaType = type,
                    displayName = output.substringAfterLast('/'),
                    sizeBytes = editor.sizeOf(output),
                    durationMs = if (type == MediaType.VIDEO) editor.durationMs(output) else null
                )
                val limitError = proofMediaError(media.mediaType, media.sizeBytes, media.durationMs)
                if (limitError != null) {
                    if (output != captured) editor.discard(output)
                    throw IllegalArgumentException(limitError)
                }
                media
            }.onSuccess { media ->
                if (media.location != captured) editor.discard(captured)
                val previous = _state.value.pickedLocation
                if (previous != existingLocation) editor.discard(previous)
                _state.update {
                    it.copy(
                        captureStage = ProofCaptureStage.FORM,
                        reviewLocation = null,
                        isProcessingCapture = false,
                        mediaType = media.mediaType,
                        pickedLocation = media.location,
                        pickedName = media.displayName,
                        validationError = null,
                        submitError = null
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isProcessingCapture = false,
                        reviewError = error.userMessage("No se pudo preparar la prueba.")
                    )
                }
            }
        }
    }

    fun onClearMedia() {
        val previous = _state.value.pickedLocation
        if (previous != existingLocation) editor.discard(previous)
        _state.update { it.copy(pickedLocation = null, pickedName = null) }
    }

    fun submit() {
        val current = _state.value
        if (current.isSubmitting) return
        if (!current.isOpen) {
            _state.update { it.copy(validationError = "El plazo del reto ya se ha cerrado.") }
            return
        }
        if (current.pickedLocation == null) {
            _state.update {
                it.copy(validationError = "Haz una foto o graba un vídeo antes de enviar tu prueba.")
            }
            return
        }

        _state.update { it.copy(isSubmitting = true, submitError = null, validationError = null) }
        viewModelScope.launch {
            runCatching {
                val groupIds = groupRepository.observeGroupsForUser(currentUserId)
                    .first()
                    .map { it.groupId }
                proofRepository.submitProof(
                    userId = currentUserId,
                    dailyChallengeId = current.dailyChallengeId,
                    mediaType = current.mediaType,
                    localLocation = requireNotNull(current.pickedLocation),
                    groupIds = groupIds
                )
            }.onSuccess {
                _state.update { it.copy(isSubmitting = false, submitted = true) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = error.userMessage("No se pudo enviar la prueba.")
                    )
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            runCatching {
                val daily = challengeRepository.getActiveChallenge()
                    ?: error("No hay ningún reto activo ahora mismo.")
                val challenge = challengeRepository.getChallenge(daily.challengeId)
                val existing = findMyProof()
                existingLocation = existing?.displayLocation
                SubmitProofUiState(
                    isLoading = false,
                    dailyChallengeId = daily.dailyChallengeId,
                    challengeTitle = challenge?.title ?: "Reto del día",
                    isOpen = daily.status == DailyChallengeStatus.OPEN &&
                        daily.closesAt > System.currentTimeMillis(),
                    mediaType = existing?.mediaType ?: MediaType.PHOTO,
                    pickedLocation = existing?.displayLocation,
                    pickedName = existing?.storagePath?.substringAfterLast('/'),
                    isReplacing = existing != null
                )
            }.onSuccess { _state.value = it }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            loadError = error.userMessage("No se pudo preparar la entrega.")
                        )
                    }
                }
        }
    }

    private suspend fun findMyProof(): Proof? {
        val daily = challengeRepository.getActiveChallenge() ?: return null
        return proofRepository.observeMyProof(currentUserId, daily.dailyChallengeId).first()
    }
}
