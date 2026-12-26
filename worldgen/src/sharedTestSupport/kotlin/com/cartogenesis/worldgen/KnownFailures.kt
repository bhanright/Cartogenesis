package com.cartogenesis.worldgen

import java.io.File

/**
 * A re-armed clause's own failure, with the [signature] that says which failure it is: the list of
 * what the clause found wrong, written out in full with its figures, and compared whole.
 *
 * One class for every module's tests, compiled into each from the shared test support; `:desktop`
 * and `:cartography` name it in their own packages, and `:ui`'s common tests, which cannot see this
 * directory, throw their own and have it turned into this one on the JVM (`heldByTheSharedHelper`).
 * A clause throws this only where the assertion it re-arms has failed, and [KnownFailures.expect]
 * catches it and nothing else.
 */
internal class RecordedViolation(message: String, val signature: String) : AssertionError(message)

/**
 * Clauses that fail today and are kept running, each under the name of the audit finding it
 * records and the signature of the failure it is.
 *
 * The one implementation for every module's tests; `:cartography`'s geometry guard adds its own
 * overloads for a place on the grid beside it and hands its text signatures here. JUnit 4 and the
 * JUnit Platform have no expected-failure marker: `@Ignore` does not run the test and `assertFails`
 * turns it inside out, so a fix would go unnoticed either way. [expect] runs the clause; a
 * [RecordedViolation] with the recorded signature is written to the known-failures report under
 * the finding and the test passes; one with another signature fails, since a different failure has
 * taken the recorded one's place; a clause that does not fail fails the helper with the finding's
 * name and "fixed: arm this clause", so the fix is forced to turn the guard on; and anything else
 * the clause throws propagates as it would anywhere.
 *
 * Where the figures may move ([PinRecords.Mode.MOVING]), another signature and a clause that no
 * longer fails are written to the same report, the first with both signatures, and the test passes:
 * the known failure at another size, or on another world. One that finds something wrong of a kind
 * the recorded signature does not name ([kindsIn]) is another failure beside it, and fails, as
 * whatever else the clause throws does.
 *
 * A signature carries its figure. One with no digit in it ([carriesAFigure]) is refused before the
 * clause runs: a constant such as "the share under the bar" matches a miss of any size, so a
 * known failure recorded that way could get worse without limit and still pass.
 *
 * The report goes to the file named by the system property [REPORT_PROPERTY], which the test task
 * sets and prints once the task has run; without it (a run from an IDE) the line is printed only.
 */
internal object KnownFailures {

    const val REPORT_PROPERTY = "cartogenesis.knownFailures"

    fun expect(finding: String, signature: String, clause: () -> Unit) =
        held(finding, signature, clause, recordable = true, ::toReport)

    /** The same, reporting to [report]: the helper's own test uses it to keep out of the report. */
    fun expect(finding: String, signature: String, clause: () -> Unit, report: (String, String) -> Unit) =
        held(finding, signature, clause, recordable = false, report)

