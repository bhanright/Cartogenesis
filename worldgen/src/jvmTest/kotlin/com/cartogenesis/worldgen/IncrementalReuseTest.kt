package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.LoadedWorld
import com.cartogenesis.worldgen.model.WildernessMode
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ClimateResult
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.CrustMapInputs
import com.cartogenesis.worldgen.pipeline.CrustMapOutputs
import com.cartogenesis.worldgen.pipeline.CultureResult
import com.cartogenesis.worldgen.pipeline.ErosionResult
import com.cartogenesis.worldgen.pipeline.LakeResult
import com.cartogenesis.worldgen.pipeline.LandmarkResult
import com.cartogenesis.worldgen.pipeline.NationResult
import com.cartogenesis.worldgen.pipeline.NormalField
import com.cartogenesis.worldgen.pipeline.OceanResult
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.RiverResult
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.TerrainResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Whether reusing the previous world's stages gives the same answer as generating from scratch.
 *
 * [WorldGenerationEngine.generate] can be handed the last world and skip any stage whose settings
 * have not changed, which is what keeps a change to a late setting — realm count, wilderness — from
 * re-running erosion. That is only sound if each stage's guard names every config section the stage
 * actually reads, and three of them did not: erosion reads `seaLevel`, ocean reads `climate`, and
 * rivers read `lakes`, while each was guarded on its own section alone. The bugs stayed invisible
 * because no app ever passed a previous world — only `PipelineTest` did, and it checks that terrain
 * and plates *are* reused rather than that anything downstream is correctly discarded.
 *
 * So this compares the two routes for a change to every section in turn. They must agree exactly,
 * which they do or do not on any grid, so the equality and identity cases are built at
 * [REUSE_ROWS], and each variant is held to moving something in the world: a setting that moved
 * nothing would agree with a stale stage and prove nothing about its guard.
 */
class IncrementalReuseTest {

    // The first of the standard seeds (42, 7, 1234, 99) whose world here has a basin the water
    // balance closes, a lake that overflows and ice that cuts the ground. The lakes section's
    // settings act on the first two, and a world without one has nothing for some of them to move:
    // turning the balance off only fills closed basins, and a lower evaporation only fills them too;
    // a world whose every basin overflows, as seed 99's came to, moves under neither. The ice is the
    // glaciation section's: `GlaciationStage` hands back the sea stage's own ground where it cuts no
    // glacier, basin or outlet, whatever sheet stands there, as on seed 42's world since BR, so
    // turning it off moves nothing there. The lakes are asserted below, and the ice by the check that
    // every setting moves something. On the 12,000 km planet
    // ([CalibrationPlanet]), where 128 rows are cells of 46.9 km: on the Earth-sized planet's 157 km
    // cells the uplift, shelf and littoral settings move no cell of the world, and a setting that
    // moves nothing cannot show its stage's guard working. The reuse chain is the engine's, and
    // the same on a planet of any size.
    private val base = CalibrationPlanet.of(WorldGenConfig.forRows(7L, REUSE_ROWS))

    // The guards' own case keeps seed 99, the world it was written on: with the climate feed off,
    // seed 42's sea does not move under the cooling the sea guard's climate clause is tried with,
    // and a clause whose stage does not move cannot show that it decided.
    private val guardBase = CalibrationPlanet.of(WorldGenConfig.forRows(99L, REUSE_ROWS))

