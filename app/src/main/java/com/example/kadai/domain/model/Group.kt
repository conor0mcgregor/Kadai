package com.example.kadai.domain.model

/**
 * Grupo privado de amigos.
 *
 * [memberCount] es el número de miembros activos. Se incluye en el grupo para poder
 * mostrarlo antes de unirse, cuando todavía no se pueden leer sus membresías.
 */
data class Group(
    val groupId: String,
    val name: String,
    val description: String = "",
    val photoUrl: String? = null,
    val adminId: String,
    val createdAt: Long = 0L,
    val status: GroupStatus = GroupStatus.ACTIVE,
    val inviteCode: String = "",
    val memberCount: Int = 0
)

enum class GroupStatus { ACTIVE, ARCHIVED }
