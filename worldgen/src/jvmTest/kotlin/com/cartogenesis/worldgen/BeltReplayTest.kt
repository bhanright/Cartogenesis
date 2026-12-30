package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BeltErosion
import com.cartogenesis.worldgen.pipeline.BeltReplay
import com.cartogenesis.worldgen.pipeline.ErosionTectonics
import com.cartogenesis.worldgen.pipeline.HydraulicErosion
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.TerrainStage
import com.cartogenesis.worldgen.pipeline.erodeBlockingWatchingWeather
import com.cartogenesis.worldgen.pipeline.thermalSweepBlocking
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The belts' replay of their uplift and wear over the exposure window (`BeltErosion`,
 * docs/DESIGN_LEDGER.md, TH1-2): its sediment books close, what it cuts does not depend on the length
 * of its step, a margin that rises out of the sea is cut as the rest of the belt is, and the rounds
 * after it cut with the rain of the ground it leaves (the same ledger, BR).
 *
 * All but the last read the replay alone, on seed [SEED]'s plate stage at [ROWS] rows under an even rain of
 * [RAIN_MM] and no cover, so the figures are the replay's and nothing else's: the rounds after it,
 * the climate and the cover are held by their own guards.
 */
class BeltReplayTest {

    /**
     * What the rivers cut leaves the belts at their outlets, into the sea or onto the ground beyond
     * them; the meters each cell lost, summed over the cells, are the rivers' cut and the slopes'
     * share; and what the slopes shed beside the belts is booked as laid there. Every term is summed
     * in double precision from the same float meters, so the books close to the rounding of a sum of
     * a few hundred thousand floats, [CLOSING_TOLERANCE] of the cut.
     */
    @Test
    fun `the replay's sediment books close`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val replay = replayOf(config, plates)
        val exported = replay.exportedToSeaCubicMeters + replay.exportedToLandCubicMeters
        val gap = abs(replay.cutCubicMeters - exported) / replay.cutCubicMeters
        println(
            ("REPLAY seed %d at %d rows: %d rounds over %d belt cells; uplift %.4g km3, rivers cut %.4g km3, to the sea %.4g," +
                " onto the land beyond %.4g, shed beside by the slopes %.4g; the rivers' books close to %.2e")
                .format(
                    Locale.ROOT, SEED, ROWS, replay.rounds, replay.beltCells, replay.upliftedCubicMeters / 1e9, replay.cutCubicMeters / 1e9,
                    replay.exportedToSeaCubicMeters / 1e9, replay.exportedToLandCubicMeters / 1e9, replay.shedBesideCubicMeters / 1e9, gap
                )
        )
        assertTrue("the replay ran no rounds on seed $SEED", replay.rounds > 0 && replay.cutCubicMeters > 0.0)
        assertTrue("what the rivers cut, ${replay.cutCubicMeters} m3, is not what left the belts, $exported", gap <= CLOSING_TOLERANCE)
    }

    /**
     * The replay at its own step, at half and at a quarter, over the same window: the rounds' years
     * halved and their count doubled, so the stream-power law's implicit step and the slopes' sweeps
     * a year are the same law at a finer step. The eroded meters, cell by cell, change less from the
     * half to the quarter than from the whole to the half: the scheme converges. Braun and Willett's
     * update is implicit Euler, first order, so the change should halve as the step does; the bar
     * asks for it to fall at least by a quarter, and the finest change to stay under [CONVERGED_SHARE]
     * of the mean eroded depth. Deep tier: three replays.
     */
    @Test
    fun `the replay converges as its step halves`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val eroded = listOf(1, 2, 4).map { split ->
            val stepped = config.copy(
                scale = config.scale.copy(yearsPerHydraulicRound = config.scale.yearsPerHydraulicRound / split),
                erosion = config.erosion.copy(hydraulicRounds = config.erosion.hydraulicRounds * split)
            )
            val replay = replayOf(stepped, plates)
            println("REPLAY step 1/%d: %d rounds, rivers cut %.4g km3, slopes shed %.4g km3".format(Locale.ROOT, split, replay.rounds, replay.cutCubicMeters / 1e9, replay.shedBesideCubicMeters / 1e9))
            replay.erodedMeters
        }
        val mean = eroded.last().average()
        fun change(a: FloatArray, b: FloatArray): Double = a.indices.sumOf { abs((a[it] - b[it]).toDouble()) } / a.size
        val coarse = change(eroded[0], eroded[1])
        val fine = change(eroded[1], eroded[2])
        println(
            "REPLAY convergence: mean eroded %.1f m a cell; change from the step to its half %.2f m, from the half to the quarter %.2f m (ratio %.2f)"
                .format(Locale.ROOT, mean, coarse, fine, fine / coarse)
        )
        assertTrue("the eroded depth changes by $fine m from the half step to the quarter, not less than the $coarse m before", fine <= CONVERGENCE_RATIO * coarse)
        assertTrue("the eroded depth still changes by $fine m a cell at a quarter step, over $CONVERGED_SHARE of its mean $mean", fine <= CONVERGED_SHARE * mean)
    }

    /**
     * A belt cell's window opens where the plate stage's own column stands its crust without the
     * window's thickening, on the margin and under the sea as on the continent: the replay's
     * lowering is read against [Isostasy.Columns.altitudeMetres], an independent reading of the
     * same column, for a cell all continental above the sea, a margin half continental above it, and
     * a margin a third continental below it, each thickened by [THICKENED_KM] and worn by
     * [WORN_KM], with none of today's uplift left for the rounds.
     *
     * The replay that lowered every belt cell by a whole continental column's freeboard in air,
     * 141 m a kilometer, fails it on both margins.
     */
    @Test
    fun `a belt opens the window where the plate stage's column stood it`() {
        val isostasy = WorldGenConfig.forRows(SEED, ROWS).isostasy
        val columns = Isostasy.Columns(isostasy)
        for ((share, extraKm) in listOf(1.0f to 8f, 0.5f to 6f, 0.3f to 2f)) {
            val standing = columns.altitudeMetres(share, SEAFLOOR_AGE_MYR, extraKm).toDouble()
            val opened = columns.altitudeMetres(share, SEAFLOOR_AGE_MYR, extraKm - THICKENED_KM + WORN_KM).toDouble()
            val unworn = columns.altitudeMetres(share, SEAFLOOR_AGE_MYR, extraKm + WORN_KM).toDouble()
            val window = BeltErosion.windowOpening(isostasy, standing, share.toDouble(), THICKENED_KM.toDouble(), WORN_KM.toDouble(), 0.0)
            println(
                "WINDOW share %.1f: stood at %.0f m, opens at %.0f m against the column's %.0f, ends at %.0f against %.0f"
                    .format(Locale.ROOT, share, standing, window.startMeters, opened, window.startMeters + window.riseMeters, unworn)
            )
            assertTrue("a cell $share continental at $standing m opens at ${window.startMeters} m, not the column's $opened", abs(window.startMeters - opened) <= COLUMN_ROUNDING_METERS)
            assertTrue("a cell $share continental at $standing m ends at ${window.startMeters + window.riseMeters} m, not the column's $unworn", abs(window.startMeters + window.riseMeters - unworn) <= COLUMN_ROUNDING_METERS)
        }
    }

    /**
     * A belt being thickened does not sink over the replay: where today's uplift over the rounds,
     * [ROUNDS_UPLIFT_METERS], outruns the freeboard of the window's thickening, the cell rises by
     * nothing and opens the window where the replay leaves it, and it still ends where the plate
     * stage put it once the rounds have raised it.
     *
     * The replay that subtracted the rounds' share from the thickening's freeboard lowered such a
     * cell over the window by the difference: on seed 42 at 256 rows 2,923 of its 13,937 belt cells,
     * by 1,029 m on average and 5,755 m at the most. It fails this.
     */
    @Test
    fun `a belt the rounds raise faster than its thickening does not sink`() {
        val isostasy = WorldGenConfig.forRows(SEED, ROWS).isostasy
        val standing = 1_500.0
        val window = BeltErosion.windowOpening(isostasy, standing, 1.0, THIN_BELT_KM, 0.0, ROUNDS_UPLIFT_METERS)
        assertTrue("a belt thickened by $THIN_BELT_KM km rises by ${window.riseMeters} m over the replay", window.riseMeters >= 0.0)
        assertTrue(
            "the belt ends the rounds at ${window.startMeters + window.riseMeters + ROUNDS_UPLIFT_METERS} m, not at $standing",
            abs(window.startMeters + window.riseMeters + ROUNDS_UPLIFT_METERS - standing) <= COLUMN_ROUNDING_METERS
        )
    }

    /**
     * A margin that opens the window under the sea is land from the round it rises out of it, and its
     * rivers cut it as they cut the belts that were never under water. Read over the belt cells that
     * end the replay at least [RISEN_METERS] above the shoreline: the share the rivers took nothing
     * from, for those that opened under the sea against those that opened dry. A cell is left uncut on
     * both where it stands on a pond's floor or level with its receiver, so the dry belts' share is
     * what the risen ones' is held to, [UNCUT_ALLOWANCE] over it.
     *
     * The replay that took its land once, as the window opened, left every risen cell an outlet at sea
     * level however high it stood: all of them uncut, and their neighbors graded to the sea beside
     * them. It fails this.
     */
    @Test
    fun `a margin that rises out of the sea is cut like the rest of the belt`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val scale = config.scale
        val window = ErosionTectonics.of(plates).window!!
        val roundsUpliftMetersPerMmPerYear = config.erosion.hydraulicRounds * scale.yearsPerHydraulicRound / 1_000.0
        val opened = plates.height.data.copyOf()
        val belt = opened.indices.filter { window.onsetMyrAgo.data[it] >= 0f }
        for (cell in belt) {
            val opening = BeltErosion.windowOpening(
                config.isostasy, scale.altitudeAtField(opened[cell]).toDouble(), window.continentalShare.data[cell].toDouble(),
                window.tectonicKm.data[cell].toDouble(), window.wearKm.data[cell].toDouble(),
                plates.upliftRateMmPerYear.data[cell] * roundsUpliftMetersPerMmPerYear
            )
            opened[cell] = scale.fieldAtAltitude(opening.startMeters.toFloat())
        }
        val shoreline = SeaLevelStage.percentileCut(FloatField(config.width, config.height, opened), config.seaLevel, scale).shorelineHeight
        val surface = plates.height.data.copyOf()
        val replay = replayOf(config, plates, surface)
        val standing = belt.filter { (surface[it] - shoreline) * scale.reliefSpanMetres >= RISEN_METERS }
        val (risen, dry) = standing.partition { opened[it] <= shoreline }
        fun uncutShare(cells: List<Int>): Double = cells.count { replay.erodedMeters[it] == 0f } / cells.size.toDouble()
        println(
            ("REPLAY seed %d at %d rows: of the belt cells ending over %.0f m, %d opened under the sea and %.1f%% of them are uncut," +
                " %d opened dry and %.1f%% are uncut; the risen ones lost %.0f m on average, the dry ones %.0f")
                .format(
                    Locale.ROOT, SEED, ROWS, RISEN_METERS, risen.size, 100 * uncutShare(risen), dry.size, 100 * uncutShare(dry),
                    risen.map { replay.erodedMeters[it] }.average(), dry.map { replay.erodedMeters[it] }.average()
                )
        )
        assertTrue("only ${risen.size} belt cells rose out of the sea on seed $SEED, too few to read", risen.size >= LEAST_RISEN_CELLS)
        assertTrue(
            "the rivers cut nothing from ${uncutShare(risen)} of the margin that rose out of the sea, against ${uncutShare(dry)} of the belts that opened dry",
            uncutShare(risen) <= uncutShare(dry) + UNCUT_ALLOWANCE
        )
    }

    /**
     * The rain the rounds cut with is the rain of the ground they open on, at the first round, which
     * opens on what the replay left, and at the refresh halfway. Each is held to the rain a cold run
     * of the same weather gives that ground, both over their own land's mean as the rounds weigh them:
     * the root mean square between them stays under [RAIN_DRIFT_BAR].
     *
     * The control is the rain solved before the replay, which the first rounds used to cut with: read
     * against the ground the replay left it stands past the bar, so the bar can tell the two apart.
     */
    @Test
    fun `the rounds cut with the rain of the ground they open on`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val opened = LinkedHashMap<Int, Pair<FloatField, FloatArray>>()
        erodeBlockingWatchingWeather(config, plates.height, ErosionTectonics.of(plates)) { round, ground, rainMm ->
            opened[round] = ground.copy() to rainMm.copyOf()
        }
        assertTrue("the rounds took weather at ${opened.keys}, not at the first round and halfway", opened.size == 2)
        val drift = opened.map { (round, opening) -> round to rainDrift(config, opening.first, round, opening.second) }
        val weathered = thermalSweepBlocking(config, plates.height, skipSettled = true).height
        val beforeTheReplay = HydraulicErosion.provisionalWeather(config, weathered, config.seaLevel).rainfallMm
        val control = rainDrift(config, opened.getValue(0).first, 0, beforeTheReplay)
        println(
            "REPLAY RAIN seed %d at %d rows: %s of the land's mean from its own ground's rain; the rain solved before the replay, %.1f%%"
                .format(Locale.ROOT, SEED, ROWS, drift.joinToString { (round, share) -> "round %d's %.1f%%".format(Locale.ROOT, round, 100 * share) }, 100 * control)
        )
        for ((round, share) in drift) {
            assertTrue("round $round cuts with rain $share of the land's mean from its own ground's, over $RAIN_DRIFT_BAR", share < RAIN_DRIFT_BAR)
        }
        assertTrue("the rain solved before the replay stands $control from the replayed ground's, inside the bar that should refuse it", control > RAIN_DRIFT_BAR)
    }

    /**
     * How far [rainMm] stands from the rain a cold run gives [ground] as [round] sees it, as the root
     * mean square over today's land of the two, each over its own mean there.
     */
    private fun rainDrift(config: WorldGenConfig, ground: FloatField, round: Int, rainMm: FloatArray): Double {
        val own = HydraulicErosion.provisionalWeather(config, ground, config.seaLevel, round).rainfallMm
        val isLand = SeaLevelStage.percentileCut(ground, config.seaLevel, config.scale).isLand
        val land = isLand.indices.filter { isLand[it] }
        val rainMean = land.sumOf { rainMm[it].toDouble() } / land.size
        val ownMean = land.sumOf { own[it].toDouble() } / land.size
        return sqrt(land.sumOf { (rainMm[it] / rainMean - own[it] / ownMean).pow(2) } / land.size)
    }

    private fun platesOf(config: WorldGenConfig): PlateResult = PlateStage.generate(config, TerrainStage.generate(config))

    /** The replay over [surface], the plate stage's ground unless given, which it leaves as the replay ends. */
    private fun replayOf(config: WorldGenConfig, plates: PlateResult, surface: FloatArray = plates.height.data.copyOf()): BeltReplay {
        val cells = config.width * config.height
        val tectonics = ErosionTectonics.of(plates)
        return BeltErosion.replay(
            config, surface, tectonics.window!!, plates.upliftRateMmPerYear.data, FloatArray(cells) { RAIN_MM },
            FloatArray(cells), plates.rockErodibility.data, config.seaLevel, shieldCut = false
        )
    }

    private companion object {
        const val SEED = 42L
        const val ROWS = 256
        const val RAIN_MM = 1_000f

        /** A double sum of float meters: some 2^-24 of each of a few hundred thousand terms, far under a part in a million of the whole. */
        const val CLOSING_TOLERANCE = 1e-6

        /** First order halves the change as the step halves; the bar asks for at least a quarter's fall. */
        const val CONVERGENCE_RATIO = 0.75

        /** The finest change, as a share of the mean eroded depth, under which the step no longer shapes the cut. */
        const val CONVERGED_SHARE = 0.1

        /** What the synthetic belt cells' window thickened and wore, km: a young collision belt's. */
        const val THICKENED_KM = 10f
        const val WORN_KM = 3f

        /** The ocean floor's age under the margins' oceanic part, Myr: any age serves, the same on both readings. */
        const val SEAFLOOR_AGE_MYR = 40f

        /**
         * The plate stage reads its column in single precision: a float's last place on a column's
         * mass of up to some 2e7 kg a square meter is 2 kg, under a millimeter of ground; a tenth of
         * a meter leaves room for the few roundings of each reading.
         */
        const val COLUMN_ROUNDING_METERS = 0.1

        /** High enough over the shoreline that rivers have ground to cut, and far over the ponds' 24 m floor depth. */
        const val RISEN_METERS = 100.0

        /** How much more of the risen margin than of the dry belts may stand uncut. */
        const val UNCUT_ALLOWANCE = 0.05

        /** The fewest risen cells a share of them is read from. */
        const val LEAST_RISEN_CELLS = 100

        /**
         * A tenth of the land's mean: the drift of the rain past which the rounds owe their ground a
         * new march (docs/DESIGN_LEDGER.md, S3).
         */
        const val RAIN_DRIFT_BAR = 0.1

        /** A thin belt and a stamped feature's uplift over the rounds: 141 m of freeboard against 4 km. */
        const val THIN_BELT_KM = 1.0
        const val ROUNDS_UPLIFT_METERS = 4_000.0
    }
}