    @Test
    fun `reusing stages gives the same world as generating afresh`() {
        val previous = WorldGenerationEngine.generateBlocking(base)
        println("REUSE base ${fingerprint(previous)}")

        // A case can only 'agree' meaningfully if there was something to disagree about. The first
        // version of this ran on a world with no lakes, so the lakes case passed while reusing a
        // stale river stage — it went through the motions without looking at what the setting
        // changes. These assertions make that failure loud instead of green.
        assertTrue(previous.rivers.lakes.lakes.isNotEmpty(), "base world has no lakes to compare")
        assertTrue(
            previous.rivers.lakes.lakes.any { it.endorheic } || previous.rivers.lakes.playa.any { it },
            "base world has no basin the water balance closes, which the balance and evaporation cases act on"
        )
        assertTrue(previous.rivers.lakes.lakes.any { !it.endorheic }, "base world has no lake that overflows")
        assertTrue(previous.rivers.rivers.isNotEmpty(), "base world has no rivers to compare")
        assertTrue(previous.nations.nations.isNotEmpty(), "base world has no realms to compare")
        assertTrue(previous.landmarks.landmarks.isNotEmpty(), "base world has no landmarks")

        val variants = listOf(
            // S1: the world's own size and the years a round stands for. Every rate and reach from
            // erosion onward is converted through it, so a stale erosion stage would carry a
            // terrain cut to the wrong ruler through everything below it. A taller world is the
            // largest change the section can make short of resizing the map itself.
            "scale" to base.copy(
                scale = base.scale.copy(highestLandMetres = base.scale.highestLandMetres * 1.5f)
            ),
            "worldWidthKm" to base.copy(
                scale = base.scale.copy(worldWidthKm = base.scale.worldWidthKm * 0.5)
            ),
            "terrain" to base.copy(terrain = base.terrain.copy(octaves = base.terrain.octaves - 1)),
            "tectonics" to base.copy(
                tectonics = base.tectonics.withPlateCount(base.tectonics.plateCount(base.scale) + 3, base.scale)
            ),
            // The crust's own settings, which the plate stage reads to turn a crust into an
            // altitude and the erosion stage reads to bend the plate under what it moves.
            "isostasy" to base.copy(
                isostasy = base.isostasy.copy(elasticThicknessKm = base.isostasy.elasticThicknessKm * 2f)
            ),
            "isostasyOff" to base.copy(isostasy = base.isostasy.copy(enabled = false)),
            // The island arcs' rate, since the collisional and Andean belts' rock rises at the crust's
            // own thickening rate (TH1-2) and their stamped rates no longer reach the world.
            "uplift" to base.copy(
                tectonics = base.tectonics.copy(islandArcUpliftMmPerYear = 0f)
            ),
            // The tectonic history's knobs live on the same section, so the tectonics guard already
            // covers them — but only if a case actually moves one, and the history is the largest
            // change that section can make: it rewrites the height field every later stage is
            // built on.
            "tectonicHistory" to base.copy(
                tectonics = base.tectonics.copy(historyLengthMyr = base.tectonics.historyLengthMyr / 2)
            ),
            "erosion" to base.copy(erosion = base.erosion.copy(enabled = false)),
            // S3: the rounds cut with a provisional climate, so switching that feed off changes
            // every valley on the map — and, the other way about, leaving it on makes erosion
            // depend on three sections that used to be decided after it ran. The guard above this
            // one is conditioned on the flag, so this case is what shows the flag itself is seen.
            "climateFeed" to base.copy(erosion = base.erosion.copy(climateFeed = false)),
            "facetRouting" to base.copy(facetRouting = false),
            "flatPotential" to base.copy(flatPotential = false),
            "seaLevel" to base.copy(seaLevel = base.seaLevel - 0.04f),
            "sea" to base.copy(sea = base.sea.copy(shelfDepthMetres = base.sea.shelfDepthMetres + 500f)),
            // H5: the lowstand is the one field of the sea section that reaches *back* into
            // erosion, since it is the base level the hydraulic rounds grade to. The sea stage's
            // own guard would never have caught it going stale, because the sea stage would have
            // been recomputed anyway and would simply have recut a terrain nobody re-eroded.
            "lowstand" to base.copy(sea = base.sea.copy(lowstandMetres = 0f)),
            // And the other half of H5, which changes only the cut: water the ocean cannot reach
            // is land, so this moves `isLand` and everything downstream of it without touching a
            // single height.
            "enclosedSea" to base.copy(sea = base.sea.copy(enclosedSeaIsLand = false)),
            // H5b: the outlet pass that runs on the far side of the cut. Like the enclosure rule
            // above it changes only the sea stage's own two fields — the notch it cuts lives in
            // `relativeElevation`, and where the notch reaches the waterline it moves `isLand` too
            // — so a stale sea stage would carry an undrained basin through every stage below it.
            "postCutOutlet" to base.copy(sea = base.sea.copy(postCutOutlet = false)),
            // F17's littoral grading moves the shoreline itself, which is the loudest thing a
            // setting in this section can do: a stale sea stage would hand every stage below it a
            // land mask from the other arm.
            "littoralGrading" to base.copy(sea = base.sea.copy(littoralGrading = false)),
            // Glaciation carves the sea stage's own field, in the same step, so its guard is the
            // sea stage's guard. Turning it off rather than nudging a number, because off is the
            // largest change the section can make and so the loudest failure if it went stale.
            "glaciation" to base.copy(
                glaciation = base.glaciation.copy(enabled = !base.glaciation.enabled)
            ),
            "climate" to base.copy(
                climate = base.climate.copy(
                    globalMeanShiftC = base.climate.globalMeanShiftC + 4f
                )
            ),
            // The seasonal knobs live in the same section as the rest of the climate, so the guard
            // above already covers them — but only if a case actually moves one. A change to the
            // tilt has to reach the ocean stage too, since the currents are driven by the wind
            // belts, which is exactly the kind of cross-stage staleness this test exists for.
            "seasonalTiltDegrees" to base.copy(
                climate = base.climate.copy(
                    seasonalTiltDegrees = base.climate.seasonalTiltDegrees + 6f
                )
            ),
            "seasons" to base.copy(climate = base.climate.copy(seasons = false)),
            // W4: the cover on the ground and the frozen ground under it are the climate stage's
            // own fields, so its section is not the only one that stage reads.
            "vegetation" to base.copy(
                vegetation = base.vegetation.copy(enabled = false)
            ),
            "permafrost" to base.copy(
                vegetation = base.vegetation.copy(permafrost = false)
            ),
            // The slant of the wind belts is the same section again. It turns the wind the
            // moisture march follows and, since the belts became one vector, the ocean's stress.
            "meridionalWindShare" to base.copy(
                climate = base.climate.copy(meridionalWindShare = 0f)
            ),
            "lapseRateCPerKm" to base.copy(
                climate = base.climate.copy(
                    lapseRateCPerKm = base.climate.lapseRateCPerKm + 2f
                )
            ),
            // W1: the sea-ice masks are climate sections, and the march reads them, so a change
            // here has to invalidate everything downstream the way the rest of this section does.
            "seaIce" to base.copy(climate = base.climate.copy(seaIce = false)),
            // The march's convergence sink is a climate setting the march reads.
            "convergenceRain" to base.copy(climate = base.climate.copy(convergenceRain = true)),
            "groundReturn" to base.copy(climate = base.climate.copy(groundReturn = false)),
            "rivers" to base.copy(
                rivers = base.rivers.copy(
                    channelHeadAreaSlopeKm2 =
                        base.rivers.channelHeadAreaSlopeKm2 * 4f
                )
            ),
            "lakes" to base.copy(lakes = base.lakes.copy(enabled = !base.lakes.enabled)),
            // E2's knobs live on the same section, and the river stage's guard covers the whole of
            // it - but the water balance reaches further than any earlier lake setting did, since
            // an endorheic basin rewrites the flow targets under it and takes its catchment out of
            // everything downstream. A stale river stage would show up here and nowhere else.
            "waterBalance" to base.copy(lakes = base.lakes.copy(waterBalance = false)),
            "evaporationScale" to base.copy(lakes = base.lakes.copy(evaporationScale = 0.5f)),
            "ocean" to base.copy(ocean = base.ocean.copy(enabled = !base.ocean.enabled)),
            "upwelling" to base.copy(ocean = base.ocean.copy(upwelling = !base.ocean.upwelling)),
            "nations" to base.copy(nations = base.nations.copy(nationCount = base.nations.nationCount + 4)),
            "wilderness" to base.copy(
                nations = base.nations.copy(wilderness = WildernessMode.LEAVE_WILDERNESS)
            ),
            "landmarks" to base.copy(landmarks = base.landmarks.copy(count = base.landmarks.count + 7)),
            // The cultures section, which rule 12 asks for and this list did not have.
            "cultures" to base.copy(cultures = base.cultures.copy(cultureCount = base.cultures.cultureCount + 3))
        )

        val baseWorld = worldBranches(previous)
        val disagreed = ArrayList<String>()
        val inert = ArrayList<String>()
        val groundMovedByTheOcean = ArrayList<String>()
        variants.forEach { (name, config) ->
            val freshWorld = WorldGenerationEngine.generateBlocking(config)
            val fresh = fingerprint(freshWorld)
            val reused = fingerprint(WorldGenerationEngine.generateBlocking(config, previous = previous))
            val moved = worldBranches(freshWorld).filter { (branch, digest) -> baseWorld[branch] != digest }.keys
            if (moved.isEmpty()) inert.add(name)
            val stages = moved.map { it.substringBefore('.') }.distinct()
            if (config.ocean != base.ocean && stages.any { it in STAGES_BEFORE_THE_OCEAN }) {
                groundMovedByTheOcean.add("$name moved $stages")
            }
            if (fresh != reused) {
                disagreed.add(name)
                println("REUSE $name DIFFERS\n  fresh  $fresh\n  reused $reused")
            } else {
                println("REUSE $name agrees, having moved ${moved.size} branches of $stages")
            }
        }
        assertEquals(
            emptyList(), disagreed,
            "reusing the previous world changed the result for: $disagreed"
        )
        assertEquals(
            emptyList(), inert,
            "these settings moved nothing in the world, so a stale stage would agree with a fresh one: $inert"
        )
        // The erosion and sea guards each carry an `ocean` clause that no case reaches, here or
        // below, because an ocean setting has never moved what those stages make: the weather the
        // rounds cut with and the snow balance the ice is taken from both run over a still ocean.
        // This holds that to be so; the day it fails, a clause has begun to decide, and is owed a
        // case of its own and a corrected comment in the engine.
        assertEquals(
            emptyList(), groundMovedByTheOcean,
            "an ocean setting moved a stage before the ocean's, so the erosion guard's or the sea guard's `ocean` clause " +
                "now decides and needs a case that reaches it (the sea guard's, in the feed-off case): $groundMovedByTheOcean"
        )
    }

