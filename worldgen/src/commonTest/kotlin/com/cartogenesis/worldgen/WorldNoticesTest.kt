package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.minutes

/**
 * What is known of a world whose stages were partly reused: [GenerationNotices.about].
 *
 * A generation hears only from the stages it runs, and most of what a reader changes re-runs the
 * last few. The notices here are put in by hand under the stages that would report them; which
 * stages were reused is the engine's own doing, on two real worlds.
 *
 * Shown failing on an [GenerationNotices.about] that answers with what this generation reported and
 * no more, which took the climate's notice off a climate that had not changed, and on one that keeps
 * everything known, which left the realms' notice on realms that had been drawn again.
 */
class WorldNoticesTest {

    private val config = WorldGenConfig.forRows(seed = 42L, rows = 32)

    private fun known(vararg stages: GenerationStage) = stages.map { WorldNotice(it, "the last world's ${it.shortLabel}") }

    @Test
    fun `a reused stage keeps its notice and a stage run again answers for itself`() = runTest(timeout = 5.minutes) {
        val last = WorldGenerationEngine.generate(config)
        val lastKnown = known(GenerationStage.OCEAN, GenerationStage.CLIMATE, GenerationStage.NATIONS)

        // A change of the realm count: the climate is the last world's own and the realms are not.
        val realmsMoved = generatedAfter(last, config.copy(nations = config.nations.copy(nationCount = config.nations.nationCount + 5)))
        assertSame(last.climate, realmsMoved.climate, "the engine no longer reuses the climate here, so this asks nothing")
        assertNotSame(last.nations, realmsMoved.nations)
        assertEquals(known(GenerationStage.OCEAN, GenerationStage.CLIMATE), GenerationNotices().about(realmsMoved, last, lastKnown))

        // A change of the climate: everything from the ocean on was run again, and what the new
        // march said stands in place of what the old one did.
        val climateMoved = generatedAfter(
            last, config.copy(climate = config.climate.copy(rainShadowScale = config.climate.rainShadowScale * 1.5f))
        )
        assertNotSame(last.climate, climateMoved.climate)
        val notices = GenerationNotices()
        notices.during(GenerationStage.CLIMATE).unsettled("the moisture march", 40, "laps", "the rain's change", Double.NaN, 0.01)
        val said = notices.about(climateMoved, last, lastKnown).single()
        assertEquals(GenerationStage.CLIMATE, said.stage)
        assertEquals(notices.unsettledLoops.single().toString(), said.line)
    }

    @Test
    fun `notices stand in stage order whichever world they came from`() = runTest(timeout = 5.minutes) {
        val last = WorldGenerationEngine.generate(config)
        val again = generatedAfter(last, config)
        val notices = GenerationNotices()
        notices.during(GenerationStage.RIVERS).routingFallback("The flat at cell 7 kept the staircase")
        notices.during(GenerationStage.EROSION).unsettled("the moisture march", 40, "laps", "the rain's change", 0.02, 0.01)
        assertEquals(
            listOf(GenerationStage.EROSION, GenerationStage.OCEAN, GenerationStage.RIVERS),
            notices.about(again, last, known(GenerationStage.OCEAN)).map { it.stage }
        )
        // With no world before this one there is nothing of its to keep.
        assertEquals(
            listOf(GenerationStage.EROSION, GenerationStage.RIVERS),
            notices.about(again, null, known(GenerationStage.OCEAN)).map { it.stage }
        )
    }

    /** The line is read in the application, where a double's seventeen digits said nothing more than three. */
    @Test
    fun `a notice gives its figure to three digits`() {
        fun lineOf(reached: Double) =
            UnsettledLoop(GenerationStage.CLIMATE, "the moisture march", 40, "laps", "the change", reached, 0.01).toString()
        mapOf(
            0.11388038553843816 to "0.114", 0.02406436281963343 to "0.0241", 12.3456 to "12.3", 0.0 to "0.0", Double.NaN to "NaN"
        ).forEach { (reached, words) ->
            assertEquals(
                "climate: the moisture march stopped at its cap of 40 laps unsettled; the change: $words, where under 0.01 is settled.",
                lineOf(reached)
            )
        }
    }

    private suspend fun generatedAfter(last: WorldMap, config: WorldGenConfig): WorldMap =
        WorldGenerationEngine.generate(config, previous = last, notices = GenerationNotices())
}
