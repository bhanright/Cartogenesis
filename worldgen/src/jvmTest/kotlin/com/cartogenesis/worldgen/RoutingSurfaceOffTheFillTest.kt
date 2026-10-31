package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.FlatRouting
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
 *
 * Beside it, a hold on the flats the routing lays over the fill: no generation of the same worlds
 * keeps more of them on the staircase, or stops more solves short, than R1's base did
 * (docs/DESIGN_LEDGER.md, R1 row steps).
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

    /**
     * No world's generation keeps more flats on the fill's staircase, stops more flats' solves short
     * of their tolerance, or leaves a worse residual on any flat than R1's base did, the river stage
     * and every other router on the equator's step east (docs/DESIGN_LEDGER.md, R1 row steps). On each row's
     * own steps the flat's Laplacian near a pole is stiffer along the rows than down the columns,
     * 158 times at 80 degrees on square cells, and is preconditioned along them there; a solve the
     * preconditioner did not reach would stop at its cap and be laid unconverged, or kept. The
     * residual held is the worst among the flats laid, which is what reaches the routing: a solve
     * that stops far short tends to leave a member at or below nothing, and its flat keeps the
     * staircase, so the worst of all, printed beside it, is usually a kept flat's. Every routing pass of a
     * generation is watched as it is laid ([FlatRouting.surfaceWatch]), on the standard four and the
     * site's world at 1,024 rows, generated here because a world read from the cache lays nothing.
     * A hold, which the base passes by construction: its figures were read on that commit by the same
     * watch.
     */
    @Test
    fun `no generation keeps or stops short more flats than R1's base`() {
        val complaints = ArrayList<String>()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            var kept = 0
            var capped = 0
            var worst = 0.0
            var worstLaid = 0.0
            var passes = 0
            FlatRouting.surfaceWatch = { surface ->
                synchronized(this) {
                    passes++
                    kept += surface.flatsKept
                    capped += surface.flatsCapped
                    if (surface.worstRelativeResidual > worst) worst = surface.worstRelativeResidual
                    if (surface.worstLaidRelativeResidual > worstLaid) worstLaid = surface.worstLaidRelativeResidual
                }
            }
            try {
                WorldGenerationEngine.generateBlocking(config)
            } finally {
                FlatRouting.surfaceWatch = null
            }
            val base = BASE_FLATS.getValue(name)
            println(("ROUTING FLATS %s at %d rows: %d passes, %d flats kept (base %d), %d stopped short (base %d), worst relative residual " +
                "among the flats laid %.3e (base %.3e), among all %.3e (base %.3e)").format(
                Locale.ROOT, name, ROWS, passes, kept, base.kept, capped, base.capped, worstLaid, base.worstLaidRelativeResidual, worst, base.worstRelativeResidual))
            if (kept > base.kept) complaints.add("$name keeps $kept flats on the staircase against the base's ${base.kept}")
            if (capped > base.capped) complaints.add("$name stops $capped flats' solves short against the base's ${base.capped}")
            if (worstLaid > base.worstLaidRelativeResidual) {
                complaints.add("$name lays a flat at %.3e of its rain against the base's %.3e".format(Locale.ROOT, worstLaid, base.worstLaidRelativeResidual))
            }
        }
        assertTrue(complaints.isEmpty(), complaints.joinToString("; "))
    }

    /**
     * One world's flats on R1's base: kept on the staircase, stopped short, and the worst relative
     * residual at exit among the flats laid and among all.
     */
    private class BaseFlats(val kept: Int, val capped: Int, val worstLaidRelativeResidual: Double, val worstRelativeResidual: Double)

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

        /**
         * Each world's flats over a whole generation on R1's base, 9442cefe, the arithmetic of
         * 89562028 to the bit: kept on the staircase, stopped short of the tolerance, and the worst
         * relative residual at exit among the flats laid and among all, read with the watch this case
         * reads. The worst of all are kept flats' on four of the five.
         */
        val BASE_FLATS: Map<String, BaseFlats> = mapOf(
            "seed 7" to BaseFlats(0, 10, 1.557e-01, 1.557e-01),
            "seed 42" to BaseFlats(1, 11, 2.076e-03, 3.216e+00),
            "seed 1234" to BaseFlats(3, 14, 3.121e-01, 9.820e+00),
            "seed 99" to BaseFlats(1, 10, 6.152e-01, 1.837e+00),
            "site world" to BaseFlats(8, 29, 1.824e-01, 2.265e+01)
        )
    }
}
