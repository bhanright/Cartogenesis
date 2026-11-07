package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.BeltErosion
import com.cartogenesis.worldgen.pipeline.BeltReplay
import com.cartogenesis.worldgen.pipeline.CrustAnswer
import com.cartogenesis.worldgen.pipeline.ErosionTectonics
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.ReplayRound
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.TerrainStage
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * The belts' replay of their uplift and wear over the exposure window (`BeltErosion`,
 * docs/DESIGN_LEDGER.md, TH1-2 and BR1): its books close on the ground, what it cuts does not
 * depend on the length of its step, and the crust answers its loss every round as the plate does.
 *
 * Each reads the replay alone, on seed [SEED]'s plate stage or on a plateau laid in kilometers
 * ([PlateauFixture]), at [ROWS] rows under an even rain of [RAIN_MM] and no cover, so the figures
 * are the replay's and nothing else's: the rounds after it, the climate and the cover are held by
 * their own guards. Every mean is taken on the ground, each cell weighed by its row's cosine, since
 * a belt a fixed number of kilometers wide covers many slivers of cells by a pole.
 */
class BeltReplayTest {

    /**
     * What the rivers cut leaves the belts at their outlets, into the sea or onto the ground beyond
     * them, and every term is summed in double precision from the same float meters, so the books
     * close to the rounding of a sum of a few hundred thousand floats, [CLOSING_TOLERANCE] of the cut.
     *
     * And they close on the ground: the cut is the meters each cell lost times its own ground, within
     * [GROUND_VOLUME_TOLERANCE], not its cells counted as the equator's. The crust gives back the
     * crust's share of the mantle's density of everything taken off, on the ground, within the same
     * hundredth, the share at the plate's zero frequency. And no belt cell stands on the other side of
     * the replay's sea from where an uncentered bend would put it, on any round: the bend's planet-wide
     * mean is the datum's, and the sea the replay's rivers reach moves with it. A cell graded to the sea
     * stands on it, within [SHORE_ROUNDING_ULPS] of the field's last bit, and is on neither side; the
     * same count against the opening's sea, held still, is the clause's control.
     */
    @Test
    fun `the replay's books close on the ground`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val frame = GroundFrame.of(config)
        val metersPerFieldUnit = config.scale.reliefSpanMetres
        var stranded = 0
        var strandedByAStillSea = 0
        var watchedRounds = 0
        val replay = watching({ state ->
            watchedRounds++
            val rise = state.datumRiseMeters / metersPerFieldUnit
            val onTheShore = SHORE_ROUNDING_ULPS * Math.ulp(state.shorelineHeight)
            for (cell in state.beltCells) {
                val onTheUncenteredLand = state.surface[cell] + rise > state.openingShorelineHeight
                val offTheShore = abs(state.surface[cell] - state.shorelineHeight) > onTheShore
                if (offTheShore && (state.surface[cell] > state.shorelineHeight) != onTheUncenteredLand) stranded++
                if ((state.surface[cell] > state.openingShorelineHeight) != onTheUncenteredLand) strandedByAStillSea++
            }
        }) { replayOf(config, plates) }

