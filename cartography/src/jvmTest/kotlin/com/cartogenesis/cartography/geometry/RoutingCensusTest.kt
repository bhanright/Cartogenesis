package com.cartogenesis.cartography.geometry

import com.cartogenesis.worldgen.LayerCapture
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.abs
import kotlin.math.asin
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The rivers routed on each row's own steps draw no shape of the grid on the coast, the lakes or
 * the rivers that the census had not found before (docs/DESIGN_LEDGER.md, R1 row steps; docs/CONVENTIONS.md,
 * rule 13).
 *
 * Routed on the equator's step east on every row, the rivers near the poles ran down the meridians:
 * a fall east or west read up to twenty times too gentle there, and one of seed 59758's courses
 * curved round a sheet arc at 79.6 S. Read with the census's judge on the seven worlds of the
 * geometry audit at 1,024 rows, the grid the application draws, from the world cache:
 * - **No arc on a polar river course:** the river courses of seeds 1234 and 59758, the two worlds
 *   whose courses carried polar arcs, hold no arc whose center lies poleward of 60 degrees.
 * - **No record but 05e2daab's:** the coast, the coast as drawn, the lakes, their open water, the
 *   river courses and the rivers as drawn of all seven carry no violation but the five the census
 *   read on 05e2daab, before the plains were graded on the ground, each at its own place
 *   ([Signature.PLACE_CELLS]). A record that moves is a new one, to be traced, and is not recorded.
 */
class RoutingCensusTest {

    @Test
    fun `no river course poleward of 60 degrees runs in an arc`() {
        val polar = ArrayList<String>()
        for (seed in ARC_SEEDS) {
            val config = WorldGenConfig.forRows(seed, ROWS)
            val reading = readingsOf(config).first { it.layer == RIVER_COURSES }
            val ground = GroundFrame.of(config)
            val arcs = reading.verdict(Detector.ARCS)
            println("ROUTING CENSUS seed $seed river courses, arcs: ${arcs.outcome} | ${arcs.text}")
            for (place in arcs.places) {
                val latitude = Math.toDegrees(asin(ground.sinLatitude[place.row.coerceIn(0, ground.cellsDown - 1)]))
                println("ROUTING CENSUS seed $seed river courses, an arc about (${place.column},${place.row}) at %.1f degrees, %.1f degrees round".format(latitude, place.figure))
                if (abs(latitude) >= POLAR_DEGREES) polar.add("seed $seed about (${place.column},${place.row}) at %.1f degrees".format(latitude))
            }
        }
        assertTrue(polar.isEmpty(), "river courses poleward of $POLAR_DEGREES degrees run in arcs: $polar")
    }

    @Test
    fun `the coast, lakes and rivers of the seven worlds carry no record but 05e2daab's`() {
        val new = ArrayList<String>()
        val found = HashSet<String>()
        for ((seed, config) in CENSUS_WORLDS) {
            for (reading in readingsOf(config)) {
                for (detector in Detector.entries) {
                    val verdict = reading.verdict(detector)
                    if (verdict.outcome != Outcome.VIOLATION) continue
                    val key = "$seed/${reading.layer}/${detector.name}"
                    val signature = verdict.signature()
                    val recorded = RECORDED_BEFORE[key]
                    val known = recorded != null && abs(signature.column - recorded.first) <= Signature.PLACE_CELLS &&
                        abs(signature.row - recorded.second) <= Signature.PLACE_CELLS
                    println("ROUTING CENSUS $key: $signature ${if (known) "05e2daab's" else "NEW"} | ${verdict.text}")
                    if (known) found.add(key) else new.add("$key $signature")
                }
            }
        }
        RECORDED_BEFORE.keys.filter { it !in found }.forEach { println("ROUTING CENSUS $it: 05e2daab's record is gone") }
        assertTrue(new.isEmpty(), "the census finds records 05e2daab's did not carry: $new")
    }

    /** The six layers this guard reads, with the census's judge for the seven worlds. */
    private fun readingsOf(config: WorldGenConfig): List<LayerReading> {
        val world = SharedWorlds.world(config)
        val frame = GridFrame.of(config)
        return MapLayers.of(world, LayerCapture()).filter { it.name in READ_LAYERS }.map { GeometryGuard.read(it, frame, JUDGE) }
    }

    private companion object {
        /** The application's grid. */
        const val ROWS = 1_024

        const val RIVER_COURSES = "river courses"
        val READ_LAYERS = setOf("coast", "coast as drawn", "lakes", "lakes' open water", RIVER_COURSES, "rivers as drawn")

        /** The latitude poleward of which no river course may run in an arc, degrees. */
        const val POLAR_DEGREES = 60.0

        /** The worlds whose polar courses ran in arcs on the sheet's router. */
        val ARC_SEEDS = listOf(1234L, 59758L)

        /** The geometry audit's seven: the standard four, the site's world, and the author's two. */
        const val SITE_SEED = 718106L
        val CENSUS_WORLDS: List<Pair<Long, WorldGenConfig>> =
            listOf(7L, 42L, 1234L, 99L).map { it to WorldGenConfig.forRows(it, ROWS) } +
                (SITE_SEED to WorldGenConfig(seed = SITE_SEED, width = 512, height = 512).atResolution(2 * ROWS, ROWS).let { base ->
                    base.copy(
                        tectonics = base.tectonics.withPlateCount(SITE_PLATES, base.scale),
                        nations = base.nations.copy(nationCount = SITE_NATIONS),
                        oceanWaterInEarthOceans = SITE_OCEAN_WATER_IN_EARTH_OCEANS
                    )
                }) +
                listOf(59758L, 969495L).map { it to WorldGenConfig.forRows(it, ROWS) }
        const val SITE_PLATES = 14
        const val SITE_NATIONS = 12
        const val SITE_OCEAN_WATER_IN_EARTH_OCEANS = 1f

        /** The census's judge for a census of seven worlds. */
        val JUDGE = Judge.forCensus(CENSUS_WORLDS.size)

        /**
         * The five records the census read on these layers at 05e2daab, by world, layer and detector,
         * each at its worst place: seed 7's coast as drawn, a right angle; seed 42's, a crease; the
         * site's lakes and their open water, an aligned side; and 969495's coast as drawn, an arc.
         */
        val RECORDED_BEFORE: Map<String, Pair<Int, Int>> = mapOf(
            "7/coast as drawn/RIGHT_ANGLES" to (903 to 603),
            "42/coast as drawn/CREASES" to (870 to 29),
            "$SITE_SEED/lakes/ALIGNED_SIDE" to (244 to 879),
            "$SITE_SEED/lakes' open water/ALIGNED_SIDE" to (243 to 879),
            "969495/coast as drawn/ARCS" to (1537 to 376)
        )
    }
}
