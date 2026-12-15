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
}
