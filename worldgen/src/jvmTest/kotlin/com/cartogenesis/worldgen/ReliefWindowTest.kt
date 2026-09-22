package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.GlaciationStage
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What shape the relief window actually is, drawn cell by cell from a single impulse.
 *
 * The window is a sliding extremum, so the field it makes is a plateau around every summit whose
 * edge is the window's own outline turned inside out: every straight facet of the window becomes a
 * straight run on the `channelled` mask, and through it on whatever the mask decides. F30 found
 * that with a square, whose facets are twice its radius; I1 replaced it with an octagon; X1a found
 * that the octagon's two constants had been solved for the wrong property and that the figures I1
 * quoted for it — 8.2% out of round, a longest facet 0.83 of the radius — belonged to the regular
 * octagon and not to the one that shipped.
 *
 * So the window is measured rather than described. A single cell raised on a flat field makes the
 * relief field exactly the window's footprint, because the sliding maximum spreads that one value
 * over the window and the sliding minimum still finds flat ground everywhere.
 *
 * See [GlaciationStage.localRelief] and the derivation beside its two constants.
 */
class ReliefWindowTest {

    private companion object {
        /** Big enough that the footprint is a shape and not four cells, small enough to be fast. */
        const val SIDE = 128
        const val RADIUS = 24

        /** A regular octagon's corner over its flat, `sec(22.5 degrees)`. */
        const val REGULAR_OCTAGON_OUT_OF_ROUND = 1.08239f

        /** A square window's, `sqrt(2)`: the control this one is read against. */
        const val SQUARE_OUT_OF_ROUND = 1.41421f

        /**
         * How far past a regular octagon's roundness a whole-cell window may read.
         *
         * Both radii are whole cells, so the shape a caller's radius lands on is the nearest one
         * the lattice offers rather than the exact solution; at the radii this generator asks for
         * that is worth a few hundredths.
         */
        const val OUT_OF_ROUND_CELL_SLACK = 0.06f
    }

    /** The window's footprint: the offsets from the impulse at which relief is positive. */
    private class Footprint(val offsets: Set<Pair<Int, Int>>) {
        val axisReach = offsets.filter { it.second == 0 }.maxOf { it.first }
        val diagonalReach = offsets.filter { it.first == it.second }.maxOf { it.first }

        /** The octagon's two radii, read back off the shape: `a + 2k` and `2a + 2k`. */
        val axisRadius = axisReach
        val diagonalSum = 2 * diagonalReach
        val squareRadius = diagonalSum - axisRadius
        val diamondRadius = (axisRadius - squareRadius) / 2f

        /** Furthest and nearest points of the boundary, in cells. */
        val circumradius: Float
            get() = offsets.maxOf { sqrt((it.first * it.first + it.second * it.second).toFloat()) }
        val inradius: Float get() = minOf(axisRadius.toFloat(), diagonalSum / sqrt(2f))
        val outOfRound: Float get() = circumradius / inradius

        /** The straight facets, in cells: the axis one is `2a + 1` long and the diagonal one runs
         * from one corner to the next. */
        val axisFacetCells: Int get() = offsets.count { it.first == axisRadius }
        val diagonalFacetCells: Int
            get() = offsets.count { it.first + it.second == diagonalSum && it.first >= 0 && it.second >= 0 }
    }

