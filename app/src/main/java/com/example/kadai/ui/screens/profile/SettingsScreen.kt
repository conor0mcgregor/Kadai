package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun SettingsScreen(onLogout: () -> Unit = {}, onDeleteAccount: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Einstellungen", style = MaterialTheme.typography.headlineSmall)
        TextButton(onClick = onLogout) { Text("Abmelden") }
        Button(onClick = onDeleteAccount) { Text("Konto löschen") }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() { KadaiTheme { SettingsScreen() } }
