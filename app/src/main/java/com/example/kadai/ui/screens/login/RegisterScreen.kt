package com.example.kadai.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.domain.usecase.MIN_PASSWORD_LENGTH
import com.example.kadai.ui.components.KadaiFieldLabel
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiSecondaryButton
import com.example.kadai.ui.components.KadaiTextField
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary

@Composable
fun RegisterRoute(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    viewModel: RegisterViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.registered) {
        if (state.registered) onRegistered()
    }
    RegisterScreen(
        state = state,
        onBack = onBack,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmationChange = viewModel::onConfirmationChange,
        onRegister = viewModel::register
    )
}

/** Registro de una cuenta nueva (P-03). */
@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onBack: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmationChange: (String) -> Unit,
    onRegister: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Crear cuenta", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Únete a KADAI",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Crea tu cuenta para competir en los retos diarios con tus amigos.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextDisabled
            )
            Spacer(modifier = Modifier.height(24.dp))

            KadaiFieldLabel("Nombre de usuario")
            KadaiTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                placeholder = "Cómo te verán tus amigos",
                leadingIcon = Icons.Outlined.Person,
                isError = state.usernameError != null,
                errorMessage = state.usernameError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            Spacer(modifier = Modifier.height(14.dp))
            KadaiFieldLabel("Correo electrónico")
            KadaiTextField(
                value = state.email,
                onValueChange = onEmailChange,
                placeholder = "tu@email.com",
                leadingIcon = Icons.Outlined.Email,
                isError = state.emailError != null,
                errorMessage = state.emailError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(modifier = Modifier.height(14.dp))
            KadaiFieldLabel("Contraseña")
            KadaiTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                placeholder = "Mínimo $MIN_PASSWORD_LENGTH caracteres",
                leadingIcon = Icons.Outlined.Lock,
                isPassword = true,
                isError = state.passwordError != null,
                errorMessage = state.passwordError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(modifier = Modifier.height(14.dp))
            KadaiFieldLabel("Repite la contraseña")
            KadaiTextField(
                value = state.confirmation,
                onValueChange = onConfirmationChange,
                placeholder = "••••••••",
                leadingIcon = Icons.Outlined.Lock,
                isPassword = true,
                isError = state.confirmationError != null,
                errorMessage = state.confirmationError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onRegister() })
            )

            if (state.error != null) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthErrorBanner(state.error)
            }

            Spacer(modifier = Modifier.height(24.dp))
            KadaiPrimaryButton(text = "Crear cuenta", onClick = onRegister, loading = state.isLoading)
            Spacer(modifier = Modifier.height(12.dp))
            KadaiSecondaryButton(
                text = "Ya tengo cuenta",
                onClick = onBack,
                enabled = !state.isLoading
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12, heightDp = 900)
@Composable
private fun RegisterScreenPreview() {
    KadaiTheme {
        RegisterScreen(
            state = RegisterUiState(
                username = "Alex",
                email = "alex@kadai",
                emailError = "El correo no tiene un formato válido."
            ),
            onBack = {},
            onUsernameChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onConfirmationChange = {},
            onRegister = {}
        )
    }
}
