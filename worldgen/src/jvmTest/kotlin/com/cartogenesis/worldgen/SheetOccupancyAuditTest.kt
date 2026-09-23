package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.SnowBalance
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the reported world's southern sheet reads, before and after X1a, printed and not asserted.
 *
 * The author generated seed 969495 at 2048 on the application's defaults and reported an ice sheet
 * with dead-straight axis-aligned edges hundreds of cells long. Two of the figures that describes
 * are worth keeping and neither can be turned into a bar.
 *
 * **The longest straight run on the sheet's outline** is a shape, and how straight a body of that
 * size is entitled to be is already `OutlineRuns`' question with `OutlineRuns.allowedRunCells`'
 * answer — which this world does not break either side of the chunk, the defect being a *step* in
 * the surface rather than a run on the outline. The run is printed because it is what the eye
 * caught, and the allowance is printed beside it so a reader can see that the eye was ahead of the
 * instrument.
 *
 * **The count of land cells with a positive snow balance and no ice on them** is a census and not
 * a claim: some of that ground is genuinely ice-free — a balance of a hundredth of a millimetre, a
 * cap too small to be a sheet, a nunatak — and how much of it ought to be is the moisture supply's
 * question and not this stage's. No Earth figure stands beside either print. The 10.1% of Earth's
 * land that carries ice benchmarks neither of them, and I3's 4.86% pooled is the *final* climate's
 * ice coverage, which is a different quantity again; see docs/GEOGRAPHY.md.
 *
 * "Before" is the same envelope gated on the carving regime, which is exactly the arithmetic X1a
 * replaced — [IceSheet.profile] decides each cell on its own and reads a margin field measured
 * over the frozen ground either way, so laying the carving mask back over the thickness reproduces
 * the old field cell for cell. What it cannot reproduce is the relief window X1a also corrected,
 * so the run on the tree this chunk branched from is carried in the ledger row rather than
 * recomputed here.
 *
 * In the audit tier: one world at 2048, and it is the author's own.
 */
class SheetOccupancyAuditTest {

    private companion object {
        const val SEED = 969495L
        const val SIDE = 2048

        /** The row the wall was reported on, and the one the diagnosis could not reconcile. */
        const val REPORTED_ROW = 1600
        const val UNRECONCILED_ROW = 1700
        const val REPORTED_FROM = 1205
        const val REPORTED_TO = 1232
    }

    @Test
    fun `the southern sheet of 969495 at 2048, gated and ungated`() {
        val config = WorldGenConfig(seed = SEED, width = 512, height = 512)
            .atResolution(SIDE, SIDE)
        val generationStarted = System.nanoTime()
        val world = WorldGenerationEngine.generateBlocking(config)
        val generationSeconds = (System.nanoTime() - generationStarted) / 1e9
        val lakeId = world.rivers.lakes.lakeId
        val finishedField = world.sea.relativeElevation
        val fillStarted = System.nanoTime()
        FlowRouting.fillDepressions(config.width, config.height, world.sea.isLand, finishedField)
        val fillSeconds = (System.nanoTime() - fillStarted) / 1e9
        val bed = SeaLevelStage.apply(world.erosion.height, config)
        val balance = ClimateStage.provisionalSnowBalance(
            config, bed, OceanStage.withoutCurrents(config, bed)
        )
        var mass: GlacialMass? = null
        runBlocking { GlaciationStage.apply(config, bed, balance, null) { mass = it } }
        val tally = mass!!
        val thickness = tally.iceThicknessMetres
        val gated = FloatArray(thickness.size) {
            if (tally.sheetCarving[it]) thickness[it] else 0f
        }

        // One whole-grid priority flood, timed on the same grid against the whole generation it
        // is part of. The stage's least-slope raise is one such flood with a different step and
        // is private to it, so this is its cost measured on the same work, and it has no device
        // path, like every other flood in the pipeline.
        println(
            ("X1 FILL seed %d at %d: a whole-grid priority flood, the work of the ice surface's" +
                " least-slope raise, takes %.2f s against %.1f s for the whole world, %.2f%%")
                .format(SEED, SIDE, fillSeconds, generationSeconds, 100 * fillSeconds / generationSeconds)
        )
        var lakeCells = 0
        var lakeCellsOnIce = 0
        for (cell in lakeId.indices) {
            if (lakeId[cell] < 0) continue
            lakeCells++
            if (tally.iceThicknessMetres[cell] > 0f) lakeCellsOnIce++
        }
        println("X1 LAKES seed $SEED at $SIDE: $lakeCells lake cells, $lakeCellsOnIce on sheet ice")
        var envelopeMetres = 0.0
        var overCarvingMetres = 0.0
        var overCarvingCells = 0
        for (cell in tally.iceThicknessMetres.indices) {
            envelopeMetres += tally.iceThicknessMetres[cell]
            if (tally.iceOverCarvingMetres[cell] <= 0f) continue
            overCarvingCells++
            overCarvingMetres += tally.iceOverCarvingMetres[cell]
        }
        println(
            ("X1 OVER THE CARVING seed %d at %d: %d cells of ice fill a cut under the sheet," +
                " %.0f m deep on average, %.3f%% of the sheet's ice and not weighed by the load;" +
                " %d of them are hollows the envelope left, raised to their brim")
                .format(
                    SEED, SIDE, overCarvingCells,
                    if (overCarvingCells == 0) 0.0 else overCarvingMetres / overCarvingCells,
                    100 * overCarvingMetres / (envelopeMetres + overCarvingMetres),
                    tally.hollowFilledCells
                )
        )

        reportTheWall(config, bed, balance.data, tally)
        reportTheCensus(config, bed, balance.data, thickness, gated)
        reportTheOutline(config, thickness, gated)

        // The case asserts only that it has a subject. Everything above is a census, for the
        // reason the class comment gives.
        assertTrue(
            "the reported world carries no sheet ice at all, so this report has nothing to" +
                " measure",
            tally.sheetIce.count { it } > 0
        )
        // Except the one invariant, which is not a census: no lake stands on the ice. This world
        // put 2,630 lake cells on it when the ice surface kept its hollows. See
        // `LakesOffTheIceTest`.
        assertEquals("lake cells standing on sheet ice", 0, lakeCellsOnIce)
    }

