package com.cartogenesis.desktop

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.opentest4j.TestAbortedException

/*
 * The two reasons a test here stands aside, each reported as a skip rather than as a pass.
 *
 * A test that returned early used to pass, so a run on a machine with no graphics device, or one
 * that did not ask for the benchmarks, counted every such case as checked. JUnit reports an aborted
 * test as skipped, so the count now says which of them did not run.
 */

/**
 * Ends the calling test as skipped, because this machine has no graphics device.
 *
 * A headless runner is not a broken build, so this is not a failure; but a kernel nothing compared
 * with the processor has not been checked either. [unavailableBecause] is the probe's own reason,
 * and is carried into the skip's message.
 */
internal fun skipWithoutDevice(unavailableBecause: String?): Nothing =
    throw TestAbortedException("no graphics device here: $unavailableBecause")

/**
 * The [accelerator] a probe found, or a skip when this machine has no graphics context at all.
 *
 * Every probe reports "no accelerator" both for a machine with no device and for a device whose
 * driver would not compile or link the kernel. Only the first is a reason to stand aside: the
 * second is the fault the parity tests exist to catch, so where `GlContext` holds a context the
 * missing [kernel] is thrown as a failure, with the probe's [unavailableBecause].
 */
internal fun <Accelerator : Any> acceleratorOrSkip(
    kernel: String,
    accelerator: Accelerator?,
    unavailableBecause: String?
): Accelerator {
    accelerator?.let { return it }
    if (GlContext.ensure().device != null) {
        throw AssertionError("this machine has an OpenGL context but no $kernel: $unavailableBecause")
    }
    skipWithoutDevice(unavailableBecause)
}

/**
 * Skips the calling test unless the run asked for measurements with `-Pbenchmark=true`, which
 * `desktop/build.gradle.kts` hands the test JVM as the `cartogenesis.benchmark` property.
 */
internal fun skipUnlessBenchmarking() {
    assumeTrue(
        System.getProperty("cartogenesis.benchmark") == "true",
        "run with -Pbenchmark=true to measure"
    )
}
