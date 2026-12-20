package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeNotificationRepository : NotificationRepository {

    private val notificationsState = MutableStateFlow(MockData.notifications)

    internal fun announce(daily: DailyChallenge, title: String, users: List<String>) {
        val notices = users.map { uid ->
            Notification(daily.dailyChallengeId, uid, NotificationType.NEW_CHALLENGE,
                "¡Nuevo reto del día!", title, daily.dailyChallengeId, daily.publishedAt)
        }
        notificationsState.update { it + notices }
    }

    override fun observeNotifications(userId: String): Flow<List<Notification>> =
        notificationsState.map { list ->
            list.filter { it.userId == userId }.sortedByDescending { it.createdAt }
        }

    override fun observeUnreadCount(userId: String): Flow<Int> =
        notificationsState.map { list -> list.count { it.userId == userId && it.readAt == null } }

    override suspend fun markAsRead(userId: String, notificationId: String) =
        markRead(userId, notificationId)

    override suspend fun markAllAsRead(userId: String) = markRead(userId, null)

    private fun markRead(userId: String, notificationId: String?) {
        val now = System.currentTimeMillis()
        notificationsState.update { list ->
            list.map { item ->
                if (item.userId == userId && item.readAt == null &&
                    (notificationId == null || item.notificationId == notificationId)
                ) item.copy(readAt = now) else item
            }
        }
    }

    /** Sin backend no hay notificaciones push: el token se ignora. */
    override suspend fun registerPushToken(userId: String, token: String) = Unit
}
