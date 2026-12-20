package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.GroupStatus
import com.example.kadai.domain.model.MemberRole
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.MembershipStatus
import com.example.kadai.domain.repository.GroupRepository
import com.example.kadai.domain.usecase.inviteCodeLookupCandidates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

class FakeGroupRepository : GroupRepository {

    private val groupsState = MutableStateFlow(MockData.groups.toMutableList())
    private val membershipsState = MutableStateFlow(MockData.memberships.toMutableList())

    override fun observeGroupsForUser(userId: String): Flow<List<Group>> {
        return combine(groupsState, membershipsState) { groups, memberships ->
            val groupIds = memberships
                .filter { it.userId == userId && it.status == MembershipStatus.ACTIVE }
                .map { it.groupId }
            groups.filter { it.groupId in groupIds && it.status == GroupStatus.ACTIVE }
                .map { it.withMemberCount(memberships) }
        }
    }

    override suspend fun getGroup(groupId: String): Group? =
        groupsState.value.find { it.groupId == groupId && it.status == GroupStatus.ACTIVE }
            ?.withMemberCount(membershipsState.value)

    override suspend fun getMembershipsForUser(userId: String): List<Membership> =
        membershipsState.value.filter {
            it.userId == userId && it.status == MembershipStatus.ACTIVE && getGroup(it.groupId) != null
        }

    internal fun activeGroups(): List<Group> = groupsState.value.filter { it.status == GroupStatus.ACTIVE }

    override suspend fun getMembershipsForGroup(groupId: String): List<Membership> =
        membershipsState.value.filter { it.groupId == groupId && it.status == MembershipStatus.ACTIVE }

    override suspend fun getAllMembershipsForGroup(groupId: String): List<Membership> =
        membershipsState.value
            .filter { it.groupId == groupId }
            .sortedWith(
                compareByDescending<Membership> { it.status == MembershipStatus.ACTIVE }
                    .thenByDescending { it.role == MemberRole.ADMIN }
            )

    override suspend fun createGroup(group: Group, adminMembership: Membership) {
        groupsState.value = (groupsState.value + group).toMutableList()
        membershipsState.value = (membershipsState.value + adminMembership).toMutableList()
    }

    override suspend fun updateGroup(group: Group) {
        val current = groupsState.value.toMutableList()
        val index = current.indexOfFirst { it.groupId == group.groupId }
        if (index >= 0) current[index] = group
        groupsState.value = current
    }

    override suspend fun deleteGroup(groupId: String) {
        groupsState.value = groupsState.value
            .map { if (it.groupId == groupId) it.copy(status = GroupStatus.ARCHIVED) else it }
            .toMutableList()
    }

    override suspend fun addMember(membership: Membership, inviteCode: String) {
        val group = getGroup(membership.groupId)
        require(group != null && group.inviteCode == inviteCode) {
            "El código de invitación no es válido."
        }
        require(membership.role == MemberRole.MEMBER && membership.status == MembershipStatus.ACTIVE)
        require(getMembershipsForGroup(membership.groupId).none { it.userId == membership.userId }) {
            "Ya perteneces a este grupo."
        }
        val withoutDuplicates = membershipsState.value.filterNot {
            it.groupId == membership.groupId && it.userId == membership.userId
        }
        membershipsState.value = (withoutDuplicates + membership).toMutableList()
    }

    override suspend fun removeMember(groupId: String, userId: String) {
        require(getGroup(groupId)?.adminId != userId) { "El administrador no puede abandonar el grupo." }
        val current = membershipsState.value.toMutableList()
        val index = current.indexOfFirst { it.groupId == groupId && it.userId == userId }
        if (index >= 0) {
            current[index] = current[index].copy(
                status = MembershipStatus.INACTIVE,
                leftAt = System.currentTimeMillis()
            )
        }
        membershipsState.value = current
    }

    override suspend fun getGroupByInviteCode(inviteCode: String): Group? {
        val active = groupsState.value.filter { it.status == GroupStatus.ACTIVE }
        return inviteCodeLookupCandidates(inviteCode)
            .firstNotNullOfOrNull { code -> active.find { it.inviteCode == code } }
            ?.withMemberCount(membershipsState.value)
    }

    override suspend fun isInviteCodeAvailable(inviteCode: String): Boolean =
        groupsState.value.none { it.inviteCode == inviteCode }

    private fun Group.withMemberCount(memberships: List<Membership>): Group = copy(
        memberCount = memberships.count {
            it.groupId == groupId && it.status == MembershipStatus.ACTIVE
        }
    )
}
