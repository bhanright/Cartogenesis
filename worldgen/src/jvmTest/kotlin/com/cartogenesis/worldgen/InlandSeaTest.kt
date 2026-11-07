package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CratonReliefSeam
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.TerrainStage
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * Shallow water standing on continental crust away from the ocean's reach or far inside a
 * continent, held to Earth's (docs/DESIGN_LEDGER.md, TH1-1c).
 *
 * Earth's drowned continental crust is mostly its margins: on ETOPO5 averaged onto 512 rows, the
 * crust taken as everything above the 2,000 m isobath (the edge `CrustMeasures` reads Earth's
 * continents by), 0.70 of the drowned crust lies within 300 km of that edge. Its epicontinental
 * seas, Hudson Bay, the Baltic and the North Sea the large ones, lie farther in, and the water the
 * ocean cannot reach (the Caspian) stands at its own level, as a lake. The history's worlds drowned
 * their interiors instead: on the TH1 merge, enclosed seas of 0.06 to 0.14 of the continental crust
 * on the site's world and two assembled ones, at the ocean's level, studded with the craton's relief
 * as islets.
 *
 * Two clauses, each world on its own: no water the ocean cannot reach stands on continental crust
 * at the sea's level, Earth having none; and the shallow water on continental crust that is either
 * enclosed or more than [InlandWater.INTERIOR_KM] from the crust's edge covers no more of the crust than
 * Earth's did at its Cretaceous highstand. The worlds are the standard four, two the ensemble
 * draws assembled, and the site's world; the ensemble's by phase is `SeaByPhaseTest`'s.
 */
class InlandSeaTest {

    @Test
    fun `water stands on continental crust no more than Earth's has`() {
        val enclosed = ArrayList<String>()
        val interior = ArrayList<String>()
        for ((name, config) in worlds()) {
            val reading = InlandWater.read(SharedWorlds.world(config))
            println(
                "INLAND %s: enclosed water on the crust %.4f of it, shallow interior water %.4f (Earth %.4f, its highstand bar %.4f)"
                    .format(Locale.ROOT, name, reading.enclosedShare, reading.interiorShare, InlandWater.EARTH_INTERIOR_SHARE, InlandWater.INTERIOR_BAR)
            )
            if (reading.enclosedShare > 0.0) enclosed.add("$name %.4f".format(Locale.ROOT, reading.enclosedShare))
            if (reading.interiorShare > InlandWater.INTERIOR_BAR) interior.add("$name %.4f".format(Locale.ROOT, reading.interiorShare))
        }
        assertTrue("water the ocean cannot reach stands on continental crust at the sea's level: $enclosed", enclosed.isEmpty())
        assertTrue("shallow interior water covers more of the crust than Earth's at its highstand: $interior", interior.isEmpty())
    }

    /**
     * The plate stage's present, the surface erosion starts from, holds no more shallow interior
     * water than Earth does today ([InlandWater.EARTH_INTERIOR_SHARE]): read as the finished world is,
     * on the land Earth's ocean share leaves on the stage's height ([InlandWater.readBeforeErosion]).
     * The finished world's sediment fills a craton's sags; a sag the base relief digs before it
     * reaches the sea's edge is an embayment the stage's own fill cannot reach (docs/DESIGN_LEDGER.md,
     * CP2). Today's figure and not the highstand's, because the stage is no world's past.
     */
    @Test
    fun `the plate stage's present holds no more shallow interior water than Earth's`() {
        val interior = ArrayList<String>()
        for ((name, config) in worlds()) {
            val reading = InlandWater.readBeforeErosion(config, SharedWorlds.world(config).plates)
            println(
                "INLAND STAGE %s: enclosed water on the crust %.4f of it, shallow interior water %.4f (Earth %.4f)"
                    .format(Locale.ROOT, name, reading.enclosedShare, reading.interiorShare, InlandWater.EARTH_INTERIOR_SHARE)
            )
            if (reading.interiorShare > InlandWater.EARTH_INTERIOR_SHARE) interior.add("$name %.4f".format(Locale.ROOT, reading.interiorShare))
        }
        assertTrue("the plate stage's shallow interior water covers more of the crust than Earth's today: $interior", interior.isEmpty())
    }

    /**
     * The stage clause's control, on the same seven worlds: the craton as it was drawn before CP2
     * through its seam ([CratonReliefSeam]), once with the base relief's regional floor it had then
     * (the head's plate stage, bit for bit) and once with the floor off as it is now. The clause
     * fails on both: the head's shallow interior water stood over Earth's on five of the seven, and the
     * floor's removal, with the one figure as with CP2's split, puts more of the platform at the cut
     * (docs/DESIGN_LEDGER.md, CP2).
     */
    @Test
    fun `the stage clause fails on the craton's one figure, with the floor and without it`() {
        for ((label, floor) in listOf("with the floor" to CratonReliefSeam.HEAD_REGIONAL_RELIEF_SHARE, "with the floor off" to null)) {
            val over = ArrayList<String>()
            for ((name, base) in worlds()) {
                val config = if (floor == null) base else base.copy(terrain = base.terrain.copy(regionalReliefShare = floor))
                val plates = PlateStage.generate(config, TerrainStage.generate(config), CratonReliefSeam())
                val reading = InlandWater.readBeforeErosion(config, plates)
                println("INLAND STAGE CONTROL the one figure %s, %s: shallow interior water %.4f (Earth %.4f)".format(Locale.ROOT, label, name, reading.interiorShare, InlandWater.EARTH_INTERIOR_SHARE))
                if (reading.interiorShare > InlandWater.EARTH_INTERIOR_SHARE) over.add("$name %.4f".format(Locale.ROOT, reading.interiorShare))
            }
            println("INLAND STAGE CONTROL the one figure %s: %d of 7 over Earth's: %s".format(Locale.ROOT, label, over.size, over))
            assertTrue("the stage clause passes on the one figure $label", over.isNotEmpty())
        }
    }

    private fun worlds(): List<Pair<String, WorldGenConfig>> {
        val rows = SharedWorlds.DETAIL_ROWS
        val site = WorldGenConfig(seed = SITE_SEED, width = 512, height = 512).atResolution(2 * rows, rows).let { base ->
            SiteSea.of(base.copy(tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale), nations = base.nations.copy(nationCount = SITE_NATIONS)))
        }
        return (SharedWorlds.STANDARD_SEEDS + ASSEMBLED_SEEDS).map { "seed $it" to WorldGenConfig.forRows(it, rows) } + ("site world" to site)
    }

    private companion object {
        /** Two calibration seeds the ensemble draws assembled at 512 rows (`ContinentalConfigurationEnsembleTest`). */
        val ASSEMBLED_SEEDS = listOf(8L, 22L)

        const val SITE_SEED = 718106L
        const val SITE_PLATES = 14
        const val SITE_NATIONS = 12
    }
}
