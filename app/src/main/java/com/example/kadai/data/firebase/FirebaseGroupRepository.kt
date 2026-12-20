package com.example.kadai.data.firebase

import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.GroupStatus
import com.example.kadai.domain.model.MemberRole
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.repository.GroupRepository
import com.example.kadai.domain.usecase.inviteCodeLookupCandidates
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Grupos en `groups/{groupId}` con sus membresías en `groups/{groupId}/members/{uid}`.
 *
 * - `memberIds` (miembros activos) permite listar los grupos de un usuario y que las
 *   reglas comprueben la pertenencia con una sola lectura.
 * - `inviteCodes/{code}` garantiza que cada código es único y permite unirse sin poder
 *   listar los grupos ajenos. Las reglas validan que quien se une presenta ese código.
 */
class FirebaseGroupRepository(
    private val firestore: FirebaseFirestore,
    private val media: FirebaseMediaStorage
) : GroupRepository {

    private val groups get() = firestore.collection(Fs.GROUPS)
    private fun groupDoc(groupId: String) = groups.document(groupId)
    private fun members(groupId: String) = groupDoc(groupId).collection(Fs.MEMBERS)
    private fun inviteDoc(code: String) = firestore.collection(Fs.INVITE_CODES).document(code)

    override fun observeGroupsForUser(userId: String): Flow<List<Group>> =
        groups.whereArrayContains("memberIds", userId).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { it.toGroup() }
                .filter { it.status == GroupStatus.ACTIVE }
                .sortedBy { it.name.lowercase() }
        }

    override suspend fun getGroup(groupId: String): Group? =
        groupDoc(groupId).get().await().toGroup()?.takeIf { it.status == GroupStatus.ACTIVE }

    override suspend fun getMembershipsForUser(userId: String): List<Membership> =
        groups.whereArrayContains("memberIds", userId).get().await().documents
            .filter { it.getString("status") == GroupStatus.ACTIVE.name }
            .mapNotNull { group -> members(group.id).document(userId).get().await().toMembership(group.id) }

    override suspend fun getMembershipsForGroup(groupId: String): List<Membership> =
        getAllMembershipsForGroup(groupId).filter { it.status == MembershipStatus.ACTIVE }

    override suspend fun getAllMembershipsForGroup(groupId: String): List<Membership> =
        members(groupId).get().await().documents
            .mapNotNull { it.toMembership(groupId) }
            .sortedWith(
                compareBy<Membership> { it.status != MembershipStatus.ACTIVE }
                    .thenBy { it.role != MemberRole.ADMIN }
                    .thenBy { it.joinedAt }
            )

    override suspend fun createGroup(group: Group, adminMembership: Membership) {
        val uid = adminMembership.userId
        firestore.batch().apply {
            set(inviteDoc(group.inviteCode), mapOf("groupId" to group.groupId))
            set(
                groupDoc(group.groupId),
                mapOf(
                    "name" to group.name,
                    "description" to group.description,
                    "photoUrl" to null,
                    "adminId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "status" to GroupStatus.ACTIVE.name,
                    "inviteCode" to group.inviteCode,
                    "memberIds" to listOf(uid),
                    "memberCount" to 1
                )
            )
            set(
                members(group.groupId).document(uid),
                mapOf(
                    "userId" to uid,
                    "role" to MemberRole.ADMIN.name,
                    "status" to MembershipStatus.ACTIVE.name,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "leftAt" to null
                )
            )
        }.commit().await()

        // La portada se sube cuando el grupo ya existe: las reglas de Storage comprueban
        // que quien sube la imagen es el administrador del grupo.
        group.photoUrl?.takeIf { media.isLocal(it) }?.let { local ->
            val url = media.uploadGroupCover(group.groupId, local)
            groupDoc(group.groupId).update("photoUrl", url).await()
        }
    }

    override suspend fun updateGroup(group: Group) {
        val stored = groupDoc(group.groupId).get().await().toGroup()
            ?: error("El grupo ya no está disponible.")
        val photoUrl = group.photoUrl?.let { location ->
            if (media.isLocal(location)) media.uploadGroupCover(group.groupId, location) else location
        }
        firestore.batch().apply {
            update(
                groupDoc(group.groupId),
                mapOf(
                    "name" to group.name,
                    "description" to group.description,
                    "photoUrl" to photoUrl,
                    "inviteCode" to group.inviteCode
                )
            )
            if (group.inviteCode != stored.inviteCode) {
                set(inviteDoc(group.inviteCode), mapOf("groupId" to group.groupId))
                if (stored.inviteCode.isNotBlank()) delete(inviteDoc(stored.inviteCode))
            }
        }.commit().await()
    }

    override suspend fun deleteGroup(groupId: String) {
        val stored = groupDoc(groupId).get().await().toGroup() ?: return
        firestore.batch().apply {
            update(groupDoc(groupId), "status", GroupStatus.ARCHIVED.name)
            if (stored.inviteCode.isNotBlank()) delete(inviteDoc(stored.inviteCode))
        }.commit().await()
    }

    override suspend fun addMember(membership: Membership, inviteCode: String) {
        val uid = membership.userId
        firestore.batch().apply {
            set(
                members(membership.groupId).document(uid),
                mapOf(
                    "userId" to uid,
                    "role" to MemberRole.MEMBER.name,
                    "status" to MembershipStatus.ACTIVE.name,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "leftAt" to null,
                    "inviteCode" to inviteCode
                )
            )
            update(
                groupDoc(membership.groupId),
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "memberCount" to FieldValue.increment(1)
                )
            )
        }.commit().await()
    }

    override suspend fun removeMember(groupId: String, userId: String) {
        firestore.batch().apply {
            update(
                members(groupId).document(userId),
                mapOf(
                    "status" to MembershipStatus.INACTIVE.name,
                    "leftAt" to FieldValue.serverTimestamp()
                )
            )
            update(
                groupDoc(groupId),
                mapOf(
                    "memberIds" to FieldValue.arrayRemove(userId),
                    "memberCount" to FieldValue.increment(-1)
                )
            )
        }.commit().await()
    }

    override suspend fun getGroupByInviteCode(inviteCode: String): Group? {
        for (code in inviteCodeLookupCandidates(inviteCode)) {
            val groupId = inviteDoc(code).get().await().getString("groupId") ?: continue
            val group = getGroup(groupId) ?: continue
            if (group.inviteCode == code) return group
        }
        return null
    }

    override suspend fun isInviteCodeAvailable(inviteCode: String): Boolean =
        !inviteDoc(inviteCode).get().await().exists()

    private fun DocumentSnapshot.toGroup(): Group? {
        if (!exists()) return null
        return Group(
            groupId = id,
            name = getString("name").orEmpty(),
            description = getString("description").orEmpty(),
            photoUrl = getString("photoUrl"),
            adminId = getString("adminId").orEmpty(),
            createdAt = millis("createdAt") ?: 0L,
            status = getString("status").toEnum(GroupStatus.ACTIVE),
            inviteCode = getString("inviteCode").orEmpty(),
            memberCount = getLong("memberCount")?.toInt() ?: 0
        )
    }

    private fun DocumentSnapshot.toMembership(groupId: String): Membership? {
        if (!exists()) return null
        return Membership(
            groupId = groupId,
            userId = getString("userId") ?: id,
            role = getString("role").toEnum(MemberRole.MEMBER),
            status = getString("status").toEnum(MembershipStatus.ACTIVE),
            joinedAt = millis("joinedAt") ?: 0L,
            leftAt = millis("leftAt")
        )
    }
}
