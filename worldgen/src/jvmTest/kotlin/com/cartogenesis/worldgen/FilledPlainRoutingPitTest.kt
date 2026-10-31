package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.UnresolvedRelief
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The rivers' routing surface digs no pits into the filled plains where the fill covers the relief
 * under it (docs/DESIGN_LEDGER.md, TH1-3e4d).
 *
 * The routing surface lowers each land cell by the relief its channels run under, finer than a cell
 * ([ChannelFrame.routingSea]). Under hundreds of meters of fill that relief is buried
 * ([UnresolvedRelief.buriedRelief]); lowered by the whole of it, a plain graded a few centimeters a
 * kilometer lay over its bedrock's relief from cell to cell, and the river stage drew the pits as
 * lakes: 0.94% of the plains on TH1-3e4c's worlds, most of their lakes. Counted on the standard four
 * and the site's world at 1,024 rows: the plains' ground in a depression of the lakes' own depth
 * ([com.cartogenesis.worldgen.model.LakesConfig.minDepthMetres]) on the routing surface and in none
 * on the same ground with no relief taken off, by the fill over each cell against the relief it
 * buries, its bedrock's relief over the shore ([ChannelFrame.reliefOverTheShoreMetres]): no fill, the
 * fill under the crests, or the crests covered (`T* = (1 - integral) / integral` of the relief).
 *
 * Held where the fill covers the crests, the class the burial's design says is routed on its own
 * ground: there the routing surface is the ground, to the bit, and no pit lies in that class. Both
 * are held at zero. The routing surface with the whole relief taken off, as before, is the control:
 * it moves those cells and digs pits among them.
 *
 * The class where the fill lies under the crests is printed with its area and not held: there the
 * relief the fill has not yet covered stands over it, the real relief of a plain's thin edge, and
 * its pits are that relief's. A share of the whole plain was held at a tenth of Earth's lake share
 * on land (the 1.07% `FilledPlainLakeTest` holds) until the fix round of TH1-3e4d. That tenth was a
 * tolerance and not Earth's figure, and every pit it failed on lay in that class, so it was retired.
 * The plains' lakes are held whole by `FilledPlainLakeTest`.
 */
class FilledPlainRoutingPitTest {

    @Test
    fun `the routing surface digs no pits into the filled plains their ground does not hold`() {
        val pooled = Pits()
        val before = Pits()
        val complaints = ArrayList<String>()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val plain = FilledPlains.of(world)
            val routed = ChannelFrame.routingSea(config, world.sea, world.plates)
            val pits = Pits.of(world, plain, routed)
            val control = Pits.of(world, plain, ChannelFrame.routingSea(config, world.sea.copy(fillThicknessMetres = FloatArray(0)), world.plates))
            println("PLAIN ROUTING PITS %s at %d rows: %s; with the whole relief taken off: %s".format(Locale.ROOT, name, ROWS, pits, control))
            pooled.add(pits)
            before.add(control)
            if (pits.buriedMoved > 0) complaints.add("$name: ${pits.buriedMoved} cells whose fill covers their crests are routed off their ground")
            if (pits.pitKm2[Pits.BURIED] > 0.0) {
                complaints.add("$name: %.0f km2 whose fill covers their crests lie in pits the routing digs".format(Locale.ROOT, pits.pitKm2[Pits.BURIED]))
            }
        }
        println("PLAIN ROUTING PITS pooled: %s; with the whole relief taken off: %s".format(Locale.ROOT, pooled, before))
        println("PLAIN ROUTING PITS pooled where the fill lies under the crests, not held: %.4f%% of the plains, %.0f km2 in pits of %.2f million km2 in that class".format(
            Locale.ROOT, PERCENT * pooled.pitKm2[Pits.PARTIAL] / pooled.km2.sum().coerceAtLeast(1.0), pooled.pitKm2[Pits.PARTIAL], pooled.km2[Pits.PARTIAL] / KM2_PER_MILLION))
        assertTrue(
            "the control, the whole relief taken off, moves none of the cells whose fill covers their crests or digs no pit among them: the clauses cannot tell the two apart",
            before.buriedMoved > 0 && before.pitKm2[Pits.BURIED] > 0.0
        )
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    /** The plains' ground in pits the routing digs, and the plains by their fill against the relief it buries. */
    internal class Pits {
        val km2 = DoubleArray(BANDS)
        val cells = IntArray(BANDS)
        val pitKm2 = DoubleArray(BANDS)
        var buriedMoved = 0

