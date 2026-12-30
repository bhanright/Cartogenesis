package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateResult
import com.cartogenesis.worldgen.pipeline.RiverStage
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The water a lake passes on is what reaches it less what its own surface evaporates, whether the
 * next thing downstream is another lake or the sea.
 *
 * The first cases are routings, ground and climates drawn by hand ([HandMadeWorlds]) over land that
 * gives nothing back to the air, so every figure is a whole number of the rain laid on one cell. The
 * last holds a generated world's rivers to their own books.
 */
class LakeOutflowTest : BorrowsSharedWorlds() {

    @Test
    fun `a lake that overflows sends the lake below it only what it does not evaporate`() {
        val config = HandMadeWorlds.config()
        val upper = 10..14
        val lower = 30..34
        val drawn = Drawn(config, lakes = listOf(upper, lower))
        for (x in 2..62) drawn.route(x, ROW, x + 1, ROW)
        // Thirteen cells of rain feed the upper lake, its own five among them; it evaporates nine
        // cells' worth and overflows on four. The lower lake would evaporate five.
        val climate = bareGround(
            config,
            rainMm = { x, y -> if (y == ROW && x in 2..14) RAIN_MM else 0f },
            openWaterMm = { x, _ -> if (x in upper) 9f / 5f * RAIN_MM else if (x in lower) RAIN_MM else 0f }
        )
        val solved = RiverStage.solvedBasinsOn(config, drawn.sea, climate, drawn.filled, drawn.receiver)
        val above = solved.basins.single { drawn.cell(12, ROW) in it.cells }
        val below = solved.basins.single { drawn.cell(32, ROW) in it.cells }
        println(
            "OUTFLOW upper lake given %.0f, lower given %.0f and %s".format(
                above.catchmentRunoffMm, below.catchmentRunoffMm, if (below.endorheic) "closed" else "full"
            )
        )
        assertEquals(13f * RAIN_MM, above.catchmentRunoffMm, "the upper lake's inflow")
        assertFalse(above.endorheic, "the upper lake was meant to overflow")
        assertEquals(
            4.0 * RAIN_MM, below.catchmentRunoffMm.toDouble(), HUNDREDTH_MM,
            "the lower lake was given water the upper one evaporated"
        )
        assertTrue(below.endorheic, "the lower lake stays full on water that never reaches it")
    }

    @Test
    fun `a lake with two ways out shares its loss between them by what each carries`() {
        val config = HandMadeWorlds.config()
        val lake = 20..24
        val drawn = Drawn(config, lakes = listOf(lake, 10..12, 40..42))
        // The lake drains out of both its ends: two of its cells and a feeder down column 21 to the
        // west, three and a longer feeder down column 23 to the east, each into a lake of its own.
        for (x in 21 downTo 9) drawn.route(x, ROW, x - 1, ROW)
        for (x in 22..62) drawn.route(x, ROW, x + 1, ROW)
        for (y in ROW - 2 until ROW) drawn.route(21, y, 21, y + 1)
        for (y in ROW - 9 until ROW) drawn.route(23, y, 23, y + 1)
        // Four cells of water leave by the west and twelve by the east; the lake evaporates eight.
        val climate = bareGround(
            config,
            rainMm = { x, y ->
                val feeds = (y == ROW && x in lake) || (x == 21 && y in ROW - 2 until ROW) || (x == 23 && y in ROW - 9 until ROW)
                if (feeds) RAIN_MM else 0f
            },
            openWaterMm = { x, _ -> if (x in lake) 8f / 5f * RAIN_MM else 0f }
        )
        val solved = RiverStage.solvedBasinsOn(config, drawn.sea, climate, drawn.filled, drawn.receiver)
        fun given(x: Int) = solved.basins.single { drawn.cell(x, ROW) in it.cells }.catchmentRunoffMm.toDouble()
        println("OUTFLOW by two ways out: west given %.1f, east %.1f".format(given(11), given(41)))
        assertEquals(2.0 * RAIN_MM, given(11), HUNDREDTH_MM, "the western way out")
        assertEquals(6.0 * RAIN_MM, given(41), HUNDREDTH_MM, "the eastern way out")
    }

