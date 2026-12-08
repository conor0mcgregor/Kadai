package com.example.kadai.ui.screens.login

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.domain.usecase.emailError
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.components.KadaiEmptyState
import com.example.kadai.ui.components.KadaiFieldLabel
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiTextField
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: String? = null,
    val isSending: Boolean = false,
    val error: String? = null,
    val sentTo: String? = null
)

class ForgotPasswordViewModel(application: Application) : KadaiViewModel(application) {

    private val authRepository = container.authRepository

    private val _state = MutableStateFlow(ForgotPasswordUiState())
    val state = _state.asStateFlow()

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value.trim(), emailError = null, error = null) }

    fun send() {
        val current = _state.value
        if (current.isSending) return
        val error = emailError(current.email)
        if (error != null) {
            _state.update { it.copy(emailError = error) }
            return
        }
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            runCatching { authRepository.sendPasswordReset(current.email) }
                .onSuccess { _state.update { it.copy(isSending = false, sentTo = current.email) } }
                .onFailure { failure ->
                    _state.update { it.copy(isSending = false, error = failure.toAuthMessage()) }
                }
        }
    }
}

@Composable
fun ForgotPasswordRoute(
    onBack: () -> Unit,
    viewModel: ForgotPasswordViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ForgotPasswordScreen(
        state = state,
        onBack = onBack,
        onEmailChange = viewModel::onEmailChange,
        onSend = viewModel::send
    )
}

/** Recuperación de contraseña por correo (P-04). */
@Composable
fun ForgotPasswordScreen(
    state: ForgotPasswordUiState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Recuperar contraseña", onBack = onBack)
        if (state.sentTo != null) {
            KadaiEmptyState(
                title = "Revisa tu correo",
                message = "Te hemos enviado a ${state.sentTo} un enlace para crear una " +
                    "contraseña nueva. Puede tardar unos minutos.",
                icon = Icons.Outlined.MarkEmailRead,
                actionLabel = "Volver a iniciar sesión",
                onAction = onBack,
                modifier = Modifier.navigationBarsPadding()
            )
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "¿Olvidaste tu contraseña?",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Escribe el correo de tu cuenta y te enviaremos un enlace para restablecerla.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextDisabled
            )
            Spacer(modifier = Modifier.height(24.dp))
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
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            if (state.error != null) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthErrorBanner(state.error)
            }
            Spacer(modifier = Modifier.height(24.dp))
            KadaiPrimaryButton(text = "Enviar enlace", onClick = onSend, loading = state.isSending)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun ForgotPasswordPreview() {
    KadaiTheme {
        ForgotPasswordScreen(
            state = ForgotPasswordUiState(email = "alex@kadai.app"),
            onBack = {},
            onEmailChange = {},
            onSend = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun ForgotPasswordSentPreview() {
    KadaiTheme {
        ForgotPasswordScreen(
            state = ForgotPasswordUiState(sentTo = "alex@kadai.app"),
            onBack = {},
            onEmailChange = {},
            onSend = {}
        )
    }
}
