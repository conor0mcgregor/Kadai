package com.example.kadai.domain.repository

import com.example.kadai.domain.model.Notification
import kotlinx.coroutines.flow.Flow

/** Puerto de las notificaciones internas del usuario (las genera el backend). */
interface NotificationRepository {
    fun observeNotifications(userId: String): Flow<List<Notification>>
    fun observeUnreadCount(userId: String): Flow<Int>
    suspend fun markAsRead(userId: String, notificationId: String)
    suspend fun markAllAsRead(userId: String)
    /** Registra el token del dispositivo para recibir notificaciones push. */
    suspend fun registerPushToken(userId: String, token: String)
}