    /**
     * The guards after erosion, each reached by a change that only it can see.
     *
     * With `climateFeed` on, the default the case above runs on, erosion reads the climate, ocean
     * and vegetation sections, so a change to any of them re-runs erosion and the `===` cascade
     * re-runs everything after it: the sea, ocean and climate guards' own clauses for those
     * sections are never what re-runs a stage there, and deleting one leaves that case green. Here
     * the feed is off, so erosion is reused, and each case asserts that every stage before its
     * guard was reused and that its guard's stage moved: then the clause is the one that decides,
     * and a stale stage would be the very one the fresh world changed.
     *
     * Two bases, because the sea guard reads the climate section only while glaciation is on, and
     * then decides before the ocean guard can: with the ice the sea guard's clause is the one
     * reached, without it the ocean guard's. Two clauses have no case. The climate guard's own
     * `climate` clause needs none while the ocean guard reads the whole climate section, which it
     * does whatever the settings, so a climate change never reaches the climate guard with the
     * ocean reused. And the sea guard's `ocean` clause has none to give it: the provisional
     * climate the ice is decided from runs over a still ocean, whose velocities and anomaly are
     * zero whatever the ocean section says, and every ocean setting reaches the climate through
     * those two fields or through the gyres it solves. The clause re-runs the sea for the same
     * answer, as the erosion guard's `ocean` clause re-runs the rounds with the feed on, and the
     * ocean guard's own decides. The case above holds every ocean change to moving nothing
     * before the ocean stage, which is what leaves those two clauses without a case.
     */
    @Test
    fun `with the climate feed off each guard after erosion decides on its own sections`() {
        val withIce = guardBase.copy(erosion = guardBase.erosion.copy(climateFeed = false))
        assertTrue(withIce.glaciation.enabled, "the sea guard reads the climate section only with glaciation on")
        val withoutIce = withIce.copy(glaciation = withIce.glaciation.copy(enabled = false))

        class GuardCase(val clause: String, val before: WorldGenConfig, val after: WorldGenConfig, val decidingStage: String)
        val cases = listOf(
            GuardCase(
                "the sea guard's climate clause", withIce,
                withIce.copy(climate = withIce.climate.copy(globalMeanShiftC = withIce.climate.globalMeanShiftC - 6f)), "sea"
            ),
            GuardCase(
                "the ocean guard's climate clause", withoutIce,
                withoutIce.copy(climate = withoutIce.climate.copy(meridionalWindShare = 0f)), "ocean"
            ),
            GuardCase(
                "the ocean guard's ocean clause", withoutIce,
                withoutIce.copy(ocean = withoutIce.ocean.copy(enabled = false)), "ocean"
            ),
            GuardCase(
                "the climate guard's vegetation clause", withoutIce,
                withoutIce.copy(vegetation = withoutIce.vegetation.copy(enabled = false)), "climate"
            )
        )
        val stagesInOrder: List<Pair<String, (WorldMap) -> Any>> = listOf(
            "terrain" to { it.terrain }, "plates" to { it.plates }, "erosion" to { it.erosion },
            "sea" to { it.sea }, "ocean" to { it.ocean }, "climate" to { it.climate }
        )
        val previousByBase = HashMap<WorldGenConfig, WorldMap>()
        val problems = ArrayList<String>()
        cases.forEach { case ->
            val previous = previousByBase.getOrPut(case.before) { WorldGenerationEngine.generateBlocking(case.before) }
            val fresh = WorldGenerationEngine.generateBlocking(case.after)
            val reused = WorldGenerationEngine.generateBlocking(case.after, previous = previous)
            val upstream = stagesInOrder.takeWhile { it.first != case.decidingStage }
            val regenerated = upstream.filter { (_, of) -> of(reused) !== of(previous) }.map { it.first }
            val previousDigests = worldBranches(previous)
            val freshDigests = worldBranches(fresh)
            val reusedDigests = worldBranches(reused)
            val disagreeing = freshDigests.keys.filter { freshDigests[it] != reusedDigests[it] }
            val decidingMoved = freshDigests.keys.filter {
                it.startsWith("${case.decidingStage}.") && freshDigests[it] != previousDigests[it]
            }
            println(
                "REUSE GUARD ${case.clause}: regenerated before the guard $regenerated; the ${case.decidingStage} stage moved" +
                    " ${decidingMoved.size} branches; reuse disagrees with fresh in $disagreeing"
            )
            if (regenerated.isNotEmpty()) problems.add("${case.clause}: $regenerated re-ran, so the guard under test did not decide")
            if (decidingMoved.isEmpty()) problems.add("${case.clause}: the change moved nothing in the ${case.decidingStage} stage")
            if (disagreeing.isNotEmpty()) problems.add("${case.clause}: reuse disagrees with fresh in $disagreeing")
        }
        assertEquals(emptyList(), problems, problems.joinToString("\n"))
    }

