package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.LakeResult
import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every lake is one piece of water.
 *
 * A closed basin's floor is a tree of hollows joined at their saddles (`LakePockets`), and where
 * three hollows meet at one saddle cell the tree holds it as two joins, the first of the three
 * hollows with the second and that pair with the third. The saddle cell belongs to the last join,
 * so the first has no cell of its own, and its region is two hollows that touch nowhere but at a
 * cell outside it. Where those two stood full at the saddle and spilled across it into a third
 * that held a lower level of its own, the basin drew the first join's region as one lake: two
 * pools that never meet, under one name and one outline.
 *
 * Here three hollows reach one saddle cell through three of its corners, so no two of them touch
 * but there. The two to the north are small and wet, the one to the south-east large and dry, so
 * the two fill and spill into the third and the third holds a level below the saddle.
 */
class LakeOnePieceTest {

    @Test
    fun `two hollows full at a three-way saddle are two lakes and not one in two pieces`() {
        val config = HandMadeWorlds.config()
        val cellsAcross = config.width
        val sea = HandMadeWorlds.sea(config, ::land, ::ground)
        val climate = HandMadeWorlds.climate(
            config,
            rainMm = { x, y -> if (inWetHollow(x, y)) WET_RAIN_MM else 0f },
            openWaterMm = { _, _ -> OPEN_WATER_EVAPORATION_MM }
        )
        val lakes = RiverStage.generate(config, sea, climate).lakes

        val pieces = lakes.lakes.map { lake -> lake.id to piecesOf(lakes, lake.id, cellsAcross, config.height) }
        println(
            "ONE PIECE " + lakes.lakes.joinToString("; ") { lake ->
                "lake ${lake.id}: ${lake.cellCount} cells, endorheic ${lake.endorheic}, " +
                    "${pieces.single { it.first == lake.id }.second} piece(s)"
            }
        )
        val wetHollowLakes = (0 until cellsAcross * config.height)
            .filter { inWetHollow(it % cellsAcross, it / cellsAcross) }
            .map { lakes.lakeId[it] }
            .toSet()
        assertTrue(
            LakeResult.NO_LAKE !in wetHollowLakes,
            "a wet hollow holds no lake, so the case does not pose the question: lakes ${lakes.lakes}"
        )
        val broken = pieces.filter { it.second > 1 }
        assertTrue(
            broken.isEmpty(),
            "lakes ${broken.map { it.first }} are in ${broken.map { it.second }} pieces: hollows that meet only at a dry saddle were drawn as one lake"
        )
    }

    /** How many 8-connected pieces lake [id]'s cells make. */
    private fun piecesOf(lakes: LakeResult, id: Int, cellsAcross: Int, cellsDown: Int): Int {
        val seen = BooleanArray(lakes.lakeId.size)
        var pieces = 0
        for (start in lakes.lakeId.indices) {
            if (lakes.lakeId[start] != id || seen[start]) continue
            pieces++
            val stack = ArrayDeque<Int>()
            stack.addLast(start)
            seen[start] = true
            while (stack.isNotEmpty()) {
                val cell = stack.removeLast()
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { neighbour ->
                    if (lakes.lakeId[neighbour] == id && !seen[neighbour]) {
                        seen[neighbour] = true
                        stack.addLast(neighbour)
                    }
                }
            }
        }
        return pieces
    }

    private fun land(x: Int, y: Int): Boolean = y in LAND_ROWS

    /** How far along a hollow's arm from the saddle a cell lies, or 0 where it is on none. */
    private fun armStep(x: Int, y: Int, columnSign: Int, rowSign: Int): Int {
        val across = (x - SADDLE_X) * columnSign
        val down = (y - SADDLE_Y) * rowSign
        return if (across == down && across in 1..ARM_CELLS) across else 0
    }

    private fun inWetHollow(x: Int, y: Int): Boolean = armStep(x, y, -1, -1) > 0 || armStep(x, y, 1, -1) > 0

    private fun ground(x: Int, y: Int): Float {
        if (y !in LAND_ROWS) return SEA_FLOOR
        if (x == SADDLE_X && y == SADDLE_Y) return SADDLE
        val wet = max(armStep(x, y, -1, -1), armStep(x, y, 1, -1))
        if (wet > 0) return SADDLE - ARM_FALL * wet
        if (x in DRY_BLOCK && y in DRY_BLOCK) return DRY_FLOOR
        val dryArm = armStep(x, y, 1, 1)
        if (dryArm > 0) return SADDLE - (SADDLE - DRY_FLOOR) * dryArm / (ARM_CELLS + 1)
        if (x in BOWL && y in BOWL) return SHELF
        // The plateau round the bowl falls south to the sea, so nothing but the bowl is a hollow.
        return PLATEAU + PLATEAU_RISE * (LAND_ROWS.last - y) + PLATEAU_RISE / 10 * abs(x - SADDLE_X)
    }

    private companion object {
        /** Sea on the four rows nearest each pole, land between. */
        val LAND_ROWS = 4..59
        const val SEA_FLOOR = -0.1f

        /** The saddle cell the three hollows meet at, and the length of each one's arm. */
        const val SADDLE_X = 32
        const val SADDLE_Y = 32
        const val ARM_CELLS = 4

        /**
         * Heights in the relative field: the saddle, the fall a step down each wet arm, the dry
         * hollow's floor, the bowl's shelf all three lie in, and the plateau round the bowl. Each
         * step is several times the 24 m a lake has to clear, which is 0.004 of the field.
         */
        const val SADDLE = 0.05f
        const val ARM_FALL = 0.005f
        const val DRY_FLOOR = 0.035f
        const val SHELF = 0.06f
        const val PLATEAU = 0.1f
        const val PLATEAU_RISE = 0.0005f

        /** The dry hollow's body, south-east of its arm, and the bowl round all three hollows. */
        val DRY_BLOCK = 37..43
        val BOWL = 24..46

        /**
         * The wet hollows' rain, a year, mm, and open water's evaporation everywhere. The two wet
         * hollows, eight cells, net 4,000 mm a cell a year once full; the dry one's 53 cells would
         * lose 106,000 mm-cells full, so their surplus cannot fill it.
         */
        const val WET_RAIN_MM = 6000f
        const val OPEN_WATER_EVAPORATION_MM = 2000f
    }
}
