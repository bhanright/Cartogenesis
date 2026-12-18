package com.cartogenesis.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * This module's door to the shared known-failure helper, shown doing what the shared one does: it
 * catches its own [RecordedViolation] with the recorded signature and nothing else, fails on
 * another signature, fails with "fixed: arm this clause" when the clause passes, and refuses a
 * signature with no figure in it. A copy of the helper kept here would drift from the shared one,
 * as the one this replaced had (it had no record mode); this fails if the door stops opening on it.
 */
class KnownFailuresTest {

    @Test
    fun `the known-failure helper catches its own violation with its signature and nothing else`() {
        val recorded = ArrayList<String>()
        val sink = { finding: String, detail: String -> recorded.add("$finding: $detail"); Unit }
        KnownFailures.expect("finding", "pair 3.9", { throw RecordedViolation("short of AA", "pair 3.9") }, sink)
        assertEquals(listOf("finding: short of AA"), recorded)

        val different = assertFailsWith<AssertionError> {
            KnownFailures.expect("finding", "pair 3.9", { throw RecordedViolation("short of AA", "pair 3.8") }, sink)
        }
        assertTrue(different !is RecordedViolation && different.message!!.contains("a different violation"))

        val fixed = assertFailsWith<AssertionError> { KnownFailures.expect("finding", "pair 3.9", { }, sink) }
        assertEquals("finding fixed: arm this clause", fixed.message)

        val other = assertFailsWith<AssertionError> { KnownFailures.expect("finding", "pair 3.9", { assertEquals(1, 2) }, sink) }
        assertTrue(other !is RecordedViolation && other.message?.contains("fixed") != true)
        assertFailsWith<IllegalStateException> { KnownFailures.expect("finding", "pair 3.9", { error("setup") }, sink) }
        assertEquals(1, recorded.size, "only the violation was recorded")

        val noFigure = assertFailsWith<AssertionError> {
            KnownFailures.expect("finding", "pair under AA", { throw RecordedViolation("short of AA", "pair under AA") }, sink)
        }
        assertTrue(noFigure !is RecordedViolation && noFigure.message!!.contains("carries no figure"), "refused as: ${noFigure.message}")
        assertEquals(1, recorded.size, "a signature with no figure was recorded")
    }
}
