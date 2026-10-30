package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.ErosionTectonics
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.Isostasy
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.TerrainStage
import com.cartogenesis.worldgen.pipeline.erodeBlocking
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The solid earth floats and it bends, and both show on the map.
 *
 * S2's guards. Each clause is measured against a stated figure of Earth's and each is shown to
 * fail against the world without the mechanism it is about — which for most of them is
 * `IsostasyConfig.enabled` off, the generator as it stood before this chunk: one level for every
 * crust and a shoreline that was a percentile through a field renormalised to its own extremes.
 *
 * What each clause is for:
 *
 *  - the two crusts float at Earth's two levels, so the hypsometry has two modes and a trough
 *    between them where the continental slope is;
 *  - the ocean-coverage slider still means the share of the world under water, now by choosing how
 *    much of the world is continental crust rather than by choosing where to cut a histogram, and
 *    the cut is the check;
 *  - relief in a belt that is being pushed up while it is being cut down settles where Whipple and
 *    Tucker say it does, going as uplift over erodibility;
 *  - the plate bends under what the water moves, so a range rebounds as it is stripped and the
 *    ground in front of it sinks under the sediment;
 *  - and ice holds its bed down.
 *
 * See docs/DESIGN_LEDGER.md, S2, and [Isostasy].
 */
class IsostasyTest : BorrowsSharedWorlds() {

    // ------------------------------------------------------------------ the columns

    /**
     * Airy's equation against the two figures it is solved from, and against the one it predicts.
     *
     * Arithmetic rather than a world, so it is exact and instant. What it holds is that the
     * constants in `IsostasyConfig` are the ones the section says they are: a standard continental
     * column floats at Earth's mean land elevation, a column of new sea floor floats at Parsons
     * and Sclater's ridge depth and one of the oldest floor at their flattened asymptote, and what
     * separates the two from a *cold* oceanic column is a thermal buoyancy inside the band their
     * subsidence curve allows.
     */
    @Test
    fun `the two crusts float where Earth's do`() {
        val isostasy = WorldGenConfig().isostasy
        val columns = Isostasy.Columns(isostasy)

        val referenceAge = EARTH_MEAN_FLOOR_AGE_MYR
        println(
            ("ISOSTASY columns continental %.0f m, a ridge %.0f m, %.0f-Myr floor %.0f m, the" +
                " oldest floor %.0f m, a cold oceanic column %.0f m; thermal buoyancy %.0f m at" +
                " the ridge and %.0f m on the oldest floor").format(
                columns.altitudeMetres(1f, 0f),
                columns.altitudeMetres(0f, 0f),
                referenceAge,
                columns.altitudeMetres(0f, referenceAge),
                columns.altitudeMetres(0f, isostasy.oldestSeafloorAgeMyr),
                columns.coldOceanicFloorMetres,
                columns.oceanicThermalBuoyancyMetres(0f),
                columns.oceanicThermalBuoyancyMetres(isostasy.oldestSeafloorAgeMyr)
            )
        )
        assertEquals(
            "a standard continental column does not float at Earth's mean land elevation",
            isostasy.continentalFreeboardMetres.toDouble(),
            columns.altitudeMetres(1f, 0f).toDouble(), 1.0
        )
        assertEquals(
            "new sea floor does not float at Parsons & Sclater's ridge depth",
            -isostasy.seafloorRidgeDepthMetres.toDouble(),
            columns.altitudeMetres(0f, 0f).toDouble(), 1.0
        )
        // Parsons & Sclater's own curve: 350 m per root of a million years below the flattening
        // age, their exponential above it, and an asymptote at 6,400 m.
        assertEquals(
            "20-Myr floor does not lie where Parsons & Sclater's root puts it",
            -(isostasy.seafloorRidgeDepthMetres +
                isostasy.seafloorSubsidenceMetresPerRootMyr * sqrt(20f)).toDouble(),
            columns.altitudeMetres(0f, 20f).toDouble(), 1.0
        )
        // The crust's thickness, which is the same equation spent on thickness rather than on
        // density: a kilometre of continental crust is worth `(mantle - crust) / mantle` of itself
        // in freeboard, so Christensen and Mooney's shield-to-extended-crust swing lifts a craton
        // this far above a stretched margin's crust.
        val perKilometre = (isostasy.mantleDensity - isostasy.continentalCrustDensity) /
            isostasy.mantleDensity * 1_000f
        // Measured upward from the standard column, so both columns stand in air: since H1 the
        // standard column floats at 374 m, and a column 6 km thinner stands under water, where the
        // water's own load adds to the swing and the arithmetic is no longer the crust's alone.
        val tiltMetres =
            columns.altitudeMetres(1f, 0f, SHIELD_TO_EXTENDED_SWING_KM) - columns.altitudeMetres(1f, 0f, 0f)
        println(
            "ISOSTASY craton profile %.0f m per km of crust, %.0f m of tilt across %.1f km"
                .format(perKilometre, tiltMetres, SHIELD_TO_EXTENDED_SWING_KM)
        )
        // Five metres of slack on seventeen hundred, because the two sides are not the same
        // arithmetic in the same precision: the left is one product and the right is a difference
        // of two column masses that each carry the datum, a number near a hundred million.
        assertEquals(
            "the cratonic profile is not Airy's own arithmetic on its thickness swing",
            (SHIELD_TO_EXTENDED_SWING_KM * perKilometre).toDouble(),
            tiltMetres.toDouble(), 5.0
        )
        assertEquals(
            "a column with no extra crust is not the standard continental column",
            columns.altitudeMetres(1f, 0f).toDouble(),
            columns.altitudeMetres(1f, 0f, 0f).toDouble(), 1e-6
        )

        val oldestFloor = columns.altitudeMetres(0f, isostasy.oldestSeafloorAgeMyr)
        assertTrue(
            "the oldest floor does not approach Parsons & Sclater's asymptote: " +
                "%.0f m".format(oldestFloor),
            oldestFloor in -6_400f..-5_500f
        )
        // A model whose thermal buoyancy fell outside this band would be saying the ocean is deep
        // for some reason other than the age of its crust: Parsons & Sclater put a ridge some
        // 3,900 m above the cold asymptote and the oldest floor a few hundred metres above it.
        val ridgeBuoyancy = columns.oceanicThermalBuoyancyMetres(0f)
        val oldBuoyancy = columns.oceanicThermalBuoyancyMetres(isostasy.oldestSeafloorAgeMyr)
        assertTrue(
            "the buoyancy of new sea floor is %.0f m, outside the 2,000-4,000 m Parsons &".format(
                ridgeBuoyancy
            ) + " Sclater's subsidence curve allows",
            ridgeBuoyancy in 2_000f..4_000f
        )
        assertTrue(
            "the oldest floor keeps %.0f m of buoyancy, which is not the cold column Parsons &"
                .format(oldBuoyancy) + " Sclater's asymptote describes",
            oldBuoyancy in -600f..600f
        )
        // A margin is a mixture, so its level has to be between the two and to move one way only.
        var previous = columns.altitudeMetres(0f, referenceAge)
        for (step in 1..20) {
            val here = columns.altitudeMetres(step / 20f, referenceAge)
            assertTrue("the margin's level is not monotone in the crust it is made of", here > previous)
            previous = here
        }
        // And the floor sinks with age: monotonically along the root branch; beyond it, on Crosby
        // and McKenzie's old branch, their oscillation's slope (250 m a radian of 30 Myr, 8.3 m/Myr)
        // outruns the branch's own 5.26 m/Myr from the join at 73 Myr to 102, and the floor there
        // rises by some 60 m, as their curve does. So beyond the root the floor may stand above the
        // deepest younger floor only within the oscillation's amplitude, and the oldest floor lies
        // below the join. Before TH1-3 the old branch was Parsons and Sclater's, which only sinks.
        var deepest = columns.altitudeMetres(0f, 0f)
        var younger = deepest
        var joinAltitude = Float.NaN
        for (age in 1..isostasy.oldestSeafloorAgeMyr.toInt()) {
            val here = columns.altitudeMetres(0f, age.toFloat())
            val rootDepth = isostasy.seafloorRidgeDepthMetres +
                isostasy.seafloorSubsidenceMetresPerRootMyr * sqrt(age.toFloat())
            val onRoot = abs(columns.seafloorDepthMetres(age.toFloat()) + rootDepth) < 0.5f
            if (onRoot) {
                assertTrue(
                    "sea floor of $age Myr on the root branch does not lie below floor of one million years younger",
                    here <= younger + 1f
                )
            } else {
                if (joinAltitude.isNaN()) joinAltitude = younger
                assertTrue(
                    "sea floor of $age Myr stands %.0f m above the deepest younger floor, more than the oscillation's %.0f m"
                        .format(here - deepest, isostasy.seafloorOscillationMetres),
                    here <= deepest + isostasy.seafloorOscillationMetres
                )
            }
            deepest = minOf(deepest, here)
            younger = here
        }
        assertTrue(
            "the oldest floor does not lie below the join of the root and the old branch",
            !joinAltitude.isNaN() && younger < joinAltitude
        )
    }

    /**
     * A margin stretched by beta sinks as McKenzie's does: first by what its thinner crust takes
     * away less what the heat welling up under it gives back, then the rest of the way as the heat
     * leaves it, `E0 (beta / pi) sin(pi / beta)` under water with `E0` 8 / pi^2 of Parsons and
     * Sclater's 3,900 m (*Some remarks on the development of sedimentary basins*, EPSL 40, 1978):
     * 2,012 m for a beta of two, gone to 1/e of itself in the plate's 62.8 Myr; and a margin cooled
     * for good stands where its crust alone puts it. The control is crust never stretched, which
     * carries no heat of its own; before TH1-1b every margin stood as if cooled for good, which put
     * a margin rifted ten million years ago as deep as one rifted two hundred.
     */
    @Test
    fun `a stretched margin carries McKenzie's heat and loses it as he says`() {
        val isostasy = WorldGenConfig().isostasy
        val columns = Isostasy.Columns(isostasy)
        val beta = 2f
        val thicknessKm = isostasy.continentalCrustThicknessKm / beta
        val extraKm = thicknessKm - isostasy.continentalCrustThicknessKm
        fun standsAt(ageMyr: Float) = columns.altitudeMetres(1f, 0f, extraKm, columns.stretchedThermalBuoyancyMetres(thicknessKm, ageMyr))
        val cooled = columns.altitudeMetres(1f, 0f, extraKm, 0f)
        val young = standsAt(0f)
        val tau = isostasy.plateThermalTimeMyr
        val plateSubsidence = isostasy.plateCoolingSubsidenceMetres
        val mckenzie = 8.0 / (PI * PI) * plateSubsidence * beta / PI * sin(PI / beta)
        println(
            "ISOSTASY stretched by %.1f: %.0f m new, %.0f m at %.1f Myr, %.0f m cooled; McKenzie's thermal subsidence %.0f m"
                .format(beta, young, standsAt(tau), tau, cooled, mckenzie)
        )
        assertTrue("a margin stretched by two stands above the water when new, so the test is not under water", young < 0f)
        assertEquals("a new margin does not stand McKenzie's thermal subsidence above a cooled one", mckenzie, (young - cooled).toDouble(), 0.01 * mckenzie)
        assertEquals("the heat is not gone to 1/e in the plate's thermal time", mckenzie / kotlin.math.E, (standsAt(tau) - cooled).toDouble(), 0.01 * mckenzie)
        assertEquals("crust never stretched carries heat", 0f, columns.stretchedThermalBuoyancyMetres(isostasy.continentalCrustThicknessKm, -1f), 0f)
        assertEquals("crust at the standard thickness carries heat", 0f, columns.stretchedThermalBuoyancyMetres(isostasy.continentalCrustThicknessKm, 0f), 0f)
    }

    // ------------------------------------------------------------------ the flexure