    /**
     * Two lakes that feed each other, each by one of its two ways out, are given each other's
     * overflow and not each other's catchment, and each loses its own evaporation once. No
     * generated world is known to hold such a pair (`docs/GEOGRAPHY.md`), so it is drawn.
     */
    @Test
    fun `two lakes that feed each other each pass on what they do not evaporate`() {
        val config = HandMadeWorlds.config()
        val columns = 10..14
        val southRow = ROW + 5
        val drawn = Drawn(config, lakes = listOf(columns), southLakes = listOf(columns to southRow))
        // The northern lake leaves west down column 10 into the southern and east off the world; the
        // southern leaves west off the world and east up column 14 into the northern.
        for (row in listOf(ROW, southRow)) {
            drawn.route(12, row, 11, row); drawn.route(11, row, 10, row); drawn.route(13, row, 14, row)
        }
        for (y in ROW until southRow) drawn.route(10, y, 10, y + 1)
        drawn.route(14, ROW, 15, ROW)
        drawn.route(10, southRow, 9, southRow)
        for (y in southRow downTo ROW + 1) drawn.route(14, y, 14, y - 1)
        val climate = bareGround(config, rainMm = { _, _ -> RAIN_MM }, openWaterMm = { _, _ -> 6f / 5f * RAIN_MM })
        val solved = RiverStage.solvedBasinsOn(config, drawn.sea, climate, drawn.filled, drawn.receiver)
        val north = solved.basins.single { drawn.cell(12, ROW) in it.cells }
        val south = solved.basins.single { drawn.cell(12, southRow) in it.cells }
        fun lossAt(x: Int, y: Int) = solved.lakeLossMm[drawn.cell(x, y)].toDouble()
        println("OUTFLOW each other's: north given %.1f, south %.1f".format(north.catchmentRunoffMm, south.catchmentRunoffMm))
        assertEquals(1, solved.groupsSolvedTogether, "the two lakes were not found feeding each other")
        assertFalse(north.endorheic || south.endorheic, "both lakes were meant to overflow")
        for (lake in listOf(north, south)) {
            assertEquals(6.0 * RAIN_MM, lake.exits.sumOf { solved.lakeLossMm[it].toDouble() }, HUNDREDTH_MM, "a lake's own evaporation")
        }
        // Its own five cells, the four of the column into it, and the other's two or three.
        assertEquals(11.0 * RAIN_MM - lossAt(14, southRow), north.catchmentRunoffMm.toDouble(), HUNDREDTH_MM, "the northern lake's inflow")
        assertEquals(12.0 * RAIN_MM - lossAt(10, ROW), south.catchmentRunoffMm.toDouble(), HUNDREDTH_MM, "the southern lake's inflow")
    }

    @Test
    fun `a river below a lake carries the lake's overflow to the sea`() {
        val config = HandMadeWorlds.config()
        // A valley falling east to the sea with one hollow in it, its walls leaning to the middle row.
        fun ground(x: Int, y: Int): Float {
            if (x == SEA_COLUMN) return -0.1f
            val floor = if (x in 20..24) 0.2f else 0.6f - 0.005f * x
            return floor + 0.02f * abs(y - ROW)
        }
        val sea = HandMadeWorlds.sea(config, { x, _ -> x != SEA_COLUMN }, ::ground)
        val climate = bareGround(config, rainMm = { _, _ -> RAIN_MM }, openWaterMm = { _, _ -> 3f * RAIN_MM })
        val lake = RiverStage.solvedBasins(config, sea, climate).basins.single()
        assertFalse(lake.endorheic, "the lake was meant to overflow")

        val rivers = RiverStage.generate(config, sea, climate)
        val fallen = sea.landCellCount.toDouble() * RAIN_MM
        val evaporated = lake.cells.size * 3.0 * RAIN_MM
        val delivered = delivered(sea, rivers.flowTarget, rivers.flowAccumulation.data)
        println(
            "OUTFLOW to the sea %.0f of %.0f fallen, the lake's %d cells evaporating %.0f"
                .format(delivered, fallen, lake.cells.size, evaporated)
        )
        assertEquals(fallen - evaporated, delivered, fallen * SUMMING_ROUNDING, "what the rivers deliver to the sea")
        assertTrue(rivers.flowAccumulation.data.all { it >= 0f }, "a river carries less than no water")
    }

    @Test
    fun `a hollow that spills inside a closed basin passes on only its surplus`() {
        val config = HandMadeWorlds.config()
        // One closed basin between rims at columns 9 and 41: a small wet hollow in the west of its
        // floor, spilling over a saddle down a long slope to a hot dry end in the east.
        fun ground(x: Int, y: Int): Float {
            if (x == SEA_COLUMN) return -0.1f
            val floor = when (x) {
                in 14..16 -> 0.30f
                in 10..18 -> 0.36f - 0.0001f * x
                in 19..40 -> 0.34f - 0.004f * (x - 19)
                else -> 0.6f
            }
            return floor + 0.02f * abs(y - ROW)
        }
        fun wet(x: Int) = x < 19
        val sea = HandMadeWorlds.sea(config, { x, _ -> x != SEA_COLUMN }, ::ground)
        val climate = bareGround(
            config,
            rainMm = { x, _ -> if (wet(x)) RAIN_MM else 0f },
            openWaterMm = { x, _ -> if (wet(x)) 3f * RAIN_MM else 60f * RAIN_MM }
        )
        val inTheHollow = HandMadeWorlds.cellAt(config, 15, ROW)
        val basin = RiverStage.solvedBasins(config, sea, climate).basins.single { inTheHollow in it.cells }
        assertTrue(basin.endorheic, "the basin was meant to close")

        val rivers = RiverStage.generate(config, sea, climate)
        val hollow = rivers.lakes.lakes[rivers.lakes.lakeId[inTheHollow]]
        assertFalse(hollow.endorheic, "the hollow was meant to spill")
        val fallen = sea.isLand.indices.filter { sea.isLand[it] }.sumOf { climate.precipitationMm.data[it].toDouble() }
        val evaporated = hollow.cellCount * 3.0 * RAIN_MM
        val delivered = delivered(sea, rivers.flowTarget, rivers.flowAccumulation.data)
        println(
            "OUTFLOW inside a closed basin: %.0f of %.0f fallen reaches the end of its course, the hollow's %d cells evaporating %.0f"
                .format(delivered, fallen, hollow.cellCount, evaporated)
        )
        assertEquals(fallen - evaporated, delivered, fallen * SUMMING_ROUNDING, "what reaches the last water on each course")
    }

