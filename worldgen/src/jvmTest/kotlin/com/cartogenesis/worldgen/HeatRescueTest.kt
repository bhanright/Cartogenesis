package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.OceanCirculation
import com.cartogenesis.worldgen.pipeline.OceanStage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The sea's heat reaches its tolerance where the cycle-preconditioned solve cannot reach it
 * (`OceanStage.circulateUnder`'s rescue by relaxation alone).
 *
 * The sea is [HeatRescueSea]'s, the least of the link guard's 64-row world found to defeat the
 * cycle. Before the rescue the stage failed on that world by name (`OceanSolveFailure`, relative
 * residual 981 after the whole budget and its restarts), so a user with those settings got no
 * world: that is the failure this guards. Its first clause holds that the sea still defeats the
 * cycle, so a change that makes the cycle solve it says so rather than leaving a guard that no
 * longer reaches the rescue.
 */
class HeatRescueTest {

    @Test
    fun `the heat solves where its cycle cannot`() {
        val config = HeatRescueSea.config()
        val sea = HeatRescueSea.sea(config)
        val zonal = ClimateStage.zonalClimate(config, sea)
        val circulation = OceanStage.circulate(config, sea, zonal) { stencil, values, passes ->
            OceanCirculation.relax(stencil, values, passes); values
        }
        val heat = circulation.heat
        println(
            "HEAT RESCUE: the cycle %s; the heat's last solve took %d iterations to %.3e (tolerance %.0e)"
                .format(if (circulation.heatByRelaxation) "failed and the rescue solved it" else "solved it", heat.cycles, heat.relativeResidual, OceanCirculation.RESIDUAL_TOLERANCE)
        )
        assertTrue(circulation.heatByRelaxation, "the cycle solved this sea, so it no longer shows the failure the rescue is for")
        assertTrue(
            heat.relativeResidual < OceanCirculation.RESIDUAL_TOLERANCE && heat.values.all { it.isFinite() },
            "the heat stopped at ${heat.relativeResidual} after ${heat.cycles} iterations"
        )
    }
}
