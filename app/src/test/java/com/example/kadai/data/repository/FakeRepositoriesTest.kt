package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.MemberRole
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.Vote
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Comportamiento de los adaptadores en memoria que usan las pantallas sin backend. */
class FakeRepositoriesTest {

    @Test
    fun `sign in rejects a wrong password and accepts the demo one`() = runBlocking {
        val auth = FakeAuthRepository(FakeUserRepository())
        try {
            auth.signIn("alex@kadai.app", "mala")
            fail("Debía fallar")
        } catch (error: AuthException) {
            assertEquals(AuthError.INVALID_CREDENTIALS, error.reason)
        }
        auth.signIn("alex@kadai.app", MockData.DEMO_PASSWORD)
        assertEquals("user_alex", auth.currentUserId)
        auth.signOut()
        assertNull(auth.currentUserId)
    }

    @Test
    fun `sign up refuses an email already in use`() = runBlocking {
        val auth = FakeAuthRepository(FakeUserRepository())
        try {
            auth.signUp("Otro Alex", "alex@kadai.app", "123456")
            fail("Debía fallar")
        } catch (error: AuthException) {
            assertEquals(AuthError.EMAIL_IN_USE, error.reason)
        }
    }

    @Test
    fun `an author cannot vote for their own proof`() = runBlocking {
        val proofs = FakeProofRepository()
        val proof = proofs.submitProof("user_alex", "daily_001", MediaType.PHOTO, "content://x", emptyList())
        try {
            proofs.castVote(Vote("v", proof.proofId, "group_pandilla", "user_alex", true, 0, 0))
            fail("Debía fallar")
        } catch (expected: IllegalArgumentException) {
            assertTrue(proofs.observeVotesForProof(proof.proofId, "group_pandilla").first().isEmpty())
        }
    }

    @Test
    fun `voting again replaces the previous vote`() = runBlocking {
        val proofs = FakeProofRepository()
        proofs.castVote(Vote("v1", "proof_001", "group_pandilla", "user_sara", true, 0, 0))
        proofs.castVote(Vote("v1", "proof_001", "group_pandilla", "user_sara", false, 0, 1))
        val saraVotes = proofs.observeVotesForProof("proof_001", "group_pandilla").first()
            .filter { it.userId == "user_sara" }
        assertEquals(1, saraVotes.size)
        assertFalse(saraVotes.single().isPositive)
    }

    @Test
    fun `replacing a proof keeps the first submission time`() = runBlocking {
        val proofs = FakeProofRepository()
        val first = proofs.submitProof("user_alex", "daily_001", MediaType.PHOTO, "content://a", emptyList())
        Thread.sleep(5)
        val second = proofs.submitProof("user_alex", "daily_001", MediaType.VIDEO, "content://b", emptyList())
        assertEquals(first.proofId, second.proofId)
        assertEquals(first.submittedAt, second.submittedAt)
        assertTrue(second.updatedAt >= first.updatedAt)
    }

    @Test
    fun `joining requires the right invite code and leaving keeps history`() = runBlocking {
        val groups = FakeGroupRepository()
        val membership = Membership("group_curro", "user_sara", MemberRole.MEMBER)
        try {
            groups.addMember(membership, "XXXXXX")
            fail("Debía fallar")
        } catch (expected: IllegalArgumentException) {
        }
        // El código distingue mayúsculas y minúsculas.
        try {
            groups.addMember(membership, "cr4syb8kmz")
            fail("Debía fallar")
        } catch (expected: IllegalArgumentException) {
        }
        assertNull(groups.getGroupByInviteCode("cr4syb8kmz"))
        assertEquals("group_curro", groups.getGroupByInviteCode(" Cr4s-Yb8k-Mz ")?.groupId)
        groups.addMember(membership, "Cr4sYb8kMz")
        assertTrue(groups.getMembershipsForGroup("group_curro").any { it.userId == "user_sara" })
        groups.removeMember("group_curro", "user_sara")
        assertFalse(groups.getMembershipsForGroup("group_curro").any { it.userId == "user_sara" })
        assertTrue(groups.getAllMembershipsForGroup("group_curro").any { it.userId == "user_sara" })
    }

