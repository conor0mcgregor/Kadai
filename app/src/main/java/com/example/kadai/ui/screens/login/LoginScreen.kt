package com.example.kadai.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.R
import com.example.kadai.ui.components.GoogleSignInButton
import com.example.kadai.ui.components.KadaiFieldLabel
import com.example.kadai.ui.components.KadaiLogoMark
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiTextField
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.ErrorContainer
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextGhost
import com.example.kadai.ui.theme.TextMuted
import com.example.kadai.ui.theme.TextPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LoginRoute(
    onLoggedIn: () -> Unit,
    onRegisterClick: () -> Unit,
    onForgotClick: () -> Unit,
    viewModel: LoginViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) onLoggedIn()
    }

    LoginScreen(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onLoginClick = viewModel::signIn,
        onDemoClick = viewModel::signInDemo,
        onGoogleClick = {
            viewModel.onGoogleStarted()
            scope.launch {
                try {
                    viewModel.onGoogleToken(requestGoogleIdToken(context))
                } catch (error: Exception) {
                    viewModel.onGoogleFailed(error)
                    if (error is CancellationException) throw error
                }
            }
        },
        onRegisterClick = onRegisterClick,
        onForgotClick = onForgotClick
    )
}

/** Pantalla de inicio de sesión (P-02). Sin lógica: todo llega por estado y callbacks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onGoogleClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onForgotClick: () -> Unit,
    onDemoClick: (String) -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(PurplePrimary.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(x = 900f, y = -60f),
                        radius = 700f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            KadaiLogoMark()
            Spacer(modifier = Modifier.height(40.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.login_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextDisabled
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                KadaiFieldLabel(stringResource(R.string.field_email))
                KadaiTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    placeholder = stringResource(R.string.field_email_placeholder),
                    leadingIcon = Icons.Outlined.Email,
                    isError = state.emailError != null,
                    errorMessage = state.emailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))
                KadaiFieldLabel(stringResource(R.string.field_password))
                KadaiTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    placeholder = "••••••••",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
                    isError = state.passwordError != null,
                    errorMessage = state.passwordError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onLoginClick() })
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = stringResource(R.string.login_forgot_password),
                    style = MaterialTheme.typography.bodySmall,
                    color = PurpleSoft,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !state.isBusy) { onForgotClick() }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                )
            }

            if (state.error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AuthErrorBanner(message = state.error)
            }

            Spacer(modifier = Modifier.height(20.dp))
            KadaiPrimaryButton(
                text = stringResource(R.string.login_submit),
                onClick = onLoginClick,
                loading = state.isLoading,
                enabled = !state.isGoogleLoading
            )

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Border, thickness = 1.dp)
                Text(
                    text = if (state.demoAccounts.isEmpty()) stringResource(R.string.login_or_continue_with)
                    else "Demo sin conexión · elige una cuenta",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextGhost
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Border, thickness = 1.dp)
            }
            Spacer(modifier = Modifier.height(24.dp))
            if (state.demoAccounts.isEmpty()) {
                GoogleSignInButton(
                    onClick = onGoogleClick,
                    loading = state.isGoogleLoading,
                    enabled = !state.isLoading
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    state.demoAccounts.forEach { (email, name) ->
                        OutlinedButton(onClick = { onDemoClick(email) }, enabled = !state.isBusy) {
                            Text(name, color = PurpleSoft)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(32.dp))
            val noAccount = stringResource(R.string.login_no_account)
            val register = stringResource(R.string.login_register)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = TextDisabled)) { append(noAccount) }
                    withStyle(SpanStyle(color = PurpleSoft, fontWeight = FontWeight.SemiBold)) {
                        append(register)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !state.isBusy) { onRegisterClick() }
                    .padding(12.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Mensaje de error de los formularios de cuenta. */
@Composable
internal fun AuthErrorBanner(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = ErrorColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ErrorContainer.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12, device = "spec:width=390dp,height=844dp,dpi=460")
@Composable
private fun LoginScreenPreview() {
    KadaiTheme {
        LoginScreen(
            state = LoginUiState(
                email = "alex@kadai.app",
                error = "El correo o la contraseña no son correctos.",
                demoAccounts = mapOf("alex@kadai.app" to "Alex", "maria@kadai.app" to "María")
            ),
            onEmailChange = {},
            onPasswordChange = {},
            onLoginClick = {},
            onGoogleClick = {},
            onRegisterClick = {},
            onForgotClick = {}
        )
    }
}
