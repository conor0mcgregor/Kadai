package com.example.kadai.ui.screens.challenge

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.usecase.formatCountdown
import com.example.kadai.domain.usecase.formatDateTime
import com.example.kadai.ui.base.KadaiViewModelFactory
import com.example.kadai.ui.components.KadaiActionError
import com.example.kadai.ui.components.KadaiEmptyState
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiInlineError
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiPrimaryButton
import com.example.kadai.ui.components.KadaiSectionHeader
import com.example.kadai.ui.components.KadaiSecondaryButton
import com.example.kadai.ui.components.KadaiStatusPill
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.components.ProofMedia
import com.example.kadai.ui.components.ReactionBar
import com.example.kadai.ui.components.SwipeToVote
import com.example.kadai.ui.components.UserAvatar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.Success
import com.example.kadai.ui.theme.Surface
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextMuted
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.TextSecondary
import com.example.kadai.ui.theme.Warning
import kotlinx.coroutines.delay

@Composable
fun ChallengeDetailRoute(
    dailyChallengeId: String,
    onBack: () -> Unit,
    onSubmitProof: (dailyChallengeId: String) -> Unit,
    onProposeChallenge: () -> Unit,
    onViewHistory: (groupId: String) -> Unit,
    onOpenProof: (proofId: String, groupId: String) -> Unit
) {
    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext as Application
    val viewModel: ChallengeDetailViewModel = viewModel(
        key = "challenge-$dailyChallengeId",
        factory = KadaiViewModelFactory(application) { ChallengeDetailViewModel(it, dailyChallengeId) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChallengeDetailScreen(
        state = state,
        onBack = onBack,
        onSubmitProof = { onSubmitProof(dailyChallengeId) },
        onSelectGroup = viewModel::selectGroup,
        onVote = viewModel::vote,
        onToggleReaction = viewModel::toggleReaction,
        onClearActionError = viewModel::clearActionError,
        onProposeChallenge = onProposeChallenge,
        onViewHistory = onViewHistory,
        onViewMyProof = { proofId ->
            // Una entrega anterior al alta en el grupo solo está en los grupos originales.
            val shared = state.proofs.any { it.proofId == proofId }
            onOpenProof(proofId, if (shared) state.primaryGroupId.orEmpty() else "")
        },
        onRetry = viewModel::retry
    )
}

@Composable
fun ChallengeDetailScreen(
    state: ChallengeDetailUiState,
    onBack: () -> Unit,
    onSubmitProof: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onVote: (ChallengeProofItem, Boolean) -> Unit,
    onToggleReaction: (String, ReactionType) -> Unit,
    onClearActionError: () -> Unit,
    onProposeChallenge: () -> Unit,
    onViewHistory: (String) -> Unit,
    onViewMyProof: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Reto del día", onBack = onBack)

        when {
            state.isLoading && state.title.isBlank() -> KadaiLoadingState(message = "Cargando el reto…")
            state.error != null && state.title.isBlank() -> KadaiErrorState(message = state.error, onRetry = onRetry)
            else -> ChallengeDetailContent(
                state = state,
                loadError = state.error,
                onRetry = onRetry,
                onSubmitProof = onSubmitProof,
                onSelectGroup = onSelectGroup,
                onVote = onVote,
                onToggleReaction = onToggleReaction,
                onClearActionError = onClearActionError,
                onProposeChallenge = onProposeChallenge,
                onViewHistory = onViewHistory,
                onViewMyProof = onViewMyProof
            )
        }
    }
}

@Composable
private fun ChallengeDetailContent(
    state: ChallengeDetailUiState,
    loadError: String?,
    onRetry: () -> Unit,
    onSubmitProof: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onVote: (ChallengeProofItem, Boolean) -> Unit,
    onToggleReaction: (String, ReactionType) -> Unit,
    onClearActionError: () -> Unit,
    onProposeChallenge: () -> Unit,
    onViewHistory: (String) -> Unit,
    onViewMyProof: (String) -> Unit
) {
    val ticker by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val isOpen = state.isOpen && state.closesAt > ticker
    val selectedGroup = state.groups.firstOrNull { it.groupId == state.primaryGroupId }
    val firstPendingProof = state.proofs.firstOrNull { !it.isOwn && it.userVote == null }?.proofId

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "overview") {
            ChallengeOverview(
                state = state,
                isOpen = isOpen,
                remainingMillis = state.closesAt - ticker,
                onSubmitProof = onSubmitProof,
                onViewMyProof = onViewMyProof
            )
        }

        if (loadError != null) {
            item(key = "load-error") {
                KadaiInlineError(message = loadError, onRetry = onRetry)
            }
        }

        if (state.actionError != null) {
            item(key = "action-error") {
                KadaiActionError(message = state.actionError, onDismiss = onClearActionError)
            }
        }

        item(key = "proofs-heading") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KadaiSectionHeader(
                    title = "Pruebas del grupo",
                    badge = state.proofs.size.toString()
                )
                if (state.groups.size > 1) {
                    GroupSelector(
                        groups = state.groups,
                        selectedGroupId = state.primaryGroupId,
                        onSelectGroup = onSelectGroup
                    )
                } else if (selectedGroup != null) {
                    Text(
                        text = selectedGroup.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        when {
            state.groups.isEmpty() -> item(key = "no-groups") {
                KadaiEmptyState(
                    title = "Únete a un grupo",
                    message = "Las pruebas y votaciones aparecen aquí cuando compartes un grupo.",
                    icon = Icons.Outlined.Group
                )
            }
            state.proofs.isEmpty() -> item(key = "no-proofs") {
                KadaiEmptyState(
                    title = "Aún no hay pruebas",
                    message = "Cuando alguien del grupo participe, su foto o vídeo aparecerá aquí.",
                    icon = Icons.Outlined.Group
                )
            }
            else -> items(state.proofs, key = { it.proofId }) { item ->
                ChallengeProofCard(
                    item = item,
                    onOpen = { onViewMyProof(item.proofId) },
                    votingEnabled = isOpen,
                    showVoteHint = isOpen && item.proofId == firstPendingProof,
                    onVote = { positive -> onVote(item, positive) },
                    onToggleReaction = { type -> onToggleReaction(item.proofId, type) }
                )
            }
        }

        item(key = "more-actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    KadaiSecondaryButton(text = "Proponer reto", onClick = onProposeChallenge)
                }
                Box(modifier = Modifier.weight(1f)) {
                    KadaiSecondaryButton(
                        text = "Historial",
                        onClick = { selectedGroup?.let { onViewHistory(it.groupId) } },
                        enabled = selectedGroup != null
                    )
                }
            }
        }
    }
}

