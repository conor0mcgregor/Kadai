package com.example.kadai.ui.screens.profile

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.base.KadaiViewModelFactory
import com.example.kadai.ui.components.KadaiEmptyState
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.components.ProofGalleryGrid
import com.example.kadai.ui.components.ProofGalleryItem
import com.example.kadai.ui.components.fullWidthItem
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.TextDisabled

/** Galería personal (P-19). */
@Composable
fun MyGalleryRoute(
    onBack: () -> Unit,
    onProofClick: (proofId: String, groupId: String) -> Unit,
    viewModel: MyGalleryViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GalleryScreen(
        state = state,
        emptyTitle = "Aún no has subido pruebas",
        emptyMessage = "Completa el reto de hoy y tu prueba aparecerá aquí.",
        onBack = onBack,
        onItemClick = { onProofClick(it.proofId, it.groupId) },
        onRetry = viewModel::retry
    )
}

/** Galería de otro miembro (P-20). */
@Composable
fun UserGalleryRoute(
    userId: String,
    onBack: () -> Unit,
    onProofClick: (proofId: String, groupId: String) -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: UserGalleryViewModel = viewModel(
        key = "user_gallery_$userId",
        factory = KadaiViewModelFactory(application) { UserGalleryViewModel(it, userId) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    GalleryScreen(
        state = state,
        emptyTitle = "Sin pruebas visibles",
        emptyMessage = "Solo ves las pruebas que comparte en grupos de los que ambos sois miembros.",
        onBack = onBack,
        onItemClick = { onProofClick(it.proofId, it.groupId) },
        onRetry = viewModel::retry
    )
}

/** Favoritos (P-21). */
@Composable
fun FavoritesRoute(
    onBack: () -> Unit,
    onProofClick: (proofId: String, groupId: String) -> Unit,
    viewModel: FavoritesViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GalleryScreen(
        state = state,
        emptyTitle = "No tienes favoritos",
        emptyMessage = "Pulsa el corazón en una prueba de tus amigos para guardarla aquí.",
        onBack = onBack,
        onItemClick = { onProofClick(it.proofId, it.groupId) },
        onRetry = viewModel::retry,
        onRemove = viewModel::remove
    )
}

/** Pantalla de cuadrícula común a las galerías y a favoritos. */
@Composable
fun GalleryScreen(
    state: GalleryUiState,
    emptyTitle: String,
    emptyMessage: String,
    onBack: () -> Unit,
    onItemClick: (ProofGalleryItem) -> Unit,
    onRetry: () -> Unit,
    onRemove: ((ProofGalleryItem) -> Unit)? = null,
    emptyIcon: ImageVector = Icons.Outlined.PhotoLibrary
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = state.title, onBack = onBack)
        when {
            state.isLoading -> KadaiLoadingState()
            state.error != null && state.items.isEmpty() ->
                KadaiErrorState(message = state.error, onRetry = onRetry)
            state.items.isEmpty() -> KadaiEmptyState(
                title = emptyTitle,
                message = emptyMessage,
                icon = emptyIcon
            )
            else -> ProofGalleryGrid(
                items = state.items,
                onItemClick = onItemClick,
                onRemove = onRemove,
                modifier = Modifier.navigationBarsPadding()
            ) {
                if (state.subtitle.isNotBlank()) {
                    fullWidthItem("subtitle") {
                        Text(
                            text = state.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDisabled,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun GalleryScreenPreview() {
    KadaiTheme {
        GalleryScreen(
            state = GalleryUiState(
                isLoading = false,
                title = "Mi galería",
                subtitle = "2 pruebas",
                items = listOf(
                    ProofGalleryItem("p1", "g1", MediaType.PHOTO, "", "Foto con un perro", "12 nov"),
                    ProofGalleryItem("p2", "g1", MediaType.VIDEO, "", "Baila 10 segundos", "11 nov")
                )
            ),
            emptyTitle = "",
            emptyMessage = "",
            onBack = {},
            onItemClick = {},
            onRetry = {}
        )
    }
}
