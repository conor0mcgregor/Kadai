package com.example.kadai.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.ui.components.GroupAvatar
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiFieldLabel
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiSecondaryButton
import com.example.kadai.ui.components.KadaiTextField
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleSoft

@Composable
fun EditProfileRoute(
    onBack: () -> Unit,
    viewModel: EditProfileViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onBack() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onPhotoPicked(uri.toString())
    }
    EditProfileScreen(
        state = state,
        onBack = onBack,
        onUsernameChange = viewModel::onUsernameChange,
        onChangePhoto = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onSave = viewModel::save,
        onRetry = viewModel::retry
    )
}

/** Edición del nombre y la foto de perfil (P-18, RF-02). */
@Composable
fun EditProfileScreen(
    state: EditProfileUiState,
    onBack: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onChangePhoto: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Editar perfil", onBack = onBack)
        when {
            state.isLoading -> KadaiLoadingState()
            state.loadError != null -> KadaiErrorState(message = state.loadError, onRetry = onRetry)
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                GroupAvatar(
                    name = state.username.ifBlank { "?" },
                    photoUrl = state.photoUrl,
                    size = 104.dp,
                    cornerRadius = 52.dp,
                    contentDescription = "Foto de perfil"
                )
                TextButton(onClick = onChangePhoto, enabled = !state.isSaving) {
                    Text("Cambiar foto", color = PurpleSoft)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    KadaiFieldLabel("Nombre de usuario")
                    KadaiTextField(
                        value = state.username,
                        onValueChange = onUsernameChange,
                        placeholder = "Tu nombre",
                        leadingIcon = Icons.Outlined.Person,
                        isError = state.usernameError != null,
                        errorMessage = state.usernameError,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                    )
                }
                if (state.saveError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(state.saveError, color = ErrorColor, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(28.dp))
                KadaiPrimaryButton(text = "Guardar cambios", onClick = onSave, loading = state.isSaving)
                Spacer(modifier = Modifier.height(12.dp))
                KadaiSecondaryButton(text = "Cancelar", onClick = onBack, enabled = !state.isSaving)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun EditProfilePreview() {
    KadaiTheme {
        EditProfileScreen(
            state = EditProfileUiState(isLoading = false, username = "Alex García"),
            onBack = {},
            onUsernameChange = {},
            onChangePhoto = {},
            onSave = {},
            onRetry = {}
        )
    }
}
