package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.usecase.formatShortDate
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import com.example.kadai.ui.components.ProofGalleryItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Galería personal (P-19): todas las pruebas del usuario, de la más reciente a la más antigua. */
class MyGalleryViewModel(application: Application) : KadaiViewModel(application) {

    private val proofRepository = container.proofRepository
    private val titles = ChallengeTitles(container.challengeRepository)

    private val _state = MutableStateFlow(GalleryUiState(title = "Mi galería"))
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            proofRepository.observeProofsByUser(currentUserId)
                .map { proofs ->
                    proofs.map { proof ->
                        ProofGalleryItem(
                            proofId = proof.proofId,
                            groupId = "",
                            mediaType = proof.mediaType,
                            location = proof.displayLocation,
                            title = titles.titleOf(proof.dailyChallengeId),
                            subtitle = formatShortDate(proof.updatedAt)
                        )
                    }
                }
                .catch { failure ->
                    _state.update {
                        it.copy(isLoading = false, error = failure.userMessage("No se pudo cargar tu galería."))
                    }
                }
                .collect { items ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = null,
                            subtitle = (if (items.size == 1) "1 prueba" else "${items.size} pruebas") + " · solo las ven los miembros de tus grupos",
                            items = items
                        )
                    }
                }
        }
    }
}
