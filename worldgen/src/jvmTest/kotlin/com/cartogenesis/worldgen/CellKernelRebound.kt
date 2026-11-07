package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GaussianBlur
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CrustAnswer
import com.cartogenesis.worldgen.pipeline.CrustMap

/**
 * The answer the belts' replay gave the rock it took off before BR1, kept as the guards' control:
 * Airy's share of the loss, the crust's density over the mantle's, through a Gaussian of the
 * history's map kernel ([CrustMap.KERNEL_SPREAD_SPACINGS] of `TectonicsConfig.historyCellKm`, 48 km)
 * laid in the equator's cells on every row, in that code's own arithmetic.
 */
internal class CellKernelRebound(private val config: WorldGenConfig) {
    private val spreadKm = CrustMap.KERNEL_SPREAD_SPACINGS * config.tectonics.historyCellKm
    private val share = config.isostasy.continentalCrustDensity / config.isostasy.mantleDensity

    /** The rise under [lossMeters], meters, one entry per cell; a new array. */
    fun answer(lossMeters: FloatArray): FloatArray {
        val field = FloatField(config.width, config.height, lossMeters.copyOf())
        GaussianBlur.apply(field, spreadKm / config.cellWidthKm, spreadKm / config.cellHeightKm)
        return FloatArray(lossMeters.size) { share * field.data[it] }
    }
}

/**
 * The same, at that code's cadence, for the replay's seam: asked every [REBOUND_ROUNDS] rounds and at
 * the last, the answer before held in between, and no datum, so the replay's sea stays the opening's.
 */
internal class CellKernelEveryTenRounds(config: WorldGenConfig) : CrustAnswer {
    private val kernel = CellKernelRebound(config)

    override suspend fun answer(round: Int, rounds: Int, lossMeters: FloatArray, reboundMeters: FloatArray): Double {
        if ((round + 1) % REBOUND_ROUNDS == 0 || round == rounds - 1) kernel.answer(lossMeters).copyInto(reboundMeters)
        return 0.0
    }

    private companion object {
        /** The replay's `REBOUND_ROUNDS` before BR1: the crust answered every ten rounds and at the last. */
        const val REBOUND_ROUNDS = 10
    }
}