    /**
     * The flexure against its own two limits: a load much broader than the plate's flexural
     * parameter sinks until it floats, and one much narrower than it barely moves.
     *
     * Those are the two ends of `w(k) = L(k) / (dRho g + D k^4)`, and between them is everything the
     * filter is for. The broad limit is Airy's answer, `w = q / (dRho g)`, which for a kilometre of
     * rock at 2,835 kg/m3 against a mantle at 3,300 is 860 m; the narrow limit is nothing at all.
     * Also held: the bend carries no mean over the ground, because the load's mean over the ground
     * comes out before the plate bends and the datum is [Isostasy.Columns]' business, not the
     * plate's; what is left bends with its volume kept, to [BEND_MEAN_SHARE_OF_LOAD] of the load's
     * own Airy volume.
     */
    @Test
    fun `the flexure sinks a broad load and holds a narrow one up`() {
        val config = WorldGenConfig(seed = 1L, width = 256, height = 256)
        val flexure = Isostasy.Flexure(config)
        val isostasy = config.isostasy
        val alphaKm = flexure.flexuralParameterMetres / 1_000.0
        println(
            "ISOSTASY flexure rigidity %.3e N m, flexural parameter %.0f km, %.1f cells at %d"
                .format(flexure.rigidity, alphaKm, alphaKm / config.cellWidthKm, config.width)
        )
        // Watts (2001) puts a continent's flexural parameter between about 50 and 200 km for the
        // 20-40 km of elastic thickness it carries; outside that the plate is not a continent's.
        assertTrue(
            "a flexural parameter of ${"%.0f".format(alphaKm)} km is not a continent's",
            alphaKm in 50.0..200.0
        )

        val loadMetres = 1_000f
        val restoringPerMetre = (isostasy.mantleDensity - isostasy.deflectionFillDensity).toDouble() * isostasy.gravity
        val airy = loadMetres * isostasy.continentalCrustDensity /
            (isostasy.mantleDensity - isostasy.deflectionFillDensity)

        fun deflectionUnder(halfWidthCells: Int): Float {
            val load = FloatArray(config.width * config.height)
            for (row in 0 until config.height) {
                for (column in 0 until config.width) {
                    val insideAcross = abs(column - config.width / 2) <= halfWidthCells
                    val insideDown = abs(row - config.height / 2) <= halfWidthCells
                    if (insideAcross && insideDown) {
                        load[row * config.width + column] = Isostasy.loadPascals(
                            loadMetres, isostasy.continentalCrustDensity, isostasy.gravity
                        )
                    }
                }
            }
            val frame = GroundFrame.of(config)
            var airyVolume = 0.0
            for (cell in load.indices) airyVolume += frame.cosLatitude[frame.rowOf(cell)] * load[cell] / restoringPerMetre
            flexure.deflectionMetres(load, load)
            var bendVolume = 0.0
            for (cell in load.indices) bendVolume += frame.cosLatitude[frame.rowOf(cell)] * load[cell]
            assertTrue(
                "the bend carries a mean over the ground, %.2e of the load's Airy volume, so the filter is moving the world's datum"
                    .format(Locale.ROOT, abs(bendVolume) / airyVolume),
                abs(bendVolume) <= BEND_MEAN_SHARE_OF_LOAD * airyVolume
            )
            return load[config.height / 2 * config.width + config.width / 2]
        }

        // Thirty-three cells at 256 by 256 are 5,170 km across and 2,580 km down at the equator,
        // seventy-six flexural parameters by thirty-eight, and under three percent of the planet's
        // ground, so the mean that comes out before the plate bends is a small part of the load. One
        // cell is 157 km by 78, two flexural parameters by one.
        val broad = deflectionUnder(16)
        val narrow = deflectionUnder(0)
        println(
            ("ISOSTASY flexure a %.0f m load bends the plate %.0f m under a slab 5,170 km by 2,580 and" +
                " %.0f m under one cell, 157 km by 78; Airy's answer is %.0f m").format(
                loadMetres, broad, narrow, airy
            )
        )
        assertEquals(
            "a load scores of flexural parameters across does not reach Airy's answer",
            airy.toDouble(), broad.toDouble(), airy * 0.05
        )
        assertTrue(
            "a load a flexural parameter or two across bends the plate ${"%.0f".format(narrow)} m," +
                " which is not the ${"%.0f".format(airy)} m of Airy's answer held back by a plate" +
                " with strength in it",
            narrow < airy * 0.5
        )
    }

    /**
     * A load on one pole does not bend the other one.
     *
     * The world is a cylinder: x wraps and y does not. An FFT is periodic on both axes, so the
     * flexure solved on the map's own grid treats the top row and the bottom row as neighbours,
     * and each pole's ice then holds the other pole's ground down. [Isostasy.Flexure] bends each
     * pole on a cap of its own and the latitudes between on bands that reach neither pole, so no
     * transform's period joins the two.
     *
     * A stripe of a kilometre of crustal rock is laid along row 0 and the bend is read on the row
     * below it, on the far pole, and in the middle of the map. All three are read against the
     * middle, because the filter carries no zero-frequency term and so leaves the whole map sharing
     * one uniform offset; what this clause is about is the part of the bend that depends on where
     * the load was put.
     *
     * On the ground a stripe along row 0 is a disc of rock half a row in radius round the pole,
     * 39 km at 512 rows, and the row beside it reads 102 m. The flat sheet the plate was bent on
     * until TH1-3e took the stripe for a line of rock 40,000 km long and read 296 m there.
     */
    @Test
    fun `a load on one pole does not bend the other`() {
        val config = WorldGenConfig.forRows(1L, 512)
        val flexure = Isostasy.Flexure(config)
        val isostasy = config.isostasy
        val alphaKm = flexure.flexuralParameterMetres / 1_000.0

        val load = FloatArray(config.width * config.height)
        for (column in 0 until config.width) {
            load[column] = Isostasy.loadPascals(
                POLAR_STRIPE_METRES, isostasy.continentalCrustDensity, isostasy.gravity
            )
        }
        val deflection = FloatArray(load.size)
        flexure.deflectionMetres(load, deflection)

        val middleOfMap = deflection[config.height / 2 * config.width].toDouble()
        val nextToTheLoad =
            deflection[config.width].toDouble() - middleOfMap
        val farPole = deflection[(config.height - 1) * config.width].toDouble() - middleOfMap
        val share = abs(farPole) / abs(nextToTheLoad)
        val poleToPoleKm = (config.height - 1) * config.cellHeightKm
        println(
            ("ISOSTASY poles a %.0f m stripe on row 0 bends row 1 by %.2f m and row %d by %.3e m," +
                " a share of %.3e; the two are %.0f km apart, %.0f flexural parameters of %.0f km")
                .format(
                    POLAR_STRIPE_METRES, nextToTheLoad, config.height - 1, farPole, share,
                    poleToPoleKm, poleToPoleKm / alphaKm, alphaKm
                )
        )
        assertTrue(
            "the row below the load barely moved (${"%.2f".format(nextToTheLoad)} m), so there is" +
                " nothing for the far pole to be measured against",
            abs(nextToTheLoad) > MIN_STRIPE_DEFLECTION_METRES
        )
        assertTrue(
            "a stripe on row 0 bends the far pole by ${"%.3e".format(farPole)} m against the" +
                " ${"%.2f".format(nextToTheLoad)} m it bends the row beside it — a share of" +
                " ${"%.3e".format(share)}, over the bar of $FAR_POLE_SHARE_OF_NEAR_ROW: the" +
                " transform is still periodic in y and the two poles are neighbours",
            share < FAR_POLE_SHARE_OF_NEAR_ROW
        )
    }

    // ------------------------------------------------------------------ the ocean as a consequence

