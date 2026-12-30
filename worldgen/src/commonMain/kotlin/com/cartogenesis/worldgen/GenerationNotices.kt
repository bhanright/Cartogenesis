package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.PartialWorld
import com.cartogenesis.worldgen.model.WorldMap
import kotlinx.serialization.Serializable
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

/**
 * A capped iteration that stopped at its cap before it settled, in one generation.
 *
 * The pipeline's iterations run to a ceiling and use a fallback or their last iterate when they reach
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
    /**
     * The notice as one line, the stage's short label first, for the log and for a reader of the
     * application: the figure to three digits, which is more than it is good for.
     */
    override fun toString(): String =
        "${stage.shortLabel}: $loop stopped at its cap of $cap $capUnit unsettled; $measure: ${toThreeDigits(reached)}, " +
            "where under $settledBelow is settled" + (if (also.isEmpty()) "" else "; $also") + "."

    /** [value] rounded to three significant digits; zero, and what is not a finite number, as it stands. */
    private fun toThreeDigits(value: Double): Double {
        if (value == 0.0 || !value.isFinite()) return value
        val placesKept = 2 - floor(log10(abs(value))).toInt()
        // Divided by a whole power of ten where there are decimals to keep: multiplying by a tenth's,
        // which no double holds exactly, would bring back the long tail this takes off.
        val scale = 10.0.pow(abs(placesKept))
        return if (placesKept >= 0) round(value * scale) / scale else round(value / scale) * scale
    }
}

/**
 * One notice about a world, kept with the world: the [line] a log would print for it, under the
 * [stage] whose result it is about.
 *
 * The words and not the figures, because a figure here can be not a number ([UnsettledLoop.reached]),
 * which JSON has no way to write.
 */
@Serializable
data class WorldNotice(val stage: GenerationStage, val line: String)

/**
 * The notices of one generation: every capped iteration that stopped unsettled ([UnsettledLoop]).
 *
 * A caller that wants them makes one of these for a generation and hands it to
 * [WorldGenerationEngine.generate], as it hands a [LayerCapture]; the stages fill it in as they run
 * and the caller reads [unsettledLoops] and [routingFallbacks] when the generation returns. It belongs to that one
 * generation and to nothing else: no stage keeps one, so nothing a generation reported is there
 * for the next. A stage reused from `previous` rather than run reports nothing, so the notices
 * are whole only for a fresh generation; [about] is what puts a reused stage's own back.
 *
 * Filled from whatever threads the stages work on: a notice is added by replacing the list
 * whole, so every reader sees a list that is complete as far as it goes.
 */
@OptIn(ExperimentalAtomicApi::class)
class GenerationNotices {

    // The ceiling depends on flat size. Keep the cap and residual from the same solve.
    private data class FlatSummary(
        val capped: Int = 0,
        val worst: UnsettledLoop? = null,
        val other: Int = 0,
        val example: String? = null
    ) {
        fun record(hit: UnsettledLoop): FlatSummary {
            val replace = worst == null || hit.reached.compareTo(worst.reached) > 0
            return copy(capped = capped + 1, worst = if (replace) hit else worst)
        }

        fun notice(): UnsettledLoop? {
            val hit = worst ?: return null
            val extra = if (other == 0) "" else ", $other other fallbacks including $example"
            return UnsettledLoop(
                hit.stage, hit.loop, hit.cap, hit.capUnit, hit.measure, hit.reached, hit.settledBelow,
                "${capped + other} flat fallbacks across routing passes ($capped capped$extra). ${hit.also}"
            )
        }
    }

    private val flats = AtomicReference<Map<GenerationStage, FlatSummary>>(emptyMap())

    /** Stages with only numerical or placement failures. Mixed failures share the cap notice. */
    val routingFallbacks: List<String> get() = fallbackNotices.map { it.line }

    private val fallbackNotices: List<WorldNotice> get() = flats.load().mapNotNull { (stage, summary) ->
        if (summary.capped > 0) null
        else WorldNotice(
            stage, "${stage.shortLabel}: ${summary.other} flat fallbacks across routing passes. ${summary.example}"
        )
    }

    /** Everything this generation's own stages reported, in the order the engine prints it. */
    val reported: List<WorldNotice>
        get() = unsettledLoops.map { WorldNotice(it.stage, it.toString()) } + fallbackNotices

    /**
     * Every notice about [made], the world this generation made, in stage order: what its stages
     * [reported], and for each stage reused from [previous], what was [known] of that world.
     *
     * A reused stage's result is the last world's own, unsettled where that one was, and says
     * nothing on being handed over; without this a change of the realm count would take the
     * climate's notice off a climate that had not changed. A stage was reused when the two worlds
     * hold the same object, which is what the engine's reuse is.
     */
    fun about(made: WorldMap, previous: PartialWorld?, known: List<WorldNotice>): List<WorldNotice> {
        val carried = if (previous == null) emptyList() else known.filter { made.resultOf(it.stage) === previous.resultOf(it.stage) }
        return (carried + reported).sortedBy { it.stage.ordinal }
    }

    private fun PartialWorld.resultOf(stage: GenerationStage): Any? = when (stage) {
        GenerationStage.TERRAIN -> terrain
        GenerationStage.TECTONICS -> plates
        GenerationStage.EROSION -> erosion
        GenerationStage.SEA_LEVEL -> sea
        GenerationStage.OCEAN -> ocean
        GenerationStage.CLIMATE -> climate
        GenerationStage.RIVERS -> rivers
        GenerationStage.NATIONS -> nations
        GenerationStage.CULTURES -> cultures
        GenerationStage.LANDMARKS -> landmarks
    }

    private inline fun updateFlats(stage: GenerationStage, change: (FlatSummary) -> FlatSummary) {
        while (true) {
            val before = flats.load()
            val next = change(before[stage] ?: FlatSummary())
            if (flats.compareAndSet(before, before + (stage to next))) return
        }
    }

    internal fun flatCap(hit: UnsettledLoop) = updateFlats(hit.stage) { it.record(hit) }

    internal fun routingFallback(stage: GenerationStage, message: String) = updateFlats(stage) {
        it.copy(other = it.other + 1, example = it.example ?: message)
    }

    private val gathered = AtomicReference<List<UnsettledLoop>>(emptyList())

    /** Capped loops in report order, followed by one flat solver summary per affected stage. */
    val unsettledLoops: List<UnsettledLoop> get() = gathered.load() + flats.load().values.mapNotNull { it.notice() }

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

    internal fun routingFallback(message: String) = notices.routingFallback(stage, message)

    internal fun flatCap(cap: Int, residual: Double, target: Double, cell: Int, size: Int) {
        notices.flatCap(
            UnsettledLoop(
                stage, "the flat potential solver", cap, "iterations", "worst relative residual",
                residual, target, "The flat at cell $cell ($size cells) kept the staircase"
            )
        )
    }

    /** Reports that [loop] ran its [cap] iterations and stopped unsettled; the arguments are [UnsettledLoop]'s. */
    internal fun unsettled(loop: String, cap: Int, capUnit: String, measure: String, reached: Double, settledBelow: Double, also: String = "") {
        notices.add(UnsettledLoop(stage, loop, cap, capUnit, measure, reached, settledBelow, also))
    }
}
