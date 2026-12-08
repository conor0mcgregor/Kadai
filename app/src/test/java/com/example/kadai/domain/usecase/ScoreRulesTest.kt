package com.example.kadai.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreRulesTest {

    private val minute = 60_000L
    private val published = 1_700_000_000_000L

    @Test
    fun `position bonus follows the table of the document for six members`() {
        assertEquals(listOf(50, 40, 30, 20, 10, 0), (1..6).map { positionPoints(6, it) })
    }

    @Test
    fun `position bonus is never negative`() {
        assertEquals(0, positionPoints(activeMembers = 3, position = 5))
    }

    @Test
    fun `speed bonus uses whole minutes rounded down`() {
        assertEquals(95, speedPoints(published, published + 5 * minute))
        assertEquals(80, speedPoints(published, published + 20 * minute + 59_000))
        assertEquals(40, speedPoints(published, published + 60 * minute))
        assertEquals(0, speedPoints(published, published + 100 * minute))
        assertEquals(0, speedPoints(published, published + 150 * minute))
    }

    @Test
    fun `delivery before publication counts as zero minutes`() {
        assertEquals(100, speedPoints(published, published - minute))
    }

    @Test
    fun `example of the document totals 220 points`() {
        val results = calculateGroupResults(
            proofs = listOf(
                ClosingProof("p1", "first", published + 10 * minute, 0, 0),
                ClosingProof("p2", "second", published + 20 * minute, 3, 1)
            ),
            activeMembers = 6,
            publishedAt = published
        )
        val second = results.first { it.userId == "second" }
        assertEquals(2, second.position)
        assertEquals(100, second.completionPoints)
        assertEquals(40, second.positionPoints)
        assertEquals(80, second.speedPoints)
        assertEquals(220, second.totalPoints)
    }

    @Test
    fun `rejected proofs get no points and do not take a position`() {
        val results = calculateGroupResults(
            proofs = listOf(
                ClosingProof("p1", "rejected", published + minute, 1, 3),
                ClosingProof("p2", "valid", published + 2 * minute, 2, 2)
            ),
            activeMembers = 4,
            publishedAt = published
        )
        val rejected = results.first { it.userId == "rejected" }
        val valid = results.first { it.userId == "valid" }
        assertFalse(rejected.isValid)
        assertNull(rejected.position)
        assertEquals(0, rejected.totalPoints)
        assertTrue(valid.isValid)
        assertEquals(1, valid.position)
        assertEquals(30, valid.positionPoints)
    }

    @Test
    fun `ties on delivery time are broken by proof id`() {
        val results = calculateGroupResults(
            proofs = listOf(
                ClosingProof("b", "userB", published, 0, 0),
                ClosingProof("a", "userA", published, 0, 0)
            ),
            activeMembers = 2,
            publishedAt = published
        )
        assertEquals(1, results.first { it.proofId == "a" }.position)
        assertEquals(2, results.first { it.proofId == "b" }.position)
    }

    @Test
    fun `closing is idempotent`() {
        val proofs = listOf(
            ClosingProof("p1", "u1", published + 3 * minute, 1, 0),
            ClosingProof("p2", "u2", published + minute, 0, 1)
        )
        assertEquals(
            calculateGroupResults(proofs, 5, published),
            calculateGroupResults(proofs, 5, published)
        )
    }

    @Test
    fun `challenge without participants assigns no points`() {
        assertTrue(calculateGroupResults(emptyList(), 5, published).isEmpty())
    }
}
