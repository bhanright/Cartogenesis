package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.LakeResult
import com.cartogenesis.worldgen.pipeline.River
import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A river that reaches a lake with no outlet by one of its arms runs on down the arm to the lake.
 *
 * An arm one cell wide is drawn as the river and not as water (`LakeResult.openWater`), and where
 * the lake overflows the routing carries the course on through it. Every wet cell of a closed lake
 * keeps the water it is given, so there the routing ends at the first cell of the arm, and the
 * course with it: a line that stops at the end of a thread, with the lake in sight.
 */
class ClosedLakeArmTest : BorrowsSharedWorlds() {

    @Test
    fun `a river that enters a closed lake by its arm is drawn to the lake`() {
        val config = HandMadeWorlds.config()
        // A closed basin with a pool five cells square on its floor and an arm of the same level
        // running west from it one cell wide; the ground falls to the arm's head from the west.
        fun ground(x: Int, y: Int): Float {
            if (x == SEA_COLUMN) return -0.1f
            val fromTheRow = abs(y - ROW)
            return when {
                x in POOL && fromTheRow <= 2 -> FLOOR
                x in ARM && y == ROW -> FLOOR
                x < ARM.first && y == ROW -> FLOOR + 0.01f * (ARM.first - x)
                x > 45 -> 0.9f - 0.01f * (x - 45)
                else -> FLOOR + 0.1f + 0.02f * fromTheRow + 0.01f * maxOf(ARM.first - x, x - POOL.last, 0)
            }
        }
        val sea = HandMadeWorlds.sea(config, { x, _ -> x != SEA_COLUMN }, ::ground)
        fun climate(openWaterMm: Float) = HandMadeWorlds.climate(
            config, rainMm = { _, _ -> RAIN_MM }, potentialMm = { _, _ -> 0f }, openWaterMm = { _, _ -> openWaterMm }
        )
        val inThePool = HandMadeWorlds.cellAt(config, POOL.first + 2, ROW)
        // An evaporation that the basin's water covers over the pool and the arm, and no further.
        val wet = 25 + ARM.count()
        val given = RiverStage.solvedBasins(config, sea, climate(RAIN_MM)).basins.single { inThePool in it.cells }.pocketRunoffMm
        val rivers = RiverStage.generate(config, sea, climate((given / (wet + 0.5)).toFloat()))
        val lakes = rivers.lakes
        val lake = lakes.lakes[lakes.lakeId[inThePool]]
        assertTrue(lake.endorheic, "the lake was meant to have no outlet")
        assertEquals(wet, lake.cellCount, "the lake was meant to cover the pool and its arm")
        assertTrue(ARM.none { lakes.isOpenWater(HandMadeWorlds.cellAt(config, it, ROW)) }, "the arm was meant to be too narrow to draw")

        val headOfTheArm = HandMadeWorlds.cellAt(config, ARM.first, ROW)
        val arriving = rivers.rivers.filter { headOfTheArm in it.cells }
        println("LAKE ARM ${arriving.size} course(s) reach the arm's head, ending at columns ${arriving.map { it.cells.last() % config.width }}")
        assertTrue(arriving.isNotEmpty(), "no river reaches the arm, so the case asks nothing")
        assertEquals(0, stoppedInAnArm(rivers.rivers, lakes), "a river stops in the arm of a lake with open water")
        val through = arriving.maxBy { it.cells.size }
        assertTrue(lakes.isOpenWater(through.cells.last()), "the river does not reach the lake's open water")
        assertTrue(
            (1 until through.cells.size).all { step ->
                val from = through.cells[step - 1]
                val to = through.cells[step]
                abs(from % config.width - to % config.width) <= 1 && abs(from / config.width - to / config.width) <= 1
            },
            "the course down the arm skips a cell"
        )
        assertTrue(
            through.widthRatio.toList().zipWithNext().all { (above, below) -> below >= above },
            "the river narrows on its way down the arm: ${through.widthRatio.toList()}"
        )
    }

    @Test
    fun `no river of a generated world stops in the arm of a closed lake that has open water`() {
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world: WorldMap = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS))
            val rivers = RiverStage.generate(world.config, world.sea, world.climate)
            val stopped = stoppedInAnArm(rivers.rivers, rivers.lakes)
            val onTheWater = rivers.rivers.count { rivers.lakes.isOpenWater(it.cells.last()) }
            println("LAKE ARM seed $seed: ${rivers.rivers.size} courses, $onTheWater end on a lake's open water, $stopped in the arm of a closed one")
            assertEquals(0, stopped, "seed $seed: rivers stop in the arms of closed lakes that have open water")
        }
    }

    /** The courses that end on a cell of a closed lake too narrow to draw, where the lake has water that is not. */
    private fun stoppedInAnArm(rivers: List<River>, lakes: LakeResult): Int {
        val withOpenWater = lakes.lakeId.indices.filter { lakes.isOpenWater(it) }.mapTo(HashSet()) { lakes.lakeId[it] }
        val claimed = HashSet<Int>()
        return rivers.count { river ->
            val end = river.cells.last()
            // A course that ends where another runs on has joined it, and has not stopped.
            val joins = end in claimed
            river.cells.forEach { claimed.add(it) }
            !joins && lakes.isLake(end) && !lakes.isOpenWater(end) && lakes.lakes[lakes.lakeId[end]].endorheic &&
                lakes.lakeId[end] in withOpenWater
        }
    }

    private companion object {
        const val ROW = 30
        const val SEA_COLUMN = 63
        const val RAIN_MM = 1_000f
        const val FLOOR = 0.2f
        val ARM = 24..29
        val POOL = 30..34
    }
}
