package com.example.kadai.domain.repository

import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.Membership
import kotlinx.coroutines.flow.Flow

/**
 * Grupos y membresías.
 *
 * Si [Group.photoUrl] contiene una URI local (`content://`), la implementación se
 * encarga de subir la imagen y guardar su URL remota.
 */
interface GroupRepository {
    fun observeGroupsForUser(userId: String): Flow<List<Group>>
    suspend fun getGroup(groupId: String): Group?
    suspend fun getMembershipsForUser(userId: String): List<Membership>
    /** Miembros activos. */
    suspend fun getMembershipsForGroup(groupId: String): List<Membership>
    /** Miembros activos e inactivos (conservan su historial, RF-26). */
    suspend fun getAllMembershipsForGroup(groupId: String): List<Membership>
    suspend fun createGroup(group: Group, adminMembership: Membership)
    suspend fun updateGroup(group: Group)
    /** Archiva el grupo: deja de aparecer pero se conserva su historial. */
    suspend fun deleteGroup(groupId: String)
    /** Alta (o reincorporación) de un miembro usando el código de invitación del grupo. */
    suspend fun addMember(membership: Membership, inviteCode: String)
    /** Marca la membresía como inactiva (abandono o expulsión). */
    suspend fun removeMember(groupId: String, userId: String)
    suspend fun getGroupByInviteCode(inviteCode: String): Group?
    suspend fun isInviteCodeAvailable(inviteCode: String): Boolean
}
