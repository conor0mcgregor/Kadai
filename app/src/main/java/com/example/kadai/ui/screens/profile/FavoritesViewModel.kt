package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import com.example.kadai.ui.components.ProofGalleryItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Favoritos (P-21, RF-25): pruebas de otros usuarios guardadas. */
class FavoritesViewModel(application: Application) : KadaiViewModel(application) {

    private val proofRepository = container.proofRepository
    private val userRepository = container.userRepository
    private val titles = ChallengeTitles(container.challengeRepository)

    private val _state = MutableStateFlow(GalleryUiState(title = "Favoritos"))
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    fun remove(item: ProofGalleryItem) {
        viewModelScope.launch {
            runCatching { proofRepository.toggleFavorite(currentUserId, item.proofId, item.groupId) }
                .onFailure { failure ->
                    _state.update { it.copy(error = failure.userMessage("No se pudo quitar de favoritos.")) }
                }
        }
    }

    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            combine(
                proofRepository.observeFavorites(currentUserId),
                container.groupRepository.observeGroupsForUser(currentUserId)
            ) { favorites, groups ->
                val activeIds = groups.map { it.groupId }.toSet()
                favorites.mapNotNull { favorite ->
                    if (favorite.groupId !in activeIds) return@mapNotNull null
                    val proof = proofRepository.getProof(favorite.proofId, favorite.groupId)
                        ?: return@mapNotNull null
                    val author = userRepository.getUser(proof.userId)?.username ?: "Miembro"
                    ProofGalleryItem(
                        proofId = proof.proofId,
                        groupId = favorite.groupId,
                        mediaType = proof.mediaType,
                        location = proof.displayLocation,
                        title = titles.titleOf(proof.dailyChallengeId),
                        subtitle = author
                    )
                }
            }
                .catch { failure ->
                    _state.update {
                        it.copy(isLoading = false, error = failure.userMessage("No se pudieron cargar tus favoritos."))
                    }
                }
                .collect { items ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = null,
                            subtitle = if (items.size == 1) "1 prueba guardada" else "${items.size} pruebas guardadas",
                            items = items
                        )
                    }
                }
        }
    }
}
