package com.cartogenesis.cartography.geometry

import com.cartogenesis.cartography.SatelliteGround
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import kotlin.math.abs
import kotlin.test.Test

/**
 * The count of the straight-edged stain patches the night trace found (docs/DESIGN_LEDGER.md, CA1),
 * printed per world as a figure and asserted nowhere: the census holds the stain's shapes
 * ([MapLayers]' "iron stain as drawn"), and this is the trace's own detector, kept so its count can
 * be read against the trace's.
 *
 * The detector reads the Satellite style's red byte and its pinkish buff's byte apart. A step is
 * two land cells side by side whose byte differs by [STEP_BYTES] or more; a run is [RUN_CELLS] or
 * more such steps in a row along one row of the map (the edge between two rows) or one column (the
 * edge between two columns), about 200 km at 1,024 rows. Red and the buff share most of their edges,
 * so a straight side is counted once on each byte, and the count is an upper bound on the sides.
 */
class IronStainRunsTest {

    @Test
    fun `the stain's straight runs along the map's rows and columns, counted as the night trace counted them`() {
        for ((name, config) in WORLDS) {
            val world = SharedWorlds.world(config)
            val surface = SatelliteGround.of(world)
            val red = IntArray(surface.composition.size) { MapLayers.byteOf(surface.composition[it], RED_BYTE) }
            val blush = IntArray(surface.terrain.size) { MapLayers.byteOf(surface.terrain[it], BLUSH_BYTE) }
            val redRuns = runsOf(world, red)
            val blushRuns = runsOf(world, blush)
            println("IRON STAIN RUNS $name: red $redRuns, pinkish buff $blushRuns, together ${redRuns + blushRuns}")
        }
    }

    /** How many runs of [RUN_CELLS] or more steps of [STEP_BYTES] the byte field [bytes] has along the map's rows and columns. */
    private fun runsOf(world: WorldMap, bytes: IntArray): Int {
        val across = world.width
        val down = world.height
        val land = world.sea.isLand
        fun step(first: Int, second: Int): Boolean =
            land[first] && land[second] && abs(bytes[first] - bytes[second]) >= STEP_BYTES
        var runs = 0
        // Along a row: the edge between row r and row r + 1, walked east.
        for (row in 0 until down - 1) {
            var length = 0
            for (column in 0..across) {
                val stepping = column < across && step(row * across + column, (row + 1) * across + column)
                if (stepping) length++ else {
                    if (length >= RUN_CELLS) runs++
                    length = 0
                }
            }
        }
        // Along a column: the edge between column c and the next east, walked south.
        for (column in 0 until across) {
            val east = (column + 1) % across
            var length = 0
            for (row in 0..down) {
                val stepping = row < down && step(row * across + column, row * across + east)
                if (stepping) length++ else {
                    if (length >= RUN_CELLS) runs++
                    length = 0
                }
            }
        }
        return runs
    }

    private companion object {
        /** The trace's step: a quarter of a byte's span. */
        const val STEP_BYTES = 60

        /** The trace's run: ten cells, about 200 km at 1,024 rows. */
        const val RUN_CELLS = 10

        /** The red is the composition's first byte, the pinkish buff the terrain's third. */
        const val RED_BYTE = 0
        const val BLUSH_BYTE = 2

        const val ROWS = 1_024
        const val SITE_SEED = 718106L
        const val SITE_PLATES = 14
        const val SITE_NATIONS = 12
        const val SITE_OCEAN_WATER_IN_EARTH_OCEANS = 1f

        /** The trace's eight worlds: the standard four, the author's two, seed 718106 on its defaults, and the site's world. */
        val WORLDS: List<Pair<String, WorldGenConfig>> =
            listOf(7L, 42L, 99L, 1234L, 969495L, 59758L, SITE_SEED).map { "seed $it" to WorldGenConfig.forRows(it, ROWS) } +
                ("the site" to WorldGenConfig(seed = SITE_SEED, width = 512, height = 512).atResolution(2 * ROWS, ROWS).let { base ->
                    base.copy(
                        tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale),
                        nations = base.nations.copy(nationCount = SITE_NATIONS),
                        oceanWaterInEarthOceans = SITE_OCEAN_WATER_IN_EARTH_OCEANS
                    )
                })
    }
}
