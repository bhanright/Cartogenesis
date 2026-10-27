package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * The site's figures' water, as the tests that read the site's world make it.
 *
 * The site's figures asked for 0.62 of the surface under the sea until TH1-3, and the history drew
 * the crust from that share, 0.535 of the surface. Since TH1-3 the setting is the planet's water
 * ([WorldGenConfig.oceanWaterInEarthOceans]) and the crust is Earth's share whatever the water, so
 * the site's world (seed 718106, fourteen plates) has Earth's crust, and at 512 rows it stands at
 * 0.641 of its surface under Earth's water and at 0.618 under [OCEAN_WATER_IN_EARTH_OCEANS] of it, the
 * site's 0.62 near enough; on the old crust it would drown, 0.885 at Earth's water. Which water the
 * site keeps is the maintainer's choice (docs/DESIGN_LEDGER.md, TH1-3); this is the one place the
 * tests read it.
 */
internal object SiteSea {

    /** The water that stands at about 0.62 of the site's world's surface, in Earth's oceans. */
    const val OCEAN_WATER_IN_EARTH_OCEANS = 0.96f

    /** [config] with the site's water and nothing else changed. */
    fun of(config: WorldGenConfig): WorldGenConfig = config.copy(oceanWaterInEarthOceans = OCEAN_WATER_IN_EARTH_OCEANS)
}

/**
 * Earth's ocean's share of its surface, 0.71: the share the synthetic grids' erosion rates are
 * measured at, and the share the configuration instruments draw the land at, so that what they
 * measure is the crust's layout and not the water's stand (`CrustMeasures`). The default sea share
 * until TH1-3.
 */
internal const val EARTH_OCEAN_SHARE = 0.71f
