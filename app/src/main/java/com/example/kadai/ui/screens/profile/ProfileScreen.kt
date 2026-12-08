package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.GroupStatus
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.model.ValidationStatus
import com.example.kadai.ui.theme.KadaiTheme
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun ProfileScreen(
    onEdit: () -> Unit = {},
    onGallery: () -> Unit = {},
    onUserGallery: () -> Unit = {},
    onFavorites: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onSettings: () -> Unit = {},
    onChallengeCatalog: () -> Unit = {}
) {
    val userId = MockData.currentUserId
    val user = MockData.users.first { it.uid == userId }
    val groupIds = MockData.memberships
        .filter { it.userId == userId && it.status == MembershipStatus.ACTIVE }
        .map { it.groupId }
    val groups = MockData.groups.filter { it.groupId in groupIds && it.status == GroupStatus.ACTIVE }
    val proofs = MockData.proofs.filter { it.userId == userId }
    val closed = MockData.groupValidations.filter {
        it.proofId in proofs.map { proof -> proof.proofId } && it.status == ValidationStatus.CLOSED
    }
    val validPercent = closed.takeIf { it.isNotEmpty() }?.let { it.count { row -> row.isValid } * 100 / it.size }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mein Profil", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onEdit) { Text("Bearbeiten") }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user.username.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                    Text(user.username, style = MaterialTheme.typography.titleLarge)
                    Text(user.email)
                    Text("🔥 ${user.streak} Tage in Folge")
                }
            }
            Text("${proofs.map { it.dailyChallengeId }.distinct().size} Challenges abgeschlossen")
            Text("${validPercent?.let { "$it%" } ?: "Noch keine Ergebnisse"} gültige Beweise")
            Text("Punkte pro Gruppe", style = MaterialTheme.typography.titleMedium)
        }

        items(groups, key = { it.groupId }) { group ->
            val points = MockData.scores
                .filter { it.userId == userId && it.groupId == group.groupId }
                .sumOf { it.totalPoints }
            Text("${group.emoji}  ${group.name} · $points Punkte")
        }

        item {
            Button(onClick = onGallery) { Text("Meine Galerie") }
            TextButton(onClick = onUserGallery) { Text("Galerie von Sara") }
            TextButton(onClick = onFavorites) { Text("Favoriten") }
            TextButton(onClick = onNotifications) { Text("Benachrichtigungen") }
            TextButton(onClick = onSettings) { Text("Einstellungen") }
            TextButton(onClick = onChallengeCatalog) { Text("Challenge-Katalog") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    KadaiTheme { ProfileScreen() }
}