    /**
     * The wall itself, cell by cell across it, on the row the author reported and on the row the
     * diagnosis could not reconcile.
     *
     * The second is the point of printing the first. The diagnosis had the relief share crossing
     * its threshold at x = 1213 on row 1700 while the sheet ended at x = 1216, three cells it
     * could not account for; measured against the stage's own masks the two agree to the cell, and
     * the three cells were the diagnosis's own.
     */
    private fun reportTheWall(
        config: WorldGenConfig,
        bed: SeaLevelResult,
        balance: FloatArray,
        tally: GlacialMass
    ) {
        val across = config.width
        val relief = GlaciationStage.localRelief(
            config.width, config.height, bed.relativeElevation.data,
            (config.glaciation.reliefWindow * config.cellsFor(config.glaciation.valleyWidthKm))
                .toInt().coerceIn(2, 64),
            config.glaciation.reliefWindowOctagon
        )
        val threshold = config.scale.reliefShareOfMetres(config.glaciation.valleyReliefMetres)
        listOf(REPORTED_ROW, UNRECONCILED_ROW).forEach { row ->
            var lastCarving = -1
            var lastIce = -1
            var firstChannelled = -1
            for (column in REPORTED_FROM..REPORTED_TO) {
                val cell = row * across + column
                if (firstChannelled < 0 && relief[cell] >= threshold) firstChannelled = column
                if (tally.sheetCarving[cell]) lastCarving = column
                if (tally.sheetIce[cell]) lastIce = column
            }
            println(
                ("X1 WALL seed %d at %d row %d: the relief share first reaches 1.0 at x=%d, the" +
                    " carving regime ends at x=%d, the ice now ends at x=%d")
                    .format(SEED, SIDE, row, firstChannelled, lastCarving, lastIce)
            )
            for (column in REPORTED_FROM..REPORTED_TO) {
                val cell = row * across + column
                println(
                    ("X1 WALL row %d x=%d: balance %.3f mm/yr, glaciated %b, relief share %.3f," +
                        " margin %.0f km, carving %b, ice %b, thickness %.0f m")
                        .format(
                            row, column, balance[cell],
                            SnowBalance.isGlaciated(balance[cell]), relief[cell] / threshold,
                            tally.marginDistanceKm[cell], tally.sheetCarving[cell],
                            tally.sheetIce[cell], tally.iceThicknessMetres[cell]
                        )
                )
            }
        }
    }

    /** The two counts the chunk is asked to print, each beside what it was before. */
    private fun reportTheCensus(
        config: WorldGenConfig,
        bed: SeaLevelResult,
        balance: FloatArray,
        thickness: FloatArray,
        gated: FloatArray
    ) {
        var positiveBalanceWithIce = 0
        var positiveBalanceWithoutIce = 0
        var positiveBalanceWithoutGatedIce = 0
        var frozenWithoutIce = 0
        var carriesIce = 0
        var carriesGatedIce = 0
        for (cell in bed.isLand.indices) {
            if (!bed.isLand[cell]) continue
            if (thickness[cell] > 0f) carriesIce++
            if (gated[cell] > 0f) carriesGatedIce++
            if (SnowBalance.isGlaciated(balance[cell]) && thickness[cell] <= 0f) frozenWithoutIce++
            if (balance[cell] <= 0f) continue
            if (thickness[cell] > 0f) positiveBalanceWithIce++ else positiveBalanceWithoutIce++
            if (gated[cell] <= 0f) positiveBalanceWithoutGatedIce++
        }
        println(
            ("X1 CENSUS seed %d at %d: %d land cells; cells carrying ice %d after against %d" +
                " gated; land cells with a positive balance and no ice %d after against %d" +
                " gated; frozen ground with no ice %d after")
                .format(
                    SEED, SIDE, bed.landCellCount, carriesIce, carriesGatedIce,
                    positiveBalanceWithoutIce, positiveBalanceWithoutGatedIce, frozenWithoutIce
                )
        )
        println(
            ("X1 CENSUS of the %d land cells with a positive balance, %d now carry ice and %d" +
                " do not")
                .format(
                    positiveBalanceWithIce + positiveBalanceWithoutIce, positiveBalanceWithIce,
                    positiveBalanceWithoutIce
                )
        )
    }

