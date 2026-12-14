package com.example.kadai.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupInviteCodesTest {

    @Test
    fun `normalizes separators case and accents`() {
        assertEquals("PANDILLA", normalizeInviteCode(" pand-illa "))
        assertEquals("MUSICOS", normalizeInviteCode("Músicos"))
    }

    @Test
    fun `generates a short readable code from the name`() {
        assertEquals("PANDIL", generateInviteCode("Pandilla"))
        assertEquals("MUSICO", generateInviteCode("Músicos"))
    }

    @Test
    fun `blank names fall back to a generic code`() {
        assertEquals("KADAI", generateInviteCode("   "))
    }

    @Test
    fun `avoids collisions with existing codes`() {
        assertEquals("LOSDEL2", uniqueInviteCode("Los del bar", listOf("LOSDEL")))
        assertEquals("LOSDEL", uniqueInviteCode("Los del bar", listOf("OTRO")))
    }

    @Test
    fun `allocate returns the base code when it is free`() = kotlinx.coroutines.runBlocking {
        assertEquals("PANDIL", allocateInviteCode("Pandilla") { true })
    }

    @Test
    fun `allocate adds a numeric suffix when the base is taken`() = kotlinx.coroutines.runBlocking {
        val taken = setOf("PANDIL", "PANDIL2")
        assertEquals("PANDIL3", allocateInviteCode("Pandilla") { it !in taken })
    }

    @Test
    fun `allocate falls back to a random code without ambiguous characters`() =
        kotlinx.coroutines.runBlocking {
            val code = allocateInviteCode("Pandilla", kotlin.random.Random(42)) { candidate ->
                !candidate.startsWith("PANDIL")
            }
            assertEquals(6, code.length)
            org.junit.Assert.assertTrue(code.none { it in "01IO" })
        }
}
