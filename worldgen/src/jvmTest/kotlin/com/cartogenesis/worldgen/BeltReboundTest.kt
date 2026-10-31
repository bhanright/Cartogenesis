package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GaussianBlur
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CrustMap
import com.cartogenesis.worldgen.pipeline.CrustRebound
import com.cartogenesis.worldgen.pipeline.Isostasy
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * The crust's answer to the rock the belts' replay takes off (`CrustRebound`, docs/DESIGN_LEDGER.md,
 * BR1): the plate's flexure on the sphere, the same at every latitude on the ground, its volume the
 * Airy share of the loss's on the ground, and a narrow cut held up by the plate's stiffness.
 *
 * Each clause is run twice: on [CrustRebound], where it must hold, and on the answer the replay gave
 * before BR1, Airy's share of the loss through a Gaussian of the history's map kernel laid in cells
 * ([CellKernelRebound]), where it must fail. That second half is each guard shown failing on the
 * code it exists to catch, kept so it cannot quietly stop biting.
 */
class BeltReboundTest {

    /**
     * A trench one cell wide and [TRENCH_DEPTH_METERS] deep cut across a broad block at the equator
     * rebounds, at its own cells, as the plate's flexure run directly on the trench's loss has it,
     * within [SAME_ANSWER_TOLERANCE]: the replay's answer is the plate's, with nothing laid over it.
     * A cut a cell wide is broadband, so its rebound is no single wavelength's share of Airy's; at
     * 256 rows the plate gives back about half of Airy's at the trench, the kernel in cells two thirds.
     */
    @Test
    fun `a trench a cell wide rebounds as the plate holds it`() {
        val config = WorldGenConfig.forRows(SEED, TRENCH_ROWS)
        val block = PlateauFixture(config, 0.0, BROAD_BLOCK_KM, BROAD_BLOCK_KM)
        val column = config.width / 2
        val trench = (0 until config.height).map { it * config.width + column }.filter { block.share[it] > HALF }
        check(trench.size > 2) { "the trench crosses no block" }
        val loss = FloatArray(config.width * config.height)
        for (cell in trench) loss[cell] = TRENCH_DEPTH_METERS
        val airy = airyShareOf(config) * TRENCH_DEPTH_METERS

        val direct = FloatArray(loss.size)
        val load = FloatArray(loss.size) { -loss[it] * config.isostasy.continentalCrustDensity * config.isostasy.gravity }
        val directRise = -Isostasy.Flexure(config).deflectionMetres(load, direct)
        for (cell in direct.indices) direct[cell] = -direct[cell]

        fun worstAgainstTheDirect(label: String, rebound: FloatArray, rise: Double): Double {
            var worst = 0.0
            for (cell in trench) worst = maxOf(worst, abs((rebound[cell] + rise) / (direct[cell] + directRise) - 1))
            val middle = trench[trench.size / 2]
            println(
                "REBOUND %s: the trench's middle cell rises %.1f m, %.3f of Airy's %.1f (the plate's own %.3f); worst %.4f off the plate's along the trench"
                    .format(Locale.ROOT, label, rebound[middle] + rise, (rebound[middle] + rise) / airy, airy, (direct[middle] + directRise) / airy, worst)
            )
            return worst
        }
        val replay = FloatArray(loss.size)
        val replayRise = runBlocking { CrustRebound(config, null).answer(loss, replay) }
        val worst = worstAgainstTheDirect("trench, the replay", replay, replayRise)
        val kernel = CellKernelRebound(config).answer(loss)
        val kernelWorst = worstAgainstTheDirect("trench, the kernel in cells", kernel, 0.0)
        assertTrue("the replay's trench stands %.4f off the plate's, outside %.2f".format(Locale.ROOT, worst, SAME_ANSWER_TOLERANCE), worst <= SAME_ANSWER_TOLERANCE)
        assertTrue(
            "the kernel in cells answers the trench within %.2f of the plate (worst %.4f), so this clause no longer reads the answer".format(Locale.ROOT, SAME_ANSWER_TOLERANCE, kernelWorst),
            kernelWorst > SAME_ANSWER_TOLERANCE
        )
    }

