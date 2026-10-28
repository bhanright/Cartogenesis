package com.cartogenesis.worldgen

import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * The filled plains carry no more lakes than Earth's land does (docs/DESIGN_LEDGER.md, TH1-3b).
 *
 * A plain its rivers built is graded to its outlet, every cell of it with a way down, and the
 * mouths of the valleys that drain onto it are backfilled as it rises; Earth's great filled plains
 * (West Siberia, the Amazon lowland, the Indo-Gangetic Plain, the Mississippi embayment) carry
 * meander lakes and oxbows far smaller than a cell of this grid. Until TH1-3b the plain was laid
 * only over its basin's cells, its edge rising past the floors of the valleys that drained onto it,
 * and a lake stood in each: a lace of small lakes around the plains.
 *
 * Earth's figure is Messager, Lehner, Grill, Nedeva and Schmitt's (*Estimating the volume and age
 * of water stored in global lakes using a geo-statistical approach*, Nature Communications 7,
 * 13603, 2016, table 1): of the natural lakes of 10 ha and more on Earth's 148.7 million km² of
 * land (their 2.68 million km² at 1.8% of it), those of 100 km² and more, the size class that holds
 * a cell of the application's grid (384 km² at the equator at 1,024 rows), number 1,353 and cover
 * 1.586 million km² (1,220 of 100 to 1,000 km² over 313,500; 115 of 1,000 to 10,000 over 313,300;
 * 18 larger over 959,100, the Caspian among them). So 9.1 lakes a million km² and 1.07% of the land.
 * Those are the whole land's, the glaciated shields' thousands of lakes included (Canada's
 * limnicity 8.6%, Brazil's 0.4%), so a plain held to them is held to more lakes than Earth's plains
 * carry, which is the side to err on for a guard against too many.
 *
 * Counted on the standard four and the site's world at 1,024 rows, pooled: the lakes lying on the
 * filled plains ([FilledPlains.of]) or against their edges, per million km² of plain and of those
 * lakes, and their share of it.
 */
class FilledPlainLakeTest {

    @Test
    fun `the filled plains carry no more lakes than Earth's land`() {
        var plainKm2 = 0.0
        var lakeKm2 = 0.0
        var lakes = 0
        for ((name, config) in FilledPlains.worlds(ROWS)) {
            val world = SharedWorlds.world(config)
            val plain = FilledPlains.of(world)
            val width = config.width
            val height = config.height
            val rowArea = DoubleArray(height) { config.cellWidthKm * config.cellHeightKm * kotlin.math.cos(kotlin.math.PI / 2 - (it + 0.5) / height * kotlin.math.PI) }
            val lakeId = world.rivers.lakes.lakeId
            fun lakeAt(cell: Int) = if (world.rivers.lakes.isOpenWater(cell)) lakeId[cell] else -1
            // The lakes on a plain or against its edge: a lake a plain's rising edge dams stands in
            // the valley beside it, on ground the sediment never reached.
            val touching = HashSet<Int>()
            var worldPlainKm2 = 0.0
            for (cell in plain.indices) {
                if (!plain[cell]) continue
                worldPlainKm2 += rowArea[cell / width]
                if (lakeAt(cell) >= 0) touching.add(lakeAt(cell))
                val row = cell / width
                val column = cell % width
                for (rowStep in -1..1) for (columnStep in -1..1) {
                    val near = row + rowStep
                    if (near < 0 || near >= height) continue
                    val lake = lakeAt(near * width + (column + columnStep + width) % width)
                    if (lake >= 0) touching.add(lake)
                }
            }
            var worldLakeKm2 = 0.0
            var lakeOffPlainKm2 = 0.0
            for (cell in plain.indices) {
                val lake = lakeAt(cell)
                if (lake < 0 || lake !in touching) continue
                worldLakeKm2 += rowArea[cell / width]
                if (!plain[cell]) lakeOffPlainKm2 += rowArea[cell / width]
            }
            worldPlainKm2 += lakeOffPlainKm2
            val worldLakes = touching.size
            println(
                "PLAIN LAKES %s at %d rows: %d lakes over %.0f km2 of %.2f million km2 of filled plain (%.2f a million km2, %.3f%% of it)"
                    .format(Locale.ROOT, name, ROWS, worldLakes, worldLakeKm2, worldPlainKm2 / KM2_PER_MILLION, worldLakes / (worldPlainKm2 / KM2_PER_MILLION).coerceAtLeast(1e-9), PERCENT * worldLakeKm2 / worldPlainKm2.coerceAtLeast(1e-9))
            )
            plainKm2 += worldPlainKm2
            lakeKm2 += worldLakeKm2
            lakes += worldLakes
        }
        val density = lakes / (plainKm2 / KM2_PER_MILLION)
        val share = lakeKm2 / plainKm2
        println(
            "PLAIN LAKES pooled: %.2f lakes a million km2 (Earth's land %.1f), %.3f%% of the plains under them (Earth's land %.2f%%)"
                .format(Locale.ROOT, density, EARTH_LAKES_PER_MILLION_KM2, PERCENT * share, PERCENT * EARTH_LAKE_SHARE)
        )
        assertTrue("there are no filled plains to measure", plainKm2 > 0.0)
        val complaints = ArrayList<String>()
        if (density > EARTH_LAKES_PER_MILLION_KM2) complaints.add("%.2f lakes a million km2 of filled plain against Earth's land's %.1f".format(Locale.ROOT, density, EARTH_LAKES_PER_MILLION_KM2))
        if (share > EARTH_LAKE_SHARE) complaints.add("%.3f%% of the filled plains under lakes against Earth's land's %.2f%%".format(Locale.ROOT, PERCENT * share, PERCENT * EARTH_LAKE_SHARE))
        assertTrue(complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
        /** The application's grid, where the lace of lakes on the site's world was seen. */
        const val ROWS = 1_024

        /** Messager and others' lakes of 100 km² and more (table 1): 1,353 of them over 148.7 million km² of land. */
        const val EARTH_LAKES_OF_A_CELL_OR_MORE = 1_353.0
        const val EARTH_LAKES_OF_A_CELL_OR_MORE_KM2 = 1_585_900.0
        const val EARTH_LAND_MILLION_KM2 = 148.7
        const val EARTH_LAKES_PER_MILLION_KM2 = EARTH_LAKES_OF_A_CELL_OR_MORE / EARTH_LAND_MILLION_KM2
        const val EARTH_LAKE_SHARE = EARTH_LAKES_OF_A_CELL_OR_MORE_KM2 / (EARTH_LAND_MILLION_KM2 * 1e6)

        const val KM2_PER_MILLION = 1e6
        const val PERCENT = 100.0
    }
}