    @Test
    fun `read status is idempotent and belongs to the current account`() = runBlocking {
        val notices = FakeNotificationRepository()
        val alex = "user_alex"
        val maria = "user_maria"
        assertEquals(3, notices.observeUnreadCount(alex).first())
        notices.markAsRead(alex, "daily_001")
        val read = notices.observeNotifications(alex).first().single { it.notificationId == "daily_001" }
        assertTrue(read.readAt != null)
        notices.markAsRead(alex, read.notificationId)
        assertEquals(2, notices.observeUnreadCount(alex).first())
        notices.markAllAsRead(alex)
        assertEquals(0, notices.observeUnreadCount(alex).first())
        assertTrue(read in notices.observeNotifications(alex).first())
        assertEquals(1, notices.observeUnreadCount(maria).first())
    }

    @Test
    fun `pasted invite works until rotation and archival`() = runBlocking {
        val groups = FakeGroupRepository()
        val alex = "user_alex"
        val text = "Únete a mi grupo Músicos en KADAI con el código Mu6cXe3pRf."
        val group = requireNotNull(groups.getGroupByInviteCode(text))
        val member = Membership(group.groupId, alex)
        assertFalse(groups.observeGroupsForUser(alex).first().any { it.groupId == group.groupId })
        groups.addMember(member, group.inviteCode)
        assertEquals(3, groups.getGroup(group.groupId)?.memberCount)
        assertTrue(runCatching { groups.addMember(member, group.inviteCode) }.isFailure)
        groups.removeMember(group.groupId, alex)
        groups.updateGroup(group.copy(inviteCode = "Qw9rTy2uPs"))
        assertNull(groups.getGroupByInviteCode(text))
        assertTrue(runCatching { groups.addMember(member, group.inviteCode) }.isFailure)
        groups.deleteGroup(group.groupId)
        assertNull(groups.getGroup(group.groupId))
        assertTrue(runCatching { groups.addMember(member, "Qw9rTy2uPs") }.isFailure)
    }

    @Test
    fun `manual publication closes votes scores the correct group and announces the next day`() = runBlocking {
        val groups = FakeGroupRepository()
        val proofs = FakeProofRepository()
        val ranking = FakeRankingRepository()
        val notices = FakeNotificationRepository()
        val challenges = FakeChallengeRepository(groups, proofs, ranking, FakeUserRepository(), notices)
        val day = requireNotNull(challenges.getActiveChallenge())
        val group = "group_pandilla"
        val vote = Vote("id", "proof_001", group, "user_alex", false, 1, 1)
        proofs.castVote(vote)
        val prior = ranking.getTotalPointsForUser("user_maria", group)
        notices.markAllAsRead("user_alex")
        challenges.publishChallengeNow()
        val closed = challenges.getDailyChallenge(day.dailyChallengeId)
        assertEquals(com.example.kadai.domain.model.DailyChallengeStatus.CLOSED, closed?.status)
        assertEquals(closed, challenges.getChallengeHistory().first())
        assertTrue(runCatching { proofs.castVote(vote.copy(isPositive = true)) }.isFailure)
        assertEquals(false, proofs.getValidationForGroup("proof_001", group)?.isValid)
        assertEquals(true, proofs.getValidationForGroup("proof_001", "group_uni")?.isValid)
        assertEquals(prior, ranking.getTotalPointsForUser("user_maria", group))
        val scores = ranking.getScoresForChallenge(day.dailyChallengeId, group)
        assertEquals(228, scores.single { it.userId == "user_sara" }.totalPoints)
        assertEquals(1, notices.observeUnreadCount("user_alex").first())
        challenges.publishChallengeNow()
        assertEquals(scores, ranking.getScoresForChallenge(day.dailyChallengeId, group))
    }
}
