package com.cartogenesis.ui

import com.cartogenesis.worldgen.GenerationStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

/**
 * How the application's generations end and follow one another: see [GenerationRuns].
 *
 * The pipeline is stood in for by work that throws, or that will not hear a cancellation until the
 * test lets it go, which is how blocking arithmetic behaves between two of its checks.
 *
 * Shown failing first with the holder as the application had it: with no catch, the first test
 * failed on the stage's own exception, which on the desktop closed the window; with no wait, the
 * second and third failed on a generation that began while the one before it was still running.
 * The third was also shown failing with the wait made cancellable, which a chain of restarts gets
 * through without waiting.
 */
class GenerationRunsTest {

    @Test
    fun `a generation that fails ends in a sentence naming the stage, and the controls come back`() = runTest {
        val runs = GenerationRuns()
        var line: String? = "not ended"
        launch {
            line = runs.run {
                reached(GenerationStage.TECTONICS)
                reached(GenerationStage.CLIMATE)
                throw IllegalStateException("the air would not settle")
            }
        }.join()
        assertEquals("Generation failed at climate: the air would not settle.", line)
        assertNull(runs.running, "a failed generation left Stop on screen")
        assertNull(runs.reached)

        // The message is `require`'s own, full stop and all: the sentence ends in one, not two.
        launch {
            line = runs.run {
                reached(GenerationStage.LANDMARKS)
                drawing()
                throw IllegalArgumentException("Failed requirement.")
            }
        }.join()
        assertEquals("The world was made but could not be drawn: Failed requirement.", line)

        // A cancellation that is not this generation's stop is a failure by another name, and said.
        line = "not ended"
        launch {
            line = runs.run {
                reached(GenerationStage.OCEAN)
                throw CancellationException("the device gave up waiting")
            }
        }.join()
        assertEquals("Generation failed at ocean currents: the device gave up waiting.", line)
        assertNull(runs.running)
    }

    @Test
    fun `a generation begun while the last is unwinding waits for it`() = runTest {
        val runs = GenerationRuns()
        val letGo = CompletableDeferred<Unit>()
        var firstEnded = false
        var secondStarted = false
        val first = launch {
            runs.run {
                try {
                    withContext(NonCancellable) { letGo.await() }
                } finally {
                    firstEnded = true
                }
            }
        }
        try {
            runCurrent()
            // What a settings change does: the effect's coroutine is cancelled and the next one begins.
            first.cancel()
            val second = launch { runs.run { secondStarted = true } }
            runCurrent()
            assertFalse(secondStarted, "the next generation began while the last was still running")
            assertSame(second, runs.running, "Stop is the next generation's from the moment it is asked for")

            letGo.complete(Unit)
            second.join()
            assertTrue(firstEnded && secondStarted)
            assertNull(runs.running)
        } finally {
            // Let go whatever happened, or a failed assertion leaves the first run waiting and the
            // test waiting for it.
            letGo.complete(Unit)
        }
    }

    @Test
    fun `a chain of restarts waits for the first`() = runTest {
        val runs = GenerationRuns()
        val letGo = CompletableDeferred<Unit>()
        var firstEnded = false
        var secondStarted = false
        var thirdStarted = false
        val first = launch {
            runs.run {
                try {
                    withContext(NonCancellable) { letGo.await() }
                } finally {
                    firstEnded = true
                }
            }
        }
        try {
            runCurrent()
            first.cancel()
            val second = launch { runs.run { secondStarted = true } }
            runCurrent()
            // Two settings changes in a row: the second's generation is cancelled while it waits.
            second.cancel()
            val third = launch { runs.run { thirdStarted = true } }
            runCurrent()
            assertFalse(thirdStarted, "a generation began while the one two before it was still running")

            letGo.complete(Unit)
            third.join()
            assertTrue(firstEnded && thirdStarted)
            assertFalse(secondStarted, "a generation cancelled while it waited went on to run")
            assertNull(runs.running)
        } finally {
            letGo.complete(Unit)
        }
    }
}
