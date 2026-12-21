package com.cartogenesis.ui

/**
 * A re-armed clause's own failure, with the [signature] that says which failure it is: the list of
 * what the clause found wrong, written out in full with its figures, and compared whole.
 *
 * This module's own, because its tests are common code and cannot see the shared test support's
 * `RecordedViolation`; on the JVM [heldByTheSharedHelper] turns it into that one. A clause throws
 * this only where the assertion it re-arms has failed, and [KnownFailures.expect] catches it and
 * nothing else.
 */
internal class RecordedViolation(message: String, val signature: String) : AssertionError(message)

/**
 * Clauses that fail today and are kept running, each under the name of the finding it records and
 * the signature of the failure it is.
 *
 * Not a twin of the helper the other modules share but a door to it: common code cannot see the
 * shared test support, so each call is handed on through [heldByTheSharedHelper], whose JVM side
 * runs the shared helper (`com.cartogenesis.worldgen.KnownFailures`), and this module's known
 * failures behave as every other module's do, record mode and the refusal of a signature without a
 * figure included. [KnownFailuresTest] holds the door to the shared helper's behavior.
 */
internal object KnownFailures {

    fun expect(finding: String, signature: String, clause: () -> Unit) =
        heldByTheSharedHelper(finding, signature, clause, report = null)

    /** The same, reporting to [report]: the helper's own test uses it to keep out of the report. */
    fun expect(finding: String, signature: String, clause: () -> Unit, report: (String, String) -> Unit) =
        heldByTheSharedHelper(finding, signature, clause, report)
}

/**
 * Runs [clause] under the shared known-failure helper, as the finding [finding] with [signature]:
 * to the tier's report and under record mode where [report] is null, and to [report] alone
 * otherwise. A platform with no shared test support (the browser's, were it restored) supplies its
 * own.
 */
internal expect fun heldByTheSharedHelper(
    finding: String,
    signature: String,
    clause: () -> Unit,
    report: ((String, String) -> Unit)?
)