    /**
     * Rule 12 for the one graphics switch, at the plate stage: it reads `erosion.acceleration`
     * where it would call its device, so turning the switch on has to read the crust again rather
     * than hand back plates read under the other answer. The device here counts what it is asked
     * and declines it, so the world is the processor's either way and the count alone says
     * whether the stage ran; `IceAcceleratorSwitchTest` holds the ice to the same. Fails with the
     * switch taken out of the plate guard: the plates are reused and the device is never asked.
     */
    @Test
    fun `turning acceleration on reads the crust again rather than reusing the plates`() {
        val device = DecliningCrustDevice()
        val onTheProcessor = WorldGenerationEngine.generateBlocking(base, crustAccelerator = device)
        assertEquals(0, device.reads, "the processor's world asked the crust device")

        val accelerated = base.copy(erosion = base.erosion.copy(acceleration = Acceleration.GPU))
        val turnedOn = WorldGenerationEngine.generateBlocking(accelerated, previous = onTheProcessor, crustAccelerator = device)
        // The switch itself was seen: erosion's guard reads its whole section, and the terrain,
        // which has no device, is the one handed in.
        assertSame(onTheProcessor.terrain, turnedOn.terrain, "terrain was regenerated")
        assertNotSame(onTheProcessor.erosion, turnedOn.erosion, "erosion was reused across the switch")

        assertTrue(device.reads > 0, "turning acceleration on reused the processor's plates instead of asking the crust device")
        assertNotSame(onTheProcessor.plates, turnedOn.plates, "the plates were reused across the switch")
    }

