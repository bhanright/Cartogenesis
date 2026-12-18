package com.cartogenesis.worldgen

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * A capped iteration that stopped at its cap before it settled, in one generation.
 *
 * The pipeline's iterations each run to a ceiling and hand on their last iterate when they reach
 * it, so that a world whose loop will not settle is still a world. This is what says that it
 * happened: which [loop] of which [stage], the [cap] it stopped at, and how far from settled it
 * stood there, as [reached] against [settledBelow] in the terms [measure] names. The world is the
 * same world whether anyone reads this or not.
 */
class UnsettledLoop(
    /** The stage whose run of the loop this was. */
    val stage: GenerationStage,
    /** The loop, as the noun a sentence can start with after the stage's: "the moisture march". */
    val loop: String,
    /** The most iterations the loop runs, which it ran. */
    val cap: Int,
    /** What one iteration of the loop is called, in the plural: "laps". */
    val capUnit: String,
    /** What [reached] and [settledBelow] measure, as a noun phrase. */
    val measure: String,
    /** The measure where the loop stopped; not a number where the loop had none to give. */
    val reached: Double,
    /** What the measure has to be under for the loop to have settled. */
    val settledBelow: Double,
    /** What else the loop has to say about where it stopped, as a sentence without its period; empty when nothing. */
    val also: String = ""
) {
    /** The notice as one line of a log, the stage's short label first. */
    override fun toString(): String =
        "${stage.shortLabel}: $loop stopped at its cap of $cap $capUnit unsettled; $measure: $reached, " +
            "where under $settledBelow is settled" + (if (also.isEmpty()) "" else "; $also") + "."
}

/**
 * The notices of one generation: every capped iteration that stopped unsettled ([UnsettledLoop]).
 *
 * A caller that wants them makes one of these for a generation and hands it to
 * [WorldGenerationEngine.generate], as it hands a [LayerCapture]; the stages fill it in as they run
 * and the caller reads [unsettledLoops] when the generation returns. It belongs to that one
 * generation and to nothing else: no stage keeps one, so nothing a generation reported is there
 * for the next. A stage reused from `previous` rather than run reports nothing, so the notices
 * are whole only for a fresh generation.
 *
 * Filled from whatever threads the stages work on: a notice is added by replacing the list
 * whole, so every reader sees a list that is complete as far as it goes.
 */
@OptIn(ExperimentalAtomicApi::class)
class GenerationNotices {

    private val gathered = AtomicReference<List<UnsettledLoop>>(emptyList())

    /** Every loop that stopped at its cap unsettled so far, in the order they were reported. */
    val unsettledLoops: List<UnsettledLoop> get() = gathered.load()

    /** Where [stage]'s loops report to this generation. */
    internal fun during(stage: GenerationStage): StageNotices = StageNotices(this, stage)

    internal fun add(notice: UnsettledLoop) {
        while (true) {
            val before = gathered.load()
            if (gathered.compareAndSet(before, before + notice)) return
        }
    }
}

/**
 * Where one stage's loops report what they have to tell the generation's caller: a
 * [GenerationNotices] and the stage the report is made under, which a loop cannot know for
 * itself because the same march runs under three stages.
 *
 * Handed down to a loop beside its other observers and null for every caller that has not asked,
 * which costs the loop one null check where it stops. Safe to report to from any thread.
 */
class StageNotices internal constructor(private val notices: GenerationNotices, val stage: GenerationStage) {

    /** Reports that [loop] ran its [cap] iterations and stopped unsettled; the arguments are [UnsettledLoop]'s. */
    internal fun unsettled(loop: String, cap: Int, capUnit: String, measure: String, reached: Double, settledBelow: Double, also: String = "") {
        notices.add(UnsettledLoop(stage, loop, cap, capUnit, measure, reached, settledBelow, also))
    }
}