    /**
     * The same plateau of loss, [PLATEAU_EAST_WEST_KM] by [PLATEAU_NORTH_SOUTH_KM] of ground taken
     * down [BLOCK_LOSS_METERS], rebounds alike at the equator and at [POLAR_LATITUDE_DEGREES]: its
     * rebound over Airy's share of the loss across its east and west edges, along the middle half of
     * its width north to south, binned by [PROFILE_BIN_KM] of ground distance from the edge out to
     * [PROFILE_REACH_KM], within [FlexureOnTheSphereTest.DISC_TOLERANCE] of the equator's in every
     * bin, the bar a disc of load is held to at every latitude. At the application's grid, where a
     * cell is under a third of the flexural parameter; east and west, since that is the bearing a
     * row's cells narrow along.
     *
     * The kernel in cells spreads 48 km of the equator's cells east and west on every row, a seventh
     * of that on the ground at 82 degrees, so the plateau's flanks there rise as a step.
     */
    @Test
    fun `the rebound round a plateau is the same by the pole as at the equator`() {
        val config = WorldGenConfig.forRows(SEED, PROFILE_ROWS)
        val airy = airyShareOf(config) * BLOCK_LOSS_METERS
        val placements = listOf(0.0, POLAR_LATITUDE_DEGREES).map { PlateauFixture(config, it, PLATEAU_EAST_WEST_KM, PLATEAU_NORTH_SOUTH_KM) }
        val losses = placements.map { fixture -> FloatArray(fixture.share.size) { fixture.share[it] * BLOCK_LOSS_METERS } }
        val crust = CrustRebound(config, null)
        val onThePlate = placements.indices.map { index ->
            val rebound = FloatArray(losses[index].size)
            val rise = runBlocking { crust.answer(losses[index], rebound) }
            profileOf(placements[index], rebound, rise, airy)
        }
        val kernel = CellKernelRebound(config)
        val inCells = placements.indices.map { profileOf(placements[it], kernel.answer(losses[it]), 0.0, airy) }
        val worst = worstBin("the plate", onThePlate)
        val kernelWorst = worstBin("the kernel in cells", inCells)
        assertTrue(
            "the plateau's rebound by the pole stands %.3f of Airy's off the equator's, outside %.2f".format(Locale.ROOT, worst, FlexureOnTheSphereTest.DISC_TOLERANCE),
            worst <= FlexureOnTheSphereTest.DISC_TOLERANCE
        )
        assertTrue(
            "the kernel in cells keeps the plateau's rebound within %.2f by the pole (worst %.3f), so this clause no longer reads the metric".format(Locale.ROOT, FlexureOnTheSphereTest.DISC_TOLERANCE, kernelWorst),
            kernelWorst > FlexureOnTheSphereTest.DISC_TOLERANCE
        )
    }

    /**
     * A loss on the rows by a pole, [BLOCK_LOSS_METERS] over every cell of the [POLAR_LOSS_ROWS] rows
     * nearest the north pole, comes back on the ground as Airy's share of its volume on the ground,
     * within [VOLUME_TOLERANCE]: the bend keeps its load's volume where the load is, the planet-wide
     * mean it leaves to the datum added back. A kernel in cells keeps the cells' sum, and at the pole
     * it clamps, so the slivers' loss comes back on rows with several times their ground.
     *
     * The same on row 0 alone falls short, and is recorded: the cap reads a node's load as the mean
     * of the cells round it at their centers, and row 0's centers stand half a row from the pole,
     * where its ground runs from the pole to a whole row out, so a load on that row alone loses a
     * twentieth of its volume at 256 rows and a tenth at 1,024 (docs/TODO.md, the cap's entry).
     */
    @Test
    fun `a loss by the pole comes back as Airy's share of its volume, on the ground`() {
        val config = WorldGenConfig.forRows(SEED, TRENCH_ROWS)
        val frame = GroundFrame.of(config)
        val crust = CrustRebound(config, null)
        val kernel = CellKernelRebound(config)
        fun lossOnRows(rows: Int) = FloatArray(config.width * config.height).also { loss ->
            for (cell in 0 until rows * config.width) loss[cell] = BLOCK_LOSS_METERS
        }
        fun volumeShare(loss: FloatArray, rebound: FloatArray, rise: Double): Double {
            var given = 0.0
            var lost = 0.0
            for (cell in loss.indices) {
                val ground = frame.cosLatitude[cell / config.width]
                given += (rebound[cell] + rise) * ground
                lost += loss[cell] * ground
            }
            return given / (airyShareOf(config) * lost)
        }
        fun plateShare(loss: FloatArray): Double {
            val rebound = FloatArray(loss.size)
            val rise = runBlocking { crust.answer(loss, rebound) }
            return volumeShare(loss, rebound, rise)
        }
        val polar = lossOnRows(POLAR_LOSS_ROWS)
        val share = plateShare(polar)
        val kernelShare = volumeShare(polar, kernel.answer(polar), 0.0)
        val poleRow = lossOnRows(1)
        val poleRowShare = plateShare(poleRow)
        println(
            "REBOUND by the pole: the plate gives back %.4f of Airy's volume on the ground, the kernel in cells %.4f; on row 0 alone the plate %.4f, the kernel %.4f"
                .format(Locale.ROOT, share, kernelShare, poleRowShare, volumeShare(poleRow, kernel.answer(poleRow), 0.0))
        )
        assertTrue("the plate gives back %.4f of Airy's volume for a loss by the pole".format(Locale.ROOT, share), abs(share - 1) <= VOLUME_TOLERANCE)
        assertTrue(
            "the kernel in cells gives back %.4f of Airy's volume, within %.2f, so this clause no longer reads the ground".format(Locale.ROOT, kernelShare, VOLUME_TOLERANCE),
            abs(kernelShare - 1) > VOLUME_TOLERANCE
        )
        KnownFailures.expect(POLE_ROW_FINDING, "0.9447 of Airy's") {
            if (abs(poleRowShare - 1) > VOLUME_TOLERANCE) {
                throw RecordedViolation(
                    "the plate gives back %.4f of Airy's volume for a loss on row 0 alone".format(Locale.ROOT, poleRowShare),
                    "%.4f of Airy's".format(Locale.ROOT, poleRowShare)
                )
            }
        }
    }

