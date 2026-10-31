package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldScale
import com.cartogenesis.worldgen.pipeline.ErosionStage
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Rock settles to the same critical slope on the ground whichever way it faces.
 *
 * `ErosionConfig.criticalFallMetresPerKm` is a gradient: past sixty metres of fall a kilometre the
 * thermal sweeps move material off a cell until the slope comes down to it. A step to a neighbour
 * north or south is half as long on the ground as one east or west on this map's cells, so the drop
 * a neighbour may hold is half as large there; a sweep that allowed the east-west drop to every
 * orthogonal neighbour left north- and south-facing slopes standing at twice the critical gradient
 * (Audit III's B-D2).
 *
 * A mesa round on the ground and taller than the critical slope lets any wall stand is swept until
 * it settles, and the steepest fall left between neighbours is read off each kind of step in metres
 * a kilometre: along a row, down a column and on the diagonal. None stands past the critical slope
 * and each has settled against it. The three need not be the same figure: a wall of a given height
 * settles as a staircase whose top step is whatever is left over the whole limits below it, and the
 * limits are different drops on the three kinds of step, so each kind's steepest step sits its own
 * way inside the limit.
 */
class ThermalAspectTest {

    @Test
    fun `a settled slope stands at the critical gradient whichever way it faces`() = listOf(
        WorldGenConfig(seed = 1L, width = SIDE, height = SIDE, scale = WorldScale(worldWidthKm = PLANET_KM)),
        WorldGenConfig(seed = 1L, width = 2 * SIDE, height = SIDE, scale = WorldScale(worldWidthKm = PLANET_KM))
    ).forEach { config ->
        val cellsAcross = config.width
        val cellsDown = config.height
        val span = config.scale.reliefSpanMetres
        val cellWidthKm = config.cellWidthKm
        val cellHeightKm = config.cellHeightKm
        val mesa = FloatField.of(cellsAcross, cellsDown) { column, row ->
            val eastKm = (column - cellsAcross / 2) * cellWidthKm
            val southKm = (row - cellsDown / 2) * cellHeightKm
            val onTop = sqrt(eastKm * eastKm + southKm * southKm) < MESA_RADIUS_KM
            (BASE_METRES + if (onTop) MESA_METRES else 0.0).toFloat() / span
        }
        val settled = runBlocking {
            ErosionStage.thermalSweep(config, mesa, skipSettled = true, sweeps = SWEEPS)
        }.height

        var eastWest = 0.0
        var northSouth = 0.0
        var diagonal = 0.0
        val diagonalKm = sqrt(cellWidthKm * cellWidthKm + cellHeightKm * cellHeightKm)
        for (row in 1 until cellsDown - 1) {
            for (column in 1 until cellsAcross - 1) {
                val here = settled[column, row].toDouble() * span
                eastWest = maxOf(eastWest, abs(settled[column + 1, row] * span - here) / cellWidthKm)
                northSouth = maxOf(northSouth, abs(settled[column, row + 1] * span - here) / cellHeightKm)
                diagonal = maxOf(diagonal, abs(settled[column + 1, row + 1] * span - here) / diagonalKm)
            }
        }
        val critical = config.erosion.criticalFallMetresPerKm.toDouble()
        println(
            "THERMAL cells %.1f by %.1f km, after $SWEEPS sweeps the steepest fall left is %.1f m/km along a row, %.1f down a column and %.1f on a diagonal, against %.0f critical"
                .format(cellWidthKm, cellHeightKm, eastWest, northSouth, diagonal, critical)
        )
        listOf("along a row" to eastWest, "down a column" to northSouth, "on a diagonal" to diagonal).forEach { (step, fall) ->
            assertTrue(
                fall <= critical * (1.0 + SETTLED_EXCESS) && fall >= critical * SETTLED_AGAINST_THE_LIMIT,
                "on cells $cellWidthKm by $cellHeightKm km the steepest settled fall $step is ${"%.1f".format(fall)} m/km against the critical ${critical.toInt()}"
            )
        }
    }

    /** The mesa round on the ground, [MESA_ON_THE_GROUND_KM] about the center of ([column], [row]). */
    private fun groundMesa(config: WorldGenConfig, column: Int, row: Int): FloatField {
        val frame = GroundFrame.of(config)
        val center = row * config.width + column
        val span = config.scale.reliefSpanMetres
        return FloatField.of(config.width, config.height) { cellColumn, cellRow ->
            val onTop = frame.distanceKm(cellRow * config.width + cellColumn, center) < MESA_ON_THE_GROUND_KM
            (BASE_METRES + if (onTop) MESA_METRES else 0.0).toFloat() / span
        }
    }

    /**
     * The steepest fall a settled field holds along a row, down a column and on a diagonal, in
     * meters a kilometer of the ground each step crosses: the row's own step east, a row's height,
     * and the great circle between the two cells of a diagonal.
     */
    private fun steepestFallsOnTheGround(config: WorldGenConfig, settled: FloatField): Triple<Double, Double, Double> {
        val frame = GroundFrame.of(config)
        val span = config.scale.reliefSpanMetres
        var eastWest = 0.0
        var northSouth = 0.0
        var diagonal = 0.0
        for (row in 0 until config.height - 1) {
            for (column in 0 until config.width) {
                val east = (column + 1) % config.width
                val here = settled[column, row].toDouble() * span
                eastWest = maxOf(eastWest, abs(settled[east, row] * span - here) / frame.eastWestStepKm[row])
                northSouth = maxOf(northSouth, abs(settled[column, row + 1] * span - here) / config.cellHeightKm)
                val diagonalKm = frame.distanceKm(row * config.width + column, (row + 1) * config.width + east)
                diagonal = maxOf(diagonal, abs(settled[east, row + 1] * span - here) / diagonalKm)
            }
        }
        return Triple(eastWest, northSouth, diagonal)
    }

    /**
     * Rock settles to the critical slope on the ground at 70 degrees as it does at the equator,
     * whichever way it faces: a step east there is a third of the equator's on the ground, and the
     * drop the slope allows across it a third as large.
     *
     * A mesa round on the ground, [MESA_ON_THE_GROUND_KM] about a point at 70 degrees on the
     * 12,000 km planet's square cells, and its twin about the equator, the control, are swept until
     * they settle, and each kind of step's steepest fall is read in meters a kilometer of the
     * ground it crosses, against [SETTLED_EXCESS] and [SETTLED_AGAINST_THE_LIMIT] as above. Read as
     * the equator's on every row, a step east at 70 degrees held the equator's drop over a third of
     * the ground, about 175 m a kilometer against the 60 allowed (docs/DESIGN_LEDGER.md, R2 ground
     * magnitudes).
     */
    @Test
    fun `a settled slope stands at the critical gradient on the ground at 70 degrees as at the equator`() {
        val config = WorldGenConfig(seed = 1L, width = 2 * SIDE, height = SIDE, scale = WorldScale(worldWidthKm = PLANET_KM))
        val critical = config.erosion.criticalFallMetresPerKm.toDouble()
        val failures = ArrayList<String>()
        for ((place, row) in listOf("70 degrees" to POLAR_MESA_ROW, "the equator" to config.height / 2)) {
            val settled = runBlocking {
                ErosionStage.thermalSweep(config, groundMesa(config, config.width / 2, row), skipSettled = true, sweeps = GROUND_SWEEPS)
            }.height
            val (eastWest, northSouth, diagonal) = steepestFallsOnTheGround(config, settled)
            println(
                "THERMAL on the ground, a mesa about %s (row %d): the steepest settled fall is %.1f m/km along a row, %.1f down a column and %.1f on a diagonal, against %.0f critical"
                    .format(place, row, eastWest, northSouth, diagonal, critical)
            )
            listOf("along a row" to eastWest, "down a column" to northSouth, "on a diagonal" to diagonal).forEach { (step, fall) ->
                if (fall > critical * (1.0 + SETTLED_EXCESS) || fall < critical * SETTLED_AGAINST_THE_LIMIT) {
                    failures.add("about $place the steepest settled fall $step is ${"%.1f".format(fall)} m/km")
                }
            }
        }
        assertTrue(failures.isEmpty(), "against the critical ${critical.toInt()} m/km: $failures")
    }

    /**
     * The sweeps move material and make none, row by row: each transfer is subtracted from the
     * giver and added to the receiver as one figure, because both read one limit for the edge
     * between them, so what a sweep changes in the field's total is only its own rounding.
     *
     * Over the polar mesa's sweeps, the double sum of the field's float heights moves by no more
     * than one float step of a height of one for every cell a sweep changed, the count taken here;
     * a cell's new height is two float operations on heights under one, each rounded by half a
     * step at most. The control keys each diagonal's limit by the cell's own row, so the two ends
     * of an edge across rows subtract different figures and the transfers no longer balance; it
     * breaks the bound, and its reading is printed.
     */
    @Test
    fun `the sweeps conserve the field's mass on every row, and keyed by the cell they do not`() {
        val config = WorldGenConfig(seed = 1L, width = 2 * SIDE, height = SIDE, scale = WorldScale(worldWidthKm = PLANET_KM))
        val readings = ArrayList<String>()
        val fits = HashMap<Boolean, Boolean>()
        for (keyedByEdge in listOf(true, false)) {
            var field = groundMesa(config, config.width / 2, POLAR_MESA_ROW)
            val before = field.data.sumOf { it.toDouble() }
            var updatedCells = 0L
            repeat(MASS_SWEEPS) {
                val next = runBlocking {
                    ErosionStage.thermalSweep(config, field, skipSettled = true, sweeps = 1, diagonalKeyedByEdge = keyedByEdge)
                }.height
                for (cell in next.data.indices) if (next.data[cell] != field.data[cell]) updatedCells++
                field = next
            }
            val after = field.data.sumOf { it.toDouble() }
            val bound = updatedCells * Math.ulp(1f).toDouble()
            val moved = abs(after - before)
            fits[keyedByEdge] = moved <= bound
            readings.add(
                "keyed by the %s: the total moved %.3e of the field (%.3f m a cell changed) over %d cells changed, against %.3e"
                    .format(if (keyedByEdge) "edge" else "cell", moved, moved * config.scale.reliefSpanMetres / updatedCells.coerceAtLeast(1), updatedCells, bound)
            )
        }
        println("THERMAL mass over $MASS_SWEEPS sweeps of the polar mesa: " + readings.joinToString("; "))
        assertTrue(fits.getValue(true), "the sweeps made or lost mass past their rounding: ${readings[0]}")
        assertTrue(!fits.getValue(false), "the control keyed by the cell balanced too, so the bound cannot tell the two apart: ${readings[1]}")
    }

    private companion object {
        /**
         * A 256 grid: cells 46.9 km across and 23.4 km down, so the critical slope allows a drop of
         * 2,812 m to a neighbor east or west and 1,406 m to one north or south; and twice as many
         * columns, whose square cells allow 1,406 m both ways.
         */
        const val SIDE = 256

        /**
         * The planet the mesa stands on, 12,000 km round, so that a 256 grid's cells are the ones
         * above. On the Earth-sized planet they are 157 km across, a wall of one cell may hold
         * 9,400 m, and the mesa would stand without a sweep; what is measured is the sweep, not the
         * planet.
         */
        const val PLANET_KM = 12_000.0

        /** The mesa: 6,000 m above its plain, which no wall of one cell can hold either way. */
        const val MESA_METRES = 6_000.0
        const val MESA_RADIUS_KM = 1_200.0

        /** The plain, well above the floor of the height field. */
        const val BASE_METRES = 9_000.0

        /** Enough sweeps for the walls to settle: each moves a share of the excess a cell. */
        const val SWEEPS = 1_500

        /**
         * How far past the critical slope a settled fall may stand: a hundredth. A cell stops
         * handing material on once its whole excess over every neighbour is a thousandth of the
         * limit, so no single step stands further past it than that and its rounding; the
         * square-celled sweep left north- and south-facing falls at twice the limit.
         */
        const val SETTLED_EXCESS = 0.01

        /**
         * How far below the critical slope the steepest settled fall may stand: three quarters of
         * it. Each sweep hands on a share of the excess and no more than half the steepest drop, so
         * a wall relaxes to a staircase a little inside the limit rather than onto it — measured at
         * 0.85 of it along a row — and a reading far below would mean the walls had been flattened
         * rather than settled.
         */
        const val SETTLED_AGAINST_THE_LIMIT = 0.75

        /**
         * The mesa round on the ground, its radius in kilometers: 18 degrees of the 12,000 km
         * planet, so the one about 70 degrees reaches 88 and its apron the rows by the pole, where a
         * step east is a kilometer or less.
         */
        const val MESA_ON_THE_GROUND_KM = 600.0

        /** The row of the 256-row grid whose center stands at 70 degrees north: 90 - 70 degrees over 180/256 a row, less half a row. */
        const val POLAR_MESA_ROW = 28

        /**
         * Enough sweeps for the mesa on the ground to settle: by the pole a step east is half a
         * kilometer, so the 100 km apron a 6,000 m wall needs at 60 m a kilometer is two hundred
         * cells along a row, where above it was four, and material moves a cell a sweep. The
         * rows by the pole stand within the settled excess at this count and not at 1,500
         * (docs/DESIGN_LEDGER.md, R2 ground magnitudes).
         */
        const val GROUND_SWEEPS = 10_000

        /** The sweeps the mass is followed over, one at a time. */
        const val MASS_SWEEPS = 400
    }
}
