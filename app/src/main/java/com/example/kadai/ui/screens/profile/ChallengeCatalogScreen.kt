package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Challenge
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun ChallengeCatalogScreen(
    challenges: List<Challenge> = MockData.challenges,
    onApprove: (Challenge) -> Unit = {},
    onReject: (Challenge) -> Unit = {}
) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Challenge-Katalog") }
        items(challenges, key = { it.challengeId }) { challenge ->
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(challenge.title)
                    Text(challenge.description)
                    Text("Status: ${challenge.status}")
                    Button(onClick = { onApprove(challenge) }) { Text("Freigeben") }
                    TextButton(onClick = { onReject(challenge) }) { Text("Ablehnen") }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChallengeCatalogPreview() { KadaiTheme { ChallengeCatalogScreen() } }
