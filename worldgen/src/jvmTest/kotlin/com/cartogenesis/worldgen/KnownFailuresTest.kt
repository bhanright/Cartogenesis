package com.cartogenesis.worldgen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The shared [KnownFailures], which every module's tests use: it catches its own
 * [RecordedViolation] with the recorded signature and nothing else, fails on another signature,
 * fails with "fixed: arm this clause" when the clause passes, and refuses a signature with no
 * figure in it before the clause runs.
 */
class KnownFailuresTest {

    @Test
    fun `the known-failure helper catches its own violation with its signature and nothing else`() {
        val recorded = ArrayList<String>()
        val sink = { finding: String, detail: String -> recorded.add("$finding: $detail"); Unit }
        KnownFailures.expect("finding", "seed 7 at 0.198", { throw RecordedViolation("a seed under the pin", "seed 7 at 0.198") }, sink)
        assertEquals(listOf("finding: a seed under the pin"), recorded)

        val different = assertFailsWith<AssertionError> {
            KnownFailures.expect("finding", "seed 7 at 0.198", { throw RecordedViolation("a seed under the pin", "seed 7 at 0.198, seed 42 at 0.150") }, sink)
        }
        assertTrue(different !is RecordedViolation && different.message!!.contains("a different violation"))

        val fixed = assertFailsWith<AssertionError> { KnownFailures.expect("finding", "seed 7 at 0.198", { }, sink) }
        assertEquals("finding fixed: arm this clause", fixed.message)

        val other = assertFailsWith<AssertionError> { KnownFailures.expect("finding", "seed 7 at 0.198", { assertEquals(1, 2) }, sink) }
        assertTrue(other !is RecordedViolation && other.message?.contains("fixed") != true)
        assertFailsWith<IllegalStateException> { KnownFailures.expect("finding", "seed 7 at 0.198", { error("setup") }, sink) }
        assertEquals(1, recorded.size, "only the violation was recorded")
    }

    /**
     * A signature with no figure matches a miss of any size, so it is refused whatever the clause
     * does, and before it runs: even the violation it names, thrown with that very signature, fails.
     */
    @Test
    fun `a signature with no figure in it is refused`() {
        var ran = false
        val refused = assertFailsWith<AssertionError> {
            KnownFailures.expect("finding", "the share under the bar", {
                ran = true
                throw RecordedViolation("the share is under the bar", "the share under the bar")
            }) { _, _ -> }
        }
        assertTrue(refused !is RecordedViolation && refused.message!!.contains("carries no figure"), "refused as: ${refused.message}")
        assertTrue(!ran, "the clause ran under a signature with no figure")
    }
}
