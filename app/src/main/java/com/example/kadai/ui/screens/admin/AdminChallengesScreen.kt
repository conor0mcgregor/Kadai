package com.example.kadai.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.BuildConfig
import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.domain.usecase.formatShortDate
import com.example.kadai.ui.components.KadaiCard
import com.example.kadai.ui.components.KadaiEmptyState
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiSecondaryButton
import com.example.kadai.ui.components.KadaiStatusPill
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleContainer
import com.example.kadai.ui.theme.Success
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.TextSecondary
import com.example.kadai.ui.theme.Warning

@Composable
fun AdminChallengesRoute(
    onBack: () -> Unit,
    viewModel: AdminChallengesViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AdminChallengesScreen(
        state = state,
        onBack = onBack,
        onFilterChange = viewModel::selectFilter,
        onApprove = viewModel::approve,
        onReject = viewModel::reject,
        onPublishNow = viewModel::publishNow,
        onRetry = viewModel::retry
    )
}

/** Moderación del catálogo de retos (P-24). */
@Composable
fun AdminChallengesScreen(
    state: AdminChallengesUiState,
    onBack: () -> Unit,
    onFilterChange: (ChallengeStatus) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onPublishNow: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Catálogo de retos", onBack = onBack)
        when {
            state.isLoading -> KadaiLoadingState()
            !state.isAdmin -> KadaiEmptyState(
                title = "Acceso restringido",
                message = "Solo los administradores de KADAI pueden moderar el catálogo.",
                icon = Icons.Outlined.AdminPanelSettings
            )
            state.error != null && state.challenges.isEmpty() ->
                KadaiErrorState(message = state.error, onRetry = onRetry)
            else -> Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChallengeStatus.entries.forEach { status ->
                        FilterChip(
                            selected = state.filter == status,
                            onClick = { onFilterChange(status) },
                            label = { Text("${status.label()} (${state.countOf(status)})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleContainer,
                                selectedLabelColor = TextPrimary,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                var confirmPublish by rememberSaveable { mutableStateOf(false) }
                if (confirmPublish) {
                    AlertDialog(
                        onDismissRequest = { confirmPublish = false },
                        title = { Text("¿Publicar un reto ahora?") },
                        text = { Text("Se cerrará la votación actual y se publicará un nuevo reto para todos los grupos.") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmPublish = false
                                onPublishNow()
                            }) { Text("Cerrar y publicar") }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmPublish = false }) { Text("Cancelar") }
                        }
                    )
                }
                KadaiSecondaryButton(
                    text = when {
                        state.isPublishing -> "Publicando…"
                        BuildConfig.USE_FIREBASE -> "Publicar un reto ahora"
                        else -> "Publicar un reto ahora (demo)"
                    },
                    onClick = { if (BuildConfig.USE_FIREBASE) confirmPublish = true else onPublishNow() },
                    enabled = !state.isPublishing,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                if (state.message != null) {
                    Text(
                        state.message,
                        color = Success,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                if (state.error != null) {
                    Text(
                        state.error,
                        color = ErrorColor,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                if (state.visible.isEmpty()) {
                    KadaiEmptyState(
                        title = "Nada por aquí",
                        message = "No hay retos ${state.filter.label().lowercase()}.",
                        icon = Icons.Outlined.Inbox
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.visible, key = { it.challengeId }) { challenge ->
                            ChallengeModerationCard(
                                challenge = challenge,
                                author = state.authorNames[challenge.createdBy] ?: "KADAI",
                                isUpdating = state.updatingId == challenge.challengeId,
                                onApprove = { onApprove(challenge.challengeId) },
                                onReject = { onReject(challenge.challengeId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeModerationCard(
    challenge: Challenge,
    author: String,
    isUpdating: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    KadaiCard {
        Row {
            Text(
                text = challenge.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            KadaiStatusPill(text = challenge.status.label(), color = challenge.status.color())
        }
        if (challenge.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(challenge.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        val meta = buildList {
            if (challenge.category.isNotBlank()) add(challenge.category)
            add("por $author")
            if (challenge.createdAt > 0) add(formatShortDate(challenge.createdAt))
        }.joinToString(" · ")
        Text(meta, style = MaterialTheme.typography.labelSmall, color = TextDisabled)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (challenge.status != ChallengeStatus.REJECTED) {
                TextButton(onClick = onReject, enabled = !isUpdating) { Text("Rechazar", color = ErrorColor) }
            }
            if (challenge.status != ChallengeStatus.APPROVED) {
                TextButton(onClick = onApprove, enabled = !isUpdating) { Text("Aprobar", color = Success) }
            }
        }
    }
}

private fun ChallengeStatus.label() = when (this) {
    ChallengeStatus.PENDING -> "Pendientes"
    ChallengeStatus.APPROVED -> "Aprobados"
    ChallengeStatus.REJECTED -> "Rechazados"
}

private fun ChallengeStatus.color() = when (this) {
    ChallengeStatus.PENDING -> Warning
    ChallengeStatus.APPROVED -> Success
    ChallengeStatus.REJECTED -> ErrorColor
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun AdminChallengesPreview() {
    KadaiTheme {
        AdminChallengesScreen(
            state = AdminChallengesUiState(
                isLoading = false,
                isAdmin = true,
                challenges = listOf(
                    Challenge("c1", "Baila en la calle", "10 segundos de baile en público", "Social", "u1")
                ),
                authorNames = mapOf("u1" to "Sara")
            ),
            onBack = {},
            onFilterChange = {},
            onApprove = {},
            onReject = {},
            onPublishNow = {},
            onRetry = {}
        )
    }
}
