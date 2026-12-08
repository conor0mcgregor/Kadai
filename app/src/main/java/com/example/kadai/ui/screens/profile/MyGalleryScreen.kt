package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun MyGalleryScreen(
    proofs: List<Proof> = MockData.proofs.filter { it.userId == MockData.currentUserId },
    title: String = "Meine Galerie",
    onProofClick: (Proof) -> Unit = {}
) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text("${proofs.size} Beweise", modifier = Modifier.padding(vertical = 8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(proofs, key = { it.proofId }) { proof ->
                Card(onClick = { onProofClick(proof) }) {
                    Column(Modifier.aspectRatio(1f).padding(12.dp), verticalArrangement = Arrangement.Center) {
                        Text(if (proof.mediaType == MediaType.VIDEO) "🎥" else "📷", style = MaterialTheme.typography.headlineMedium)
                        Text(if (proof.mediaType == MediaType.VIDEO) "Video" else "Foto")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyGalleryScreenPreview() {
    KadaiTheme { MyGalleryScreen() }
}