@Composable
private fun ChallengeOverview(
    state: ChallengeDetailUiState,
    isOpen: Boolean,
    remainingMillis: Long,
    onSubmitProof: () -> Unit,
    onViewMyProof: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF581C87), Color(0xFF7C3AED), Color(0xFF9333EA)))
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.category.ifBlank { "RETO GLOBAL" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.22f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = "Tiempo restante",
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isOpen) formatCountdown(remainingMillis) else "Cerrado",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFFDE68A)
                    )
                }
            }
            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.4).sp
                ),
                color = Color.White
            )
        }

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = state.description,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = TextSecondary
            )
            InfoRow(
                icon = Icons.Outlined.CalendarToday,
                label = "Publicado",
                value = formatDateTime(state.publishedAt)
            )
            InfoRow(
                icon = Icons.Outlined.Group,
                label = "Participación",
                value = if (state.memberCount == 0) "Sin grupo activo"
                else "${state.participantsCount} de ${state.memberCount}"
            )
            if (state.alreadySubmitted && state.myProofId != null) {
                KadaiStatusPill(text = "Prueba entregada", color = Success)
                KadaiSecondaryButton(
                    text = "Ver mi prueba",
                    onClick = { onViewMyProof(state.myProofId) }
                )
            }
            KadaiPrimaryButton(
                text = when {
                    !isOpen -> "Reto cerrado"
                    state.alreadySubmitted -> "Sustituir mi prueba"
                    else -> "Subir mi prueba"
                },
                onClick = onSubmitProof,
                enabled = isOpen
            )
        }
    }
}

