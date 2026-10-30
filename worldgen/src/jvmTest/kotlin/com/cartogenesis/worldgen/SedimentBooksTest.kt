package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.MarineSediment
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.SedimentFill
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The sediment's books close, from the rounds to the margins and the basins (docs/DESIGN_LEDGER.md,
 * TH1-3): every meter of grain the land sheds goes along its water's path to a basin or to the sea;
 * a basin keeps what it is owed or passes the rest on; a margin keeps what it receives or gives it
 * to a trench; and what the books say was kept is what lies on the ground.
 *
 * Until TH1-3 the rounds' sediment that reached the sea left the model at the coast: on 455d43f1
 * the sea floor the cut drew was the eroded ground, with nothing laid on it.
 *
 * The plains are laid in their channels' frame (docs/DESIGN_LEDGER.md, TH1-3e4d), the grain that
 * puts a cell's channel at its plain's level found by bisection; every such solve ends within the
 * grain table's own step of its level ([SedimentFill.CHANNEL_SOLVE_RESIDUAL_METRES]).
 */
class SedimentBooksTest {

    @Test
    fun `the sediment the land sheds is all laid or subducted`() {
        val complaints = ArrayList<String>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS))
            var solves = 0
            var worstResidualMetres = 0.0
            SedimentFill.channelSolved = { residual ->
                solves++
                worstResidualMetres = maxOf(worstResidualMetres, residual)
            }
            val laid = try {
                SeaLevelStage.layAndCut(world.erosion, world.plates, world.config)
            } finally {
                SedimentFill.channelSolved = null
            }
            println("SEDIMENT BOOKS seed %d: %d channel solves, the worst %.2e m from its level".format(Locale.ROOT, seed, solves, worstResidualMetres))
            if (worstResidualMetres > SedimentFill.CHANNEL_SOLVE_RESIDUAL_METRES) {
                complaints.add("seed $seed: a channel solve ends $worstResidualMetres m from its level")
            }
            val books = laid.fill.books
            val margins = books.marginsKept + books.subducted
            val basins = books.basinsKept + books.basinsPassedOn
            // What lies on the ground, read back from each cell's compacted thickness.
            var onTheGround = 0.0
            for (thickness in laid.fill.depositMetres) {
                if (thickness <= 0f) continue
                onTheGround += thickness * MarineSediment.grainShare(thickness.toDouble(), MarineSediment.Domain.MARGIN)
            }
            val kept = books.basinsKept + books.marginsKept
            println(
                (
                    "SEDIMENT BOOKS seed %d at %d rows: supplied %.6e, routed %.6e; basins received %.6e, kept %.6e, passed on %.6e;" +
                        " margins received %.6e, kept %.6e, subducted %.6e; the books keep %.6e and the ground holds %.6e"
                    ).format(
                    Locale.ROOT, seed, SharedWorlds.COARSE_ROWS, books.suppliedPerMyr, books.routedPerMyr, books.basinsReceived,
                    books.basinsKept, books.basinsPassedOn, books.marginsReceived, books.marginsKept, books.subducted, kept, onTheGround
                )
            )
            if (books.marginsReceived <= 0.0) complaints.add("seed $seed: no sediment reached a margin")
            if (relativeGap(books.routedPerMyr, books.suppliedPerMyr) > BOOKS_TOLERANCE) {
                complaints.add("seed $seed: routed ${books.routedPerMyr} of ${books.suppliedPerMyr} supplied")
            }
            if (relativeGap(basins, books.basinsReceived) > BOOKS_TOLERANCE) {
                complaints.add("seed $seed: the basins account for $basins of ${books.basinsReceived}")
            }
            if (relativeGap(margins, books.marginsReceived) > BOOKS_TOLERANCE) {
                complaints.add("seed $seed: the margins account for $margins of ${books.marginsReceived}")
            }
            if (relativeGap(onTheGround, kept) > GROUND_TOLERANCE) {
                complaints.add("seed $seed: the ground holds $onTheGround of the $kept the books keep")
            }
        }
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private fun relativeGap(value: Double, reference: Double): Double = abs(value - reference) / maxOf(abs(reference), Double.MIN_VALUE)

    private companion object {
        /**
         * The books are sums of doubles over a few hundred thousand cells, and every step that moves
         * sediment moves it whole (the fronts' balance is scaled to the last part), so they close to
         * a part in a million.
         */
        const val BOOKS_TOLERANCE = 1e-6

        /**
         * The ground's thickness is read back through the fill's grain table, linear between
         * decimeter steps of thickness, and stored as a float: a part in ten thousand covers both.
         */
        const val GROUND_TOLERANCE = 1e-4
    }
}