    /** A crust device that counts the readings it is asked for and declines each, which leaves the reading to the processor. */
    private class DecliningCrustDevice : CrustMapAccelerator {
        override val name = "declining test device"
        var reads = 0

        override suspend fun read(inputs: CrustMapInputs): CrustMapOutputs? {
            reads++
            return null
        }
    }

    @Test
    fun `a world rebuilt from its parts reuses every stage and generates nothing`() {
        // What an opened save meets when a setting is next edited: the world arrives as freshly
        // built objects holding freshly allocated arrays — nothing in it came from this engine —
        // and is handed back as the world to reuse. Every stage should match its config and none should run. Identity rather than
        // equality, because a stage that recomputed the same answer would pass an equality check
        // while costing exactly what reuse exists to avoid.
        //
        // The codec's own version of this lives in `:cartography`, where a save can actually be
        // written; this pins the engine half of the contract, which is where it can break.
        val generated = WorldGenerationEngine.generateBlocking(base)
        val loaded = rebuiltAsIfLoaded(generated)

        val opened = WorldGenerationEngine.generateBlocking(base, previous = loaded)

        assertSame(loaded.terrain, opened.terrain, "terrain was regenerated")
        assertSame(loaded.plates, opened.plates, "plates were regenerated")
        assertSame(loaded.erosion, opened.erosion, "erosion was regenerated")
        assertSame(loaded.sea, opened.sea, "sea level was regenerated")
        assertSame(loaded.ocean, opened.ocean, "ocean was regenerated")
        assertSame(loaded.climate, opened.climate, "climate was regenerated")
        assertSame(loaded.rivers, opened.rivers, "rivers were regenerated")
        assertSame(loaded.nations, opened.nations, "realms were regenerated")
        assertSame(loaded.cultures, opened.cultures, "peoples were regenerated")
        assertSame(loaded.landmarks, opened.landmarks, "landmarks were regenerated")
        assertEquals(fingerprint(generated), fingerprint(opened))
    }

