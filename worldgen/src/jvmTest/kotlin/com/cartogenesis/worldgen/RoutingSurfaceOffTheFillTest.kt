package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.UnresolvedRelief
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Off the fill the rivers' routing surface is what it was (docs/DESIGN_LEDGER.md, TH1-3e4d): the
 * relief finer than a cell is buried only where sediment lies on the bedrock
 * ([UnresolvedRelief.buriedRelief]), and every land cell with none is lowered by TH1-1c's rule, the
 * whole relief and no lower than the shoreline, to the bit. Read on the standard four and the
 * site's world at 1,024 rows, against that rule written out here. The control flips one bit of
 * one bare cell's relief in the rule written out, its exponent's lowest, and the comparison must
 * find that cell.
 */
class RoutingSurfaceOffTheFillTest {

    @Test
    fun `every land cell with no fill is routed as before, to the bit`() {
        var bare = 0
        var moved = 0
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val routed = ChannelFrame.routingSea(config, world.sea, world.plates)
            val relief = UnresolvedRelief.meters(config, world.plates.orogenicExcessKm.data, world.plates.rockErodibility.data)
            val (worldBare, worldMoved) = compare(world, routed, relief)
            println("ROUTING OFF THE FILL %s at %d rows: %d land cells with no fill, %d routed otherwise than before".format(Locale.ROOT, name, ROWS, worldBare, worldMoved))
            bare += worldBare
            moved += worldMoved
            if (name == FilledPlains.worlds(ROWS).first().first) {
                // The control: one bare cell holding relief, its relief a bit off in the rule written out.
                val flipped = relief.copyOf()
                val fill = world.sea.fillThicknessMetres
                // A cell whose drop the shoreline does not cap, its relief's lowest exponent bit
                // flipped, which halves or doubles it.
                val cell = relief.indices.first {
                    world.sea.isLand[it] && relief[it] > 0f && (fill.isEmpty() || fill[it] <= 0f) &&
                        2f * config.scale.reliefShareOfMetres(relief[it]) < world.sea.relativeElevation.data[it]
                }
                flipped[cell] = Float.fromBits(relief[cell].toRawBits() xor LOWEST_EXPONENT_BIT)
                assertEquals(1, compare(world, routed, flipped).second, "the control's flipped bit at cell $cell was not found")
            }
        }
        assertTrue(bare > 0, "no bare land to read")
        assertEquals(0, moved, "$moved bare land cells are routed otherwise than TH1-1c's rule")
    }

    /** [world]'s bare land cells and how many [routed] holds otherwise than TH1-1c's rule with [relief]. */
    private fun compare(world: WorldMap, routed: SeaLevelResult, relief: FloatArray): Pair<Int, Int> {
        val sea = world.sea
        val fill = sea.fillThicknessMetres
        val ground = sea.relativeElevation.data
        var bare = 0
        var moved = 0
        for (cell in ground.indices) {
            if (!sea.isLand[cell] || (fill.isNotEmpty() && fill[cell] > 0f)) continue
            bare++
            val drop = minOf(world.config.scale.reliefShareOfMetres(relief[cell]), ground[cell])
            val before = if (drop > 0f) ground[cell] - drop else ground[cell]
            if (before.toRawBits() != routed.relativeElevation.data[cell].toRawBits()) moved++
        }
        return bare to moved
    }

    private companion object {
        const val ROWS = 1_024

        /** A float's lowest exponent bit: flipped, the value doubles or halves. */
        const val LOWEST_EXPONENT_BIT = 1 shl 23
    }
}
