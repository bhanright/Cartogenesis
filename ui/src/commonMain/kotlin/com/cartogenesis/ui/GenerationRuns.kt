package com.cartogenesis.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cartogenesis.worldgen.GenerationStage
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

/**
 * The application's generations: which one is under way, how far it has got, and how one ends.
 *
 * Kept out of the composition so that its two promises can be asked of it directly
 * (`GenerationRunsTest`):
 *
 * - A generation that fails ends in a sentence naming the stage it failed at. The exception used
 *   to leave the effect it ran in, and on the desktop an exception out of an effect goes to the
 *   window's handler, which shows an error dialog and then closes the window: the world on screen,
 *   and every unsaved edit to it, went with a world the reader did not have yet.
 * - A generation started while the one it replaces is still unwinding waits for it. A settings
 *   change cancels the effect and starts the next at once, and cancelling is only a request: the
 *   pipeline is blocking arithmetic that hears it at its next check, so the two used to run side by
 *   side, each holding a whole world's working set.
 */
internal class GenerationRuns {

    /**
     * The generation now running, and the whole of what Stop cancels. Null when none is.
     *
     * Exports keep state of their own and never set this, so a Stop button is never a button for
     * something else, and an export's end never puts a running generation's controls back.
     */
    var running: Job? by mutableStateOf(null)
        private set

    /** Which stage the running generation has reached, so a stop can say where it was stopped. */
    var reached: GenerationStage? by mutableStateOf(null)
        private set

    /** The sentence of the stage under way, for the banner. */
    val stage: String? get() = reached?.label

    /** The last generation begun, finished or not: the one the next must wait for. */
    private var latest: Job? = null

    /** What one generation tells the holder as it goes, which reaches the screen only while it is the current one. */
    inner class Run internal constructor(private val job: Job) {

        internal var stageHere: GenerationStage? = null
            private set

        internal var drawingStarted = false
            private set

        /** The pipeline has begun [stage]. */
        fun reached(stage: GenerationStage) {
            stageHere = stage
            if (running === job) this@GenerationRuns.reached = stage
        }

        /** The world is made and is being drawn: a failure from here on is the drawing's, not a stage's. */
        fun drawing() {
            drawingStarted = true
        }
    }

    /**
     * Runs [work] as the generation, once the one begun before it has unwound, and returns null when
     * it finished or the sentence saying where and why it failed. A generation stopped or replaced
     * unwinds as its own cancellation, which is thrown on.
     *
     * Called from the coroutine that is the generation: its job is what [running] holds and Stop
     * cancels, and the job the next call waits for.
     */
    suspend fun run(work: suspend Run.() -> Unit): String? {
        val job = currentCoroutineContext().job
        val before = latest
        latest = job
        running = job
        reached = null
        val run = Run(job)
        try {
            if (before != null && before !== job) {
                // Cancelled already when a settings change replaced it, and cancelled here for any
                // other way in. The wait cannot itself be cancelled: a generation cancelled while it
                // waits must still not end before the one it waits for, or the one after it would
                // wait for a job that is over and begin beside the one still running.
                before.cancel()
                withContext(NonCancellable) { before.join() }
                currentCoroutineContext().ensureActive()
            }
            run.work()
            return null
        } catch (failure: Throwable) {
            // A failure met while the generation was being stopped is the stop's, and says nothing:
            // this throws the generation's own cancellation on. A cancellation that reaches here
            // while the generation is still wanted is not a stop, whatever it is called (a device's
            // own timeout is one), and is reported like any other failure rather than ending the
            // generation with nothing said.
            currentCoroutineContext().ensureActive()
            // The status line has room for the reason; the stack is for whoever reads the log.
            failure.printStackTrace()
            return failureLine(failure, run.stageHere, run.drawingStarted)
        } finally {
            // In a `finally` because the settings have to come back whichever way this ended, and
            // the way that matters is the throw a cancelled coroutine unwinds with. Writing a
            // snapshot value is not a suspending call, so it still works after the cancellation.
            //
            // Guarded on this run still being the current one: a settings change cancels this
            // effect and starts the next before this one's unwinding gets the thread back, and
            // clearing then would put the interface back to idle over a generation still running.
            if (running === job) {
                running = null
                reached = null
            }
        }
    }

    companion object {

        /** What the status line says of a generation that threw [failure] at [stage], or while [drawing] what it made. */
        internal fun failureLine(failure: Throwable, stage: GenerationStage?, drawing: Boolean): String {
            // Without the full stop a `require` or a `check` ends its own message with: the line
            // ends in one either way.
            val why = (failure.message?.takeIf { it.isNotBlank() } ?: failure::class.simpleName.orEmpty()).trimEnd('.')
            return when {
                drawing -> "The world was made but could not be drawn: $why."
                stage != null -> "Generation failed at ${stage.shortLabel}: $why."
                else -> "Generation failed: $why."
            }
        }
    }
}
