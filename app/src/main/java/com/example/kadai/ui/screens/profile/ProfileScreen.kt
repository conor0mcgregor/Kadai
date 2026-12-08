package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.ui.components.GroupAvatar
import com.example.kadai.ui.components.KadaiCard
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiSectionHeader
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.Success
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextMuted
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.Warning

/** Accesos desde el perfil a otras pantallas. */
data class ProfileActions(
    val onEdit: () -> Unit = {},
    val onGallery: () -> Unit = {},
    val onFavorites: () -> Unit = {},
    val onNotifications: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onProposeChallenge: () -> Unit = {},
    val onAdminChallenges: () -> Unit = {},
    val onGroupClick: (String) -> Unit = {}
)

@Composable
fun ProfileRoute(
    actions: ProfileActions,
    viewModel: ProfileViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileScreen(state = state, actions = actions, onRetry = viewModel::retry)
}

/** Perfil del usuario (P-17). */
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    actions: ProfileActions,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .statusBarsPadding()
    ) {
        when {
            state.isLoading -> KadaiLoadingState(message = "Cargando tu perfil…")
            state.error != null -> KadaiErrorState(message = state.error, onRetry = onRetry)
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { ProfileHeader(state, onEdit = actions.onEdit) }
                item { ProfileStats(state) }
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    KadaiSectionHeader(title = "Mis grupos", badge = state.groups.size.toString())
                }
                if (state.groups.isEmpty()) {
                    item {
                        Text(
                            text = "Todavía no perteneces a ningún grupo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextDisabled
                        )
                    }
                } else {
                    items(state.groups, key = { it.groupId }) { group ->
                        KadaiCard(onClick = { actions.onGroupClick(group.groupId) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GroupAvatar(name = group.name, photoUrl = group.photoUrl, size = 40.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${group.points} pts",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Success
                                )
                            }
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    KadaiSectionHeader(title = "Mi actividad")
                }
                item {
                    KadaiCard {
                        ProfileMenuRow(Icons.Outlined.PhotoLibrary, "Mi galería", actions.onGallery)
                        ProfileMenuRow(Icons.Outlined.FavoriteBorder, "Favoritos", actions.onFavorites)
                        ProfileMenuRow(Icons.Outlined.Notifications, "Notificaciones", actions.onNotifications)
                        ProfileMenuRow(Icons.Outlined.Lightbulb, "Proponer un reto", actions.onProposeChallenge)
                        if (state.isAppAdmin) {
                            ProfileMenuRow(
                                Icons.Outlined.AdminPanelSettings,
                                "Administrar catálogo de retos",
                                actions.onAdminChallenges
                            )
                        }
                        ProfileMenuRow(Icons.Outlined.Settings, "Ajustes de la cuenta", actions.onSettings)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(state: ProfileUiState, onEdit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GroupAvatar(
            name = state.username,
            photoUrl = state.photoUrl,
            size = 72.dp,
            cornerRadius = 36.dp,
            contentDescription = "Foto de perfil"
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.username,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (state.email.isNotBlank()) {
                Text(
                    text = state.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDisabled,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Editar perfil", tint = PurpleSoft)
        }
    }
}

@Composable
private fun ProfileStats(state: ProfileUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("🔥 ${state.streak}", "Racha", Warning, Modifier.weight(1f))
        StatTile(state.completedChallenges.toString(), "Retos", TextPrimary, Modifier.weight(1f))
        StatTile(
            state.completionRate?.let { "$it %" } ?: "—",
            "Completados",
            Success,
            Modifier.weight(1f)
        )
        StatTile(state.totalPoints.toString(), "Puntos", PurpleSoft, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    KadaiCard(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun ProfileMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = PurpleSoft, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = Border
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12, heightDp = 900)
@Composable
private fun ProfilePreview() {
    KadaiTheme {
        ProfileScreen(
            state = ProfileUiState(
                isLoading = false,
                username = "Alex García",
                email = "alex@kadai.app",
                streak = 7,
                completedChallenges = 12,
                completionRate = 80,
                totalPoints = 700,
                groups = listOf(
                    ProfileGroupItem("g1", "Pandilla", null, 440),
                    ProfileGroupItem("g2", "Uni 2024", null, 145)
                ),
                isAppAdmin = true
            ),
            actions = ProfileActions(),
            onRetry = {}
        )
    }
}
