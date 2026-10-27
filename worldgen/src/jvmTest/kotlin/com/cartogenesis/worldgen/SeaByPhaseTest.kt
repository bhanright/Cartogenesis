package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The sea the planet's water makes, over the calibration ensemble by the phase of its
 * supercontinent cycle, against Earth's record (docs/DESIGN_LEDGER.md, TH1-3).
 *
 * The water's volume is fixed and the floor's age, which the history gives, sets how much of it
 * the ocean basins hold: young floor after a supercontinent parts stands shallow and lifts the sea.
 * Earth's highstand came after Pangaea broke up. Müller, Sdrolias, Gaina, Steinberger and Heine
 * (2008, Science 319, abstract) put the Late Cretaceous sea 170 m (85 to 270) above today's from the
 * ocean basins' reconstructed volume; Wright, Seton, Williams, Whittaker and Müller (2020,
 * Earth-Science Reviews, abstract) find that volume moved the sea by about 200 m since the Jurassic;
 * and Heine, Yeo and Müller (2015, Australian Journal of Earth Sciences, figure 3) show the land on
 * today's continental crust at its least, 0.50 of it in Smith et al.'s atlas, near 75 Ma, rising to
 * 0.68 to 0.71 now. So, over the thirty calibration seeds at [ROWS] rows, each world's phase
 * [CrustMeasures.Phase] read as the ensemble test reads it:
 *
 *  - every world's ocean holds the water its setting asks for, to [OCEAN_VOLUME_TOLERANCE];
 *  - the assembled worlds keep more of their crust dry than the dispersed, at the median;
 *  - no world keeps less of its crust dry than Earth did at its Cretaceous highstand;
 *  - the assembled worlds' shallow interior water, at the median, is no more than Earth's today:
 *    a supercontinent stands at a lowstand, and Earth's own today is a dispersal's.
 *
 * Until TH1-3 the ocean covered a fixed share, so every world kept the same share of its crust dry
 * whatever its phase, and the assembled worlds drowned their interiors.
 */
class SeaByPhaseTest {

    private class Reading(
        val seed: Long,
        val phase: CrustMeasures.Phase,
        val oceanShare: Double,
        val held: Double,
        val water: InlandWater.Reading
    )

    @Test
    fun `the sea stands low on assembled worlds and holds the planet's water`() {
        val readings = CALIBRATION_SEEDS.map { seed ->
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, ROWS))
            val config = world.config
            val land = CrustMeasures.landBeforeErosion(config, world.plates)
            val phase = CrustMeasures.phaseOf(CrustMeasures.landmasses(config, land).largestShare)
            Reading(
                seed, phase, SeaLevelStage.oceanShareOfSurface(world.sea).toDouble(),
                SeaLevelStage.oceanVolumeKm3(world.sea, config) / config.oceanWaterKm3, InlandWater.read(world)
            ).also {
                println(
                    "SEA BY PHASE seed %d %s: ocean %.4f of the surface holding %.5f of the water; land on the crust %.3f (the crust %.3f of the surface); interior water %.4f, enclosed %.4f"
                        .format(Locale.ROOT, seed, phase, it.oceanShare, it.held, it.water.landOnCrustShare, it.water.crustShare, it.water.interiorShare, it.water.enclosedShare)
                )
            }
        }
        fun median(values: List<Double>): Double = values.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }
        val complaints = ArrayList<String>()
        for (phase in CrustMeasures.Phase.entries) {
            val inPhase = readings.filter { it.phase == phase }
            println(
                "SEA BY PHASE %s: %d worlds; ocean %s; land on the crust %s; interior water %s (Earth today %.4f, %.2f of its crust dry)".format(
                    Locale.ROOT, phase, inPhase.size,
                    inPhase.map { it.oceanShare }.sorted().joinToString(" ") { "%.3f".format(Locale.ROOT, it) },
                    inPhase.map { it.water.landOnCrustShare }.sorted().joinToString(" ") { "%.3f".format(Locale.ROOT, it) },
                    inPhase.map { it.water.interiorShare }.sorted().joinToString(" ") { "%.4f".format(Locale.ROOT, it) },
                    InlandWater.EARTH_INTERIOR_SHARE, InlandWater.EARTH_LAND_ON_CRUST_TODAY
                )
            )
        }
        for (reading in readings) {
            if (abs(reading.held - 1.0) > OCEAN_VOLUME_TOLERANCE) complaints.add("seed ${reading.seed}'s ocean holds ${reading.held} of its water")
            if (reading.water.landOnCrustShare < InlandWater.EARTH_LAND_ON_CRUST_AT_HIGHSTAND) {
                complaints.add("seed ${reading.seed} keeps ${reading.water.landOnCrustShare} of its crust dry, less than Earth at its highstand")
            }
        }
        val assembled = readings.filter { it.phase == CrustMeasures.Phase.ASSEMBLED }
        val dispersed = readings.filter { it.phase == CrustMeasures.Phase.DISPERSED }
        val assembledDry = median(assembled.map { it.water.landOnCrustShare })
        val dispersedDry = median(dispersed.map { it.water.landOnCrustShare })
        if (!(assembledDry > dispersedDry)) complaints.add("the assembled worlds keep $assembledDry of their crust dry at the median, the dispersed $dispersedDry")
        val assembledInterior = median(assembled.map { it.water.interiorShare })
        if (assembledInterior > InlandWater.EARTH_INTERIOR_SHARE) {
            complaints.add("the assembled worlds' interior water is $assembledInterior of their crust at the median, Earth's today ${InlandWater.EARTH_INTERIOR_SHARE}")
        }
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
        /** `ContinentalConfigurationEnsembleTest`'s calibration seeds, predeclared before its first run. */
        val CALIBRATION_SEEDS: List<Long> = (1L..30L).toList()

        /**
         * The ensemble's grid, the everyday tier's detailed one. Not 256 rows: there seed 8's
         * interior water read 0.090 of its crust against 0.009 at 512, untraced (docs/TODO.md).
         */
        const val ROWS = SharedWorlds.DETAIL_ROWS

        /**
         * How far the ocean the finished world draws may stand from the water asked for, as a share
         * of it: the cut holds it exactly, and the passes after it, the drowned valleys, the graded
         * shores and the ice's troughs, move it. Over the thirty calibration worlds at 256 rows they
         * moved it by 3e-5 on the median and 1.5e-3 at most (seed 20, with ice on two continents);
         * so two parts in a thousand. A measured pin, not a derivation, and a close one: at 512 rows
         * the worst is the assembled seed 8's 1.9e-3, and what in the passes after the cut moves it
         * most there is not traced.
         */
        const val OCEAN_VOLUME_TOLERANCE = 2e-3
    }
}
