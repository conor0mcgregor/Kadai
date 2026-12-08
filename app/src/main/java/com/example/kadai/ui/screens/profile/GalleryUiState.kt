package com.example.kadai.ui.screens.profile

import com.example.kadai.ui.components.ProofGalleryItem

/** Estado común de las galerías (personal, de otro usuario y favoritos). */
data class GalleryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val items: List<ProofGalleryItem> = emptyList()
)
