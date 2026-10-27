package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class PipelineTest {

    private fun config(seed: Long = 42L, size: Int = 128) =
        WorldGenConfig.forRows(seed, size)

    /**
     * Two generations of one seed in one process are the same world: every stage's per-cell
     * answer that the rest of the pipeline reads, compared array by array. `WorldFingerprintTest`
     * holds the same property over every field reachable from the world, by reflection.
     */
    @Test
    fun `generation is deterministic for a given seed`() = runTest(timeout = 10.minutes) {
        val a = WorldGenerationEngine.generate(config())
        val b = WorldGenerationEngine.generate(config())
        val fields = listOf<Pair<String, (com.cartogenesis.worldgen.model.WorldMap) -> Any>>(
            "plates.height" to { it.plates.height.data },
            "erosion.height" to { it.elevation.data },
            "sea.isLand" to { it.sea.isLand },
            "sea.relativeElevation" to { it.sea.relativeElevation.data },
            "climate.temperature" to { it.climate.temperature.data },
            "climate.precipitation" to { it.climate.precipitation.data },
            "climate.biome" to { it.climate.biome.map { biome -> biome.ordinal }.toIntArray() },
            "rivers.flowTarget" to { it.rivers.flowTarget },
            "rivers.lakeId" to { it.rivers.lakes.lakeId },
            "nations.nationId" to { it.nations.nationId }
        )
        fields.forEach { (name, read) ->
            val first = read(a)
            val second = read(b)
            val same = when (first) {
                is FloatArray -> first.contentEquals(second as FloatArray)
                is IntArray -> first.contentEquals(second as IntArray)
                is BooleanArray -> first.contentEquals(second as BooleanArray)
                else -> error("no comparison for $name")
            }
            assertTrue(same, "$name differs between two generations of the same seed")
        }
        assertEquals(a.rivers.rivers.map { it.cells.toList() }, b.rivers.rivers.map { it.cells.toList() })
        assertEquals(a.nations.nations.map { it.name }, b.nations.nations.map { it.name })
        assertEquals(a.landmarks.landmarks.size, b.landmarks.landmarks.size)
    }

    @Test
    fun `different seeds produce different worlds`() = runTest(timeout = 10.minutes) {
        val a = WorldGenerationEngine.generate(config(seed = 1L))
        val b = WorldGenerationEngine.generate(config(seed = 2L))
        assertNotEquals(
            a.elevation.data.toList().hashCode(),
            b.elevation.data.toList().hashCode()
        )
    }

    /**
     * The water's setting moves the coast the right way, and the ocean the finished world draws
     * holds the water the setting asks for.
     *
     * Holds, and not exactly: the cut holds it to the last float, and the passes after it only ever
     * turn a drowned valley or a graded shore into land, or let the ice carve a trough, which moves
     * the water the ocean draws by [OCEAN_VOLUME_TOLERANCE] at most.
     */
    @Test
    fun `the water's setting moves the coast, and the ocean holds that water`() = runTest(timeout = 10.minutes) {
        val dry = WorldGenerationEngine.generate(config().copy(oceanWaterInEarthOceans = 0.5f))
        val wet = WorldGenerationEngine.generate(config().copy(oceanWaterInEarthOceans = 1.5f))
        assertTrue(
            dry.landFraction() > wet.landFraction(),
            "more water must leave less land (${dry.landFraction()} vs ${wet.landFraction()})"
        )
        for (world in listOf(dry, wet)) {
            val held = SeaLevelStage.oceanVolumeKm3(world.sea, world.config) / world.config.oceanWaterKm3
            assertEquals(1.0, held, OCEAN_VOLUME_TOLERANCE, "the ocean holds $held of the water asked for")
        }
    }

    /**
     * Every cell where the plate partition changes plate carries a boundary type, and lies on or
     * beside a boundary the stage classified: a plate edge the classification missed would carry no
     * belt, and a type read off a boundary somewhere else would carry the wrong one.
     */
    @Test
    fun `every plate boundary cell is assigned a boundary type`() = runTest(timeout = 10.minutes) {
        val world = WorldGenerationEngine.generate(config())
        val plateIds = world.plates.plateId.toSet()
        assertTrue(plateIds.size > 1, "expected several plates, got ${plateIds.size}")
        val across = world.width
        var edgeCells = 0
        val untyped = ArrayList<Int>()
        val unclassified = ArrayList<Int>()
        for (cell in 0 until across * world.height) {
            val column = cell % across
            val row = cell / across
            val plate = world.plates.plateId[cell]
            val east = world.plates.plateId[row * across + (column + 1) % across]
            val south = if (row + 1 < world.height) world.plates.plateId[cell + across] else plate
            if (east == plate && south == plate) continue
            edgeCells++
            if (world.plates.nearestBoundaryType[cell] < 0) untyped += cell
            if (world.plates.boundaryDistance.data[cell] > 1.5f) unclassified += cell
        }
        assertTrue(edgeCells > 0, "the partition has no edge between plates to check")
        assertTrue(untyped.isEmpty(), "${untyped.size} of $edgeCells plate-edge cells carry no boundary type, the first at ${untyped.firstOrNull()}")
        assertTrue(
            unclassified.isEmpty(),
            "${unclassified.size} of $edgeCells plate-edge cells lie further than a cell and a half from any classified boundary, the first at ${unclassified.firstOrNull()}"
        )
    }

    /**
     * The load-bearing hydrology invariant: depression filling must leave every land cell with a
     * downhill path, so no river can dead-end in an inland pit.
     */
    @Test
    fun `every river ends at the sea or joins another river`() = runTest(timeout = 10.minutes) {
        val world = WorldGenerationEngine.generate(config())
        assertTrue(world.rivers.rivers.isNotEmpty(), "expected some rivers")

        val claimedByOtherRiver = HashSet<Int>()
        world.rivers.rivers.forEach { river ->
            river.cells.dropLast(1).forEach { claimedByOtherRiver.add(it) }
        }

        world.rivers.rivers.forEach { river ->
            val mouth = river.cells.last()
            val reachedSea = !world.sea.isLand[mouth]
            val joinedAnother = claimedByOtherRiver.contains(mouth)
            val leftTheMap = mouth / world.width == 0 || mouth / world.width == world.height - 1
            // E2: a river may also end in standing water that has no outlet. A basin held below
            // its rim by evaporation is where a real desert river stops — the Amu Darya in the
            // Aral, the Chari in Chad — and stopping there is reaching water, not dead-ending.
            val reachedClosedWater = world.rivers.lakes.isLake(mouth) ||
                world.rivers.lakes.isPlaya(mouth)
            assertTrue(
                reachedSea || joinedAnother || leftTheMap || reachedClosedWater,
                "river ending at cell $mouth neither reached the sea or a closed lake, " +
                    "joined another river, nor ran off the polar edge"
            )
        }
    }

    /**
     * Every land cell drains downhill on the filled surface — except inside a closed basin, where
     * the fill is not the surface the water is on.
     *
     * E2 drains a basin whose catchment cannot keep it full to the brim, and re-routes the ground
     * it exposes toward the lake that is left rather than over the rim the fill invented. Those
     * cells no longer descend on the *filled* elevation, because the filled elevation there is a
     * level that never existed. They are identified the same way the lake step identifies them —
     * the filled surface standing at least a minimum depth above the real ground — and held to the
     * weaker rule that their water must reach standing water rather than stop on dry land.
     */
    @Test
    fun `every land cell drains downhill`() = runTest(timeout = 10.minutes) {
        val config = config()
        val world = WorldGenerationEngine.generate(config)
        val filled = world.rivers.filledElevation
        // The surface the river stage filled: the channels, the ground less its relief finer than
        // a cell (`ChannelFrame.routingSea`).
        val ground = ChannelFrame.routingSea(config, world.sea, world.plates).relativeElevation
        val target = world.rivers.flowTarget
        val lakes = world.rivers.lakes
        var stranded = 0
        val minDepth = config.scale.reliefShareOfMetres(config.lakes.minDepthMetres)
        var insideBasins = 0
        // Every stranded cell is printed rather than counted, because the count on its own says
        // nothing about which of the two rules below let it through, and a handful of cells in four
        // million is a needle that has to be described to be found. See `GEOGRAPHY.md`.
        fun report(cell: Int, why: String) {
            val target1 = target[cell]
            println(
                "PIPELINE stranded at (${cell % world.width}, ${cell / world.width}): $why," +
                    " ground ${ground.data[cell]}, filled ${filled.data[cell]}," +
                    " fill depth ${filled.data[cell] - ground.data[cell]} against a minimum" +
                    " of $minDepth, target $target1" +
                    (
                        if (target1 >= 0) {
                            ", which is ${if (world.sea.isLand[target1]) "land" else "water"}" +
                                " at ${filled.data[target1]}"
                        } else {
                            ""
                        }
                        ) +
                    ", lake ${lakes.isLake(cell)}, playa ${lakes.isPlaya(cell)}"
            )
        }
        for (i in target.indices) {
            if (!world.sea.isLand[i]) continue
            val row = i / world.width
            // Polar rows drain off the map, so -1 is legitimate there.
            if (row == 0 || row == world.height - 1) continue

            if (filled.data[i] - ground.data[i] >= minDepth) {
                insideBasins++
                // A cell under, or on the drained floor of, a basin the flood had to raise.
                if (lakes.isLake(i) || lakes.isPlaya(i)) continue
                val t = target[i]
                if (t < 0 || (world.sea.isLand[t] && !reachesWater(world, t))) {
                    stranded++
                    report(i, "inside a filled basin and its water reaches no standing water")
                }
                continue
            }

            val t = target[i]
            if (t < 0) {
                stranded++
                report(i, "no receiver at all, away from the poles")
            } else if (world.sea.isLand[t] && filled.data[t] >= filled.data[i]) {
                // A flat the fill raised is routed on its own potential and not on the fill's
                // staircase (FlatRouting), so across one a receiver may stand level with the cell
                // on the filled surface: such a cell is held to the weaker rule, that its water
                // reaches standing water. Seed 42's world at 128 rows has one since K1, at (96, 4),
                // raised about half a lake's minimum depth (docs/DESIGN_LEDGER.md, K1).
                val onARaisedFlat = filled.data[i] > ground.data[i] && filled.data[t] == filled.data[i]
                if (!onARaisedFlat || !reachesWater(world, t)) {
                    stranded++
                    report(i, "its receiver stands no lower than it does on the filled surface")
                }
            }
        }
        println("PIPELINE $insideBasins cells inside filled basins, $stranded stranded")
        assertEquals(0, stranded, "interior land cells with no downhill neighbour")
    }

    /** Whether following the flow from [start] arrives at the sea, a lake, a playa or the edge. */
    private fun reachesWater(
        world: com.cartogenesis.worldgen.model.WorldMap,
        start: Int
    ): Boolean {
        var cell = start
        var steps = 0
        val limit = world.width * world.height
        while (steps++ < limit) {
            if (!world.sea.isLand[cell]) return true
            if (world.rivers.lakes.isLake(cell) || world.rivers.lakes.isPlaya(cell)) return true
            val next = world.rivers.flowTarget[cell]
            if (next < 0) {
                val row = cell / world.width
                return row == 0 || row == world.height - 1
            }
            cell = next
        }
        return false
    }

    @Test
    fun `poles are colder than the equator`() = runTest(timeout = 10.minutes) {
        val world = WorldGenerationEngine.generate(config())
        val temperature = world.climate.temperature
        val mid = world.height / 2

        val equatorMean = (0 until world.width).map { temperature[it, mid] }.average()
        val poleMean = (0 until world.width).map { temperature[it, 0] }.average()
        assertTrue(equatorMean > poleMean + 20, "equator ($equatorMean) should be warmer than pole ($poleMean)")
    }

    @Test
    fun `latitude mapping spans pole to pole`() = runTest(timeout = 10.minutes) {
        assertEquals(90f, ClimateStage.latitudeOf(0, 512), 0.5f)
        assertEquals(-90f, ClimateStage.latitudeOf(511, 512), 0.5f)
        assertTrue(abs(ClimateStage.latitudeOf(256, 512)) < 0.5f)
    }

    @Test
    fun `ocean cells are classified as water biomes`() = runTest(timeout = 10.minutes) {
        val world = WorldGenerationEngine.generate(config())
        val waterBiomes = setOf(Biome.OCEAN, Biome.SHALLOW_OCEAN, Biome.ICE_SHEET)
        for (i in world.climate.biome.indices) {
            if (!world.sea.isLand[i]) {
                assertTrue(
                    world.climate.biome[i] in waterBiomes,
                    "water cell $i had biome ${world.climate.biome[i]}"
                )
            }
        }
    }

    /**
     * Guards the rainfall scaling. Normalizing precipitation by its absolute maximum lets a few
     * extreme windward mountain cells set the scale, which pushes almost every other land cell
     * below the desert threshold and turns the whole world into a desert.
     */
    @Test
    fun `land has a varied spread of biomes`() = runTest(timeout = 10.minutes) {
        val world = WorldGenerationEngine.generate(config())
        val counts = HashMap<Biome, Int>()
        var land = 0
        for (i in world.climate.biome.indices) {
            if (!world.sea.isLand[i]) continue
            land++
            counts[world.climate.biome[i]] = (counts[world.climate.biome[i]] ?: 0) + 1
        }

        val desertShare = (counts[Biome.DESERT] ?: 0).toFloat() / land
        assertTrue(desertShare < 0.45f, "desert covered ${(desertShare * 100).toInt()}% of land")
        assertTrue(counts.size >= 5, "only ${counts.size} distinct land biomes: ${counts.keys}")

        val wet = world.climate.precipitation
        val meanLandRain = (0 until wet.data.size)
            .filter { world.sea.isLand[it] }
            .map { wet.data[it].toDouble() }
            .average()
        assertTrue(meanLandRain > 0.15, "mean land rainfall was $meanLandRain")
    }

    /**
     * A bigger grid should mean more detail in the same world — not a different one. Every setting
     * is a length on the ground, so [WorldGenConfig.atResolution] moves the grid and nothing else;
     * this measures the finished world against it. Reported rather than asserted: the application
     * makes one grid (docs/DESIGN_LEDGER.md, G1), and a common test cannot see `CrossGridReport`,
     * so it prints that report's line itself.
     */
    @Test
    fun `world keeps its character when regenerated at a larger resolution`() = runTest(timeout = 10.minutes) {
        val preview = WorldGenerationEngine.generate(config())
        val exported = WorldGenerationEngine.generate(config().atResolution(1024, 512))

        val landDelta = kotlin.math.abs(preview.landFraction() - exported.landFraction())
        println(
            "CROSS-GRID ${if (landDelta < 0.08f) "holds" else "departs"} [world keeps its character when " +
                "regenerated at a larger resolution] land fraction ${preview.landFraction()} at 128 rows and " +
                "${exported.landFraction()} at 512, against a bar of 0.08"
        )

        // Mountain-belt reach is reported rather than asserted, and that is a deliberate
        // retreat from a guard that stopped working.
        //
        // It began as mean slope away from the plate boundaries, on the reasoning that such
        // terrain is pure scale-consistent noise. Erosion ended that reasoning: it shapes the
        // ground everywhere and resolves finer channels on a finer grid, so the figure drifted on
        // a perfectly correct world. Checking it against the bug it was written for -- the
        // mountain-belt falloff left in absolute cells -- showed something worse: with that bug
        // deliberately reintroduced the assertion still passed, because the bug moves the belts
        // and the measure was looking away from them.
        //
        // Measuring the belts directly does not rescue it either. At 256 against 512 the reach
        // differs by 1.7x on correct code, because a 256 grid is coarse enough that erosion has
        // materially less to work with -- the two are not the same world at different detail, and
        // pretending otherwise is what produced a guard nobody could trust.
        //
        // What actually pins the behaviour is ResolutionScalingTest, which asserts the contract of
        // atResolution directly: every setting measured in cells scales with the grid, and the
        // scaling round-trips exactly. That catches the bug this could not.
        val previewReach = beltReach(preview)
        val exportedReach = beltReach(exported)
        println(
            "RESOLUTION belt reach ${round2(previewReach)} at ${preview.width} " +
                "against ${round2(exportedReach)} at ${exported.width}; high ground on a" +
                " convergent boundary ${beltCells(preview)} against ${beltCells(exported)}"
        )
        // A count rather than a difference of means. The difference was only ever a vacuity check
        // — the comment above explains why it cannot be more than that — and since S2 gave the
        // height field an absolute scale it can come out at zero or below on a perfectly good
        // world, because the near band now includes the drowned half of every margin as well as
        // the belts. What "this world has mountains in it" means is that some land on a convergent
        // boundary stands high, so that is what is counted.
        assertTrue(
            beltCells(preview) > 0 && beltCells(exported) > 0,
            "one of the two worlds has no mountain belts at all"
        )
    }

    /** String.format is JVM-only, so shared tests round by hand. */
    private fun round2(value: Double): Double = kotlin.math.round(value * 100) / 100.0

    /**
     * How much higher the ground stands near a plate boundary than far from it, measuring "near"
     * and "far" as fractions of the map rather than counts of cells.
     *
     * A belt that keeps its width on the map gives the same answer at any resolution. A belt whose
     * falloff was left in cells is half as wide on a grid twice as fine, so much less of the near
     * band is raised and the figure falls.
     *
     * Convergent boundaries only, since S2. Averaging over *every* boundary used to work because
     * the step between two plate interiors was small next to the terrain noise; now isostasy puts
     * four and a half kilometres between the two crusts, so the near band is dominated by whether
     * a boundary happens to have ocean on one side of it rather than by anything a belt did, and
     * the figure came out negative on worlds with perfectly good mountains in them. A collision, a
     * margin and an island arc are the three boundaries that raise ground, and they are the ones
     * this is about.
     */
    private fun beltReach(world: com.cartogenesis.worldgen.model.WorldMap): Double {
        val e = world.sea.relativeElevation
        val near = world.width * 0.035f
        val far = world.width * 0.09f
        val raising = setOf(
            com.cartogenesis.worldgen.pipeline.BoundaryClass.ANDEAN_MARGIN.ordinal,
            com.cartogenesis.worldgen.pipeline.BoundaryClass.COLLISION_PLATEAU.ordinal,
            com.cartogenesis.worldgen.pipeline.BoundaryClass.ISLAND_ARC.ordinal
        )

        var nearTotal = 0.0
        var nearCount = 0
        var farTotal = 0.0
        var farCount = 0
        for (i in 0 until world.width * world.height) {
            if (!world.sea.isLand[i]) continue
            if (world.plates.nearestBoundaryClass[i] !in raising) continue
            val d = world.plates.boundaryDistance.data[i]
            when {
                d < near -> { nearTotal += e.data[i]; nearCount++ }
                d > far -> { farTotal += e.data[i]; farCount++ }
            }
        }
        if (nearCount == 0 || farCount == 0) return 0.0
        return (nearTotal / nearCount) - (farTotal / farCount)
    }

    /**
     * Land within a belt's own half-width of a convergent boundary standing over a kilometre up:
     * "this world has mountains in it", counted rather than inferred from a mean.
     */
    private fun beltCells(world: com.cartogenesis.worldgen.model.WorldMap): Int {
        val raising = setOf(
            com.cartogenesis.worldgen.pipeline.BoundaryClass.ANDEAN_MARGIN.ordinal,
            com.cartogenesis.worldgen.pipeline.BoundaryClass.COLLISION_PLATEAU.ordinal,
            com.cartogenesis.worldgen.pipeline.BoundaryClass.ISLAND_ARC.ordinal
        )
        val reach = world.config.cellsFor(world.config.tectonics.boundaryFalloffKm)
        val high = world.config.scale.reliefShareOfMetres(1_000f)
        var count = 0
        for (i in 0 until world.width * world.height) {
            if (!world.sea.isLand[i]) continue
            if (world.plates.nearestBoundaryClass[i] !in raising) continue
            if (world.plates.boundaryDistance.data[i] > reach) continue
            if (world.sea.relativeElevation.data[i] >= high) count++
        }
        return count
    }

    @Test
    fun `changing only the water reuses the terrain and the plates and recomputes the erosion and the sea`() = runTest(timeout = 10.minutes) {
        val base = WorldGenerationEngine.generate(config())
        val adjusted = WorldGenerationEngine.generate(config().copy(oceanWaterInEarthOceans = 0.8f), previous = base)
        assertTrue(base.terrain === adjusted.terrain, "terrain should be reused")
        // The plates are reused again since TH1-3: the crust's share is the planet's own setting
        // and the water no longer decides it, so moving the water moves the rounds' provisional sea
        // and the sea's stand, not the tectonics.
        assertTrue(
            base.plates === adjusted.plates,
            "the plates were recomputed, so the water's setting is still reaching the crust"
        )
        assertTrue(base.erosion !== adjusted.erosion, "the rounds must grade to the new water's sea")
        assertTrue(base.sea !== adjusted.sea, "sea level must be recomputed")
    }
}

/**
 * How far the water the finished ocean holds may stand from the water asked for, as a share of it:
 * the cut holds it to the last float, and the passes after it turn drowned valleys and graded
 * shores into land and let the ice carve troughs, which moved it by 1.5e-3 at most over the thirty
 * calibration worlds at 256 rows (`SeaByPhaseTest`; docs/DESIGN_LEDGER.md, TH1-3), so two parts in
 * a thousand: a measured pin, which seed 8 at 512 rows meets with 1.9e-3.
 */
private const val OCEAN_VOLUME_TOLERANCE = 2e-3
