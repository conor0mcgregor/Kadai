package com.example.kadai.ui.screens.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HowToVote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.domain.usecase.formatRelativeTime
import com.example.kadai.ui.components.KadaiInlineError
import com.example.kadai.ui.components.KadaiCard
import com.example.kadai.ui.components.KadaiEmptyState
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiSectionHeader
import com.example.kadai.ui.components.KadaiTopBar
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleContainer
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextGhost
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.TextSecondary

@Composable
fun NotificationsRoute(
    onOpen: (NotificationTarget) -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: NotificationsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NotificationsScreen(
        state = state,
        onBack = onBack,
        onNotificationClick = { notification ->
            viewModel.markAsRead(notification)
            notification.target()?.let(onOpen)
        },
        onMarkRead = viewModel::markAsRead,
        onRetryAction = viewModel::retryAction,
        onMarkAllRead = viewModel::markAllAsRead,
        onRetry = viewModel::retry
    )
}

/** Lista de avisos del usuario, de la más reciente a la más antigua (P-22). */
@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onBack: (() -> Unit)?,
    onNotificationClick: (Notification) -> Unit,
    onMarkRead: (Notification) -> Unit,
    onRetryAction: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        KadaiTopBar(title = "Notificaciones", onBack = onBack)
        if (state.notifications.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (state.unreadCount) {
                        0 -> "Todo leído"
                        1 -> "1 sin leer"
                        else -> "${state.unreadCount} sin leer"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (state.unreadCount > 0 || state.isMarkingAll) {
                    TextButton(onClick = onMarkAllRead, enabled = !state.isMarkingAll) {
                        Text(if (state.isMarkingAll) "Marcando…" else "Marcar todo como leído", color = PurpleSoft)
                    }
                }
            }
        }
        state.actionError?.let {
            KadaiInlineError(message = it, onRetry = onRetryAction, modifier = Modifier.padding(horizontal = 20.dp))
        }
        when {
            state.isLoading && state.notifications.isEmpty() -> KadaiLoadingState()
            state.error != null && state.notifications.isEmpty() ->
                KadaiErrorState(message = state.error, onRetry = onRetry)
            state.notifications.isEmpty() -> KadaiEmptyState(
                title = "Todo al día",
                message = "Aquí verás los nuevos retos, las pruebas de tus amigos y las reacciones que recibas.",
                icon = Icons.Outlined.Notifications
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.error != null) {
                    item(key = "load-error") {
                        KadaiInlineError(
                            message = state.error,
                            onRetry = onRetry,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
                item(key = "activity-heading") {
                    KadaiSectionHeader(
                        title = "Actividad reciente",
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(state.notifications, key = { it.notificationId }) { notification ->
                    NotificationRow(
                        notification = notification,
                        onClick = { onNotificationClick(notification) },
                        onMarkRead = { onMarkRead(notification) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(notification: Notification, onClick: () -> Unit, onMarkRead: () -> Unit) {
    val unread = notification.readAt == null
    KadaiCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PurpleContainer.copy(alpha = if (unread) 0.8f else 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = notification.type.icon(),
                    contentDescription = null,
                    tint = if (unread) PurpleSoft else TextDisabled,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                    color = TextPrimary
                )
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = formatRelativeTime(notification.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextGhost,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (unread) {
                IconButton(onClick = onMarkRead) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = "Marcar como leído", tint = PurpleSoft)
                }
            }
        }
    }
}

private fun NotificationType.icon(): ImageVector = when (this) {
    NotificationType.NEW_CHALLENGE -> Icons.Outlined.FlashOn
    NotificationType.NEW_PROOF -> Icons.Outlined.PhotoCamera
    NotificationType.PROOF_VOTED -> Icons.Outlined.HowToVote
    NotificationType.RANKING_UPDATED -> Icons.Outlined.EmojiEvents
    NotificationType.CHALLENGE_CLOSED -> Icons.Outlined.TimerOff
    NotificationType.REACTION_RECEIVED -> Icons.Outlined.ThumbUp
    NotificationType.GROUP_INVITATION -> Icons.Outlined.Group
    NotificationType.CHALLENGE_REMINDER -> Icons.Outlined.Alarm
    NotificationType.MEMBER_JOINED -> Icons.Outlined.PersonAdd
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun NotificationsPreview() {
    val now = System.currentTimeMillis()
    KadaiTheme {
        NotificationsScreen(
            state = NotificationsUiState(
                isLoading = false,
                notifications = listOf(
                    Notification("n1", "u", NotificationType.NEW_CHALLENGE, "¡Nuevo reto!", "Haz 20 sentadillas", "d1", now - 60_000),
                    Notification("n2", "u", NotificationType.REACTION_RECEIVED, "Sara reaccionó", "🔥 a tu prueba", "p1", now - 3_600_000, readAt = now)
                )
            ),
            onBack = null,
            onNotificationClick = {},
            onMarkRead = {},
            onRetryAction = {},
            onMarkAllRead = {},
            onRetry = {}
        )
    }
}