    @Test
    fun `a partial world reuses what it has and regenerates climate downstream`() {
        // A `PartialWorld` with a stage `null` - here, climate - is not a world the engine
        // refuses: the same guard chain that forces a recompute of a changed stage forces a
        // recompute of a missing one, cascading to every stage built from it. No save hands the
        // engine one any more - `WorldCodecTest` in `:cartography` pins that a save missing a
        // section is refused - so this pins the engine's side on its own.
        val generated = WorldGenerationEngine.generateBlocking(base)
        val loaded = rebuiltAsIfLoaded(generated)
        val partial = LoadedWorld(
            config = loaded.config,
            terrain = loaded.terrain,
            plates = loaded.plates,
            erosion = loaded.erosion,
            sea = loaded.sea,
            ocean = loaded.ocean,
            climate = null,
            rivers = loaded.rivers,
            nations = loaded.nations,
            cultures = loaded.cultures,
            landmarks = loaded.landmarks,
            labels = loaded.labels
        )

        val opened = WorldGenerationEngine.generateBlocking(base, previous = partial)

        assertSame(partial.terrain, opened.terrain, "terrain was regenerated")
        assertSame(partial.plates, opened.plates, "plates were regenerated")
        assertSame(partial.erosion, opened.erosion, "erosion was regenerated")
        assertSame(partial.sea, opened.sea, "sea level was regenerated")
        assertSame(partial.ocean, opened.ocean, "ocean was regenerated")
        // Rivers, nations, cultures and landmarks all had real (if stale) data in `partial`, so a
        // bug that reused them anyway would still pass a null check. Only identity catches it.
        assertNotSame(partial.rivers, opened.rivers, "rivers should regenerate along with climate")
        assertNotSame(partial.nations, opened.nations, "realms should regenerate along with climate")
        assertNotSame(partial.cultures, opened.cultures, "peoples should regenerate along with climate")
        assertNotSame(partial.landmarks, opened.landmarks, "landmarks should regenerate along with climate")
        assertEquals(fingerprint(generated), fingerprint(opened))
    }