    /**
     * The helper itself. Under record mode ([PinRecords]), and only for a clause reporting to the
     * tier's report, a different signature is recorded as its literal's replacement and the clause
     * passes, and a notice beside it names the finding with the old signature and the new, so that
     * a finding's name, the comment above it and its TODO entry that no longer describe the figure
     * are read at review and not left to drift. A clause that no longer fails is a notice too, since
     * arming it is a decision, and still fails. The helper's own tests report elsewhere, so record
     * mode cannot turn their controls.
     *
     * Where the figures may move, and again only for a [recordable] clause, both are handed to
     * [listed] under a heading instead ([MOVED], [MOVED_AND_SPREAD], [NO_LONGER_FAILS]) and pass,
     * but for a signature with a new kind of violation in it ([kindsIn]), which fails.
     *
     * [callers] are the classes between a test and this object, a module's own helper that hands
     * its clauses on, which record mode steps over to find the literal at the test's call.
     * Internal, and not private, so that record mode's own test (`PinRecordsTest`) can run the
     * recordable path without writing to the tier's report, and the modules' helpers can call it.
     */
    internal fun held(
        finding: String,
        signature: String,
        clause: () -> Unit,
        recordable: Boolean,
        report: (String, String) -> Unit,
        callers: List<Class<*>> = emptyList(),
        listed: (String, String) -> Unit = ::record
    ) {
        if (!carriesAFigure(signature)) throw AssertionError(withoutAFigure(finding, signature))
        val helpers = listOf(KnownFailures::class.java) + callers
        try {
            clause()
        } catch (violation: RecordedViolation) {
            if (violation.signature != signature) {
                val mayMove = recordable && PinRecords.figuresMayMove
                if (mayMove && !carriesAFigure(violation.signature)) throw AssertionError(withoutAFigure(finding, violation.signature))
                if (mayMove && !PinRecords.recording) {
                    val newKinds = kindsIn(violation.signature) - kindsIn(signature)
                    if (newKinds.isNotEmpty()) {
                        throw AssertionError(
                            "$finding: a violation of a kind not recorded, [${newKinds.joinToString("; ")}], " +
                                "[$signature] recorded and [${violation.signature}] found: " + (violation.message ?: "")
                        )
                    }
                    val heading = if (spread(signature, violation.signature)) MOVED_AND_SPREAD else MOVED
                    listed("$heading [$finding]", "[$signature] -> [${violation.signature}]")
                    report(finding, violation.message ?: "")
                    return
                }
                if (mayMove) {
                    PinRecords.staleString("known failure", helpers, signature, violation.signature)
                    PinRecords.notice(
                        "known failure", helpers,
                        "$finding: re-recorded from [$signature] to [${violation.signature}]; read the finding's name, " +
                            "the comment above it and its TODO entry against the new figure"
                    )
                    report(finding, violation.message ?: "")
                    return
                }
                throw AssertionError(
                    "$finding: a different violation in its place, [$signature] recorded and [${violation.signature}] found: " +
                        (violation.message ?: "")
                )
            }
            report(finding, violation.message ?: "")
            return
        }
        if (recordable && PinRecords.mode == PinRecords.Mode.MOVING) {
            listed("$NO_LONGER_FAILS [$finding]", "recorded as [$signature]")
            return
        }
        if (recordable && PinRecords.recording) {
            PinRecords.notice("known failure", helpers, "$finding no longer fails: arm the clause by hand")
        }
        throw AssertionError("$finding fixed: arm this clause")
    }

    /** Whether [signature] holds a figure at all: a digit, which a measured count or share always has. */
    fun carriesAFigure(signature: String): Boolean = signature.any { it.isDigit() }

    /**
     * The kinds of violation [signature] lists: its entries with their numbers blanked, so that one
     * clause failing on two seeds, or by two sizes, is one kind, and two clauses are two.
     */
    private fun kindsIn(signature: String): Set<String> =
        entriesOf(signature).map { it.replace(NUMBER, "#") }.toSet()

    private fun entriesOf(signature: String): List<String> =
        signature.split(ENTRY_BREAK).map { it.trim() }.filter { it.isNotEmpty() }

    /** Whether [found] has more entries than [recorded], or names a seed it does not. */
    private fun spread(recorded: String, found: String): Boolean =
        entriesOf(found).size > entriesOf(recorded).size || (seedsIn(found) - seedsIn(recorded)).isNotEmpty()

    private fun seedsIn(signature: String): Set<String> = SEED.findAll(signature).map { it.groupValues[1] }.toSet()

    private val NUMBER = Regex("""[+-]?(\d[\d,]*(\.\d+)?|NaN|Infinity)""")
    private val ENTRY_BREAK = Regex("""[;|]|, | and """)
    private val SEED = Regex("""seed (\d+)""")

    /** A known failure whose figures alone differ from the recorded ones. */
    const val MOVED = "MOVED"

    /** A known failure with more entries than recorded, or on a seed not recorded: the ones to read first. */
    const val MOVED_AND_SPREAD = "MOVED AND SPREAD"

    /** A known failure whose clause passes, to be armed before the figures are held exactly again. */
    const val NO_LONGER_FAILS = "NO LONGER FAILS"

    private fun withoutAFigure(finding: String, signature: String) =
        "$finding: the signature [$signature] carries no figure, so a miss of any size would match it; " +
            "write what the clause measures into it"

    /** Writes a known failure to the tier's report under its finding. */
    fun toReport(finding: String, detail: String) = record("KNOWN FAILURE [$finding]", detail)

    /** Writes [detail]'s first line to the tier's report under [heading], and echoes a few more. */
    @Synchronized
    fun record(heading: String, detail: String) {
        val line = "$heading ${detail.lines().first()}"
        println(line)
        detail.lines().drop(1).take(DETAIL_LINES).forEach { println("    $it") }
        val path = System.getProperty(REPORT_PROPERTY) ?: return
        val file = File(path)
        file.parentFile?.mkdirs()
        file.appendText(line + "\n")
    }

    /** How many lines of a failure's detail are echoed under its heading. */
    private const val DETAIL_LINES = 6
}
