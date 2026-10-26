package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * The site's figures' sea and crust, as the tests that read the site's world make them.
 *
 * The site's figures asked for 0.62 of the surface under the sea until TH1-3, and the history drew
 * the crust from that share: 0.38 over the 0.71 of a crust that stands above the sea, 0.535 of the
 * surface. Since TH1-3 the setting is the planet's water
 * ([WorldGenConfig.oceanWaterInEarthOceans]) and the crust's share is the planet's own
 * (`TectonicsConfig.continentalCrustShareOfSurface`), so the site's world is that crust, which
 * keeps its history as it was, and [OCEAN_WATER_IN_EARTH_OCEANS] of Earth's water, which stands at
 * about 0.62 of its surface. Which water the site keeps is the maintainer's choice
 * (docs/DESIGN_LEDGER.md, TH1-3); this is the one place the tests read it.
 */
internal object SiteSea {

    /** The crust the site's 0.62 sea drew before TH1-3: its land over Earth's dry share of crust, the same double. */
    val CRUST_SHARE_OF_SURFACE: Double = (1.0 - 0.62f.toDouble()) / (1.0 - 0.29f.toDouble())

    /** The water that stands at about 0.62 of the site's world's surface, in Earth's oceans. */
    const val OCEAN_WATER_IN_EARTH_OCEANS = 0.86f

    /** [config] with the site's water and crust and nothing else changed. */
    fun of(config: WorldGenConfig): WorldGenConfig =
        config.copy(
            oceanWaterInEarthOceans = OCEAN_WATER_IN_EARTH_OCEANS,
            tectonics = config.tectonics.copy(continentalCrustShareOfSurface = CRUST_SHARE_OF_SURFACE)
        )
}

/**
 * Earth's ocean's share of its surface, 0.71: the share the synthetic grids' erosion rates are
 * measured at, and the share the configuration instruments draw the land at, so that what they
 * measure is the crust's layout and not the water's stand (`CrustMeasures`). The default sea share
 * until TH1-3.
 */
internal const val EARTH_OCEAN_SHARE = 0.71f