        fun add(other: Pits) {
            for (band in 0 until BANDS) {
                km2[band] += other.km2[band]
                cells[band] += other.cells[band]
                pitKm2[band] += other.pitKm2[band]
            }
            buriedMoved += other.buriedMoved
        }

        fun pitShare(): Double = pitKm2.sum() / km2.sum().coerceAtLeast(1.0)

        override fun toString(): String =
            "%.4f%% of %.2f million km2 of plain in pits the routing digs; by the fill: none %d cells %.2f million km2 (%.4f%% in pits), under the crests %d cells %.2f million km2 (%.4f%%), over them %d cells %.2f million km2 (%.4f%%)".format(
                Locale.ROOT, PERCENT * pitShare(), km2.sum() / KM2_PER_MILLION,
                cells[NONE], km2[NONE] / KM2_PER_MILLION, PERCENT * pitKm2[NONE] / km2.sum().coerceAtLeast(1.0),
                cells[PARTIAL], km2[PARTIAL] / KM2_PER_MILLION, PERCENT * pitKm2[PARTIAL] / km2.sum().coerceAtLeast(1.0),
                cells[BURIED], km2[BURIED] / KM2_PER_MILLION, PERCENT * pitKm2[BURIED] / km2.sum().coerceAtLeast(1.0)
            )

        companion object {
            const val NONE = 0
            const val PARTIAL = 1
            const val BURIED = 2
            private const val BANDS = 3

            /** [world]'s plain ([plain]) on [routed], against the same sea with no relief taken off. */
            fun of(world: WorldMap, plain: BooleanArray, routed: SeaLevelResult): Pits {
                val config: WorldGenConfig = world.config
                val frame = GroundFrame.of(config)
                val sea = world.sea
                val relief = UnresolvedRelief.meters(config, world.plates.orogenicExcessKm.data, world.plates.rockErodibility.data)
                val ground = sea.relativeElevation.data
                val fill = sea.fillThicknessMetres
                val landMetres = config.scale.highestLandMetres
                val minDepth = config.lakes.minDepthMetres
                val onRouted = FlowRouting.fillDepressions(frame.cellsAcross, frame.cellsDown, routed.isLand, routed.relativeElevation)
                val onGround = FlowRouting.fillDepressions(frame.cellsAcross, frame.cellsDown, sea.isLand, sea.relativeElevation)
                val pits = Pits()
                for (cell in 0 until frame.cellCount) {
                    if (!plain[cell]) continue
                    val thickness = if (fill.isEmpty()) 0f else fill[cell]
                    val band = when {
                        thickness <= 0f -> NONE
                        thickness >= UnresolvedRelief.CRESTS_COVERED_PER_RELIEF *
                            ChannelFrame.reliefOverTheShoreMetres(config, relief[cell], ground[cell], thickness) -> BURIED
                        else -> PARTIAL
                    }
                    val km2 = frame.eastWestStepKm[frame.rowOf(cell)] * frame.cellHeightKm
                    pits.km2[band] += km2
                    pits.cells[band]++
                    if (band == BURIED && routed.relativeElevation.data[cell].toRawBits() != sea.relativeElevation.data[cell].toRawBits()) pits.buriedMoved++
                    val routedDepth = (onRouted.data[cell] - routed.relativeElevation.data[cell]) * landMetres
                    val groundDepth = (onGround.data[cell] - sea.relativeElevation.data[cell]) * landMetres
                    if (routedDepth >= minDepth && groundDepth < minDepth) pits.pitKm2[band] += km2
                }
                return pits
            }

        }
    }

    private companion object {
        const val ROWS = 1_024

        const val PERCENT = 100.0

        const val KM2_PER_MILLION = 1e6
    }
}
