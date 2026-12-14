package com.example.kadai.data.firebase

import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.domain.repository.NotificationRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Notificaciones internas en `users/{uid}/notifications`. Las crean las Cloud Functions;
 * el cliente solo puede marcarlas como leídas. Los tokens push se guardan en
 * `users/{uid}/devices/{token}` para que el backend envíe mensajes FCM.
 */
class FirebaseNotificationRepository(private val firestore: FirebaseFirestore) : NotificationRepository {

    private fun notifications(userId: String) =
        firestore.collection(Fs.USERS).document(userId).collection(Fs.NOTIFICATIONS)

    override fun observeNotifications(userId: String): Flow<List<Notification>> =
        notifications(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(MAX_NOTIFICATIONS)
            .snapshotFlow()
            .map { snapshot -> snapshot.documents.mapNotNull { it.toNotification(userId) } }

    override fun observeUnreadCount(userId: String): Flow<Int> =
        observeNotifications(userId).map { list -> list.count { it.readAt == null } }.distinctUntilChanged()

    override suspend fun markAsRead(userId: String, notificationId: String) {
        notifications(userId).document(notificationId)
            .update("readAt", FieldValue.serverTimestamp()).await()
    }

    override suspend fun markAllAsRead(userId: String) {
        val unread = notifications(userId).whereEqualTo("readAt", null).get().await()
        if (unread.isEmpty) return
        unread.documents.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            firestore.batch().apply {
                chunk.forEach { update(it.reference, "readAt", FieldValue.serverTimestamp()) }
            }.commit().await()
        }
    }

    override suspend fun registerPushToken(userId: String, token: String) {
        firestore.collection(Fs.USERS).document(userId).collection(Fs.DEVICES).document(token).set(
            mapOf(
                "platform" to "android",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /** Da de baja el token al cerrar sesión para no notificar a quien ya no usa el móvil. */
    suspend fun unregisterPushToken(userId: String, token: String) {
        firestore.collection(Fs.USERS).document(userId).collection(Fs.DEVICES).document(token)
            .delete().await()
    }

    private fun DocumentSnapshot.toNotification(userId: String): Notification? {
        if (!exists()) return null
        return Notification(
            notificationId = id,
            userId = userId,
            type = getString("type").toEnum(NotificationType.NEW_CHALLENGE),
            title = getString("title").orEmpty(),
            body = getString("body").orEmpty(),
            relatedId = getString("relatedId"),
            createdAt = millis("createdAt") ?: 0L,
            readAt = millis("readAt"),
            groupId = getString("groupId")
        )
    }

    private companion object {
        const val MAX_NOTIFICATIONS = 50L
        const val MAX_BATCH_WRITES = 400
    }
}
