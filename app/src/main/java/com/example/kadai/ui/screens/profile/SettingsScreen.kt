package com.example.kadai.ui.screens.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.BuildConfig
import com.example.kadai.domain.model.ThemeMode
import com.example.kadai.ui.components.KadaiCard
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiSecondaryButton
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.Surface
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.TextSecondary
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val leaving = state.isWorking || state.signedOut
    BackHandler(enabled = leaving) { }
    LaunchedEffect(state.signedOut) {
        if (!state.signedOut) return@LaunchedEffect
        if (BuildConfig.USE_FIREBASE) {
            try {
                withTimeoutOrNull(2_000L) {
                    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (_: ClearCredentialException) {
                // Firebase ya cerró la sesión aunque el proveedor no pueda restablecer el selector.
            }
        }
        onSignedOut()
    }
    SettingsScreen(
        state = state.copy(isWorking = leaving),
        onBack = { if (!leaving) onBack() },
        onThemeModeChange = viewModel::setThemeMode,
        onSignOut = viewModel::signOut,
        onDeleteClick = viewModel::askDelete,
        onDeleteConfirm = viewModel::confirmDelete,
        onDeleteDismiss = viewModel::dismissDelete
    )
}

/** Ajustes de la cuenta, apariencia y privacidad (P-25). */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    onDeleteClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Ajustes", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSection(Icons.Outlined.Person, "Cuenta") {
                SettingsText(if (state.email.isBlank()) "Sesión iniciada" else "Sesión iniciada como ${state.email}")
            }
            SettingsSection(Icons.Outlined.Palette, "Apariencia") {
                SettingsText("Elige el tema de la app. \"Sistema\" sigue el modo claro u oscuro del móvil.")
                Spacer(modifier = Modifier.height(8.dp))
                ThemeModeSelector(selected = state.themeMode, onSelect = onThemeModeChange)
            }
            SettingsSection(Icons.Outlined.Notifications, "Notificaciones") {
                SettingsText("• Retos diarios: nuevo reto, aviso 2 horas antes del cierre y tus resultados.")
                SettingsText("• Actividad de tus grupos: pruebas de tus amigos y nuevos miembros.")
                SettingsText("• Reacciones y votos a tus pruebas.")
                TextButton(
                    onClick = { context.startActivity(notificationSettingsIntent(context)) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Elegir qué avisos recibir", color = PurpleSoft)
                }
            }
            SettingsSection(Icons.Outlined.Lock, "Privacidad") {
                SettingsText("• Tus pruebas solo las ven los miembros de los grupos en los que estás.")
                SettingsText("• Si abandonas un grupo, sus miembros dejan de ver tus pruebas nuevas.")
                SettingsText("• Al eliminar la cuenta se borra tu perfil; las puntuaciones históricas de los grupos se conservan de forma anónima.")
            }
            SettingsSection(Icons.Outlined.Info, "Acerca de") {
                SettingsText("KADAI ${BuildConfig.VERSION_NAME}")
                SettingsText("Un reto al día con tus amigos.")
            }
            if (state.error != null) {
                Text(state.error, color = ErrorColor, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(4.dp))
            KadaiSecondaryButton(text = "Cerrar sesión", onClick = onSignOut, enabled = !state.isWorking)
            KadaiPrimaryButton(
                text = "Eliminar cuenta",
                onClick = onDeleteClick,
                loading = state.isWorking
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (state.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = onDeleteDismiss,
            containerColor = Surface,
            title = { Text("¿Eliminar tu cuenta?", color = TextPrimary) },
            text = {
                Text(
                    "Esta acción no se puede deshacer. Perderás tu perfil, tu galería y tus favoritos.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = onDeleteConfirm) { Text("Eliminar", color = ErrorColor) }
            },
            dismissButton = {
                TextButton(onClick = onDeleteDismiss) { Text("Cancelar", color = PurpleSoft) }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    KadaiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = PurpleSoft, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

/** Ajustes de notificaciones de la app, donde se silencia cada canal por separado. */
private fun notificationSettingsIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }

@Composable
private fun ThemeModeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(ThemeMode.SYSTEM, "Sistema", Icons.Outlined.PhoneAndroid),
            Triple(ThemeMode.LIGHT, "Claro", Icons.Outlined.LightMode),
            Triple(ThemeMode.DARK, "Oscuro", Icons.Outlined.DarkMode)
        ).forEach { (mode, label, icon) ->
            val isSelected = mode == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) PurpleSoft.copy(alpha = 0.14f) else SurfaceElevated)
                    .border(1.dp, if (isSelected) PurpleSoft else Border, RoundedCornerShape(14.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(mode) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) PurpleSoft else TextDisabled,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) PurpleSoft else TextDisabled
                )
            }
        }
    }
}

@Composable
private fun SettingsText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = TextDisabled,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun SettingsPreview() {
    KadaiTheme(darkTheme = true) {
        SettingsScreen(
            state = SettingsUiState(email = "alex@kadai.app", themeMode = ThemeMode.DARK),
            onBack = {},
            onThemeModeChange = {},
            onSignOut = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF6F5FA)
@Composable
private fun SettingsLightPreview() {
    KadaiTheme(darkTheme = false) {
        SettingsScreen(
            state = SettingsUiState(email = "alex@kadai.app", themeMode = ThemeMode.LIGHT),
            onBack = {},
            onThemeModeChange = {},
            onSignOut = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {}
        )
    }
}