    /**
     * The planet's water stands near the datum the continents float at.
     *
     * Two readings, and the gap between them is the measurement. The plate stage draws Earth's
     * share of continental crust whatever the water (`TectonicsConfig.continentalCrustShareOfSurface`),
     * and the isostatic datum, zero meters, which is `WorldScale.shorelineFieldLevel` of the height
     * field, is where a standard continental column stands at the declared freeboard. The sea
     * stands where the planet's water fills the basins (`SeaLevelStage.levelHolding`), a statement
     * about how much water there is and how much room the ocean floor gives it, which isostasy
     * cannot supply. How far the water stands from the datum is what this measures, in meters.
     * Until TH1-3 the water setting was the ocean's share and the crust was drawn for it, so the
     * same residual measured that conversion; the crust no longer depends on the water.
     *
     * The control is a world drawn nearly all continent, whose water has nowhere to go but over it.
     */
    @Test
    fun `the planet's water stands near the datum the continents float at`() {
        val worst = ArrayList<Pair<Long, Double>>()
        SEEDS.forEach { seed ->
            val world = worldAt(seed)
            val residual = shorelineResidualMetres(world)
            val isostatic = isostaticLandShare(world)
            worst.add(seed to residual)
            println(
                ("ISOSTASY coverage seed %-6d crust puts %.3f of the world above the datum, the" +
                    " water leaves %.3f dry, the sea stands %+.0f m from it").format(
                    seed, isostatic, 1f - SeaLevelStage.oceanShareOfSurface(world.sea), residual
                )
            )
        }
        val furthest = worst.maxByOrNull { abs(it.second) }!!
        // Recorded at TH1-1 and measured again at TH1-1b; armed again at TH1-2c, whose crust drawn
        // for the slider's share landed the cut inside the bar (docs/DESIGN_LEDGER.md, TH1-2c).
        // Recorded again at TH1-3: with Earth's water poured on Earth's share of crust the sea stands
        // 147 to 599 m under the datum on these seeds, furthest on seed 7 (its land 0.299 of the
        // surface against the 0.283 the crust puts above the datum, so the shore there runs over
        // flat ground). Whether the declared freeboard or the basins' room is what is off is open
        // (docs/TODO.md).
        KnownFailures.expect(
            "TH1-3: the planet's water stands hundreds of meters under the datum",
            "seed 7: -432 m"
        ) {
            if (abs(furthest.second) > SHORELINE_RESIDUAL_BAR_METRES) {
                throw RecordedViolation(
                    "seed ${furthest.first}: the sea stands ${"%.0f".format(furthest.second)} m" +
                        " from the level isostasy puts the shoreline at, outside the stated" +
                        " $SHORELINE_RESIDUAL_BAR_METRES m: the water does not fill the basins to" +
                        " where the continents' freeboard puts the shore",
                    String.format(java.util.Locale.ROOT, "seed %d: %.0f m", furthest.first, furthest.second)
                )
            }
        }

        // The control: the aim told to draw 0.97 of the world as continental crust. Nothing else
        // changes, the same seeds, plates, erosion and grid, so what it isolates is the room the
        // ocean floor gives the water: with none, the water climbs far over the datum.
        val control = SEEDS.map { seed ->
            val base = WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS)
            shorelineResidualMetres(
                SharedWorlds.world(
                    base.copy(
                        tectonics = base.tectonics.copy(
                            continentalCrustShareOfSurface = (1.0 - EARTH_OCEAN_SHARE.toDouble()) / (1.0 - CONTROL_SUBMERGED_SHARE.toDouble())
                        )
                    )
                )
            )
        }
        println(
            "ISOSTASY coverage control at $CONTROL_SUBMERGED_SHARE submerged: " +
                control.joinToString(", ") { "%+.0f m".format(it) }
        )
        assertTrue(
            "the control passes, so the room the ocean floor gives the water is not what" +
                " sets where the sea stands against the datum",
            control.any { abs(it) > SHORELINE_RESIDUAL_BAR_METRES }
        )
    }

    /**
     * The hypsometry has two modes with a trough between them, and does not without isostasy.
     *
     * `EarthLikenessTest` asserts the same two clauses on every standard seed; this is where they
     * are shown to bite, against the world S2 replaced. The figures either way are printed.
     */
    @Test
    fun `the hypsometry is bimodal, and is one mode without the two crusts`() {
        val deepSea = ArrayList<String>()
        SEEDS.take(3).forEach { seed ->
            val world = worldAt(seed)
            val flat = SharedWorlds.world(
                WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS).let { it.copy(isostasy = it.isostasy.copy(enabled = false)) }
            )
            listOf("isostatic" to world, "control" to flat).forEach { (label, measured) ->
                val hypsometry = EarthLikeness.hypsometryOf(measured)
                println(
                    ("ISOSTASY hypsometry seed %-6d %-9s land mode %s, sea mode %s, trough %s of" +
                        " the smaller mode").format(
                        seed, label,
                        hypsometry.landModeMetres?.let { "%.0f m".format(it) } ?: "none",
                        hypsometry.seaModeMetres?.let { "%.0f m".format(it) } ?: "none",
                        hypsometry.troughShareOfSmallerMode?.let { "%.3f".format(it) } ?: "none"
                    )
                )
            }
            val here = EarthLikeness.hypsometryOf(world)
            val there = EarthLikeness.hypsometryOf(flat)
            assertTrue(
                "seed $seed: " + (EarthLikeness.bimodalityComplaint("$seed", here) ?: ""),
                EarthLikeness.bimodalityComplaint("$seed", here) == null
            )
            EarthLikeness.seaModeComplaint("$seed", here)?.let { deepSea += it }
            assertTrue(
                "seed $seed: the curve is still two modes with a trough with isostasy switched" +
                    " off, so neither clause is measuring the two crusts",
                EarthLikeness.bimodalityComplaint("$seed", there) != null ||
                    EarthLikeness.seaModeComplaint("$seed", there) != null
            )
        }
        // Recorded at TH1-1: on the history's seed 1234, whose floor is the oldest of the three (a mean
        // of 60 Myr), the sea's mode stands at -5,325 m, the depth the floor's cooling gives 60 Myr
        // floor (-5,169 m in `the two crusts float where Earth's do`), as `EarthLikenessTest` records
        // (docs/DESIGN_LEDGER.md, TH1-1; docs/TODO.md).
        // Armed at TH1-1b, whose worlds pass it (docs/DESIGN_LEDGER.md, TH1-1b).
        run {
            if (deepSea.isNotEmpty()) throw RecordedViolation(deepSea.joinToString("; "), deepSea.joinToString("; ") { it.substringBefore(":") })
        }
    }

    // ------------------------------------------------------------------ uplift against erosion

    /**
     * Steady-state relief in a belt goes as uplift over erodibility, which is Whipple and Tucker's
     * result and the reason the two have to run together.
     *
     * `E = K A^m S^n` balanced against an uplift `U` gives `S = (U / (K A^m))^(1/n)`, so a channel's
     * whole relief scales as `(U / K)^(1/n)` — with this model's `n` of 1, in proportion. Measured
     * on a synthetic belt: a strip of ground pushed up at a fixed rate across a flat world, run
     * long enough for the rivers to catch it, its relief read at four uplift rates and four
     * erodibilities.
     *
     * Both sweeps are run because either alone can be passed by accident. Relief that is simply
     * uplift piling up untouched also goes as `U` to the first power, and would pass the first
     * sweep while telling us nothing; what it cannot do is *fall* when the rock is made softer,
     * which is what the second sweep asks. So the erodibility exponent is the guard and the uplift
     * exponent is its corroboration, and the share of the uplift the rivers have taken away by the
     * end is printed beside them.
     */
    @Test
    fun `steady-state relief goes as uplift over erodibility`() {
        val upliftRates = listOf(0.01875f, 0.0375f, 0.075f, 0.15f)
        val erodibilities = listOf(0.5e-6f, 1e-6f, 2e-6f, 4e-6f)

        // Recorded on H1's ground under the coupled climate, the first deep run of this class since
        // the atmosphere was coupled to the erosion's climate feed: the atmosphere's grid on the
        // synthetic belt's 200 km world has one row, and the grid refuses fewer than two
        // (docs/DESIGN_LEDGER.md, M1; docs/TODO.md).
        val belts = try {
            upliftRates.map { rate -> syntheticBelt(rate, 1e-6f) } to
                erodibilities.map { erodibility -> syntheticBelt(0.0375f, erodibility) }
        } catch (noGrid: IllegalArgumentException) {
            KnownFailures.expect("M1: the coupled atmosphere has no grid for a world 200 km across", "a spherical grid needs two rows and two columns, got 1 by 2") {
                throw RecordedViolation("the synthetic belt's world cannot be generated: ${noGrid.message}", noGrid.message ?: "")
            }
            return
        } catch (noCells: IllegalStateException) {
            // Recorded at TH1-1, and failing the same way on main before it: on the 200 km world the
            // Hadley cells close at no heating latitude, and `HadleyCirculation.heldWhereTheyClose`
            // finds none (docs/DESIGN_LEDGER.md, TH1-1; docs/TODO.md).
            KnownFailures.expect("TH1-1: on main and here the synthetic belt's 200 km world has no Hadley cells that close", "Required value was null.") {
                throw RecordedViolation("the synthetic belt's world cannot be generated: ${noCells.message}", noCells.message ?: "")
            }
            return
        }
        val (byUplift, byErodibility) = belts

        upliftRates.zip(byUplift).forEach { (rate, belt) ->
            println(
                "ISOSTASY steady state U=%.4f mm/yr K=1.0e-6: relief %.0f m of %.0f m uplifted (%.2f removed)"
                    .format(rate, belt.reliefMetres, belt.upliftedMetres, belt.removedShare)
            )
        }
        erodibilities.zip(byErodibility).forEach { (erodibility, belt) ->
            println(
                "ISOSTASY steady state U=0.0375 mm/yr K=%.1e: relief %.0f m of %.0f m uplifted (%.2f removed)"
                    .format(erodibility, belt.reliefMetres, belt.upliftedMetres, belt.removedShare)
            )
        }

        val upliftExponent = EarthLikeness.fitLine(
            upliftRates.map { ln(it.toDouble()) },
            byUplift.map { ln(it.reliefMetres) }
        ).slope
        val erodibilityExponent = EarthLikeness.fitLine(
            erodibilities.map { ln(it.toDouble()) },
            byErodibility.map { ln(it.reliefMetres) }
        ).slope
        println(
            "ISOSTASY steady state relief goes as U^%.2f and as K^%.2f, against Whipple & Tucker's"
                .format(upliftExponent, erodibilityExponent) + " 1/n = 1.00 and -1/n = -1.00"
        )

        assertTrue(
            "the belts never reached a state the rivers were working on: the least eroded of them" +
                " kept ${"%.2f".format(1.0 - byUplift.minOf { it.removedShare })} of everything" +
                " pushed into it, so the sweeps below measure uplift piling up and not a balance",
            byUplift.all { it.removedShare > 0.3 } && byErodibility.all { it.removedShare > 0.3 }
        )
        assertTrue(
            "relief goes as K^${"%.2f".format(erodibilityExponent)} where Whipple & Tucker's" +
                " steady state with n = 1 makes it K^-1: outside -1 +/-" +
                " $STREAM_POWER_EXPONENT_TOLERANCE, the belts are not balancing uplift against" +
                " erosion at all",
            abs(erodibilityExponent + 1.0) <= STREAM_POWER_EXPONENT_TOLERANCE
        )
        assertTrue(
            "relief goes as U^${"%.2f".format(upliftExponent)}, outside 1 +/-" +
                " $STREAM_POWER_EXPONENT_TOLERANCE",
            abs(upliftExponent - 1.0) <= STREAM_POWER_EXPONENT_TOLERANCE
        )
    }

    /** What one synthetic belt came out at. */
    private class Belt(
        val reliefMetres: Double,
        val upliftedMetres: Double,
        /** Of everything pushed up, the share the rivers and the hillslopes took away again. */
        val removedShare: Double
    )

    /**
     * A strip of ground pushed up at [upliftMmPerYear] across an otherwise flat world, run until
     * the rivers have caught it, and the relief it settles at.
     *
     * Deliberately not a generated world. What Whipple and Tucker's relation is about is one belt
     * with one uplift rate and one erodibility, and a map's belts have neither: their profiles vary
     * along strike, their catchments differ by an order of magnitude, and their crust pairs push at
     * four different rates. So this is the experiment rather than the world — a flat plain at the
     * waterline with a band raised through it — and the world's own belts are what the render is
     * for.
     *
     * Flexure off and deposition off, because neither is in the relation being tested: the
     * stream-power law is detachment-limited and says nothing about a plate with strength.
     */
    private fun syntheticBelt(upliftMmPerYear: Float, erodibilityPerYear: Float): Belt {
        val rounds = BELT_ROUNDS
        val base = WorldGenConfig(seed = 4242L, width = 128, height = 128)
        val config = base.copy(
            // A small world and a short round, because the relation being tested is about one
            // channel and this map's own are the wrong size for it. Steady-state relief is
            // `(U / K) / sqrt(A)` along a channel, and on a 12,000 km world a mid-belt catchment
            // is 10^12 m², so the relief a millimetre a year would hold up is a few centimetres.
            // Two hundred kilometres across puts the catchments where a real orogen's are and the
            // relief in hundreds of metres.
            //
            // Twenty thousand years and sixteen hundred rounds, 32 million years. The round was
            // sized while an explicit update capped each round's bite at half the drop and had to
            // stay inside that cap for the law to be what was read (docs/DESIGN_LEDGER.md, Fix 2
            // and Fix 3). The implicit update has no cap and its steady state is the law's at any
            // round, so the length now matters only for how finely the approach to balance is
            // resolved, and the run keeps the years it was given.
            scale = base.scale.copy(worldWidthKm = 200.0, yearsPerHydraulicRound = BELT_ROUND_YEARS),
            isostasy = base.isostasy.copy(flexure = false),
            erosion = base.erosion.copy(
                hydraulicRounds = rounds,
                bedrockErodibilityPerYear = erodibilityPerYear,
                deposition = false,
                // Neither belongs in the relation. The stream-power law is detachment-limited and
                // says nothing about a hillslope failing at an angle, and the outlet notch is a
                // second rate with a multiplier of its own.
                criticalFallMetresPerKm = 100_000f,
                debrisTravelKm = 0.0,
                outletIncision = false
            ),
            sea = base.sea.copy(lowstandMetres = 0f)
        )
        val cellsAcross = config.width
        val cellsDown = config.height
        val scale = config.scale

        // The plain: the terrain noise alone, a couple of hundred metres of it, half of it under
        // water once the percentile cuts. Nothing tectonic, so the only relief that appears is the
        // relief the band's own uplift and the rivers make between them.
        val noise = TerrainStage.generate(config).height
        val ground = FloatField(cellsAcross, cellsDown)
        for (cell in ground.data.indices) {
            ground.data[cell] = scale.fieldAtAltitude((noise.data[cell] - 0.5f) * PLAIN_RELIEF_METRES)
        }

        // The belt: a band a quarter of the map deep, pushed up at one rate over its whole width.
        val uplift = FloatField(cellsAcross, cellsDown)
        val beltFirstRow = cellsDown * 3 / 8
        val beltLastRow = cellsDown * 5 / 8
        for (row in beltFirstRow until beltLastRow) {
            for (column in 0 until cellsAcross) uplift.data[row * cellsAcross + column] = upliftMmPerYear
        }

        val eroded = erodeBlocking(config, ground, tectonics = ErosionTectonics(uplift), provisionalOceanShare = HALF_UNDER_WATER)
        val upliftedMetres =
            upliftMmPerYear.toDouble() * scale.yearsPerHydraulicRound * rounds / 1_000.0

        var beltSum = 0.0
        var beltCells = 0
        var plainSum = 0.0
        var plainCells = 0
        for (row in 0 until cellsDown) {
            val inBelt = row in beltFirstRow until beltLastRow
            for (column in 0 until cellsAcross) {
                val altitude = scale.altitudeAtField(eroded.height.data[row * cellsAcross + column])
                if (inBelt) {
                    beltSum += altitude
                    beltCells++
                } else {
                    plainSum += altitude
                    plainCells++
                }
            }
        }
        val relief = beltSum / beltCells - plainSum / plainCells
        return Belt(relief, upliftedMetres, 1.0 - relief / upliftedMetres)
    }

    // ------------------------------------------------------------------ the loads

    /**
     * The plate bends under what the water moves: a range that is being stripped rebounds, and the
     * ground in front of it goes down under the sediment.
     *
     * One pair of worlds, the same seed with the flexure on and off, read as the altitude
     * difference between them binned by distance from the nearest continental collision. Over the
     * belt itself the difference is positive — the range has lost mass and the plate has answered —
     * and out in the foreland it is negative, which is a foreland basin: DeCelles and Giles' (1996)
     * flexural moat, filled by the orogen's own debris.
     *
     * Earth's are deeper than this, and the reason is worth stating rather than glossing. The
     * Ganges basin holds 5 km of sediment over 300 km and the Alpine molasse 4 km over 100, but
     * those are *thrust* loads: an orogen emplaces its own crust on the undeformed plate beside it,
     * and the plate bends under the weight. This model's orogens do not do that. A belt's height
     * arrives already compensated — the stamp is the surface a thickened column supports, and the
     * uplift the rounds add is more of the same thickening — so the only load the plate ever feels
     * is what the water moves, and the moat that makes is the debris the range sheds rather than
     * the range itself. Measured on seed 42 the belt comes up by 233 to 791 m over its own width
     * and the ground beyond 32 cells goes down by 12 to 71, which is a real basin and a shallow
     * one. Giving the orogen a thrust load of its own means building a belt out of crustal
     * thickness rather than out of a stamped profile, and it is in `TODO.md`.
     */
    /**
     * The uplift rate against the erosion it is racing, which is where the rate came from.
     *
     * England and Molnar (*Surface uplift, uplift of rocks, and exhumation of rocks*, Geology 18,
     * 1990) exist to insist that rock uplift, surface uplift and exhumation are three quantities:
     * rock uplift is surface uplift plus exhumation. The Himalaya's rock rises five millimetres a
     * year and its surface gains about half of one, because the rest comes off as sediment. A model
     * can only copy the *surface* figure; the rock rate it needs is that plus whatever its own
     * rivers and hillslopes remove, which is a property of this grid and this erodibility and has
     * to be measured.
     *
     * So this runs the standard worlds with every uplift rate at zero and the flexure off, and
     * measures what the rounds take off the present belts: the mean lowering of the ground over the
     * collisional and Andean belts' land, over the twelve rounds' years. With the flexure off that
     * lowering is the net denudation and nothing else; with it on, the plate's rebound under the
     * unloading would hide part of it, and the rebound is the third quantity, the flexural response,
     * which the rounds apply to the uplift the setting feeds them and which this derivation keeps
     * out. The rate held is Earth's surface uplift plus that denudation, run rather than remembered.
     */
    @Test
    fun `the collision rate is Earth's surface uplift plus this model's own denudation`() {
        // At [SharedWorlds.DETAIL_ROWS]: the setting this holds was derived from the denudation
        // the rounds make on this grid's cells, and a channel's slope, and so its cut, is steeper
        // on a finer grid, so the rate is re-derived rather than read on another grid.
        val rates = SEEDS.map { seed ->
            val base = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            val still = base.copy(
                tectonics = base.tectonics.copy(
                    collisionUpliftMmPerYear = 0f,
                    andeanUpliftMmPerYear = 0f,
                    islandArcUpliftMmPerYear = 0f,
                    riftShoulderUpliftMmPerYear = 0f
                ),
                isostasy = base.isostasy.copy(flexure = false)
            )
            val world = SharedWorlds.world(still)
            val rate = beltDenudationMmPerYear(world)
            println("ISOSTASY denudation seed %d: %.3f mm/yr off an active belt, uplift off"
                .format(seed, rate))
            rate
        }
        val denudation = rates.average()
        val tectonics = WorldGenConfig().tectonics
        val implied = EARTH_COLLISION_SURFACE_UPLIFT_MM_PER_YEAR + denudation
        println(
            ("ISOSTASY denudation pooled %.3f mm/yr; Earth's collision surface uplift %.2f, so the" +
                " rock uplift is %.2f mm/yr against the %.2f the setting carries").format(
                denudation, EARTH_COLLISION_SURFACE_UPLIFT_MM_PER_YEAR, implied,
                tectonics.collisionUpliftMmPerYear
            )
        )
        // Armed again at Fix 3b, whose implicit incision lets the law and not the cap set the
        // denudation this is derived from (docs/DESIGN_LEDGER.md, Fix 3 and Fix 3b). Recorded on
        // H1's ground under the coupled climate, whose rain takes more off the belts: the setting is
        // the generator's to re-derive, not this merge's (docs/DESIGN_LEDGER.md, M1; docs/TODO.md).
        // Moved at TH1-3, the rounds grading to the sea the planet's water holds: 1.045 implied.
        // Moved at TH1-3e, the belts' lowering weighed by their ground: 1.003 implied (the base
        // tree reads 1.023 the same way; docs/DESIGN_LEDGER.md, TH1-3e3).
        KnownFailures.expect("M1: the collision rate trails this model's denudation under the coupled climate", "1.003 implied") {
            if (abs(implied - tectonics.collisionUpliftMmPerYear) > UPLIFT_RATE_TOLERANCE_MM_PER_YEAR) {
                throw RecordedViolation(
                    "the collision uplift rate is not Earth's surface uplift plus what this model's own rivers take off a " +
                        "belt: %.3f implied against the %.3f the setting carries".format(implied, tectonics.collisionUpliftMmPerYear),
                    "%.3f implied".format(implied)
                )
            }
        }
        // And the ratios between the four are England & Molnar's, unchanged by the scale above.
        assertEquals(
            "the Andean rate is not England & Molnar's 2-in-5 of the collision rate",
            0.4, tectonics.andeanUpliftMmPerYear / tectonics.collisionUpliftMmPerYear.toDouble(),
            0.02
        )
    }

    /**
     * Metres of rock the rounds took off the present belts, as a rate over the time they stand for:
     * the mean lowering over the belts' ground, each cell weighed by its area on the sphere. A belt
     * is measured on the ground (`PlateStage.boundaryDistance`), so near a pole it spans 1 / cos
     * latitude as many cells as the same belt at the equator, and counted cell by cell a belt across
     * a pole outweighs the rest with slivers of ground (docs/DESIGN_LEDGER.md, TH1-3e3).
     */
    private fun beltDenudationMmPerYear(world: WorldMap): Double {
        val scale = world.config.scale
        val frame = GroundFrame.of(world.config)
        val falloff = world.config.cellsFor(world.config.tectonics.boundaryFalloffKm)
        var sum = 0.0
        var ground = 0.0
        for (cell in world.sea.isLand.indices) {
            if (!world.sea.isLand[cell]) continue
            if (world.plates.boundaryDistance.data[cell] > falloff) continue
            val pairClass = world.plates.nearestBoundaryClass[cell]
            if (pairClass != BoundaryClass.COLLISION_PLATEAU.ordinal &&
                pairClass != BoundaryClass.ANDEAN_MARGIN.ordinal
            ) continue
            val area = frame.cosLatitude[frame.rowOf(cell)]
            sum += area * (
                scale.altitudeAtField(world.plates.height.data[cell]) -
                    scale.altitudeAtField(world.erosion.height.data[cell])
                ).toDouble()
            ground += area
        }
        if (ground == 0.0) return 0.0
        val years = scale.yearsPerHydraulicRound * world.config.erosion.hydraulicRounds
        return (sum / ground) * METRES_TO_MILLIMETRES / years
    }

    @Test
    fun `a stripped range rebounds and its foreland sinks`() {
        val seed = 42L
        val world = worldAt(seed)
        val without = SharedWorlds.world(
            world.config.copy(isostasy = world.config.isostasy.copy(flexure = false))
        )
        val scale = world.config.scale
        val cellCount = world.config.width * world.config.height
        val distance = world.plates.boundaryDistance.data
        val boundaryClass = world.plates.nearestBoundaryClass

        // Each bin's mean over its ground, each cell weighed by its area on the sphere: the distance
        // is the ground's, so a band round a collision near a pole crosses 1 / cos latitude as many
        // cells as one at the equator, and counted cell by cell the slivers of a belt across a pole
        // set the profile (docs/DESIGN_LEDGER.md, TH1-3e3).
        val frame = GroundFrame.of(world.config)
        val binsPerCellWidth = world.config.cellWidthKm / FLEXURE_BIN_KM
        val bins = DoubleArray(FLEXURE_BINS)
        val groundOfBin = DoubleArray(FLEXURE_BINS)
        val counts = IntArray(FLEXURE_BINS)
        for (cell in 0 until cellCount) {
            if (boundaryClass[cell] != BoundaryClass.COLLISION_PLATEAU.ordinal) continue
            val bin = (distance[cell] * binsPerCellWidth).toInt()
            if (bin >= FLEXURE_BINS) continue
            val area = frame.cosLatitude[frame.rowOf(cell)]
            bins[bin] += area * (
                scale.altitudeAtField(world.erosion.height.data[cell]) -
                    scale.altitudeAtField(without.erosion.height.data[cell])
                ).toDouble()
            groundOfBin[bin] += area
            counts[bin]++
        }
        val profile = DoubleArray(FLEXURE_BINS) {
            if (counts[it] == 0) 0.0 else bins[it] / groundOfBin[it]
        }
        println(
            "ISOSTASY foreland seed $seed, metres the flexure moved the ground, by distance from" +
                " the collision: " + profile.mapIndexed { bin, metres ->
                "%.0f-%.0f km %+.0f".format(
                    bin * FLEXURE_BIN_KM, (bin + 1) * FLEXURE_BIN_KM, metres
                )
            }.joinToString(", ")
        )

        val overTheBelt = profile.take(2).average()
        // The moat is a *trough* in the profile and not a negative number in it, and the difference
        // is the whole continent. Erosion strips the land everywhere, so the plate under it rebounds
        // everywhere and the compensating downward bend is out under the ocean where the filter's
        // missing mean has to go; measured against the same world with the flexure off, every bin
        // in front of a belt can be positive and the ground still be bent. What a load does that no
        // uniform rise can is put a *local minimum* between the range it is under and the swell
        // beyond it, which is a moat and a forebulge. So that is what is measured: the lowest bin
        // clear of the belt, and the requirement that the ground comes back up past it.
        val forelandBins = FIRST_FORELAND_BIN..LAST_FORELAND_BIN
        val moatBin = forelandBins.filter { counts[it] > 0 }.minByOrNull { profile[it] }
            ?: FIRST_FORELAND_BIN
        val inTheForeland = profile[moatBin]
        val beyondTheMoat = (moatBin + 1..LAST_FORELAND_BIN)
            .filter { counts[it] > 0 }.maxOfOrNull { profile[it] } ?: inTheForeland
        println(
            ("ISOSTASY foreland seed %d: the belt stands %+.0f m higher, the moat is %.0f m below" +
                " it at %.0f-%.0f km from the suture, and the ground rises %.0f m" +
                " again beyond it").format(
                seed, overTheBelt, overTheBelt - inTheForeland, moatBin * FLEXURE_BIN_KM,
                (moatBin + 1) * FLEXURE_BIN_KM,
                beyondTheMoat - inTheForeland
            )
        )
        assertTrue(
            "the belt is ${"%.0f".format(overTheBelt)} m higher with the flexure on, not the" +
                " $MIN_REBOUND_METRES m a range that has lost this much rock should rebound by",
            overTheBelt >= MIN_REBOUND_METRES
        )
        assertTrue(
            "the moat in front of the belt lies ${"%.0f".format(overTheBelt - inTheForeland)} m" +
                " below the belt's own rebound, not the $MIN_FORELAND_METRES m a flexed plate" +
                " carries there",
            overTheBelt - inTheForeland >= MIN_FORELAND_METRES
        )
        // Failing since the boundary distance was measured on the ground, and kept running as a
        // known failure rather than widened. On the ground's ruler no ground the collision owns
        // lies further than 53 cell widths from it on seed 42 (13,205 cells in the first bin, 272
        // in the seventh, none in the eighth), and the profile falls through the last foreland
        // bin, so the moat is found at the edge of the window with nothing beyond it to rise.
        // Widening the window would be reading the far field [LAST_FORELAND_BIN] was set to keep
        // out; the plates' shape, queued as its own chunk, is where the collision's ground is decided.
        // Re-recorded at Q2 in kilometers, on square cells: the same bin, 1,125 to 1,313 km, 480 m.
        // And at 256 rows at Q2b, the same bin again: the belt rebounds 603 m there against 412 at
        // 512 rows, so its moat lies 721 m under it (docs/DESIGN_LEDGER.md, Q2b).
        // Re-recorded at L1. Armed again at H1, where seed 42's collision is another collision (more
        // of its plates are continents) and its moat lies at 750-938 km, 1,140 m under the belt,
        // with the ground rising 10 m beyond it (docs/DESIGN_LEDGER.md, H1).
        // Recorded at TH1-1: on the history's seed 42 the collision was another collision, its moat
        // at the window's last bin, with no ground beyond it to rise; armed at TH1-2, whose seed 42's
        // foreland rises beyond its moat (docs/DESIGN_LEDGER.md, TH1-2). Recorded again at TH1-2c: on
        // the history's seed 42 the collision is another collision once more, its moat at the window's
        // last bin, with no ground beyond it to rise (docs/DESIGN_LEDGER.md, TH1-2c; docs/TODO.md).
        val forebulge = String.format(
            java.util.Locale.ROOT, "moat at %.0f-%.0f km, %.0f m under the belt, rising %.0f m beyond it",
            moatBin * FLEXURE_BIN_KM, (moatBin + 1) * FLEXURE_BIN_KM,
            overTheBelt - inTheForeland, beyondTheMoat - inTheForeland
        )
        // Moved at TH1-3, the sea where the water fills the basins and the basins filled: the moat
        // 342 m under the belt. Moved at TH1-3e, each bin read over its ground: 422 m (the base
        // tree reads 434 m the same way; docs/DESIGN_LEDGER.md, TH1-3e3).
        KnownFailures.expect("TH1-2c: on the history's seed 42 the foreland's moat lies at the window's edge", "moat at 1125-1313 km, 422 m under the belt, rising 0 m beyond it") {
            if (beyondTheMoat - inTheForeland < MIN_FOREBULGE_METRES) {
                throw RecordedViolation(
                    "the ground beyond the moat does not come back up, so what was measured is a slope" +
                        " away from the belt and not a trough — and a trough with a rise beyond it is the" +
                        " one thing no uniform bend can make: " + forebulge,
                    forebulge
                )
            }
        }
    }

    /**
     * Ice holds its bed down, by Airy's share of its own volume.
     *
     * The same world with the ice load on and off. Ice at 917 kg/m3 floating on mantle at 3,300
     * displaces its own weight once the mantle has flowed, so a sheet standing `H` thick presses
     * its bed down by `iceDensity / mantleDensity` of `H` - 27.8% of it, about a third, and the
     * most directly observed number in this whole section: Greenland's bed lies below sea level
     * over most of its interior for exactly this reason, and Scandinavia is still coming back up
     * at a centimeter a year from a load that left ten thousand years ago.
     *
     * A plate spreads its load over a few flexural parameters, so what is exact is a volume and not
     * a cell. The plate's response `1 / (dRho g + D k^4)` is Airy's `1 / (dRho g)` at zero
     * frequency, so the bend's signed volume is Airy's share of the ice's; but its kernel in space
     * changes sign, a forebulge and oscillating tails round a positive core, so the identity holds
     * only for the signed volume over the whole sphere. The clause reads every cell, land and sea,
     * each through its own half of the ruler and weighed by its ground, since the stage sinks the
     * sea floor under grounded ice and under a moat as it sinks the land. The stage writes the
     * plate's whole answer, its moat and forebulge with it, and nothing past three pi flexural
     * parameters of the load, where it is the far field; so the world's volume is the sheet's and
     * its reach's.
     *
     * What the stage leaves out is bounded term by term, each bound read off something other than
     * the volume the clause measures, so their sum is a bar and not the result restated
     * ([IceBedBounds]): the tail past the reach by the kernel's envelope along the ice's margin, the
     * one-meter floor by the cells it drops at a meter each, the plate's own datum by its volume
     * measured on discs at every latitude (`FlexureOnTheSphereTest`), and the far field by how far
     * the ground past the reach strays from it.
     *
     * Per cell, a bound the kernel makes rigorous: no cell sinks by more than Airy's share of the
     * thickest ice within the bend's reach of it, times one and the share of the kernel's volume
     * that lies in its negative lobes, measured on a one-cell load ([negativeLobeShare]). And kept
     * as a check on the plumbing rather than on the physics, the deepest interior cell's sinking
     * against the stage's own bend of the world's own ice there: one, by construction.
     *
     * The thickness is `IceSheet`'s Vialov profile, read off the stage's own tally, and both worlds
     * carry the ice on the map, since the surface write is not an isostasy setting, so the
     * difference between them is the bed's and the bed's only.
     */
    @Test
    fun `ice holds its bed down by Airy's share of its own volume`() {
        val seed = 7L
        val world = worldAt(seed)
        val without = SharedWorlds.world(
            world.config.copy(isostasy = world.config.isostasy.copy(iceLoad = false))
        )
        val config = world.config
        val scale = config.scale
        // The profile, off the stage's own tally, run on the same ground the engine ran it on: the
        // sea with the sediment laid in it, since TH1-3. The mask is struck on the provisional
        // climate, which neither world's isostasy setting can reach, so one array describes both.
        val sea = SeaLevelStage.apply(world.erosion, world.plates, config)
        val balance =
            if (config.climate.snowBalance) {
                ClimateStage.provisionalSnowBalance(
                    config, sea, OceanStage.withoutCurrents(config, sea)
                )
            } else null
        var thickness = FloatArray(0)
        var onTheSheet = BooleanArray(0)
        var frozen = BooleanArray(0)
        runBlocking {
            GlaciationStage.apply(config, sea, balance, null) { mass ->
                thickness = mass.iceThicknessMetres
                onTheSheet = mass.onTheSheet
                frozen = mass.frozen
            }
        }
        val thickest = thickness.max()
        val airyRatio = config.isostasy.iceDensity / config.isostasy.mantleDensity
        val cellsAcross = world.width
        val cellsDown = world.height
        val frame = GroundFrame.of(config)
        val alphaKm = Isostasy.Flexure(config).flexuralParameterMetres / 1_000.0

        // The bend on every cell, in meters through the cell's own half of the ruler. The glaciation
        // stage leaves `isLand` as it found it, so one mask says which half for both worlds.
        val sinking = FloatArray(cellsAcross * cellsDown)
        var landDiffers = 0
        for (cell in sinking.indices) {
            if (world.sea.isLand[cell] != without.sea.isLand[cell]) landDiffers++
            val land = world.sea.isLand[cell]
            fun meters(relative: Float) = if (land) scale.metresAboveShoreline(relative) else scale.metresBelowShoreline(relative)
            sinking[cell] = meters(without.sea.relativeElevation.data[cell]) - meters(world.sea.relativeElevation.data[cell])
        }
        assertEquals("the ice's load moved the coast, so a cell's half of the ruler is not one in both worlds", 0, landDiffers)

        var sunk = 0.0
        var iceVolume = 0.0
        for (cell in sinking.indices) {
            val ground = frame.cosLatitude[frame.rowOf(cell)]
            sunk += ground * sinking[cell]
            iceVolume += ground * thickness[cell]
        }
        assertTrue("seed $seed carries no ice, so there is no load to weigh", iceVolume > 0.0)
        val realized = sunk / (airyRatio * iceVolume)
        val bounds = IceBedBounds.of(config, frozen, thickness)
        val written = runBlocking { GlaciationStage.iceLoadBendMeters(config, frozen, thickness, floor = true) }
        val whole = runBlocking { GlaciationStage.iceLoadBendMeters(config, frozen, thickness) }
        val ideal = airyRatio * onTheGround(frame, thickness)
        println(
            ("ISOSTASY ice seed %d: the bed sank %.4f of Airy's share of the ice's volume on the ground, every cell; the stage's bend" +
                " of it holds %.4f whole and %.4f as written; the bounds: the tail past %.1f flexural parameters %.5f, the floor %.5f (%.5f at a meter a cell)," +
                " the datum %.5f, the far field %.5f (%.3f m off it at worst, over %.3f of the ground), so %.4f to %.4f")
                .format(
                    Locale.ROOT, seed, realized, onTheGround(frame, whole) / ideal, onTheGround(frame, written) / ideal,
                    IceBedBounds.REACH_FLEXURAL_PARAMETERS, bounds.tail, bounds.floor, bounds.floorAtAMeter, bounds.datum, bounds.farField,
                    bounds.farFieldSpreadMeters, bounds.groundPastTheReach, 1 - bounds.allowed, 1 + bounds.allowed
                )
        )

        // The local bound, and the plumbing.
        val lobes = negativeLobeShare(config)
        var worstShare = 0.0
        var worstAt = -1
        for (cell in sinking.indices) {
            if (sinking[cell] <= 1f) continue
            val nearbyThickest = thickestWithin(frame, thickness, cell, IceBedBounds.REACH_FLEXURAL_PARAMETERS * alphaKm)
            if (nearbyThickest <= 0f) continue
            val share = sinking[cell] / (airyRatio * nearbyThickest * (1 + lobes))
            if (share > worstShare) { worstShare = share; worstAt = cell }
        }
        var deepestInterior = -1
        for (cell in sinking.indices) {
            if (!onTheSheet[cell] || thickness[cell] < thickest * INTERIOR_SHARE_OF_THICKEST) continue
            if (deepestInterior < 0 || sinking[cell] > sinking[deepestInterior]) deepestInterior = cell
        }
        println(
            ("ISOSTASY ice seed %d: per cell, the kernel's negative lobes hold %.4f of its volume; the cell nearest its bound" +
                " sinks %.3f of Airy's share of the thickest ice within %.1f flexural parameters, times %.4f (at %d, %d);" +
                " the deepest interior cell sinks %.0f m under %.0f m of ice, %.3f of its own column's Airy share and %.4f of" +
                " the stage's own bend there")
                .format(
                    Locale.ROOT, seed, lobes, worstShare, IceBedBounds.REACH_FLEXURAL_PARAMETERS, 1 + lobes,
                    worstAt % cellsAcross, worstAt / cellsAcross, sinking[deepestInterior], thickness[deepestInterior],
                    sinking[deepestInterior] / (airyRatio * thickness[deepestInterior]), sinking[deepestInterior] / written[deepestInterior]
                )
        )
        assertTrue(
            "the bed sank %.4f of Airy's share of the ice's volume, outside the %.4f to %.4f the stage's bounds leave".format(
                Locale.ROOT, realized, 1 - bounds.allowed, 1 + bounds.allowed
            ),
            abs(realized - 1) <= bounds.allowed
        )
        assertTrue(
            "a cell at (${worstAt % cellsAcross}, ${worstAt / cellsAcross}) sinks %.3f of the most the plate can press it,".format(Locale.ROOT, worstShare) +
                " Airy's share of the thickest ice within the bend's reach times one and the kernel's negative lobes",
            worstShare <= 1.0
        )
        assertEquals(
            "the bed's sinking at the deepest interior cell is not the stage's own bend of the world's ice there",
            1.0, sinking[deepestInterior] / written[deepestInterior].toDouble(), PLUMBING_TOLERANCE
        )

        // The edge of the load: ground off the sheet within [MOAT_REACH_FLEXURAL_PARAMETERS]
        // flexural parameters of it on the ground, which is where a load's basin lies.
        val fromTheSheetKm = FloatArray(cellsAcross * cellsDown) { if (onTheSheet[it]) 0f else JumpFloodDistance.INFINITE }
        JumpFloodDistance.run(frame, fromTheSheetKm, IntArray(cellsAcross * cellsDown) { if (onTheSheet[it]) it else -1 })
        val moatReachKm = MOAT_REACH_FLEXURAL_PARAMETERS * alphaKm
        var deepestMoat = 0.0
        for (cell in sinking.indices) {
            if (!world.sea.isLand[cell] || onTheSheet[cell] || fromTheSheetKm[cell] > moatReachKm) continue
            if (sinking[cell] > deepestMoat) deepestMoat = sinking[cell].toDouble()
        }
        println(
            "ISOSTASY ice seed %d: the moat deepest by %.0f m against the %.0f m the thickest ice floats out".format(
                Locale.ROOT, seed, deepestMoat, thickest * airyRatio
            )
        )
        // Recorded at K2 at 69 m of 433, and armed again at H1 at 62 m of 239: the moat is about as
        // deep as it was, and what moved is seed 7's thickest ice, 860 m against 1,558, so this
        // passes on a smaller sheet rather than a deeper moat (docs/DESIGN_LEDGER.md, K2 and H1).
        // Recorded at TH1-1: on the history's seed 7 the thickest ice is 5,065 m and floats out at
        // 1,408 m, and its moat is 226 m, under the fifth (docs/DESIGN_LEDGER.md, TH1-1; docs/TODO.md);
        // at TH1-1b 173 m of the 1,096 its thickest ice floats out at.
        // Armed at TH1-2, whose worlds pass it (docs/DESIGN_LEDGER.md, TH1-2).
        assertTrue(
            "the moat round the ice is ${"%.0f".format(deepestMoat)} m deep, which is not between" +
                " a fifth and the whole of the ${"%.0f".format(thickest * airyRatio)} m the" +
                " thickest ice on this world floats out at",
            deepestMoat in (thickest * airyRatio * MOAT_SHARE_OF_AIRY_FLOOR)..(thickest * airyRatio).toDouble()
        )
    }

    /**
     * The stage writes a sheet's whole bend, its moat and its forebulge, on a disc of ice the size
     * of Greenland's (docs/DESIGN_LEDGER.md, TH1-3e3).
     *
     * Against the plate's own answer to the disc, read here apart from the stage: the flexure's
     * bend referred to the mean of the ground past the bend's reach, with nothing faded and nothing
     * floored. The stage's written bend holds that whole bend's volume within what its one-meter
     * floor can drop, the dropped cells' own bends by magnitude, and a part in ten thousand for the
     * floats ([DISC_WRITTEN_VOLUME_SLACK]); and its forebulge, the upward
     * bend between [FOREBULGE_INNER_FLEXURAL_PARAMETERS] and [FOREBULGE_OUTER_FLEXURAL_PARAMETERS]
     * off the load, where a step edge lifts the ground highest at `3 pi / 4`, stands at least
     * [FOREBULGE_WRITTEN_SHARE] of the whole bend's there. A fade over three flexural parameters
     * from the margin cut both: a tenth of a percent of the volume on the ground, the moat's outer
     * part and the forebulge nearly cancelling, and two thirds of the forebulge.
     *
     * Printed beside them, the disc's profile against a step edge's: the moat's depth, where it
     * crosses zero, the forebulge's height and place, and the bend's outer extent.
     */
    @Test
    fun `the stage writes a disc's whole moat and forebulge`() {
        val config = WorldGenConfig.forRows(DISC_SEED, SharedWorlds.DETAIL_ROWS)
        val frame = GroundFrame.of(config)
        val (frozen, thickness) = budgetDisc(config)
        val alphaKm = Isostasy.Flexure(config).flexuralParameterMetres / 1_000.0
        val toLoadKm = groundDistanceToLoadKm(frame, thickness)
        val whole = wholeBendMeters(config, frozen, thickness, toLoadKm)
        val written = runBlocking { GlaciationStage.iceLoadBendMeters(config, frozen, thickness, floor = true) }
        val wholeVolume = onTheGround(frame, whole)
        val writtenVolume = onTheGround(frame, written)
        var droppedMagnitude = 0.0
        for (cell in whole.indices) if (abs(whole[cell]) < IceBedBounds.FLOOR_METERS) droppedMagnitude += frame.cosLatitude[frame.rowOf(cell)] * abs(whole[cell])
        val writtenTolerance = droppedMagnitude / wholeVolume + DISC_WRITTEN_VOLUME_SLACK
        var wholeUpward = 0.0
        var writtenUpward = 0.0
        for (cell in whole.indices) {
            val outKm = toLoadKm[cell]
            if (outKm < FOREBULGE_INNER_FLEXURAL_PARAMETERS * alphaKm || outKm > FOREBULGE_OUTER_FLEXURAL_PARAMETERS * alphaKm) continue
            wholeUpward = maxOf(wholeUpward, -whole[cell].toDouble())
            writtenUpward = maxOf(writtenUpward, -written[cell].toDouble())
        }
        val airyRatio = config.isostasy.iceDensity / config.isostasy.mantleDensity
        val ideal = airyRatio * onTheGround(frame, thickness)
        println(
            ("ISOSTASY disc %.0f km across at %.0f N, %.0f m thick, on %d rows: the plate's whole bend holds %.5f of Airy's volume," +
                " the stage's written %.5f, %.5f of the whole apart against the floor's %.5f; the forebulge rises %.1f m whole and %.1f m written, %.3f of it; %s")
                .format(
                    Locale.ROOT, BUDGET_DISC_KM, Math.toDegrees(BUDGET_DISC_LATITUDE), BUDGET_DISC_METERS, config.height,
                    wholeVolume / ideal, writtenVolume / ideal, abs(writtenVolume - wholeVolume) / wholeVolume, writtenTolerance,
                    wholeUpward, writtenUpward, writtenUpward / wholeUpward, profileAgainstTheStepEdge(frame, whole, frozen, toLoadKm, alphaKm)
                )
        )
        assertTrue(
            "the stage writes %.5f of the disc's whole bend, more than the %.5f its floor can drop off it".format(
                Locale.ROOT, writtenVolume / wholeVolume, writtenTolerance
            ),
            abs(writtenVolume - wholeVolume) / wholeVolume <= writtenTolerance
        )
        assertTrue(
            "the stage writes %.3f of the disc's forebulge, under %.2f".format(Locale.ROOT, writtenUpward / wholeUpward, FOREBULGE_WRITTEN_SHARE),
            writtenUpward >= FOREBULGE_WRITTEN_SHARE * wholeUpward
        )
    }

    /**
     * What the stage's bend of a sheet may leave out of its Airy volume, each term a share of that
     * volume and bounded by something other than the volume itself, so the four do not add up to
     * the result they bound.
     *
     * - [tail]: past [REACH_FLEXURAL_PARAMETERS] of the load the stage writes nothing. A half-plane
     *   load's bend outside its edge lies under `(w_Airy / 2) exp(-x / alpha)`, so what lies past
     *   `a` flexural parameters of a margin is at most `(w_Airy alpha / 2) exp(-a)` per unit length
     *   of it, `w_Airy` being Airy's share of the thickest ice within three flexural parameters of
     *   each margin cell and the margin's length each margin cell's ground diagonal, an upper bound
     *   by at most the square root of two for a staircase. A geometric figure, not the bend's.
     * - [floor]: what the one-meter floor drops within the reach is at most the dropped cells' own
     *   bends, each read off the stage's bend unfloored and counted by its magnitude over its ground,
     *   whatever its sign. Counted at the whole meter each, the floor's worst case ([floorAtAMeter],
     *   printed), the bound is wider than the loss a fade from the margin cut, so a bar of it could
     *   not see one (docs/DESIGN_LEDGER.md, TH1-3e3). Past the reach the bend is the far field's
     *   residue, whose sum over that ground the far field's subtraction makes nothing.
     * - [datum]: the plate's own volume, kept within [DATUM_SHARE] on discs at every latitude
     *   (`FlexureOnTheSphereTest`), its resamples and blends included.
     * - [farField]: the level subtracted is the mean of the ground past the reach, which strays from
     *   it by [farFieldSpreadMeters] at most; a level that far off moves every written cell by as
     *   much, so that over the ground the stage writes.
     *
     * The bar is their sum and [ALLOWED_SLACK], a part in a thousand for the floats.
     */
    private class IceBedBounds(
        val tail: Double,
        val floor: Double,
        val floorAtAMeter: Double,
        val datum: Double,
        val farField: Double,
        val farFieldSpreadMeters: Double,
        val groundPastTheReach: Double
    ) {
        val allowed: Double get() = tail + floor + datum + farField + ALLOWED_SLACK

        companion object {
            /** The stage's bend's reach, in flexural parameters: `GlaciationStage`'s three pi. */
            const val REACH_FLEXURAL_PARAMETERS = 3.0 * PI

            /** The flexure's volume on the ground, kept within 0.998 to 1.001 of the load's Airy volume on discs from the equator to 85 degrees. */
            const val DATUM_SHARE = 0.002

            /** The bar's slack for float rounding: a part in a thousand. */
            const val ALLOWED_SLACK = 1e-3

            /** The reach the margin's thickest ice is looked for in: three flexural parameters, the plate's own spread. */
            const val MARGIN_THICKEST_REACH_FLEXURAL_PARAMETERS = 3.0

            fun of(config: WorldGenConfig, frozen: BooleanArray, thickness: FloatArray): IceBedBounds {
                val frame = GroundFrame.of(config)
                val alphaKm = Isostasy.Flexure(config).flexuralParameterMetres / 1_000.0
                val reachKm = REACH_FLEXURAL_PARAMETERS * alphaKm
                val airyRatio = config.isostasy.iceDensity / config.isostasy.mantleDensity
                var airyVolume = 0.0
                for (cell in thickness.indices) airyVolume += cellKm2(frame, cell) * airyRatio * thickness[cell]

                val margin = IceSheet.marginCells(config, frozen)
                var tailVolume = 0.0
                for (cell in margin.indices) {
                    if (!margin[cell]) continue
                    val wAiry = airyRatio * thickestWithinFor(frame, thickness, cell, MARGIN_THICKEST_REACH_FLEXURAL_PARAMETERS * alphaKm)
                    if (wAiry <= 0.0) continue
                    val row = frame.rowOf(cell)
                    val diagonalKm = sqrt(frame.eastWestStepKm[row] * frame.eastWestStepKm[row] + frame.cellHeightKm * frame.cellHeightKm)
                    tailVolume += wAiry * alphaKm / 2 * kotlin.math.exp(-REACH_FLEXURAL_PARAMETERS) * diagonalKm
                }

                val unfloored = runBlocking { GlaciationStage.iceLoadBendMeters(config, frozen, thickness) }
                val toLoadKm = groundDistanceToLoadKm(frame, thickness)
                var flooredVolume = 0.0
                var flooredAtAMeter = 0.0
                var spread = 0.0
                var pastGround = 0.0
                var allGround = 0.0
                var writtenGroundKm2 = 0.0
                for (cell in unfloored.indices) {
                    val area = cellKm2(frame, cell)
                    allGround += area
                    val bend = abs(unfloored[cell].toDouble())
                    if (bend >= FLOOR_METERS) writtenGroundKm2 += area
                    if (toLoadKm[cell] > reachKm) {
                        pastGround += area
                        spread = maxOf(spread, bend)
                    } else if (bend < FLOOR_METERS) {
                        flooredVolume += bend * area
                        flooredAtAMeter += FLOOR_METERS * area
                    }
                }
                return IceBedBounds(
                    tail = tailVolume / airyVolume,
                    floor = flooredVolume / airyVolume,
                    floorAtAMeter = flooredAtAMeter / airyVolume,
                    datum = DATUM_SHARE,
                    farField = spread * writtenGroundKm2 / airyVolume,
                    farFieldSpreadMeters = spread,
                    groundPastTheReach = pastGround / allGround
                )
            }

            /** The stage's floor, a meter: `GlaciationStage`'s least bend it writes. */
            const val FLOOR_METERS = 1.0
        }
    }

    /**
     * The budget's disc, a Vialov dome [BUDGET_DISC_KM] across at [BUDGET_DISC_LATITUDE] and
     * [BUDGET_DISC_METERS] thick at its middle on [config]'s grid: its frozen mask and thickness.
     */
    private fun budgetDisc(config: WorldGenConfig): Pair<BooleanArray, FloatArray> {
        val frame = GroundFrame.of(config)
        val cells = config.width * config.height
        val frozen = BooleanArray(cells)
        val thickness = FloatArray(cells)
        val radiusKm = BUDGET_DISC_KM / 2
        val center = frame.cellAt(config.width / 3, ((PI / 2 - BUDGET_DISC_LATITUDE) / (PI / config.height)).toInt(), 0, 0)
        for (cell in 0 until cells) {
            val fromCenter = frame.distanceKm(cell, center)
            if (fromCenter >= radiusKm) continue
            frozen[cell] = true
            // Vialov's profile, `(1 - r^(4/3))^(3/8)` of the middle's thickness at `r` of the way out.
            thickness[cell] = (BUDGET_DISC_METERS * Math.pow(1.0 - Math.pow(fromCenter / radiusKm, 4.0 / 3.0), 3.0 / 8.0)).toFloat()
        }
        return frozen to thickness
    }

    /**
     * The plate's whole answer to the ice on [frozen], read apart from the stage: the flexure's bend
     * less the mean of the ground past [IceBedBounds.REACH_FLEXURAL_PARAMETERS] of the load, every
     * cell kept, nothing faded or floored.
     */
    private fun wholeBendMeters(config: WorldGenConfig, frozen: BooleanArray, thickness: FloatArray, toLoadKm: FloatArray): FloatArray {
        val frame = GroundFrame.of(config)
        val flexure = Isostasy.Flexure(config)
        val load = FloatArray(thickness.size) { if (frozen[it]) Isostasy.loadPascals(thickness[it], config.isostasy.iceDensity, config.isostasy.gravity) else 0f }
        val bent = FloatArray(load.size).also { flexure.deflectionMetres(load, it) }
        val reachKm = IceBedBounds.REACH_FLEXURAL_PARAMETERS * flexure.flexuralParameterMetres / 1_000.0
        var far = 0.0
        var farGround = 0.0
        for (cell in bent.indices) {
            if (toLoadKm[cell] <= reachKm) continue
            val ground = frame.cosLatitude[frame.rowOf(cell)]
            far += ground * bent[cell]
            farGround += ground
        }
        val level = (far / farGround).toFloat()
        return FloatArray(bent.size) { bent[it] - level }
    }

    /**
     * The disc's bend off the load against a step edge's, `(w_Airy / 2) exp(-x) cos x`: the moat's
     * depth beside the load, where the bend crosses zero (the step edge's `pi / 2`), the forebulge's
     * height and place (3.3% of Airy at `3 pi / 4`), and the farthest the bend stands a meter off
     * nothing, all by ground in rings a quarter of a flexural parameter wide.
     */
    private fun profileAgainstTheStepEdge(frame: GroundFrame, bend: FloatArray, frozen: BooleanArray, toLoadKm: FloatArray, alphaKm: Double): String {
        val rings = 40
        val sum = DoubleArray(rings)
        val ground = DoubleArray(rings)
        for (cell in bend.indices) {
            if (frozen[cell]) continue
            val ring = (toLoadKm[cell] / (alphaKm / 4)).toInt()
            if (ring >= rings) continue
            val weight = frame.cosLatitude[frame.rowOf(cell)]
            sum[ring] += weight * bend[cell]
            ground[ring] += weight
        }
        var zeroAt = Double.NaN
        var bulge = 0.0
        var bulgeAt = Double.NaN
        var lastMeterAt = Double.NaN
        for (ring in 0 until rings) {
            if (ground[ring] <= 0.0) continue
            val mean = sum[ring] / ground[ring]
            val at = (ring + 0.5) / 4
            if (zeroAt.isNaN() && mean < 0.0) zeroAt = at
            if (-mean > bulge) { bulge = -mean; bulgeAt = at }
            if (abs(mean) >= 1.0) lastMeterAt = at
        }
        val moat = if (ground[0] > 0.0) sum[0] / ground[0] else 0.0
        return "the moat %.1f m beside the load, crossing zero at %.2f flexural parameters (a step edge's 1.57), the forebulge %.1f m at %.2f (2.36), a meter off nothing to %.2f".format(
            Locale.ROOT, moat, zeroAt, bulge, bulgeAt, lastMeterAt
        )
    }

    /**
     * The share of the plate's kernel's volume in its negative lobes: a one-cell load at the
     * equator, its bend's negative part over its net, on the ground.
     */
    private fun negativeLobeShare(config: WorldGenConfig): Double {
        val frame = GroundFrame.of(config)
        val load = FloatArray(config.width * config.height)
        val center = frame.cellAt(config.width / 2, config.height / 2, 0, 0)
        load[center] = Isostasy.loadPascals(1_000f, config.isostasy.iceDensity, config.isostasy.gravity)
        val bent = FloatArray(load.size).also { Isostasy.Flexure(config).deflectionMetres(load, it) }
        val reachKm = GroundLoads.VOLUME_REACH * Isostasy.Flexure(config).flexuralParameterMetres / 1_000.0
        // The uniform level the plate's mean leaves the planet at, read far off the load.
        val far = bent[frame.cellAt(0, config.height / 2, 0, 0)].toDouble()
        var negative = 0.0
        var net = 0.0
        for (cell in bent.indices) {
            if (frame.distanceKm(cell, center) > reachKm) continue
            val ground = frame.cosLatitude[frame.rowOf(cell)]
            val here = bent[cell] - far
            net += ground * here
            if (here < 0) negative -= ground * here
        }
        return negative / net
    }

    /** The thickest ice within [reachKm] of [cell] on the ground. */
    private fun thickestWithin(frame: GroundFrame, thickness: FloatArray, cell: Int, reachKm: Double): Float =
        thickestWithinFor(frame, thickness, cell, reachKm).toFloat()

    /**
     * How far inside the ice every frozen cell stands, in cells, by a two-pass chamfer sweep from
     * the ice-free ground. The same distance the glaciation stage ramps the sheet's thickness over.
     */
    private fun insideTheIce(world: WorldMap, frozen: BooleanArray): FloatArray {
        val cellsAcross = world.width
        val cellsDown = world.height
        val far = (cellsAcross + cellsDown).toFloat()
        val inside = FloatArray(cellsAcross * cellsDown) { if (frozen[it]) far else 0f }
        val diagonal = 1.41421356f
        for (pass in 0..1) {
            val rows = if (pass == 0) 0 until cellsDown else cellsDown - 1 downTo 0
            for (row in rows) {
                val columns = if (pass == 0) 0 until cellsAcross else cellsAcross - 1 downTo 0
                for (column in columns) {
                    val cell = row * cellsAcross + column
                    if (!frozen[cell]) continue
                    var best = inside[cell]
                    for (rowStep in -1..1) {
                        val neighbourRow = row + rowStep
                        if (neighbourRow < 0 || neighbourRow >= cellsDown) continue
                        for (columnStep in -1..1) {
                            if (rowStep == 0 && columnStep == 0) continue
                            val neighbourColumn =
                                (column + columnStep + cellsAcross) % cellsAcross
                            val step = if (rowStep != 0 && columnStep != 0) diagonal else 1f
                            val reached = inside[neighbourRow * cellsAcross + neighbourColumn] + step
                            if (reached < best) best = reached
                        }
                    }
                    inside[cell] = best
                }
            }
        }
        return inside
    }

    /**
     * [seed] at [SharedWorlds.COARSE_ROWS]: where the sea-level cut lands, the hypsometry's two
     * modes, the plate's bend and the ice's load are shares of area and figures in meters and
     * kilometers on the ground, none of them the grid's detail.
     */
    private fun worldAt(seed: Long): WorldMap = SharedWorlds.world(
        WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS)
    )

    /** Where the sea-level cut landed, in metres above or below the isostatic datum. */
    private fun shorelineResidualMetres(world: WorldMap): Double =
        world.config.scale.altitudeAtField(world.sea.shorelineHeight).toDouble()

    /**
     * The share of the map the crust alone puts above zero metres, before any water is poured and
     * before any river has cut it: the plate stage's field, not the eroded one.
     */
    private fun isostaticLandShare(world: WorldMap): Double {
        val datum = world.config.scale.shorelineFieldLevel
        var above = 0.0
        var all = 0.0
        for (cell in world.plates.height.data.indices) {
            // By area on the sphere, as the slider's coverage is (`SeaLevelStage.percentileCut`).
            val weight = kotlin.math.cos(kotlin.math.PI / 2 - (cell / world.width + 0.5) / world.height * kotlin.math.PI)
            all += weight
            if (world.plates.height.data[cell] >= datum) above += weight
        }
        return above / all
    }

    private companion object {
        /**
         * Christensen and Mooney's swing from a shield's 41-45 km of crust to extended crust's
         * 30.5, about twelve kilometres: the thickness the cratonic profile spent before the
         * tectonic history made the crust's thickness its own (docs/DESIGN_LEDGER.md, TH1-1).
         */
        const val SHIELD_TO_EXTENDED_SWING_KM = 12f

        /**
         * Earth's floor's mean age, Myr: Bird 2003's 150 Myr of the whole surface's creation over
         * the ocean's share of it, read as a floor whose area falls linearly with age to the 180
         * Myr of the oldest, a third of that oldest: about 60.
         */
        const val EARTH_MEAN_FLOOR_AGE_MYR = 60f

        /** `GeographyAuditTest`'s standard seeds, plus the author's own world. */
        val SEEDS = listOf(7L, 42L, 1234L, 99L, 718106L)

        /**
         * How far the sea-level cut may land from the level isostasy puts the shoreline at, in
         * metres.
         *
         * A regression pin rather than a derivation: set above the residuals this generator
         * produces, which the case prints, and below the control's. Three hundred since H1, where
         * Earth's submerged share and the platform's own freeboard put the cut -169 to +133 m from
         * the datum on these seeds at 256 rows and the control +424 to +572; it was a thousand while
         * the cut stood hundreds of metres above the datum on every seed (docs/DESIGN_LEDGER.md,
         * H1). What is left of the residual is the coarseness of whole plates: the crust is drawn a
         * plate at a time, so it lands within half a plate of the share the slider asks for.
         */
        const val SHORELINE_RESIDUAL_BAR_METRES = 300.0

        /**
         * What the control tells the plate stage a continent drowns, against Earth's 29%.
         *
         * Seven tenths, which asks for `0.38 / 0.3` — the whole world — as continental crust. The
         * clause being shown to bite is the conversion from the ocean-coverage slider to a share of
         * crust, so the control is that conversion set wrong and nothing else.
         */
        const val CONTROL_SUBMERGED_SHARE = 0.7f

        /** The synthetic belt's plain is half under its provisional sea, as it was laid out. */
        const val HALF_UNDER_WATER = 0.5f


        /**
         * The surface uplift an active continental collision manages on Earth, in millimetres a
         * year.
         *
         * Half of one. England and Molnar (Geology 18, 1990) put the Himalaya's *rock* uplift near
         * five and its surface uplift near a half, the rest going out as sediment, and the Southern
         * Alps and Taiwan are the same story at higher rates. A model has to copy the surface
         * figure and add its own exhumation to get the rock figure, which is what the guard above
         * does.
         */
        const val EARTH_COLLISION_SURFACE_UPLIFT_MM_PER_YEAR = 0.5

        /**
         * How far the collision rate may sit from Earth's surface uplift plus the measured
         * denudation, in millimetres a year.
         *
         * Two hundredths: half the spread of the five worlds' own figures, which the case prints.
         * On the implicit incision they run 0.220 to 0.261 mm a year, four hundredths apart; half
         * that is tight enough that the constant cannot drift away from its derivation unnoticed
         * and loose enough that a seed's chaos cannot fail it. By the same rule it was sixteen
         * thousandths under the cap (0.059 to 0.091) and a twentieth on the clock before Fix 3.
         */
        const val UPLIFT_RATE_TOLERANCE_MM_PER_YEAR = 0.02


        /** Millimetres in a metre, for the denudation rate above. */
        const val METRES_TO_MILLIMETRES = 1_000.0

        /**
         * The synthetic belt's round, in years, and how many of them it runs: 32 million years in
         * all, long enough for the belt to reach its balance. The round was sized under the
         * explicit update's cap; see [syntheticBelt].
         */
        const val BELT_ROUND_YEARS = 20_000.0
        const val BELT_ROUNDS = 1_600

        /** How much relief the plain under a synthetic belt carries, peak to peak, in metres. */
        const val PLAIN_RELIEF_METRES = 100f

        /**
         * How far a measured stream-power exponent may sit from the one the law predicts.
         *
         * A quarter. The relation is exact only for a single channel at a single catchment area,
         * and what is measured here is the mean relief of a band of ground carrying a whole
         * drainage network whose catchments span three orders of magnitude, over the six hundred
         * rounds `syntheticBelt` runs rather than to convergence. A quarter admits that and still refuses everything the guard
         * is for: an exponent near zero, which is relief that does not answer the rock at all, and
         * an exponent near a half, which is a different `n`.
         */
        const val STREAM_POWER_EXPONENT_TOLERANCE = 0.25

        /** A kilometre of rock, the same load the two-limits clause above uses. */
        const val POLAR_STRIPE_METRES = 1_000f

        /**
         * The least the row beside the stripe may bend for the far pole's reading to mean anything,
         * in metres.
         *
         * Airy's answer for a kilometer of continental rock is 860 m, and a one-row stripe is a
         * disc round the pole a little over half a flexural parameter in radius at 512 rows, so the
         * plate holds most of it up; the row beside it reads 102 m (the clause's own KDoc). Ten
         * meters is well under that and well over nothing, and all this clause needs of it is that
         * the denominator is a real deflection.
         */
        const val MIN_STRIPE_DEFLECTION_METRES = 10.0

        /**
         * How much of the near row's bend the far pole may share.
         *
         * The physics says none at all. A line load on an elastic plate falls off as
         * `exp(-distance / flexuralParameter)`, the parameter is 67 km at Te 30 km, and the two
         * polar rows are 19,998 km apart — 296 parameters, so `exp(-296)` is about `1e-129` of the
         * near row. Nothing near that is representable beside a hundred-meter reading: a
         * float resolves it to about `6e-8` of itself, and the transform's own round trip leaves a
         * few parts in `1e-15`. So the bar is the arithmetic's floor rather than the physics' —
         * a millionth, about sixteen float steps beside the near row — and everything above it is
         * the wrap this clause exists to refuse, which on the unpadded transform is the whole bend.
         */
        const val FAR_POLE_SHARE_OF_NEAR_ROW = 1e-6

        /**
         * How wide a bin of the profile away from a collision suture is, in kilometers, and how many
         * bins: the 8 cell widths it was set as on the 512 by 512 grid, stated on the ground since
         * Q2 so a bin is the same ground on every grid.
         */
        const val FLEXURE_BIN_KM = 187.5
        const val FLEXURE_BINS = 10

        /**
         * The least the flexure must lift a stripped belt and sink its foreland, in metres.
         *
         * Both are floors rather than figures, and both are set well under what was measured so
         * that a chaotic pipeline's run-to-run wander cannot carry them: the pair of worlds this
         * compares differ in one setting, but a coastline that moves by one cell moves a realm, and
         * the two runs are not otherwise pinned to each other.
         */
        const val MIN_REBOUND_METRES = 20.0
        const val MIN_FORELAND_METRES = 20.0

        /**
         * The first bin clear of the belt itself, and the least the ground must rise again beyond
         * the moat for the trough to be a trough.
         *
         * The belt's own half-width is `boundaryFalloffKm`, 26 cells at 512, so three bins of eight
         * cells is the first ground that is foreland rather than range. The forebulge floor is a
         * tenth of the moat's, because a forebulge is a tenth of a moat: Turcotte and Schubert's
         * solution puts the peripheral swell at about four per cent of the deflection under the
         * load, and Earth's - the Deccan swell in front of the Himalaya, the Ozark dome in front of
         * the Ouachitas - is a few tens of metres against a moat of kilometres.
         */
        const val FIRST_FORELAND_BIN = 3

        /**
         * The last bin a load can still be felt in, so that the moat is looked for where a moat
         * can be and not in the far field.
         *
         * A load's basin and its peripheral swell lie within about three flexural parameters of it
         * (Turcotte & Schubert), which at Te 30 km is some 200 km, or nine cells at 512; the
         * sediment the belt sheds into the moat and the round of rivers that answers each bend
         * carry it further, and measured on seed 42 the profile peaks at 16-24 cells, troughs at
         * 32-48 and rises again by 56. Bin 6 is 48 cells, 1,100 km, five times the reach the
         * closed form gives and comfortably past where the answer is. Beyond it the numbers are
         * the far field of a filter whose mean has been removed — on seed 42 the ground reads
         * +0, -50 and +0 m across bins 7, 8 and 9 — and taking the minimum of *those* as the moat
         * finds a trough with nothing beyond it, which is how this clause failed at S2's fourth
         * pass without the flexure having changed at all.
         */
        const val LAST_FORELAND_BIN = 6
        const val MIN_FOREBULGE_METRES = 2.0

        /**
         * What the moat round an ice sheet may be, as a share of the Airy depression the thickest
         * ice on the world floats out at.
         *
         * The moat is a real bend and the whole of it reaches the surface, but it is measured at
         * the edge of the load rather than under the middle of it, where a plate holding the sheet
         * up from both sides carries part of the weight; a fifth is a floor under that with room
         * for how much ice a given seed happens to grow. The edge is ground off the sheet within
         * [MOAT_REACH_FLEXURAL_PARAMETERS] of it; until Audit III (its A-I10) the moat was the
         * deepest bend on any off-sheet land cell on the map, which is not the edge of anything.
         */
        const val MOAT_SHARE_OF_AIRY_FLOOR = 0.2

        /**
         * How far off a sheet its moat is looked for, in flexural parameters: three, which is where
         * a load's basin and its peripheral swell lie (Turcotte and Schubert), the same reach
         * [LAST_FORELAND_BIN] starts from.
         */
        const val MOAT_REACH_FLEXURAL_PARAMETERS = 3.0

        /** How thick, as a share of the thickest ice on the world, counts as a sheet's interior. */
        const val INTERIOR_SHARE_OF_THICKEST = 0.5f


        /**
         * How far the deepest interior cell's sinking may stand from the stage's own bend of the
         * world's ice there: a part in ten thousand, the two being one bend read back through the
         * field's two halves of the ruler, each a float.
         */
        const val PLUMBING_TOLERANCE = 1e-4

        /**
         * The ice bed's budget is measured on a Vialov dome this wide on the ground, this thick at
         * its middle and centered at this latitude: Greenland's sheet, about 1,500 km across its
         * middle and 3,000 m thick at its divide, at its 72 degrees north.
         */
        const val BUDGET_DISC_KM = 1_500.0
        const val BUDGET_DISC_METERS = 3_000.0
        val BUDGET_DISC_LATITUDE = 72.0 * PI / 180

        /** The settings the disc's grid borrows; only the settings are read, so any seed draws the same disc. */
        const val DISC_SEED = 7L

        /** The disc's written volume's slack past what the floor drops, for the floats: a part in ten thousand. */
        const val DISC_WRITTEN_VOLUME_SLACK = 1e-4

        /**
         * Where the forebulge is read, in flexural parameters off the load: from 1.5, past where a
         * step edge's bend crosses zero at `pi / 2`, to 3, past its peak at `3 pi / 4`.
         */
        const val FOREBULGE_INNER_FLEXURAL_PARAMETERS = 1.5
        const val FOREBULGE_OUTER_FLEXURAL_PARAMETERS = 3.0

        /**
         * How much of the plate's forebulge the stage must write: half. Written whole it is all of
         * it but where the floor drops the last meter; a fade over three flexural parameters from
         * the margin left a fifth.
         */
        const val FOREBULGE_WRITTEN_SHARE = 0.5

        /**
         * How far the bend's volume over the ground may stand from nothing, as a share of the
         * load's own Airy volume: the pieces' volume kept to a part in a hundred
         * (`FlexureOnTheSphereTest`'s volume clause).
         */
        const val BEND_MEAN_SHARE_OF_LOAD = 0.01
    }
}

