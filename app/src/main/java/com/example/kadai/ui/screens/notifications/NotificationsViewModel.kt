package com.example.kadai.ui.screens.notifications

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.base.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Destino al que lleva pulsar una notificación. */
sealed interface NotificationTarget {
    data class Challenge(val dailyChallengeId: String) : NotificationTarget
    data class Proof(val proofId: String, val groupId: String) : NotificationTarget
    data class Ranking(val groupId: String) : NotificationTarget
    data class Group(val groupId: String) : NotificationTarget
}

data class NotificationsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val notifications: List<Notification> = emptyList()
) {
    val unreadCount: Int get() = notifications.count { it.readAt == null }
}

/** Resuelve el destino según el tipo; `null` si faltan datos para abrirlo. */
fun Notification.target(): NotificationTarget? = notificationTarget(type, relatedId, groupId)

/**
 * Destino de una notificación a partir de sus datos. Lo comparten el centro de
 * notificaciones y las notificaciones push (cuyos datos llegan como extras del intent).
 */
fun notificationTarget(type: NotificationType, relatedId: String?, groupId: String?): NotificationTarget? {
    val related = relatedId?.takeIf { it.isNotBlank() }
    val group = groupId?.takeIf { it.isNotBlank() }
    return when (type) {
        NotificationType.NEW_CHALLENGE,
        NotificationType.CHALLENGE_REMINDER,
        NotificationType.CHALLENGE_CLOSED -> related?.let { NotificationTarget.Challenge(it) }
        NotificationType.NEW_PROOF,
        NotificationType.PROOF_VOTED,
        NotificationType.REACTION_RECEIVED ->
            if (related != null && group != null) NotificationTarget.Proof(related, group) else null
        NotificationType.RANKING_UPDATED -> (group ?: related)?.let { NotificationTarget.Ranking(it) }
        NotificationType.GROUP_INVITATION,
        NotificationType.MEMBER_JOINED -> (group ?: related)?.let { NotificationTarget.Group(it) }
    }
}

/** Centro de notificaciones (P-22, RF-34). */
class NotificationsViewModel(application: Application) : KadaiViewModel(application) {

    private val notificationRepository = container.notificationRepository

    private val _state = MutableStateFlow(NotificationsUiState())
    val state = _state.asStateFlow()

    private var job: Job? = null
    private var pendingErrorJob: Job? = null

    init {
        load()
    }

    fun retry() {
        pendingErrorJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    fun onNotificationClick(notification: Notification) {
        if (notification.readAt != null) return
        viewModelScope.launch {
            runCatching { notificationRepository.markAsRead(currentUserId, notification.notificationId) }
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            runCatching { notificationRepository.markAllAsRead(currentUserId) }
                .onFailure { failure ->
                    _state.update { it.copy(error = failure.userMessage("No se pudieron marcar como leídas.")) }
                }
        }
    }

    private fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            notificationRepository.observeNotifications(currentUserId)
                .catch { failure ->
                    showLoadError(failure)
                }
                .collect { list ->
                    pendingErrorJob?.cancel()
                    _state.update { it.copy(isLoading = false, error = null, notifications = list) }
                }
        }
    }

    private fun showLoadError(failure: Throwable) {
        if (failure is CancellationException) throw failure
        pendingErrorJob?.cancel()
        val message = failure.userMessage("No se pudieron cargar las notificaciones.")
        pendingErrorJob = viewModelScope.launch {
            delay(700L)
            _state.update { it.copy(isLoading = false, error = message) }
        }
    }
}