    @Test
    fun `an entirely absent previous still generates every stage`() {
        // The degenerate case of a partial world: no stage at all. Every stage has to fall through
        // to generating afresh cleanly rather than throw when each of `previous`'s stages is null.
        val empty = LoadedWorld(config = base)
        assertNull(empty.terrain)
        val fresh = fingerprint(WorldGenerationEngine.generateBlocking(base))
        val fromEmpty = fingerprint(WorldGenerationEngine.generateBlocking(base, previous = empty))
        assertEquals(fresh, fromEmpty)
    }

    /** Every stage result rebuilt around copied arrays, which is what a decoder hands back. */
    private fun rebuiltAsIfLoaded(world: WorldMap): WorldMap {
        fun field(source: FloatField) = FloatField(source.width, source.height, source.data.copyOf())
        return WorldMap(
            config = world.config,
            terrain = TerrainResult(
                normals = NormalField(
                    field(world.terrain.normals.gradientX),
                    field(world.terrain.normals.gradientY)
                ),
                height = field(world.terrain.height)
            ),
            plates = PlateResult(
                plates = world.plates.plates.toList(),
                plateId = world.plates.plateId.copyOf(),
                boundaryDistance = field(world.plates.boundaryDistance),
                nearestBoundaryClass = world.plates.nearestBoundaryClass.copyOf(),
                height = field(world.plates.height),
                continentalShare = field(world.plates.continentalShare),
                seafloorAgeMyr = field(world.plates.seafloorAgeMyr),
                upliftRateMmPerYear = field(world.plates.upliftRateMmPerYear),
                crustAgeMyr = field(world.plates.crustAgeMyr),
                crustThicknessKm = field(world.plates.crustThicknessKm),
                orogenicExcessKm = field(world.plates.orogenicExcessKm),
                orogenyKind = world.plates.orogenyKind.copyOf(),
                riftAgeMyr = field(world.plates.riftAgeMyr),
                rockErodibility = field(world.plates.rockErodibility),
                windowTectonicKm = field(world.plates.windowTectonicKm),
                windowWearKm = field(world.plates.windowWearKm),
                windowOnsetMyrAgo = field(world.plates.windowOnsetMyrAgo),
                exposureWindowMyr = world.plates.exposureWindowMyr
            ),
            erosion = ErosionResult(height = field(world.erosion.height)),
            sea = SeaLevelResult(
                shorelineHeight = world.sea.shorelineHeight,
                isLand = world.sea.isLand.copyOf(),
                relativeElevation = field(world.sea.relativeElevation),
                landCellCount = world.sea.landCellCount
            ),
            ocean = OceanResult(
                velocityX = field(world.ocean.velocityX),
                velocityY = field(world.ocean.velocityY),
                temperature = field(world.ocean.temperature),
                anomaly = field(world.ocean.anomaly)
            ),
            climate = ClimateResult(
                temperature = field(world.climate.temperature),
                summerTemperature = field(world.climate.summerTemperature),
                winterTemperature = field(world.climate.winterTemperature),
                julyTemperature = field(world.climate.julyTemperature),
                januaryTemperature = field(world.climate.januaryTemperature),
                precipitation = field(world.climate.precipitation),
                julyHalfPrecipitation = field(world.climate.julyHalfPrecipitation),
                januaryHalfPrecipitation = field(world.climate.januaryHalfPrecipitation),
                precipitationMm = field(world.climate.precipitationMm),
                windDirection = world.climate.windDirection.copyOf(),
                windMeridional = field(world.climate.windMeridional),
                julyHalfSeaIce = world.climate.julyHalfSeaIce.copyOf(),
                januaryHalfSeaIce = world.climate.januaryHalfSeaIce.copyOf(),
                biome = world.climate.biome.copyOf(),
                vegetationDensity = field(world.climate.vegetationDensity),
                permafrost = world.climate.permafrost.copyOf(),
                potentialEvapotranspirationMm = field(world.climate.potentialEvapotranspirationMm),
                openWaterEvaporationMm = field(world.climate.openWaterEvaporationMm),
                windEastwardMps = field(world.climate.windEastwardMps),
                windSouthwardMps = field(world.climate.windSouthwardMps)
            ),
            rivers = RiverResult(
                filledElevation = field(world.rivers.filledElevation),
                flowAccumulation = field(world.rivers.flowAccumulation),
                flowTarget = world.rivers.flowTarget.copyOf(),
                rivers = world.rivers.rivers.toList(),
                lakes = LakeResult(
                    world.rivers.lakes.lakeId.copyOf(),
                    world.rivers.lakes.lakes.toList(),
                    world.rivers.lakes.playa.copyOf(),
                    world.rivers.lakes.cellsAcross
                )
            ),
            nations = NationResult(
                nationId = world.nations.nationId.copyOf(),
                nations = world.nations.nations.toList(),
                habitability = field(world.nations.habitability)
            ),
            cultures = CultureResult(
                cultureId = world.cultures.cultureId.copyOf(),
                cultures = world.cultures.cultures.toList()
            ),
            landmarks = LandmarkResult(world.landmarks.landmarks.toList()),
            labels = world.labels.toList()
        )
    }