@Composable
private fun GroupSelector(
    groups: List<ChallengeGroupOption>,
    selectedGroupId: String?,
    onSelectGroup: (String) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        groups.forEach { group ->
            val selected = group.groupId == selectedGroupId
            Text(
                text = group.name,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color.White else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) PurplePrimary.copy(alpha = 0.42f) else SurfaceElevated)
                    .border(1.dp, if (selected) PurpleSoft else Border, RoundedCornerShape(14.dp))
                    .clickable { onSelectGroup(group.groupId) }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            )
        }
    }
}

@Composable
private fun ChallengeProofCard(
    onOpen: () -> Unit,
    item: ChallengeProofItem,
    votingEnabled: Boolean,
    showVoteHint: Boolean,
    onVote: (Boolean) -> Unit,
    onToggleReaction: (ReactionType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UserAvatar(
                name = item.authorName,
                photoUrl = item.authorPhotoUrl,
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.isOwn) "${item.authorName} (tú)" else item.authorName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.submittedAtText} · ${if (item.mediaType == MediaType.PHOTO) "Foto" else "Vídeo"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDisabled
                )
            }
            when {
                item.isPending -> KadaiStatusPill(text = "Pendiente", color = Warning)
                item.isValid -> KadaiStatusPill(text = "Válida", color = Success)
                else -> KadaiStatusPill(text = "Rechazada", color = ErrorColor)
            }
        }

        ProofMedia(
            storagePath = item.mediaLocation,
            mediaType = item.mediaType,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clickable(onClickLabel = "Abrir prueba", onClick = onOpen)
        )

        if (item.isOwn) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = TextDisabled,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "No puedes votar tu propia prueba",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDisabled
                )
            }
        } else {
            SwipeToVote(
                positiveVotes = item.positiveVotes,
                negativeVotes = item.negativeVotes,
                userVote = item.userVote,
                enabled = votingEnabled,
                onVote = onVote,
                showHint = showVoteHint
            )
        }

        ReactionBar(
            selected = item.myReactions,
            counts = item.reactions,
            enabled = true,
            onToggle = onToggleReaction,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        )
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextDisabled)
        Spacer(modifier = Modifier.weight(1f))
        Text(text = value, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12, heightDp = 900)
@Composable
private fun ChallengeDetailPreview() {
    KadaiTheme {
        ChallengeDetailScreen(
            state = ChallengeDetailUiState(
                isLoading = false,
                dailyChallengeId = "daily_001",
                title = "Grita en medio de la calle",
                description = "Sube un vídeo gritando en medio de la calle. Cuanto antes lo hagas, más puntos te llevas.",
                category = "Atrevido",
                publishedAt = System.currentTimeMillis() - 3_600_000L,
                closesAt = System.currentTimeMillis() + 8 * 3_600_000L,
                isOpen = true,
                alreadySubmitted = false,
                groups = listOf(ChallengeGroupOption("group_pandilla", "Pandilla")),
                primaryGroupId = "group_pandilla",
                participantsCount = 3,
                memberCount = 5,
                proofs = listOf(
                    ChallengeProofItem(
                        proofId = "proof_001",
                        authorName = "María R.",
                        authorPhotoUrl = null,
                        mediaType = MediaType.VIDEO,
                        mediaLocation = "proofs/daily_001/user_maria.mp4",
                        submittedAtText = "hace 14 min",
                        positiveVotes = 2,
                        negativeVotes = 1,
                        userVote = null,
                        isOwn = false,
                        isPending = true,
                        isValid = false,
                        reactions = mapOf(ReactionType.FIRE to 1),
                        myReactions = emptySet()
                    )
                )
            ),
            onBack = {},
            onSubmitProof = {},
            onSelectGroup = {},
            onVote = { _, _ -> },
            onToggleReaction = { _, _ -> },
            onClearActionError = {},
            onProposeChallenge = {},
            onViewHistory = {},
            onViewMyProof = {},
            onRetry = {}
        )
    }
}
