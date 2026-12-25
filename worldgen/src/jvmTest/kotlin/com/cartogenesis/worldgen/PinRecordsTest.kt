package com.cartogenesis.worldgen

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Record mode ([PinRecords] and [PinRecordRewriter]) shown on a deliberately stale pin: the pin
 * fails as it always has, record mode writes the measured value as its literal's replacement with
 * a notice naming the finding beside both, and once the rewriter has written that into (a copy of)
 * this file the pin holds.
 */
class PinRecordsTest {

    private val measured = "seed 7 at 0.211"

    private fun violation(): Unit = throw RecordedViolation("a seed under the pin", measured)

    /** The stale pin: the call whose literal record mode is to rewrite. */
    private fun stalePin(sink: (String, String) -> Unit) =
        KnownFailures.held(FINDING, "seed 7 at 0.198", ::violation, recordable = true, sink)

    private val reported = ArrayList<String>()
    private val sink = { finding: String, _: String -> reported.add(finding); Unit }

    @Test
    fun `a stale pin fails, is recorded under record mode, and holds once the rewriter writes it`() {
        val stale = under(PinRecords.Mode.EXACT) { assertFailsWith<AssertionError> { stalePin(sink) } }
        assertTrue(stale.message!!.contains("a different violation"), "the stale pin did not fail as a stale pin: ${stale.message}")

        val directory = Files.createTempDirectory("pin-records").toFile()
        try {
            val records = File(directory, "records.jsonl")
            PinRecords.redirectedTo = records
            try {
                stalePin(sink)
            } finally {
                PinRecords.redirectedTo = null
            }
            assertEquals(listOf(FINDING), reported, "under record mode the stale pin should pass and report its finding")
            val written = records.readLines().map(PinRecord::fromJson)
            // The rewrite is never silent: a notice names the finding beside the old figure and the
            // new, so a name that no longer describes its figure is read at review.
            val notice = written.singleOrNull { it.operation == PinRecord.Operation.NOTICE }
            assertTrue(
                notice != null && notice.new.contains(FINDING) && notice.new.contains("[seed 7 at 0.198]") && notice.new.contains("[$measured]"),
                "record mode rewrote the signature without a notice naming the finding, the old and the new: $written"
            )
            val record = written.single { it.operation != PinRecord.Operation.NOTICE }
            val source = File(record.file)
            assertEquals("PinRecordsTest.kt", source.name, "the record names the wrong file: ${record.file}")
            val pinLine = source.readLines().indexOfFirst { it.contains("\"seed 7 at 0.198\", ::violation") } + 1
            assertEquals(pinLine, record.line, "the record names the wrong line")
            assertEquals(PinRecord.Operation.STRING_LITERAL, record.operation)
            assertEquals("seed 7 at 0.198", record.old)
            assertEquals(measured, record.new)
            assertTrue(record.test.startsWith("PinRecordsTest."), "the record names the wrong test: ${record.test}")

            val copy = File(directory, "PinRecordsTest.kt")
            source.copyTo(copy)
            val outcome = PinRecordRewriter.apply(listOf(record.copy(file = copy.absolutePath)), write = true)
            assertEquals(1, outcome.changes.size, "the rewriter changed ${outcome.changes}, refused ${outcome.refusals}")
            val rewrittenLine = copy.readLines()[pinLine - 1]
            assertEquals(source.readLines()[pinLine - 1].replace("0.198", "0.211"), rewrittenLine, "the rewriter changed more than the literal")
            val rewritten = PinRecordRewriter.stringLiterals(rewrittenLine).first().value!!
            KnownFailures.held(FINDING, rewritten, ::violation, recordable = false, sink)
            assertEquals(listOf(FINDING, FINDING), reported, "the rewritten pin does not hold")
        } finally {
            directory.deleteRecursively()
        }
    }

