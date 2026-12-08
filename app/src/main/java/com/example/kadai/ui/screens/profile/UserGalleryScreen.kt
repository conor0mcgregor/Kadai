package com.example.kadai.ui.screens.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Proof
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun UserGalleryScreen(
    username: String,
    proofs: List<Proof>,
    onProofClick: (Proof) -> Unit = {}
) {
    MyGalleryScreen(proofs, title = "Galerie von $username", onProofClick = onProofClick)
}

@Preview(showBackground = true)
@Composable
private fun UserGalleryScreenPreview() {
    KadaiTheme {
        UserGalleryScreen(
            username = "Sara",
            proofs = MockData.proofs.filter { it.userId == "user_sara" }
        )
    }
}