        val exported = replay.exportedToSeaCubicMeters + replay.exportedToLandCubicMeters
        val gap = abs(replay.cutCubicMeters - exported) / replay.cutCubicMeters
        val cellAreaM2 = config.squareKilometresPerCell * SQUARE_METERS_PER_KM2
        var erodedOnTheGround = 0.0
        for (cell in replay.erodedMeters.indices) erodedOnTheGround += replay.erodedMeters[cell] * cellAreaM2 * frame.cosLatitude[cell / config.width]
        val groundGap = abs(replay.cutCubicMeters / erodedOnTheGround - 1)
        val airyShare = airyShareOf(config)
        val reboundGap = abs(replay.reboundCubicMeters / (airyShare * replay.lossCubicMeters) - 1)
        println(
            ("REPLAY seed %d at %d rows: %d rounds over %d belt cells; uplift %.4g km3, rivers cut %.4g km3, to the sea %.4g," +
                " onto the land beyond %.4g, shed beside by the slopes %.4g; the rivers' books close to %.2e")
                .format(
                    Locale.ROOT, SEED, ROWS, replay.rounds, replay.beltCells, replay.upliftedCubicMeters / 1e9, replay.cutCubicMeters / 1e9,
                    replay.exportedToSeaCubicMeters / 1e9, replay.exportedToLandCubicMeters / 1e9, replay.shedBesideCubicMeters / 1e9, gap
                )
        )
        println(
            ("REPLAY on the ground: the cut %.4g km3 against the eroded meters' %.4g on the ground (%.4f off); the crust's loss %.4g km3," +
                " its rebound %.4g, %.4f of it against Airy's %.4f (%.4f off); the datum %.1f m; over %d rounds, %d belt cells on the wrong side" +
                " of the sea (against the opening's sea held still, %d)")
                .format(
                    Locale.ROOT, replay.cutCubicMeters / 1e9, erodedOnTheGround / 1e9, groundGap, replay.lossCubicMeters / 1e9,
                    replay.reboundCubicMeters / 1e9, replay.reboundCubicMeters / replay.lossCubicMeters, airyShare, reboundGap,
                    replay.datumRiseMeters, watchedRounds, stranded, strandedByAStillSea
                )
        )
        val failures = ArrayList<String>()
        if (!(replay.rounds > 0 && replay.cutCubicMeters > 0.0)) failures += "the replay ran no rounds on seed $SEED"
        if (gap > CLOSING_TOLERANCE) failures += "what the rivers cut, ${replay.cutCubicMeters} m3, is not what left the belts, $exported"
        if (groundGap > GROUND_VOLUME_TOLERANCE) failures += "the cut, ${replay.cutCubicMeters} m3, is not the eroded meters on the ground, $erodedOnTheGround"
        if (reboundGap > GROUND_VOLUME_TOLERANCE) {
            failures += "the crust gave back %.4f of the loss on the ground, not Airy's %.4f".format(Locale.ROOT, replay.reboundCubicMeters / replay.lossCubicMeters, airyShare)
        }
        if (stranded > 0) failures += "$stranded belt cells stood on the other side of the replay's sea from the uncentered bend's"
        if (replay.datumRiseMeters > 0.0 && strandedByAStillSea == 0) {
            failures += "a still sea strands no belt cell under a datum of ${replay.datumRiseMeters} m, so the clause no longer reads the sea"
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    /**
     * The replay at its own step, at half and at a quarter, over the same window: the rounds' years
     * halved and their count doubled, so the stream-power law's implicit step and the crust's answer
     * are the same laws at a finer step, and so are the slopes' sweeps a year but at the quarter
     * step, where at [ROWS] rows their whole number a round, at least one, sweeps twice the half's
     * (docs/TODO.md, the replay's sweeps' entry; scheduled by the year instead, the band poleward of
     * 75 degrees moves by a thousandth of its mean, not toward the bar). The eroded meters change less
     * from the half to the quarter than from the whole to the half: the scheme converges. Braun and
     * Willett's update is implicit Euler, first order, so the change should halve as the step does;
     * the bar asks for it to fall at least by a quarter ([CONVERGENCE_RATIO]), and the finest change to
     * stay under [CONVERGED_SHARE] of the mean eroded depth.
     *
     * Both on the ground, over the whole map and in each band of latitude ([BAND_EDGES_DEGREES]) on its
     * own ground, with the same bars: a defect confined to one band cannot hide in the planet's mean.
     * The same means over cells, the clause as TH1-2 wrote it, are printed beside them and not held:
     * cell by cell the band poleward of 75 degrees, a tenth of the belts' ground, weighs as two fifths.
     * Deep tier: three replays.
     */
    @Test
    fun `the replay converges as its step halves`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val plates = platesOf(config)
        val eroded = STEP_SPLITS.map { split ->
            val replay = replayOf(stepped(config, split), plates)
            println("REPLAY step 1/%d: %d rounds, rivers cut %.4g km3, slopes shed %.4g km3".format(Locale.ROOT, split, replay.rounds, replay.cutCubicMeters / 1e9, replay.shedBesideCubicMeters / 1e9))
            replay.erodedMeters
        }
        val frame = GroundFrame.of(config)
        val byCells = StepChange(frame, eroded, onTheGround = false)
        val onTheGround = StepChange(frame, eroded, onTheGround = true)
        byCells.print("REPLAY convergence, seed $SEED, by cells")
        onTheGround.print("REPLAY convergence, seed $SEED, on the ground")
        val polar = BAND_NAMES.size
        val failures = onTheGround.failures(recorded = polar)
        assertTrue(failures.joinToString("; "), failures.isEmpty())
        // The band poleward of 75 degrees halves its change by 0.70 a step but still moves a tenth
        // of its cut at a quarter step: a step east or west there is a seventh of the equator's on
        // the ground and less, so the stream-power update's courant number is several times the
        // equator's and the replay's step resolves the band's cut more coarsely (docs/TODO.md, the
        // pole rows' entry).
        KnownFailures.expect(POLAR_SHARE_FINDING, "0.1106 of its mean") {
            val share = onTheGround.share(polar)
            if (share > CONVERGED_SHARE) {
                throw RecordedViolation(
                    "%s: the eroded depth still changes by %.2f m at a quarter step, %.4f of its mean %.1f m"
                        .format(Locale.ROOT, BAND_NAMES.last(), onTheGround.fine[polar], share, onTheGround.mean[polar]),
                    "%.4f of its mean".format(Locale.ROOT, share)
                )
            }
        }
    }

