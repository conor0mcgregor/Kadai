package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import com.example.kadai.ui.components.ProofGalleryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Galería de otro usuario (P-20). Privacidad (D-09): solo se muestran sus pruebas
 * compartidas en grupos de los que ambos son miembros activos.
 */
class UserGalleryViewModel(
    application: Application,
    private val userId: String
) : KadaiViewModel(application) {

    private val proofRepository = container.proofRepository
    private val groupRepository = container.groupRepository
    private val userRepository = container.userRepository
    private val titles = ChallengeTitles(container.challengeRepository)

    private val _state = MutableStateFlow(GalleryUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            runCatching {
                val user = userRepository.getUser(userId)
                val sharedGroups = groupRepository.observeGroupsForUser(currentUserId).first()
                    .filter { group ->
                        groupRepository.getMembershipsForGroup(group.groupId).any { it.userId == userId }
                    }
                val items = sharedGroups.flatMap { group ->
                    proofRepository.getUserProofsInGroup(userId, group.groupId).map { proof ->
                        ProofGalleryItem(
                            proofId = proof.proofId,
                            groupId = group.groupId,
                            mediaType = proof.mediaType,
                            location = proof.displayLocation,
                            title = titles.titleOf(proof.dailyChallengeId),
                            subtitle = group.name
                        )
                    }
                }.distinctBy { it.proofId }
                GalleryUiState(
                    isLoading = false,
                    title = user?.username ?: "Galería",
                    subtitle = if (sharedGroups.isEmpty()) "No compartís ningún grupo"
                    else "Pruebas en ${sharedGroups.size} grupo(s) en común",
                    items = items
                )
            }.onSuccess { _state.value = it }
                .onFailure { failure ->
                    _state.update {
                        it.copy(isLoading = false, error = failure.userMessage("No se pudo cargar la galería."))
                    }
                }
        }
    }
}
