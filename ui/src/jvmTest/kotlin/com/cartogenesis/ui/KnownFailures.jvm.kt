package com.cartogenesis.ui

import com.cartogenesis.worldgen.KnownFailures as SharedKnownFailures
import com.cartogenesis.worldgen.RecordedViolation as SharedRecordedViolation
import java.lang.invoke.MethodHandles

/**
 * The shared test support's helper, with this module's [RecordedViolation] turned into the shared
 * one so that the shared helper catches it. Record mode steps over this file and [KnownFailures] to
 * find the literal at the test's call.
 */
internal actual fun heldByTheSharedHelper(
    finding: String,
    signature: String,
    clause: () -> Unit,
    report: ((String, String) -> Unit)?
) {
    val callers = listOf(KnownFailures::class.java, MethodHandles.lookup().lookupClass())
    val translated = {
        try {
            clause()
        } catch (violation: RecordedViolation) {
            throw SharedRecordedViolation(violation.message ?: "", violation.signature)
        }
    }
    SharedKnownFailures.held(finding, signature, translated, recordable = report == null, report ?: SharedKnownFailures::toReport, callers)
}