    @Test
    fun `reuse makes a late setting change much cheaper`() {
        // At [SharedWorlds.COARSE_ROWS]: erosion is most of a generation's time at any grid the
        // program makes, so what reuse saves is a share of the generation, and a quarter of the
        // cells of 512 rows times it as well as they did. Not at [REUSE_ROWS], where a whole
        // generation is a second or two and the timing would be mostly the machine's.
        val config = WorldGenConfig.forRows(99L, SharedWorlds.COARSE_ROWS)
        val previous = WorldGenerationEngine.generateBlocking(config)
        val toggled = config.copy(
            nations = config.nations.copy(wilderness = WildernessMode.LEAVE_WILDERNESS)
        )

        fun time(block: () -> Unit): Long {
            val started = System.nanoTime()
            block()
            return (System.nanoTime() - started) / 1_000_000
        }

        // Once each first, so neither route pays for class loading or a cold JIT.
        WorldGenerationEngine.generateBlocking(toggled)
        WorldGenerationEngine.generateBlocking(toggled, previous = previous)

        val fresh = time { WorldGenerationEngine.generateBlocking(toggled) }
        val reused = time { WorldGenerationEngine.generateBlocking(toggled, previous = previous) }

        println("REUSE COST wilderness toggle: fresh ${fresh}ms, reused ${reused}ms")
        // Deliberately loose. The real figure is far better than this, but a timing assertion that
        // sits near the true ratio fails on a busy machine and teaches everyone to ignore it.
        assertTrue(
            reused * 2 < fresh,
            "reuse saved little: fresh ${fresh}ms against reused ${reused}ms"
        )
    }

    /** Every branch of [world] but its settings, which differ between any two variants. */
    private fun worldBranches(world: WorldMap): Map<String, Long> =
        ReachableState.digestsByBranch(world).filterKeys { !it.startsWith("config") }

    /**
     * Every field reachable from the world, digested branch by branch, so a disagreement says which
     * stage's field went stale instead of merely that something did.
     *
     * By reflection ([ReachableState]) rather than a list written here. The list this replaced
     * checksummed one or two fields a stage and left the cultures out entirely, and every field it
     * did not name was a field a stale stage could hide in: the `lakes` case once passed while
     * reusing a stale river stage because the lakes were not in it. A field added to any stage is
     * in this the day it is added.
     */
    private fun fingerprint(world: WorldMap): String =
        ReachableState.digestsByBranch(world).entries.joinToString("\n         ") { (branch, digest) ->
            "$branch=%016x".format(digest)
        }

    private companion object {
        /** The stages an ocean setting has never moved, by the first part of their branches' names. */
        val STAGES_BEFORE_THE_OCEAN = setOf("terrain", "plates", "erosion", "sea")

        /**
         * The rows the equality and identity cases are built at: 128, a world 256 by 128 of cells
         * 46.9 km across. Whether two routes agree, and whether a stage is reused, hold or fail on
         * any grid, and every setting the equality case moves still moves this world, which the
         * case asserts; seed 7 carries the lakes, rivers, realms and landmarks it checks for.
         * About eighty generations, so a sixteenth of the cells of 512 rows is most of its cost.
         */
        const val REUSE_ROWS = 128
    }
}