    /**
     * The longest run the ice's own outline makes along a grid bearing, gated and ungated, with
     * the run a body that size is entitled to beside it.
     *
     * Measured on the largest four-connected piece, as `IceSheetTest`'s edge clause measures it,
     * because a mask of several separate caps has no one outline.
     */
    private fun reportTheOutline(config: WorldGenConfig, thickness: FloatArray, gated: FloatArray) {
        listOf("after" to thickness, "gated" to gated).forEach { (label, field) ->
            val mask = BooleanArray(field.size) { field[it] > 0f }
            val outline = largestPieceOutline(mask, config.width, config.height)
            if (outline == null) {
                println("X1 OUTLINE seed $SEED at $SIDE $label: no ice to measure")
                return@forEach
            }
            println(
                ("X1 OUTLINE seed %d at %d %s: the largest body is %d cells, its longest straight" +
                    " run %d cells along bearing %d at (%d,%d), against %.1f allowed; the longest" +
                    " axis-aligned run anywhere on the mask is %d cells")
                    .format(
                        SEED, SIDE, label, outline.cells, outline.run.cells, outline.run.bearing,
                        outline.run.column, outline.run.row,
                        OutlineRuns.allowedRunCells(outline.cells),
                        longestAxisRun(mask, config.width, config.height)
                    )
            )
        }
    }

    private class Outline(val cells: Int, val run: OutlineRuns.Run)

    /** The largest four-connected piece of [mask], and the longest straight run of its outline. */
    private fun largestPieceOutline(mask: BooleanArray, across: Int, down: Int): Outline? {
        val piece = IntArray(mask.size) { -1 }
        var largest = emptyList<Int>()
        var largestId = -1
        var next = 0
        val stack = ArrayDeque<Int>()
        for (start in mask.indices) {
            if (!mask[start] || piece[start] >= 0) continue
            val id = next++
            piece[start] = id
            stack.addLast(start)
            val found = ArrayList<Int>()
            while (stack.isNotEmpty()) {
                val cell = stack.removeLast()
                found.add(cell)
                val column = cell % across
                val row = cell / across
                intArrayOf(
                    row * across + (column + 1) % across,
                    row * across + (column + across - 1) % across,
                    if (row > 0) (row - 1) * across + column else -1,
                    if (row < down - 1) (row + 1) * across + column else -1
                ).forEach { neighbour ->
                    if (neighbour >= 0 && mask[neighbour] && piece[neighbour] < 0) {
                        piece[neighbour] = id
                        stack.addLast(neighbour)
                    }
                }
            }
            if (found.size > largest.size) {
                largest = found
                largestId = id
            }
        }
        if (largest.isEmpty()) return null
        return Outline(
            largest.size, OutlineRuns.longestOutlineRun(largest, piece, largestId, across, down)
        )
    }

    /**
     * The longest unbroken run of outline cells along one of the two grid axes, over the whole
     * mask rather than over one body.
     *
     * The straight edge the author saw runs down the east side of one sheet, but the eye does not
     * first ask which connected piece it belongs to, so the census does not either. A cell is on
     * the outline when it is in the mask with a cell outside the mask orthogonally beside it; the
     * polar rows are not an outline, for the reason `OutlineRuns` gives.
     */
    private fun longestAxisRun(mask: BooleanArray, across: Int, down: Int): Int {
        val edge = BooleanArray(mask.size)
        for (cell in mask.indices) {
            if (!mask[cell]) continue
            val column = cell % across
            val row = cell / across
            val east = row * across + (column + 1) % across
            val west = row * across + (column + across - 1) % across
            if (!mask[east] || !mask[west] ||
                (row > 0 && !mask[(row - 1) * across + column]) ||
                (row < down - 1 && !mask[(row + 1) * across + column])
            ) {
                edge[cell] = true
            }
        }
        var longest = 0
        for (row in 0 until down) {
            var run = 0
            for (column in 0 until across) {
                run = if (edge[row * across + column]) run + 1 else 0
                if (run > longest) longest = run
            }
        }
        for (column in 0 until across) {
            var run = 0
            for (row in 0 until down) {
                run = if (edge[row * across + column]) run + 1 else 0
                if (run > longest) longest = run
            }
        }
        return longest
    }
}