    @Test
    fun `a world's rivers deliver what runs off less what its lakes evaporate on the way`() {
        val world = SharedWorlds.world(WorldGenConfig.forRows(WORLD_SEED, SharedWorlds.COARSE_ROWS))
        val solved = RiverStage.solvedBasins(world.config, world.sea, world.climate)
        val rivers = RiverStage.generate(world.config, world.sea, world.climate)
        val ranOff = world.sea.isLand.indices.filter { world.sea.isLand[it] }.sumOf { solved.runoffMm[it].toDouble() }
        val evaporated = solved.lakeLossMm.sumOf { it.toDouble() }
        val delivered = delivered(world.sea, rivers.flowTarget, rivers.flowAccumulation.data)
        println(
            "OUTFLOW seed %d: %.4g mm-cells run off, the lakes on the way evaporate %.4g, %.4g delivered"
                .format(world.config.seed, ranOff, evaporated, delivered)
        )
        assertTrue(evaporated > 0.0, "no lake on this world loses any water, so the case asks nothing")
        assertEquals(ranOff - evaporated, delivered, ranOff * SUMMING_ROUNDING, "the rivers' books do not close")
        // Down every step the discharge grows, but for what a lake is booked as losing at its outlet.
        val discharge = rivers.flowAccumulation.data
        var falls = 0
        for (cell in world.sea.isLand.indices) {
            val below = rivers.flowTarget[cell]
            if (!world.sea.isLand[cell] || below < 0 || !world.sea.isLand[below] || discharge[below] >= discharge[cell]) continue
            falls++
            val shortBy = discharge[cell] - discharge[below]
            assertTrue(
                shortBy <= solved.lakeLossMm[below] + discharge[cell] * SUMMING_ROUNDING,
                "the discharge falls by $shortBy from cell $cell to $below, where lakes lose ${solved.lakeLossMm[below]}"
            )
        }
        assertTrue(falls > 0, "no course on this world loses water at a lake, so the rule is not asked about")
        assertTrue(rivers.flowAccumulation.data.all { it >= 0f }, "a river carries less than no water")
    }

    /** The discharge at the end of every course: into the sea, or at a sink. */
    private fun delivered(sea: SeaLevelResult, flowTarget: IntArray, discharge: FloatArray): Double =
        sea.isLand.indices
            .filter { sea.isLand[it] && (flowTarget[it] < 0 || !sea.isLand[flowTarget[it]]) }
            .sumOf { discharge[it].toDouble() }

    /** A climate over ground that evaporates nothing, so every cell's runoff is its rain. */
    private fun bareGround(config: WorldGenConfig, rainMm: (Int, Int) -> Float, openWaterMm: (Int, Int) -> Float): ClimateResult =
        HandMadeWorlds.climate(config, rainMm = rainMm, potentialMm = { _, _ -> 0f }, openWaterMm = openWaterMm)

    /**
     * Level land everywhere but one column of sea, with [lakes] standing on stretches of [ROW] and
     * [southLakes] on stretches of the rows named with them.
     */
    private class Drawn(
        private val config: WorldGenConfig,
        lakes: List<IntRange>,
        southLakes: List<Pair<IntRange, Int>> = emptyList()
    ) {
        val sea = HandMadeWorlds.sea(config, { x, _ -> x != SEA_COLUMN }) { x, _ -> if (x != SEA_COLUMN) 0.1f else -0.1f }
        val filled = FloatField(config.width, config.height, sea.relativeElevation.data.copyOf())
        val receiver = IntArray(config.width * config.height) { -1 }

        init {
            for ((columns, row) in lakes.map { it to ROW } + southLakes) for (x in columns) filled.data[cell(x, row)] += 0.1f
        }

        fun cell(x: Int, y: Int) = HandMadeWorlds.cellAt(config, x, y)

        fun route(fromX: Int, fromY: Int, toX: Int, toY: Int) {
            receiver[cell(fromX, fromY)] = cell(toX, toY)
        }
    }

    private companion object {
        const val ROW = 30
        const val SEA_COLUMN = 63
        const val RAIN_MM = 100f
        const val HUNDREDTH_MM = 1e-2

        /** Seed 42 holds lakes that overflow and basins that close on every grid the tests make. */
        const val WORLD_SEED = 42L

        /** A float sum over a world's land, as a share of the water summed. */
        const val SUMMING_ROUNDING = 1e-4
    }
}