    @Test
    fun `the octagonal window is the regular octagon its constants are derived for`() {
        val octagon = footprint(octagon = true)
        val square = footprint(octagon = false)
        println(
            ("X1 WINDOW octagon at radius %d: square radius %d, diamond radius %.1f, axis reach" +
                " %d, diagonal reach %d; facets %d cells on the axis and %d on the diagonal;" +
                " out of round %.4f")
                .format(
                    RADIUS, octagon.squareRadius, octagon.diamondRadius, octagon.axisReach,
                    octagon.diagonalReach, octagon.axisFacetCells, octagon.diagonalFacetCells,
                    octagon.outOfRound
                )
        )
        println(
            "X1 WINDOW square at radius %d: axis reach %d, facet %d cells, out of round %.4f"
                .format(RADIUS, square.axisReach, square.axisFacetCells, square.outOfRound)
        )
        // I1's constants, stated here rather than kept in the code: `k = 0.4421 a` with an axis
        // radius of `1.8842 a`, which is what the window shipped as until X1a. The figures are the
        // continuous geometry, since the point is which equation was solved and not how a cell
        // grid rounds it.
        val oldSquareRadius = 1f / 1.8842f
        val oldDiamondRadius = 0.4421f * oldSquareRadius
        val oldAxis = oldSquareRadius + 2 * oldDiamondRadius
        val oldCircumradius = sqrt(oldAxis * oldAxis + oldSquareRadius * oldSquareRadius)
        val oldInradius = minOf(oldAxis, sqrt(2f) * (oldSquareRadius + oldDiamondRadius))
        println(
            ("X1 WINDOW the constants X1a replaced: axis facet %.3f of the radius, diagonal facet" +
                " %.3f, out of round %.4f")
                .format(
                    2 * oldSquareRadius / oldAxis,
                    2 * oldDiamondRadius * sqrt(2f) / oldAxis, oldCircumradius / oldInradius
                )
        )

        // The footprint is the octagon and nothing else: the square dilated by the diamond the two
        // diagonal passes make between them.
        val a = octagon.squareRadius
        val sum = octagon.diagonalSum
        octagon.offsets.forEach { (x, y) ->
            assertTrue(
                "the window reaches ($x,$y), outside |x|,|y| <= ${octagon.axisRadius} and" +
                    " |x|+|y| <= $sum",
                abs(x) <= octagon.axisRadius && abs(y) <= octagon.axisRadius &&
                    abs(x) + abs(y) <= sum
            )
        }
        assertEquals(
            "the window is not the whole octagon",
            (-octagon.axisRadius..octagon.axisRadius).sumOf { x ->
                (-octagon.axisRadius..octagon.axisRadius).count { y -> abs(x) + abs(y) <= sum }
            },
            octagon.offsets.size
        )

        // Equal facets, which for this family is also equal facet distances and the roundest the
        // four passes can be: all three want `k = a / sqrt(2)`. Allowed a cell and a half, because
        // both radii are whole cells and the caller's radius rarely divides cleanly.
        val axisFacet = 2f * a
        val diagonalFacet = 2f * octagon.diamondRadius * sqrt(2f)
        assertTrue(
            "the window's facets are ${"%.1f".format(axisFacet)} cells on the axis against" +
                " ${"%.1f".format(diagonalFacet)} on the diagonal, which is not one octagon",
            abs(axisFacet - diagonalFacet) <= 1.5f
        )
        assertTrue(
            "the window is ${"%.4f".format(octagon.outOfRound)} out of round, over the regular" +
                " octagon's $REGULAR_OCTAGON_OUT_OF_ROUND",
            octagon.outOfRound <= REGULAR_OCTAGON_OUT_OF_ROUND + OUT_OF_ROUND_CELL_SLACK
        )
        // And the control: a square window, whose facets are its whole width and which is 41% out
        // of round. It is what the octagon exists instead of, and it is still reachable as
        // `GlaciationConfig.reliefWindowOctagon` off.
        assertEquals(
            "the square window is not a square", 2 * RADIUS + 1,
            square.offsets.filter { it.second == 0 }.size
        )
        assertTrue(
            "the square window reads ${"%.4f".format(square.outOfRound)} out of round, which is" +
                " not sqrt(2) and so this control is not measuring a square",
            abs(square.outOfRound - SQUARE_OUT_OF_ROUND) <= 0.05f
        )
        assertTrue(
            "the octagon's longest facet is no shorter than the square's, so the window buys" +
                " nothing",
            maxOf(axisFacet, diagonalFacet) < 2f * square.axisReach
        )
    }

    /**
     * The window's own footprint: one cell raised on flat ground, and the cells the relief field
     * carries afterwards.
     */
    private fun footprint(octagon: Boolean): Footprint {
        val field = FloatArray(SIDE * SIDE)
        val centre = (SIDE / 2) * SIDE + SIDE / 2
        field[centre] = 1f
        val relief = GlaciationStage.localRelief(SIDE, SIDE, field, RADIUS, octagon)
        val offsets = HashSet<Pair<Int, Int>>()
        for (cell in relief.indices) {
            if (relief[cell] <= 0f) continue
            offsets += (cell % SIDE - SIDE / 2) to (cell / SIDE - SIDE / 2)
        }
        return Footprint(offsets)
    }
}