    /**
     * The same clause on a plateau laid in kilometers ([PlateauFixture], [PLATEAU_EAST_WEST_KM] by
     * [PLATEAU_NORTH_SOUTH_KM] of ground thickened 10 km from the window's opening), centered once at
     * the equator and once at [POLAR_PLATEAU_LATITUDE_DEGREES], so the clause is not seed 42's alone
     * and its polar reading has a control at the equator: the same plateau on the ground, its cells
     * square at the one and seven times as many and a seventh as wide at the other. Deep tier: six
     * replays.
     */
    @Test
    fun `a plateau laid in kilometers converges as its step halves, by the pole as at the equator`() {
        val failures = ArrayList<String>()
        for (latitude in listOf(0.0, POLAR_PLATEAU_LATITUDE_DEGREES)) {
            val fixture = PlateauFixture(WorldGenConfig.forRows(SEED, ROWS), latitude, PLATEAU_EAST_WEST_KM, PLATEAU_NORTH_SOUTH_KM)
            val eroded = STEP_SPLITS.map { split -> replayOf(stepped(fixture.config, split), fixture).erodedMeters }
            val change = StepChange(fixture.frame, eroded, onTheGround = true)
            change.print("REPLAY convergence, the plateau at %.0f degrees, on the ground".format(Locale.ROOT, latitude), wholeOnly = true)
            failures += change.failures(wholeOnly = true).map { "the plateau at %.0f degrees: $it".format(Locale.ROOT, latitude) }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    /**
     * A block [BROAD_BLOCK_KM] across at the equator stands, in its core, where Airy's columns put it
     * every round: more than [CORE_DEPTH_KM] inside its edges, the plate's response at the block's
     * width is all but the whole of Airy's, so the ground's change over the core is the rock risen
     * less what the mantle does not give back of the rock taken off, `rise - (1 - rho_c / rho_m) loss`,
     * on every round after the first and within [AIRY_TOLERANCE] of the loss. Read on the core's
     * ground mean, the bend's planet-wide mean, which the datum takes, added back.
     */
    @Test
    fun `a broad block stands as Airy has it on every round`() {
        val fixture = PlateauFixture(WorldGenConfig.forRows(SEED, ROWS), 0.0, BROAD_BLOCK_KM, BROAD_BLOCK_KM)
        val config = fixture.config
        val metersPerFieldUnit = config.scale.reliefSpanMetres
        val airyShare = airyShareOf(config)
        val core = fixture.edgeDistanceKm.indices.filter { fixture.edgeDistanceKm[it] < -CORE_DEPTH_KM }
        check(core.isNotEmpty()) { "the block has no core" }
        var worst = 0.0
        var worstRound = -1
        var rounds = 0
        watching({ state ->
            if (state.round == 0) return@watching
            rounds++
            var ground = 0.0
            var change = 0.0
            var risen = 0.0
            var lost = 0.0
            for (cell in core) {
                val weight = fixture.frame.cosLatitude[cell / config.width]
                ground += weight
                change += weight * ((state.surface[cell] - state.opening[cell]) * metersPerFieldUnit + state.datumRiseMeters)
                risen += weight * state.upliftedMeters[cell]
                lost += weight * state.lossMeters[cell]
            }
            val expected = (risen - (1 - airyShare) * lost) / ground
            val off = abs(change / ground - expected) / (lost / ground)
            if (state.round % REPORTED_EVERY_ROUNDS == 0 || state.round == state.rounds - 1) {
                println(
                    "REPLAY Airy block round %d: the core rose %.2f m, lost %.2f m, changed %.2f m against Airy's %.2f (%.4f of the loss off)"
                        .format(Locale.ROOT, state.round, risen / ground, lost / ground, change / ground, expected, off)
                )
            }
            if (off > worst || off.isNaN()) { worst = if (off.isNaN()) Double.POSITIVE_INFINITY else off; worstRound = state.round }
        }) { replayOf(config, fixture) }
        println("REPLAY Airy block: worst %.4f of the loss off Airy's, at round %d of %d read".format(Locale.ROOT, worst, worstRound, rounds))
        assertTrue("the block's core stood %.4f of its loss off Airy's at round $worstRound".format(Locale.ROOT, worst), rounds > 0 && worst <= AIRY_TOLERANCE)
    }

    /**
     * The replay's crust answers, at the end of every round, as the plate's flexure answers the
     * replay's own loss so far, run directly on it: on the plateau laid in kilometers
     * ([PlateauFixture]) at the equator and at [POLAR_PLATEAU_LATITUDE_DEGREES], the cells' rise,
     * the datum's added back, stands within [SAME_ANSWER_SHARE] of the plate's on the ground, as a
     * share of the plate's whole rise there. This reads the replay on its own path, its loss, its
     * cadence and its replacement update; what the plate's answer itself must be, a narrow cut's,
     * a plateau's flanks by the pole and a loss's volume by the pole, is `BeltReboundTest`'s
     * operator fixtures, so the two together hold the replay to the physics.
     *
     * The same replay handed the answer it gave before BR1 ([CellKernelEveryTenRounds], the kernel
     * in cells every ten rounds) must fail, and on the rounds it answered as well as between them,
     * so the clause reads the answer's shape and not its cadence alone.
     */
    @Test
    fun `the replay's crust answers every round as the plate does, by the pole as at the equator`() {
        val failures = ArrayList<String>()
        for (latitude in listOf(0.0, POLAR_PLATEAU_LATITUDE_DEGREES)) {
            val fixture = PlateauFixture(WorldGenConfig.forRows(SEED, ROWS), latitude, PLATEAU_EAST_WEST_KM, PLATEAU_NORTH_SOUTH_KM)
            val plate = worstAgainstThePlate(fixture, null)
            val kernel = worstAgainstThePlate(fixture, CellKernelEveryTenRounds(fixture.config))
            println(
                ("REPLAY crust against the plate, the plateau at %.0f degrees, over %d rounds: the replay's rise worst %.2e off the plate's; the kernel in cells" +
                    " every ten rounds, as before BR1, %.4f (round %d), and on the rounds it answered %.4f (round %d)")
                    .format(Locale.ROOT, latitude, plate.rounds, plate.share, kernel.share, kernel.round, kernel.answeredShare, kernel.answeredRound)
            )
            if (!(plate.rounds > 0 && plate.share <= SAME_ANSWER_SHARE)) {
                failures += "the plateau at %.0f degrees: the replay's rise stands %.4f off the plate's at round %d".format(Locale.ROOT, latitude, plate.share, plate.round)
            }
            if (kernel.share <= SAME_ANSWER_SHARE || kernel.answeredShare <= SAME_ANSWER_SHARE) {
                failures += "the plateau at %.0f degrees: the kernel in cells every ten rounds stands within %.2f of the plate's (%.4f, %.4f on the rounds it answered), so this clause no longer reads the answer"
                    .format(Locale.ROOT, latitude, SAME_ANSWER_SHARE, kernel.share, kernel.answeredShare)
            }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    // ------------------------------------------------------------------ the readings

    /**
     * The worst round's share of the plate's rise by which the replay's rise stands off it, on the
     * ground, and that round, of how many read; and the same over the rounds the answer before BR1
     * was asked on, every ten and the last.
     */
    private class OffThePlate(val share: Double, val round: Int, val rounds: Int, val answeredShare: Double, val answeredRound: Int)

    /**
     * Replays [fixture] with its crust answered by [crustControl] (the plate where null) and reads,
     * every round, the replay's rise against the plate's flexure run directly on the round's loss.
     */
    private fun worstAgainstThePlate(fixture: PlateauFixture, crustControl: CrustAnswer?): OffThePlate {
        val config = fixture.config
        val flexure = Isostasy.Flexure(config)
        val pascalsPerMeterLost = config.isostasy.continentalCrustDensity * config.isostasy.gravity
        val load = FloatArray(config.width * config.height)
        val bend = FloatArray(load.size)
        var worst = 0.0
        var worstRound = -1
        var answeredWorst = 0.0
        var answeredRound = -1
        var rounds = 0
        watching({ state ->
            rounds++
            for (cell in load.indices) load[cell] = -state.lossMeters[cell] * pascalsPerMeterLost
            val uniformBend = flexure.deflectionMetres(load, bend)
            var off = 0.0
            var whole = 0.0
            for (cell in load.indices) {
                val ground = fixture.frame.cosLatitude[cell / config.width]
                val plateRise = -bend[cell] - uniformBend
                off += ground * abs(state.reboundMeters[cell] + state.datumRiseMeters - plateRise)
                whole += ground * abs(plateRise)
            }
            val share = if (whole > 0.0) off / whole else 0.0
            val reading = if (share.isNaN()) Double.POSITIVE_INFINITY else share
            if (reading > worst) { worst = reading; worstRound = state.round }
            val answeredBefore = (state.round + 1) % KERNEL_ROUNDS == 0 || state.round == state.rounds - 1
            if (answeredBefore && reading > answeredWorst) { answeredWorst = reading; answeredRound = state.round }
        }) { replayOf(config, fixture, crustControl) }
        return OffThePlate(worst, worstRound, rounds, answeredWorst, answeredRound)
    }


    /**
     * How much the eroded meters change from each step to the next, over the whole map and in each
     * band of latitude, each mean over its own cells or its own ground, and the mean eroded depth at
     * the finest step: [eroded] at the step, its half and its quarter.
     */
    private class StepChange(frame: GroundFrame, eroded: List<FloatArray>, private val onTheGround: Boolean) {
        private val slots = BAND_NAMES.size + 1
        val coarse = DoubleArray(slots)
        val fine = DoubleArray(slots)
        val mean = DoubleArray(slots)

        init {
            val total = DoubleArray(slots)
            val cellsAcross = frame.cellsAcross
            for (row in 0 until frame.cellsDown) {
                val weight = if (onTheGround) frame.cosLatitude[row] else 1.0
                val latitudeDegrees = abs(Math.toDegrees(asin(frame.sinLatitude[row])))
                val band = BAND_EDGES_DEGREES.indexOfLast { latitudeDegrees >= it }
                for (column in 0 until cellsAcross) {
                    val cell = row * cellsAcross + column
                    for (slot in intArrayOf(WHOLE, 1 + band)) {
                        coarse[slot] += weight * abs((eroded[0][cell] - eroded[1][cell]).toDouble())
                        fine[slot] += weight * abs((eroded[1][cell] - eroded[2][cell]).toDouble())
                        mean[slot] += weight * eroded[2][cell]
                        total[slot] += weight
                    }
                }
            }
            for (slot in 0 until slots) {
                coarse[slot] /= total[slot]
                fine[slot] /= total[slot]
                mean[slot] /= total[slot]
            }
        }

        fun ratio(slot: Int): Double = fine[slot] / coarse[slot]
        fun share(slot: Int): Double = fine[slot] / mean[slot]

        fun print(heading: String, wholeOnly: Boolean = false) {
            for (slot in 0 until if (wholeOnly) 1 else slots) {
                println(
                    "%s, %s: mean eroded %.1f m a cell; change from the step to its half %.2f m, from the half to the quarter %.2f m (ratio %.3f, %.4f of the mean)"
                        .format(Locale.ROOT, heading, nameOf(slot), mean[slot], coarse[slot], fine[slot], ratio(slot), share(slot))
                )
            }
        }

        /** Every clause that fails, but the share of the slot [recorded], which a known failure holds. */
        fun failures(wholeOnly: Boolean = false, recorded: Int = -1): List<String> {
            val found = ArrayList<String>()
            for (slot in 0 until if (wholeOnly) 1 else slots) {
                if (!(ratio(slot) <= CONVERGENCE_RATIO)) {
                    found += "%s: the eroded depth changes by %.2f m from the half step to the quarter, not a quarter under the %.2f m before (ratio %.3f)"
                        .format(Locale.ROOT, nameOf(slot), fine[slot], coarse[slot], ratio(slot))
                }
                if (slot != recorded && !(share(slot) <= CONVERGED_SHARE)) {
                    found += "%s: the eroded depth still changes by %.2f m at a quarter step, %.4f of its mean %.1f m"
                        .format(Locale.ROOT, nameOf(slot), fine[slot], share(slot), mean[slot])
                }
            }
            return found
        }

        private fun nameOf(slot: Int) = if (slot == WHOLE) "the whole map" else BAND_NAMES[slot - 1]

        companion object {
            const val WHOLE = 0
        }
    }

    private fun platesOf(config: WorldGenConfig): PlateResult = PlateStage.generate(config, TerrainStage.generate(config))

    private fun stepped(config: WorldGenConfig, split: Int): WorldGenConfig = config.copy(
        scale = config.scale.copy(yearsPerHydraulicRound = config.scale.yearsPerHydraulicRound / split),
        erosion = config.erosion.copy(hydraulicRounds = config.erosion.hydraulicRounds * split)
    )

    private fun replayOf(config: WorldGenConfig, plates: PlateResult): BeltReplay {
        val cells = config.width * config.height
        val tectonics = ErosionTectonics.of(plates)
        return runBlocking {
            BeltErosion.replay(
                config, plates.height.data.copyOf(), tectonics.window!!, plates.upliftRateMmPerYear.data, FloatArray(cells) { RAIN_MM },
                FloatArray(cells), plates.rockErodibility.data, SeaLevelStage.oceanShareHolding(plates.height, config), shieldCut = false
            )
        }
    }

    private fun replayOf(config: WorldGenConfig, fixture: PlateauFixture, crustControl: CrustAnswer? = null): BeltReplay {
        val cells = config.width * config.height
        return runBlocking {
            BeltErosion.replay(
                config, fixture.surface.copyOf(), fixture.window, null, FloatArray(cells) { RAIN_MM }, FloatArray(cells), null,
                fixture.oceanShare, shieldCut = false, crustControl = crustControl
            )
        }
    }

    /** Runs [replay] with [watch] handed every round's state, and takes the watch off again whatever happens. */
    private fun watching(watch: (ReplayRound) -> Unit, replay: () -> BeltReplay): BeltReplay {
        BeltErosion.roundWatch = watch
        try {
            return replay()
        } finally {
            BeltErosion.roundWatch = null
        }
    }

    private companion object {
        const val SEED = 42L
        const val ROWS = 256
        const val RAIN_MM = 1_000f

        /** The replay at its own step, at half and at a quarter. */
        val STEP_SPLITS = listOf(1, 2, 4)

        /**
         * Airy's share of a broad load the crust gives back, `rho_c / (rho_m - rho_fill)`: the plate's
         * response at zero frequency, `1 / (dRho g)`, to a load of `rho_c g` a meter.
         */
        fun airyShareOf(config: WorldGenConfig): Double =
            config.isostasy.continentalCrustDensity.toDouble() / (config.isostasy.mantleDensity - config.isostasy.deflectionFillDensity)

        /** A double sum of float meters: some 2^-24 of each of a few hundred thousand terms, far under a part in a million of the whole. */
        const val CLOSING_TOLERANCE = 1e-6

        /**
         * A volume on the ground against the same volume summed another way: a hundredth, the bar the
         * plate's bend is held to against its load's volume (`FlexureOnTheSphereTest`).
         */
        const val GROUND_VOLUME_TOLERANCE = 0.01

        /** The known failure the polar band's share is held under. */
        const val POLAR_SHARE_FINDING = "BR1: the replay poleward of 75 degrees still changes by a tenth of its cut at a quarter step"

        /**
         * How near the replay's sea a belt cell may stand and be on neither side of it, in the
         * field's last bits: the sea is the opening's less the datum, rounded to a float once a
         * round, and a cell graded to it stands within that rounding of it.
         */
        const val SHORE_ROUNDING_ULPS = 2f

        /** First order halves the change as the step halves; the bar asks for at least a quarter's fall. */
        const val CONVERGENCE_RATIO = 0.75

        /** The finest change, as a share of the mean eroded depth, under which the step no longer shapes the cut. */
        const val CONVERGED_SHARE = 0.1

        /**
         * The bands the convergence is read in, degrees of latitude either side of the equator: the
         * tropics, the middle latitudes, the subpolar band, and poleward of 75 degrees, where a row's
         * cells are a quarter of the equator's width and less and where trace 2 found the change not
         * halving (docs/DESIGN_LEDGER.md, BR1).
         */
        val BAND_EDGES_DEGREES = doubleArrayOf(0.0, 30.0, 60.0, 75.0)
        val BAND_NAMES = listOf("0 to 30 degrees", "30 to 60 degrees", "60 to 75 degrees", "75 to 90 degrees")

        /** The plateau: a young range's width across and twice that along, on the ground. */
        const val PLATEAU_EAST_WEST_KM = 600.0
        const val PLATEAU_NORTH_SOUTH_KM = 300.0

        /** The plateau's polar placement, inside the band poleward of 75 degrees with its whole width. */
        const val POLAR_PLATEAU_LATITUDE_DEGREES = 82.0

        /**
         * The broad block's side and its core's depth inside its edges, km. The plate's response
         * reaches half of Airy's at a wavelength of 300 km (`Isostasy.Flexure`, a flexural parameter
         * of 67.5 km at the config's 30 km), so a core 300 km inside a block 1,200 km across stands on
         * a load whose broad part the plate gives back all but whole.
         */
        const val BROAD_BLOCK_KM = 1_200.0
        const val CORE_DEPTH_KM = 300.0

        /** How far the core may stand off Airy's, as a share of its loss: the margin for the core's distance from the edges. */
        const val AIRY_TOLERANCE = 0.05

        /**
         * How far the replay's rise may stand off the plate's run directly on the same loss, as a
         * share of the plate's on the ground: `BeltReboundTest`'s hundredth, room for a float's
         * rounding through a transform and nothing else.
         */
        const val SAME_ANSWER_SHARE = 0.01

        /** How often the answer before BR1 was asked, in rounds, as [CellKernelEveryTenRounds] asks it. */
        const val KERNEL_ROUNDS = 10

        /** How often the Airy block's reading is printed, in rounds. */
        const val REPORTED_EVERY_ROUNDS = 10

        const val SQUARE_METERS_PER_KM2 = 1e6
    }
}
