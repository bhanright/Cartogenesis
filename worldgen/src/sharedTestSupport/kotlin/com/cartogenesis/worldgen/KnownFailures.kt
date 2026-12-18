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
        callers: List<Class<*>> = emptyList()
    ) {
        if (!carriesAFigure(signature)) throw AssertionError(withoutAFigure(finding, signature))
        val helpers = listOf(KnownFailures::class.java) + callers
        try {
            clause()
        } catch (violation: RecordedViolation) {
            if (violation.signature != signature) {
                if (recordable && PinRecords.recording) {
                    if (!carriesAFigure(violation.signature)) throw AssertionError(withoutAFigure(finding, violation.signature))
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
        if (recordable && PinRecords.recording) {
            PinRecords.notice("known failure", helpers, "$finding no longer fails: arm the clause by hand")
        }
        throw AssertionError("$finding fixed: arm this clause")
    }

    /** Whether [signature] holds a figure at all: a digit, which a measured count or share always has. */
    fun carriesAFigure(signature: String): Boolean = signature.any { it.isDigit() }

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