    // ------------------------------------------------------------------ the readings

    /** [rebound] plus [rise], over [airy], each bin's mean on its ground, by the cells' ground distance east or west from [fixture]'s edge. */
    private fun profileOf(fixture: PlateauFixture, rebound: FloatArray, rise: Double, airy: Double): Map<Int, Double> {
        val sums = HashMap<Int, Double>()
        val grounds = HashMap<Int, Double>()
        for (cell in rebound.indices) {
            if (abs(fixture.northKm[cell]) > PLATEAU_NORTH_SOUTH_KM / 4) continue
            val distance = abs(fixture.eastKm[cell]) - PLATEAU_EAST_WEST_KM / 2
            if (distance > PROFILE_REACH_KM) continue
            val bin = floor(distance / PROFILE_BIN_KM).toInt()
            val ground = fixture.frame.cosLatitude[cell / fixture.config.width]
            sums[bin] = (sums[bin] ?: 0.0) + ground * (rebound[cell] + rise) / airy
            grounds[bin] = (grounds[bin] ?: 0.0) + ground
        }
        return sums.mapValues { (bin, sum) -> sum / grounds.getValue(bin) }
    }

    /** The largest difference between the two placements' profiles over the bins both read, printed bin by bin. */
    private fun worstBin(label: String, profiles: List<Map<Int, Double>>): Double {
        val (equator, polar) = profiles
        var worst = 0.0
        val line = StringBuilder()
        for (bin in equator.keys.filter { it in polar }.sorted()) {
            val off = abs(polar.getValue(bin) - equator.getValue(bin))
            worst = maxOf(worst, off)
            line.append(" %d:%.3f/%.3f".format(Locale.ROOT, bin * PROFILE_BIN_KM.toInt(), equator.getValue(bin), polar.getValue(bin)))
        }
        println("REBOUND plateau profile, %s (km from the edge: equator/%.0f degrees, of Airy's):%s; worst %.3f".format(Locale.ROOT, label, POLAR_LATITUDE_DEGREES, line, worst))
        return worst
    }

    /**
     * The answer the replay gave before BR1, kept as the guards' control: Airy's share of the loss
     * through a Gaussian of the history's map kernel ([CrustMap.KERNEL_SPREAD_SPACINGS] of
     * `TectonicsConfig.historyCellKm`, 48 km) laid in the equator's cells on every row.
     */
    private class CellKernelRebound(private val config: WorldGenConfig) {
        fun answer(lossMeters: FloatArray): FloatArray {
            val spreadKm = CrustMap.KERNEL_SPREAD_SPACINGS * config.tectonics.historyCellKm
            val field = FloatField(config.width, config.height, lossMeters.copyOf())
            GaussianBlur.apply(field, spreadKm / config.cellWidthKm, spreadKm / config.cellHeightKm)
            val share = airyShareOf(config).toFloat()
            return FloatArray(lossMeters.size) { share * field.data[it] }
        }
    }

    private companion object {
        const val SEED = 42L

        /** The replay's guard grid, where a cell is wider than the flexural parameter. */
        const val TRENCH_ROWS = 256

        /** The application's grid, where a cell is under a third of the flexural parameter. */
        const val PROFILE_ROWS = 1024

        const val TRENCH_DEPTH_METERS = 1_000f
        const val BLOCK_LOSS_METERS = 1_000f
        const val HALF = 0.5f

        /** The broad block the trench is cut across, km, `BeltReplayTest`'s. */
        const val BROAD_BLOCK_KM = 1_200.0

        /** The plateau, km on the ground, `BeltReplayTest`'s, and its polar placement. */
        const val PLATEAU_EAST_WEST_KM = 600.0
        const val PLATEAU_NORTH_SOUTH_KM = 300.0
        const val POLAR_LATITUDE_DEGREES = 82.0

        /** The profile's bins and how far out from the plateau's edge it is read, km: past the forebulge's crest. */
        const val PROFILE_BIN_KM = 20.0
        const val PROFILE_REACH_KM = 400.0

        /** The same answer as the plate's: a hundredth, room for a float's rounding through a transform and nothing else. */
        const val SAME_ANSWER_TOLERANCE = 0.01

        /** A volume of bend against its load's Airy volume on the ground, `FlexureOnTheSphereTest`'s hundredth. */
        const val VOLUME_TOLERANCE = 0.01

        /** The rows by the pole the volume clause loads: three, the rows the tents of the cap's nodes beside the pole reach. */
        const val POLAR_LOSS_ROWS = 3

        /** The known failure a load on row 0 alone is held under. */
        const val POLE_ROW_FINDING = "BR1: the flexure gives back a twentieth short of a load on the pole row alone"

        /** Airy's share of a broad load the crust gives back, `rho_c / (rho_m - rho_fill)`. */
        fun airyShareOf(config: WorldGenConfig): Double =
            config.isostasy.continentalCrustDensity.toDouble() / (config.isostasy.mantleDensity - config.isostasy.deflectionFillDensity)
    }
}
