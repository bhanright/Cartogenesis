package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.LittoralGrading
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The backshore height that splits a world's coast into the depositional share and the rest admits
 * that share of the coast, whichever way the heights pile up.
 *
 * `LittoralGrading` grades a coast cell whose backshore rise is under the limit, and the limit is a
 * rank: [com.cartogenesis.worldgen.model.SeaConfig.littoralDepositionalShare] of the coast cells,
 * lowest first. It was bracketed by a histogram of a thousand bins and returned the bracketing
 * bin's lower edge, so none of that bin's cells were admitted: the share always fell short, and fell
 * to nothing where the target lay in the first bin, which is where a coast whose backshore heights
 * crowd low against one high cliff puts it.
 */
class LittoralRiseLimitTest {

    @Test
    fun `the rise limit admits the target share of the coast where the heights crowd one bin`() {
        // A thousand coast cells under a thousandth of a unit, and one cliff a unit high that sets the
        // histogram's span, so all but one lie in its first bin.
        val crowded = FloatArray(COAST_CELLS) { if (it == 0) 1f else (it % 997) * 1e-6f }
        assertAdmitsTheTarget("crowded into one bin", crowded)
    }

    @Test
    fun `the rise limit admits the target share of the coast where the heights spread`() {
        val spread = FloatArray(COAST_CELLS) { ((it * 7919) % COAST_CELLS) / COAST_CELLS.toFloat() * 3f }
        assertAdmitsTheTarget("spread over the bins", spread)
        assertAdmitsTheTarget("spread, all of it", spread, share = 1f)
        assertAdmitsTheTarget("spread, none of it", spread, share = 0f)
    }

    private fun assertAdmitsTheTarget(label: String, rises: FloatArray, share: Float = SHARE) {
        val limit = LittoralGrading.depositionalRiseLimit(rises, share)
        val admitted = rises.count { it < limit }
        val target = (rises.size * share).toInt()
        println("LITTORAL RISE LIMIT $label: the limit %.6g admits %d of %d coast cells against a target of %d".format(limit, admitted, rises.size, target))
        assertEquals(target, admitted, "$label: the limit admits $admitted coast cells where the share asks for $target")
    }

    private companion object {
        const val COAST_CELLS = 1000

        /** Luijendijk's depositional third, the default the grading is handed. */
        const val SHARE = 0.31f
    }
}
