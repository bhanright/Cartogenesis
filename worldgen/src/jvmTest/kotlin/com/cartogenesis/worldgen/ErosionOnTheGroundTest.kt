package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.GroundSteps
import com.cartogenesis.worldgen.math.RowSteps
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.HydraulicErosion
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The erosion's magnitudes are read on the ground each row stands for, not on the sheet's cells
 * (docs/DESIGN_LEDGER.md, R2 ground magnitudes).
 *
 * A row of the map is a parallel, so a step east or west on it is `cos(latitude)` of the
 * equator's cell width and a cell on it is `cos(latitude)` of the equator's cell's ground. Read as
 * the equator's, a polar east-west reach was cut and carried at `cos` of its pace, and a polar
 * catchment was counted `1 / cos` too large.
 */
class ErosionOnTheGroundTest {

    /**
     * [RowSteps.between] reads one length for one edge from either end, the row's own step east or
     * west, a row's height north or south, and the pair of rows' diagonal; on the sheet's steps it
     * is [GroundSteps.between] to the bit.
     */
    @Test
    fun `a step between two cells reads the same from either end, and the sheet's is the equator's`() {
        val failures = ArrayList<String>()
        for (config in listOf(WorldGenConfig.forRows(1L, BETWEEN_ROWS), WorldGenConfig(seed = 1L, width = BETWEEN_ROWS, height = BETWEEN_ROWS))) {
            val width = config.width
            val height = config.height
            val rows = config.routingSteps
            val sheet = RowSteps.sheet(config.cellHeightInCellWidths, height)
            val equator = GroundSteps(config.cellHeightInCellWidths)
            for (row in 0 until height) {
                for (column in listOf(0, 1, width / 2, width - 1)) {
                    val cell = row * width + column
                    for (rowStep in -1..1) {
                        val otherRow = row + rowStep
                        if (otherRow < 0 || otherRow >= height) continue
                        for (columnStep in -1..1) {
                            if (rowStep == 0 && columnStep == 0) continue
                            val other = otherRow * width + (column + columnStep + width) % width
                            val forth = rows.between(cell, other, width)
                            val back = rows.between(other, cell, width)
                            val expected = rows.of(row, columnStep, rowStep)
                            if (forth.toRawBits() != back.toRawBits()) failures.add("$width x $height: $cell to $other reads $forth, back $back")
                            if (forth.toRawBits() != expected.toRawBits()) failures.add("$width x $height: $cell to $other reads $forth, the row's step $expected")
                            val onSheet = sheet.between(cell, other, width)
                            val equatorStep = equator.between(cell, other, width)
                            if (onSheet.toRawBits() != equatorStep.toRawBits()) failures.add("$width x $height: the sheet's $cell to $other reads $onSheet, the equator's $equatorStep")
                        }
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "${failures.size} steps read amiss: ${failures.take(6)}")
    }

    /**
     * A catchment's water is its ground: two patches of land under the same rain, one about the
     * equator and one about 75 degrees with as many times the cells as its row's cells are smaller,
     * each carry to their outlet their ground in the equator's cells, within [CATCHMENT_TOLERANCE].
     * The equator's patch is the control, whose cells are its ground to a millionth; counted as
     * cells, the polar patch's water was 3.86 times its ground.
     */
    @Test
    fun `a catchment carries its ground's water, at 75 degrees as at the equator`() {
        val config = WorldGenConfig.forRows(1L, ISOTROPY_ROWS)
        val width = config.width
        val height = config.height
        val frame = GroundFrame.of(config)
        val isLand = BooleanArray(width * height)
        val flowTarget = IntArray(width * height) { -1 }
        val rowOfPolar = ((90.0 - POLAR_CATCHMENT_DEGREES) / (180.0 / height) - 0.5).roundToInt()
        val equatorFirstRow = height / 2 - CATCHMENT_ROWS / 2
        val polarFirstRow = rowOfPolar - CATCHMENT_ROWS / 2
        fun groundOfRows(firstRow: Int): Double = (firstRow until firstRow + CATCHMENT_ROWS).sumOf { frame.cosLatitude[it] }
        val polarColumns = (CATCHMENT_COLUMNS * groundOfRows(equatorFirstRow) / groundOfRows(polarFirstRow)).roundToInt()

        // Each cell drains west along its row to the patch's first column, which drains south to
        // the outlet in its last row, which drains into the sea west of it. Returns the outlet and
        // the patch's ground in the equator's cells.
        fun lay(firstRow: Int, firstColumn: Int, columns: Int): Pair<Int, Double> {
            var ground = 0.0
            for (row in firstRow until firstRow + CATCHMENT_ROWS) {
                for (offset in 0 until columns) {
                    val cell = row * width + firstColumn + offset
                    isLand[cell] = true
                    ground += frame.cosLatitude[row]
                    flowTarget[cell] = if (offset == 0 && row < firstRow + CATCHMENT_ROWS - 1) cell + width else cell - 1
                }
            }
            return ((firstRow + CATCHMENT_ROWS - 1) * width + firstColumn) to ground
        }
        val (equatorOutlet, equatorGround) = lay(equatorFirstRow, CATCHMENT_FIRST_COLUMN, CATCHMENT_COLUMNS)
        val (polarOutlet, polarGround) = lay(polarFirstRow, CATCHMENT_FIRST_COLUMN, polarColumns)
        val landCells = isLand.count { it }
        val discharge = FlowRouting.accumulate(
            width, height, isLand, FloatField(width, height), flowTarget, landCells, config.routingSteps
        ) { 1f }.data
        val equatorShare = discharge[equatorOutlet] / equatorGround
        val polarShare = discharge[polarOutlet] / polarGround
        println(
            "GROUND catchment: about the equator %d cells of %.2f equator cells' ground carry %.2f (%.4f of it, share %.4f of the land's water); about %.0f degrees %d cells of %.2f carry %.2f (%.4f of it, share %.4f)"
                .format(CATCHMENT_ROWS * CATCHMENT_COLUMNS, equatorGround, discharge[equatorOutlet], equatorShare, discharge[equatorOutlet] / landCells,
                    POLAR_CATCHMENT_DEGREES, CATCHMENT_ROWS * polarColumns, polarGround, discharge[polarOutlet], polarShare, discharge[polarOutlet] / landCells)
        )
        assertTrue(abs(equatorShare - 1.0) <= CATCHMENT_TOLERANCE, "about the equator a catchment carries %.4f of its ground".format(equatorShare))
        assertTrue(abs(polarShare - 1.0) <= CATCHMENT_TOLERANCE, "about $POLAR_CATCHMENT_DEGREES degrees a catchment carries %.4f of its ground".format(polarShare))
    }

    /** What one round did to a channel, cell by cell from its base up. */
    private class ChannelRound(
        val groundKm: DoubleArray,
        val beforeMetres: DoubleArray,
        val afterMetres: DoubleArray,
        val predictedMetres: DoubleArray,
        val stepCellWidths: DoubleArray
    )

    /**
     * A straight channel of [CHANNEL_KM] on the ground, from a fixed base at the shoreline on the
     * row nearest [latitudeDegrees] north, stepping [columnStep] columns and [rowStep] rows a cell,
     * so poleward up a meridian, up the grid's diagonal or east along the row; its ground rises
     * [CHANNEL_SLOPE_METRES_PER_KM] a kilometer of the ground each step crosses; every cell carries
     * the same prescribed water and erodibility one. One production round of
     * [HydraulicErosion.incise] on the application's grid, against the recursion written here with
     * the ground's step: `z' = (z + F z_r') / (1 + F)`, `F = c sqrt(Q) / L`, with `L` the great
     * circle between the cell and its receiver in the equator's cell widths.
     */
    private fun channelRound(config: WorldGenConfig, latitudeDegrees: Double, columnStep: Int, rowStep: Int): ChannelRound {
        val width = config.width
        val height = config.height
        val cellCount = width * height
        val frame = GroundFrame.of(config)
        val scale = config.scale
        val rates = HydraulicErosion.Rates(config, EARTH_OCEAN_SHARE)
        val baseRow = ((90.0 - latitudeDegrees) / (180.0 / height) - 0.5).roundToInt().coerceIn(0, height - 1)
        val base = baseRow * width + width / 4
        val cells = ArrayList<Int>()
        val groundKm = ArrayList<Double>()
        var walked = 0.0
        var cell = base
        while (walked < CHANNEL_KM) {
            val next = frame.cellAt(cell % width, cell / width, columnStep, rowStep)
            walked += frame.distanceKm(cell, next)
            cells.add(next)
            groundKm.add(walked)
            cell = next
        }
        val shoreline = scale.fieldAtAltitude(0f)
        val landRange = scale.landHalfOfField
        val isLand = BooleanArray(cellCount)
        val directions = IntArray(cellCount) { -1 }
        val surface = FloatArray(cellCount) { scale.fieldAtAltitude(-1f) }
        for ((index, here) in cells.withIndex()) {
            isLand[here] = true
            directions[here] = if (index == 0) base else cells[index - 1]
            surface[here] = scale.fieldAtAltitude((CHANNEL_SLOPE_METRES_PER_KM * groundKm[index]).toFloat())
        }
        val beforeMetres = DoubleArray(cells.size) { scale.altitudeAtField(surface[cells[it]]).toDouble() }
        val relative = FloatArray(cellCount) { (surface[it] - shoreline) / landRange }
        // One land cell, so a cell's share of the water is its discharge: `F` one on a step of the
        // equator's cell width.
        val rootShare = 1.0 / rates.courantCoefficient
        val discharge = FloatArray(cellCount) { (rootShare * rootShare).toFloat() }
        HydraulicErosion.incise(
            rates, width, cells.reversed().toIntArray(), directions, isLand, relative, relative, discharge, 1f, landRange,
            shoreline, FloatArray(cellCount) { 1f }, surface, incisedAt = null
        )
        val afterMetres = DoubleArray(cells.size) { scale.altitudeAtField(surface[cells[it]]).toDouble() }
        val stepCellWidths = DoubleArray(cells.size) { index ->
            frame.distanceKm(cells[index], if (index == 0) base else cells[index - 1]) / config.cellWidthKm
        }
        val predicted = DoubleArray(cells.size)
        var receiverAfter = 0.0
        for (index in cells.indices) {
            val courant = rates.courantCoefficient * rootShare / stepCellWidths[index]
            predicted[index] = (beforeMetres[index] + courant * receiverAfter) / (1.0 + courant)
            receiverAfter = predicted[index]
        }
        return ChannelRound(groundKm.toDoubleArray(), beforeMetres, afterMetres, predicted, stepCellWidths)
    }

    /**
     * The same channel incises at the same rate whatever its bearing and its latitude: the
     * stream-power law knows the slope and the water and not which way the reach runs.
     *
     * Nine channels, up a meridian, up the grid's diagonal and east along a row, at the equator, 60
     * and 80 degrees, on the application's grid; each cell's new height against the recursion with
     * the ground's step, and beyond [ASYMPTOTE_FROM_KM] each cell's lowering against the law's
     * step-free asymptote, `F S L = c sqrt(Q) S` a round, within [HEIGHT_TOLERANCE_METRES]. The
     * equator's three are the control: there every step is the equator's to a millionth, on the
     * row's steps and on the sheet's alike. Read on the sheet's steps, an east-west channel at 60
     * degrees lowered by half the law and at 80 by a sixth.
     */
    @Test
    fun `a channel incises at the law's rate at every bearing and latitude`() {
        val config = WorldGenConfig.forRows(1L, ISOTROPY_ROWS)
        val failures = ArrayList<String>()
        val readings = ArrayList<String>()
        val asymptoteMetres = CHANNEL_SLOPE_METRES_PER_KM * config.cellWidthKm
        for (latitude in listOf(0.0, 60.0, 80.0)) {
            for ((name, step) in listOf("meridian" to (0 to -1), "diagonal" to (1 to -1), "east-west" to (1 to 0))) {
                val round = channelRound(config, latitude, step.first, step.second)
                var worstLaw = 0.0
                var worstAsymptote = 0.0
                var lowering = 0.0
                var counted = 0
                for (index in round.groundKm.indices) {
                    if (round.groundKm[index] < ASYMPTOTE_FROM_KM) continue
                    worstLaw = maxOf(worstLaw, abs(round.afterMetres[index] - round.predictedMetres[index]))
                    val lowered = round.beforeMetres[index] - round.afterMetres[index]
                    worstAsymptote = maxOf(worstAsymptote, abs(lowered - asymptoteMetres))
                    lowering += lowered
                    counted++
                }
                readings.add(
                    "%s at %.0f: %d cells of %.3f cell widths, lowered %.3f m a round beyond %.0f km (the law %.3f), worst %.4f m off the recursion"
                        .format(name, latitude, round.groundKm.size, round.stepCellWidths.last(), lowering / counted.coerceAtLeast(1),
                            ASYMPTOTE_FROM_KM, asymptoteMetres, worstLaw)
                )
                if (counted == 0) failures.add("$name at $latitude has no cell beyond $ASYMPTOTE_FROM_KM km")
                if (worstLaw > HEIGHT_TOLERANCE_METRES) failures.add("$name at $latitude stands %.4f m off the law's recursion".format(worstLaw))
                if (worstAsymptote > HEIGHT_TOLERANCE_METRES) failures.add("$name at $latitude lowers %.4f m off the law's %.3f m".format(worstAsymptote, asymptoteMetres))
            }
        }
        println("GROUND incision isotropy: " + readings.joinToString("; "))
        assertTrue(failures.isEmpty(), "the cut knows the bearing or the latitude: $failures")
    }

    private companion object {
        /** Rows of the two grids the steps are read on: square cells, 1,024 by 512, and half-height cells, 512 by 512. */
        const val BETWEEN_ROWS = 512

        /** The application's grid, 2,048 by 1,024 square cells of 19.6 km. */
        const val ISOTROPY_ROWS = 1_024

        /** The catchments: rows each, the equator's columns and first column, and the polar one's latitude. */
        const val CATCHMENT_ROWS = 10
        const val CATCHMENT_COLUMNS = 20
        const val CATCHMENT_FIRST_COLUMN = 100
        const val POLAR_CATCHMENT_DEGREES = 75.0

        /** How far a catchment's water may stand from its ground: a hundredth, the definition's bar. */
        const val CATCHMENT_TOLERANCE = 0.01

        /** The channels' length on the ground, and their fall on it. */
        const val CHANNEL_KM = 400.0
        const val CHANNEL_SLOPE_METRES_PER_KM = 1.0

        /**
         * Where a channel's lowering is read against the law's asymptote: three quarters up it.
         * From the fixed base the lowering converges on the asymptote by `F / (1 + F)` a cell, a
         * half a cell on the equator's step at `F` one, so by 300 km, fifteen of its cells, it is
         * within 2^-15 of it, under a millimeter of the 19.6 m.
         */
        const val ASYMPTOTE_FROM_KM = 300.0

        /**
         * How far a height may sit from the law, in meters: ten of the height field's float steps
         * near the shoreline, each 16,000 m over 2^24, a little under a millimeter, as
         * `ImplicitIncisionTest` holds the plane to.
         */
        const val HEIGHT_TOLERANCE_METRES = 0.01
    }
}