/** The ground one cell covers, in square kilometers. */
private fun cellKm2(frame: GroundFrame, cell: Int): Double = frame.eastWestStepKm[frame.rowOf(cell)] * frame.cellHeightKm

/** [field] summed over the ground, each cell weighed by the cosine of its row's latitude. */
private fun onTheGround(frame: GroundFrame, field: FloatArray): Double {
    var sum = 0.0
    for (cell in field.indices) sum += frame.cosLatitude[frame.rowOf(cell)] * field[cell]
    return sum
}

/** How far each cell stands from the ice that weighs something, on the ground, in kilometers. */
private fun groundDistanceToLoadKm(frame: GroundFrame, thickness: FloatArray): FloatArray {
    val distance = FloatArray(thickness.size) { if (thickness[it] > 0f) 0f else JumpFloodDistance.INFINITE }
    JumpFloodDistance.run(frame, distance, IntArray(thickness.size) { if (thickness[it] > 0f) it else -1 })
    return distance
}

/** The thickest ice within [reachKm] of [cell] on the ground, the haversine compared against the reach's. */
private fun thickestWithinFor(frame: GroundFrame, thickness: FloatArray, cell: Int, reachKm: Double): Double {
    val row = frame.rowOf(cell)
    val column = frame.columnOf(cell)
    val rowsOut = kotlin.math.ceil(reachKm / frame.cellHeightKm).toInt()
    val half = sin(reachKm / (2 * frame.radiusKm))
    val reachHaversine = half * half
    var thickest = 0f
    for (rowStep in -rowsOut..rowsOut) {
        val landingRow = row + rowStep
        if (landingRow < 0 || landingRow >= frame.cellsDown) continue
        val columnsOut = kotlin.math.ceil(reachKm / frame.eastWestStepKm[landingRow]).toInt().coerceAtMost(frame.halfTurnColumns)
        for (columnStep in -columnsOut..columnsOut) {
            val other = frame.cellAt(column, row, columnStep, rowStep)
            if (other < 0 || thickness[other] <= thickest || frame.haversineBetween(cell, other) > reachHaversine) continue
            thickest = thickness[other]
        }
    }
    return thickest.toDouble()
}
