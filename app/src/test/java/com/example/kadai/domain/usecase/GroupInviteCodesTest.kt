package com.example.kadai.domain.usecase

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GroupInviteCodesTest {

    @Test
    fun `normalize removes separators but keeps the case`() {
        assertEquals("Ab3dEf9hJk", normalizeInviteCode(" Ab3d-Ef9h Jk "))
        assertEquals("PANDIL", normalizeInviteCode("PANDIL"))
    }

    @Test
    fun `lookup tries the exact code first and supports earlier uppercase codes`() {
        assertEquals(listOf("Ab3dEf9hJk", "AB3DEF9HJK"), inviteCodeLookupCandidates(" Ab3d-Ef9h Jk "))
        assertEquals(listOf("uni123", "UNI123"), inviteCodeLookupCandidates("uni123"))
        assertEquals(listOf("UNI123"), inviteCodeLookupCandidates("UNI123"))
        assertTrue(inviteCodeLookupCandidates("   - ").isEmpty())
    }

    @Test
    fun `generated codes mix uppercase lowercase and digits`() {
        val random = Random(7)
        repeat(200) {
            val code = generateInviteCode(random)
            assertEquals(INVITE_CODE_LENGTH, code.length)
            assertTrue(code.any { it.isUpperCase() })
            assertTrue(code.any { it.isLowerCase() })
            assertTrue(code.any { it.isDigit() })
            assertTrue(isStrongInviteCode(code))
        }
    }

    @Test
    fun `generated codes avoid ambiguous characters`() {
        val random = Random(42)
        repeat(200) {
            assertTrue(generateInviteCode(random).none { it in "0Oo1Il" })
        }
    }

    @Test
    fun `codes do not depend on the group name and rarely repeat`() {
        val codes = (1..500).map { generateInviteCode() }.toSet()
        assertEquals(500, codes.size)
    }

    @Test
    fun `legacy codes derived from the name are not strong`() {
        assertFalse(isStrongInviteCode("PANDIL"))
        assertFalse(isStrongInviteCode("abcdefghjk"))
    }

    @Test
    fun `allocate retries until it finds a free code`() = runBlocking {
        val random = Random(3)
        val first = generateInviteCode(Random(3))
        val code = allocateInviteCode(random) { it != first }
        assertNotEquals(first, code)
        assertTrue(isStrongInviteCode(code))
    }

    @Test(expected = IllegalStateException::class)
    fun `allocate gives up when every attempt collides`() {
        runBlocking { allocateInviteCode(Random(1)) { false } }
    }
}
