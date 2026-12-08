package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun EditProfileScreen(
    username: String,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
    onChangePhoto: () -> Unit = {}
) {
    var name by remember { mutableStateOf(username) }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Editar perfil")
        TextButton(onClick = onChangePhoto) { Text("Cambiar foto") }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre de usuario") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { onSave(name.trim()) }, enabled = name.isNotBlank()) {
            Text("Guardar")
        }
        TextButton(onClick = onCancel) { Text("Cancelar") }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditProfileScreenPreview() {
    KadaiTheme { EditProfileScreen("Nati", onSave = {}, onCancel = {}) }
}
