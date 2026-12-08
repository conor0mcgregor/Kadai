package com.example.kadai.ui.screens.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.kadai.data.mock.MockData
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun FavoritesScreen() {
    val ids = MockData.favorites
        .filter { it.userId == MockData.currentUserId }
        .map { it.proofId }
    val proofs = MockData.proofs.filter { it.proofId in ids }
    MyGalleryScreen(proofs, title = "Favoriten")
}

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenPreview() {
    KadaiTheme { FavoritesScreen() }
}
