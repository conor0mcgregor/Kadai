package com.example.kadai.domain.model

/**
 * Aviso para un usuario. [relatedId] apunta al elemento relacionado (reto, prueba o
 * grupo según [type]) y [groupId] al grupo desde el que debe abrirse, si aplica.
 */
data class Notification(
    val notificationId: String,
    val userId: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val relatedId: String? = null,
    val createdAt: Long,
    val readAt: Long? = null,
    val groupId: String? = null
)

enum class NotificationType {
    NEW_CHALLENGE,
    NEW_PROOF,
    PROOF_VOTED,
    RANKING_UPDATED,
    CHALLENGE_CLOSED,
    REACTION_RECEIVED,
    GROUP_INVITATION,
    CHALLENGE_REMINDER,
    MEMBER_JOINED
}