    /**
     * Where the figures may move, the stale pin passes and is listed with both its figures, a
     * same failure on another seed is set apart from a moved number, and a clause that no longer
     * fails is listed too. Held exactly, each of the three fails. A second kind of violation beside
     * the recorded one, whatever the clause throws besides its own violation, and a signature that
     * measures nothing, fail in both.
     */
    @Test
    fun `figures that may move are listed and pass, and nothing else does`() {
        val listed = ArrayList<String>()
        fun held(clause: () -> Unit) = KnownFailures.held(
            FINDING, "seed 7 at 0.198", clause, recordable = true, sink, listed = { heading, detail -> listed.add("$heading $detail") }
        )
        val moved = { throw RecordedViolation("a seed under the pin", measured) }
        val another = { throw RecordedViolation("two seeds under the pin", "seed 7 at 0.198, seed 42 at 0.150") }
        val anotherKind = { throw RecordedViolation("a seed under the pin and the mean over it", "seed 7 at 0.198; the mean 0.5") }
        val unmeasured = { throw RecordedViolation("a seed under the pin", "a seed") }

        under(PinRecords.Mode.EXACT) {
            for (clause in listOf(moved, another, anotherKind, { })) assertFailsWith<AssertionError> { held(clause) }
        }
        assertEquals(emptyList(), listed + reported, "a pin held exactly was let through")

        under(PinRecords.Mode.MOVING) {
            held(moved)
            held(another)
            held { }
            val refused = assertFailsWith<AssertionError> { held(anotherKind) }
            assertTrue(refused.message!!.contains("[the mean #]"), "refused as: ${refused.message}")
            assertFailsWith<AssertionError> { held(unmeasured) }
            assertFailsWith<AssertionError> { held { assertEquals(1, 2) } }
            assertFailsWith<IllegalStateException> { held { error("setup") } }
        }
        assertEquals(
            listOf(
                "MOVED [$FINDING] [seed 7 at 0.198] -> [$measured]",
                "MOVED AND SPREAD [$FINDING] [seed 7 at 0.198] -> [seed 7 at 0.198, seed 42 at 0.150]",
                "NO LONGER FAILS [$FINDING] recorded as [seed 7 at 0.198]"
            ),
            listed
        )
        assertEquals(listOf(FINDING, FINDING), reported, "the two that still fail are known failures still")
    }

    private fun <T> under(mode: PinRecords.Mode, block: () -> T): T {
        PinRecords.forced = mode
        try {
            return block()
        } finally {
            PinRecords.forced = null
        }
    }

    /**
     * A pin written as literals joined over several lines, and a render record's number, the two
     * shapes a pin takes besides one literal: each rewritten in place and nothing else moved.
     */
    @Test
    fun `the rewriter rewrites a joined literal and a number in place`() {
        val before = """
            |        KnownFailures.expect(
            |            DIAGNOSTIC_VIEWS_STYLED,
            |            "ELEVATION: the coast, the relief; " +
            |                "BIOMES: the coast, the rivers"
            |        ) {
            |        MapStyle.SCROLL to -595599251,
            |        MapStyle.MARS to 1249990086,
            |""".trimMargin()
        val after = """
            |        KnownFailures.expect(
            |            DIAGNOSTIC_VIEWS_STYLED,
            |            "ELEVATION: the coast, the relief; " +
            |                "BIOMES: the coast, the lakes, the rivers"
            |        ) {
            |        MapStyle.SCROLL to 20260930,
            |        MapStyle.MARS to 1249990086,
            |""".trimMargin()
        val directory = Files.createTempDirectory("pin-records").toFile()
        try {
            val file = File(directory, "Pins.kt").apply { writeText(before) }
            val records = listOf(
                PinRecord(
                    "known failure", PinRecord.Operation.STRING_LITERAL, "test", file.absolutePath, 1, "",
                    "ELEVATION: the coast, the relief; BIOMES: the coast, the rivers",
                    "ELEVATION: the coast, the relief; BIOMES: the coast, the lakes, the rivers"
                ),
                PinRecord("render hash", PinRecord.Operation.CODE_TOKEN, "test", file.absolutePath, 0, "MapStyle.SCROLL to ", "-595599251", "20260930")
            )
            val outcome = PinRecordRewriter.apply(records, write = true)
            assertEquals(2, outcome.changes.size, "refused: ${outcome.refusals}")
            assertEquals(after, file.readText())
            val again = PinRecordRewriter.apply(records, write = false)
            assertEquals(0 to 2, again.changes.size to again.refusals.size, "a second pass still found a pin to change")
        } finally {
            directory.deleteRecursively()
        }
    }

    private companion object {
        const val FINDING = "record mode's control finding"
    }
}
