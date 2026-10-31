package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.SedimentFill
import com.cartogenesis.worldgen.pipeline.UnresolvedRelief
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The relief buried under the plains' fill does not tip their rims below their trunks on the
 * rivers' routing surface (docs/DESIGN_LEDGER.md, TH1-3e4d).
 *
 * The routing surface lowers a land cell by the relief over its channel that the fill leaves
 * uncovered ([UnresolvedRelief.buriedRelief], [ChannelFrame.routingSea]): the whole relief where the
 * fill is a meter thick, none once it covers the crests. A plain laid on its cells' means thins to
 * nothing at its rim and thickens toward its trunks, so the burial alone lowers its rim by the whole
 * relief and its interior by none, and a rim tens of meters lower than the trunk turns the plain's
 * water away from its trunk and along its edge. Laid in its channels' frame, a plain's channels
 * stand at the level it was graded to wherever the fill lies, so the rim stands over its trunk again.
 *
 * Read on the standard four and the site's world at 1,024 rows, on the sea the sediment's laying
 * leaves ([com.cartogenesis.worldgen.pipeline.SeaLevelStage.layAndCut]), before the ice: for each
 * plain with a trunk (a cell of the plain's courses draining [TRUNK_CATCHMENT_KM2] or more) and a rim
 * band (the plain's cells whose fill lies over none of their crests and under [RIM_BAND_SHARE] of
 * the fill that covers them), the rim band's cells' routed level less that of the trunk cell nearest
 * each through the plain. Held: the share of such plains whose rim band stands lower than its trunk
 * on the median is no more than [MOST_LOWER_RIM_SHARE], a declared tolerance of twice the share the
 * burial's design measured with the burial switched off, the plains' own grading alone. The control
 * lays the plains on their means with the burial on ([SedimentFill.plainsOnTheirMeans]), the burial
 * alone, which the design measured at 0.425.
 */
class FilledPlainInversionTest {

    @Test
    fun `the buried relief tips no more of the plains' rims below their trunks than the grading alone does`() {
        val asLaid = Rims()
        val onTheMeans = Rims()
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val drawn = FilledPlains.drawn(world)
            val laid = Rims.of(world, drawn, drawn.laid.sea)
            val built = Rims.of(world, drawn, world.sea)
            SedimentFill.plainsOnTheirMeans = true
            val control = try {
                FilledPlains.drawn(world).let { means -> Rims.of(world, means, means.laid.sea) }
            } finally {
                SedimentFill.plainsOnTheirMeans = false
            }
            println("PLAIN RIMS %s at %d rows: as laid %s; on the world as built, after the ice, %s; the plains on their means %s".format(Locale.ROOT, name, ROWS, laid, built, control))
            asLaid.add(laid)
            onTheMeans.add(control)
        }
        println("PLAIN RIMS pooled: as laid %s; the plains on their means %s".format(Locale.ROOT, asLaid, onTheMeans))
        assertTrue(
            "the control, the plains laid on their means under the burial, tips %.3f of the plains' rims below their trunks, no more than %.3f: the clause cannot tell the two apart".format(
                Locale.ROOT, onTheMeans.lowerShare(), MOST_LOWER_RIM_SHARE),
            onTheMeans.lowerShare() > MOST_LOWER_RIM_SHARE
        )
        assertTrue(
            "%d of %d plains, %.3f, have their rim band lower than their trunk on the median on the routing surface, past %.3f".format(
                Locale.ROOT, asLaid.lower, asLaid.plains, asLaid.lowerShare(), MOST_LOWER_RIM_SHARE),
            asLaid.lowerShare() <= MOST_LOWER_RIM_SHARE
        )
    }

    /** The plains with a trunk and a rim band, how many stand their rim band lower than their trunk on the median, and every rim cell's rise over its trunk. */
    internal class Rims {
        var plains = 0
        var lower = 0
        private val risesMetres = ArrayList<Double>()

        fun add(other: Rims) {
            plains += other.plains
            lower += other.lower
            risesMetres.addAll(other.risesMetres)
        }

        fun lowerShare(): Double = if (plains > 0) lower.toDouble() / plains else 0.0

        override fun toString(): String {
            val sorted = risesMetres.sorted()
            fun at(share: Double) = if (sorted.isEmpty()) Double.NaN else sorted[((sorted.size - 1) * share).toInt()]
            return "%d plains with a trunk and a rim band, %d (%.3f) with the rim band lower than its trunk on the median; rim cells over their trunk p10 %.1f, p50 %.1f, p90 %.1f m over %d cells".format(
                Locale.ROOT, plains, lower, lowerShare(), at(TENTH), at(HALF), at(NINETIETH), sorted.size)
        }

        companion object {
            private const val TENTH = 0.1
            private const val HALF = 0.5
            private const val NINETIETH = 0.9

            /** [drawn]'s plains read on [sea], their fill as [sea] carries it, routed by [ChannelFrame.routingSea]. */
            fun of(world: WorldMap, drawn: FilledPlains.Drawn, sea: SeaLevelResult): Rims {
                val config = world.config
                val frame = GroundFrame.of(config)
                val relief = UnresolvedRelief.meters(config, world.plates.orogenicExcessKm.data, world.plates.rockErodibility.data)
                val fill = sea.fillThicknessMetres
                val ground = sea.relativeElevation.data
                val routed = ChannelFrame.routingSea(config, sea, world.plates).relativeElevation.data
                val landMetres = config.scale.highestLandMetres.toDouble()
                val rims = Rims()
                val distance = FloatArray(frame.cellCount) { FastMarchingDistance.UNREACHED }
                val nearest = IntArray(frame.cellCount) { -1 }
                val permitted = BooleanArray(frame.cellCount)
                val unitSlowness = FloatArray(frame.cellCount) { 1f }
                for (plain in drawn.plains) {
                    val pass = plain.passes.last()
                    val trunks = pass.cells.indices.filter { pass.catchmentKm2[it] >= TRUNK_CATCHMENT_KM2 }.map { pass.cells[it] }
                    if (trunks.isEmpty()) continue
                    val rim = plain.cells.filter { cell ->
                        if (!drawn.plain[cell] || fill.isEmpty() || !sea.isLand[cell] || fill[cell] <= 0f) return@filter false
                        val overTheShore = ChannelFrame.reliefOverTheShoreMetres(config, relief[cell], ground[cell], fill[cell])
                        overTheShore > 0f && fill[cell] < RIM_BAND_SHARE * UnresolvedRelief.CRESTS_COVERED_PER_RELIEF * overTheShore
                    }
                    if (rim.isEmpty()) continue
                    for (cell in plain.cells) permitted[cell] = true
                    for (cell in trunks) {
                        distance[cell] = 0f
                        nearest[cell] = cell
                    }
                    FastMarchingDistance.runWeighted(frame, distance, permitted, unitSlowness, nearest)
                    val rises = ArrayList<Double>()
                    for (cell in rim) {
                        val trunk = nearest[cell]
                        if (trunk < 0 || distance[cell] == FastMarchingDistance.UNREACHED) continue
                        rises.add((routed[cell] - routed[trunk]) * landMetres)
                    }
                    for (cell in plain.cells) {
                        permitted[cell] = false
                        distance[cell] = FastMarchingDistance.UNREACHED
                        nearest[cell] = -1
                    }
                    if (rises.isEmpty()) continue
                    rims.plains++
                    rims.risesMetres.addAll(rises)
                    if (rises.sorted()[rises.size / 2] < 0.0) rims.lower++
                }
                return rims
            }
        }
    }

    private companion object {
        const val ROWS = 1_024

        /** A plain's trunk: a cell of its courses draining 10⁵ km² or more, the plains' guards' trunk (`PlainRivers.TRUNK_CATCHMENT_KM2`). */
        const val TRUNK_CATCHMENT_KM2 = 1e5f

        /**
         * The rim band, as a share of the fill that covers a cell's crests: a fifth. Its cells' fill is
         * under 0.27 of their relief, where the burial leaves them most of it, so the band is the thin
         * edge the burial lowers most and not the plain's interior.
         */
        const val RIM_BAND_SHARE = 0.2

        /**
         * The share of plains with a trunk and a rim band whose rim band stands lower than their trunk
         * on the median, measured by the burial's design with the burial switched off on the plains as
         * the burial alone laid them: 33 of 374, 0.088 (docs/DESIGN_LEDGER.md, TH1-3e4d). Some rims
         * stand lower than their trunks with no burial at all, where a plain's edge lies down a valley
         * below a trunk upstream of it.
         */
        const val LOWER_RIM_SHARE_WITHOUT_THE_BURIAL = 33.0 / 374.0

        /**
         * The most of the plains whose rim may stand lower than their trunk: twice
         * [LOWER_RIM_SHARE_WITHOUT_THE_BURIAL], 0.176. A declared tolerance, not Earth's figure and
         * not derived: the share without the burial is what the grading alone leaves, and twice it
         * is the room left for rims the burial lowers a little where the fill thins. The burial alone
         * read 0.425, and the plains laid in their channels' frame 0.127, on the world as built
         * after the ice.
         */
        const val MOST_LOWER_RIM_SHARE = 2 * LOWER_RIM_SHARE_WITHOUT_THE_BURIAL
    }
}
