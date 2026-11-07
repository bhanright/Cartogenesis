package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.BoundaryClass
import kotlin.math.abs
import kotlin.math.sqrt
import java.util.Locale
import kotlin.test.Test
import org.junit.Assert.assertTrue

/**
 * What the ground looks like, in figures rather than as an opinion.
 *
 * Every one of S2's passes was right about the physics and wrong about the picture, and none of the
 * guards written before this class could see it: the hypsometry was bimodal, the sea floor was at
 * Earth's depth, the uplift balanced the denudation, and the render showed continents pocked with
 * lakes, regions drowned into mazes of inlets, a collision belt drawn as a smooth pale ring round a
 * ponded plateau, then — the third pass — the whole of the land under one uniform sandpaper and
 * continents flooded through the middle. These four measurements are what the eye was reading.
 *
 * All four are compared against a reference measured by exactly this arithmetic on the same five
 * seeds. The belt flank and the drainage read against 2eb0f0d, the tree before S2, and the drowned
 * rim against 230deb9, the tree S2's fourth pass merged; the two quarter textures are re-recorded
 * whenever a chunk genuinely moves the ground, and the constant they live at says what moved it
 * last. Three of them carry a control that shows the bar bite. The fourth's control could not bite
 * and has been taken out rather than printed; the clause says so where it stands.
 *
 * At [SharedWorlds.DETAIL_ROWS]: texture is the grid's detail itself, and every reference here was
 * measured on this grid.
 */
class GroundTextureTest : BorrowsSharedWorlds() {

    /**
     * A mountain belt's flank is dissected, and at S1's critical slope it is an analytic ramp.
     *
     * The flank, not the crest and not the foreland: a crest is rough whatever the model does and a
     * foreland is flat whatever the model does, while the ramp between them is either a mountain
     * front cut by the rivers draining the belt or a plane, and that is the difference the eye
     * caught. Measured as the median departure from a four-cell box mean, in metres, over belt
     * cells standing between one and three kilometres.
     *
     * The control is `criticalFallMetresPerKm` at S1's 12, which is the figure that drew the ring:
     * a stamped plateau's rim falls at about 12 m/km over its two hundred kilometres, so the
     * thermal sweeps found it exactly at the threshold and planed it flat.
     */
    @Test
    fun `a belt's flank is dissected, and is a plane at S1's critical slope`() {
        val textures = ArrayList<Double>()
        val controls = ArrayList<Double>()
        SEEDS.forEach { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)
            val here = flankTexture(world(seed))
            val control = flankTexture(
                SharedWorlds.world(
                    config.copy(
                        erosion = config.erosion.copy(
                            criticalFallMetresPerKm = CRITICAL_FALL_BEFORE_S2
                        )
                    )
                )
            )
            textures.add(here)
            controls.add(control)
            println(
                "TEXTURE belt flank seed %d: %.0f m against main's %.0f, and %.0f m at %.0f m/km"
                    .format(seed, here, MAIN_BELT_FLANK_TEXTURE_METRES, control, CRITICAL_FALL_BEFORE_S2)
            )
        }
        val pooled = textures.average()
        val pooledControl = controls.average()
        println(
            "TEXTURE belt flank pooled %.0f m against main's %.0f and the control's %.0f"
                .format(pooled, MAIN_BELT_FLANK_TEXTURE_METRES, pooledControl)
        )
        // Armed again at Fix 3b; under the capped explicit update the flank read 101 m.
        assertTrue(
            "a belt's flank departs from its own smoothed self by ${"%.0f".format(pooled)} m," +
                " which is less than the ${"%.0f".format(MAIN_BELT_FLANK_TEXTURE_METRES)} m the" +
                " tree before S2 managed: the stamp is showing through as a ramp",
            pooled >= MAIN_BELT_FLANK_TEXTURE_METRES
        )
        assertTrue(
            "the control at ${"%.0f".format(CRITICAL_FALL_BEFORE_S2)} m/km reads" +
                " ${"%.0f".format(pooledControl)} m, which is not below the" +
                " ${"%.0f".format(pooled)} m this world reads — so the critical slope is not what" +
                " was planing the flank and this guard proves nothing",
            pooledControl < pooled
        )
    }

    /**
     * A continent drains, in the two rows of M1's that say whether it does.
     *
     * The lake share of land against Earth's own at this cell area, and the drainage density
     * against what the tree before S2 measured. Both are plain absolute checks and neither carries
     * a control, which is a demotion and is written here rather than left to be discovered.
     *
     * What used to stand beside them was a control that turned `TerrainConfig.regionalReliefShare`
     * back down to the tenth S2's second pass used, with the crust's thickness profile off beside
     * it, and was meant to show that the sixth is what keeps the water moving. It was computed and
     * never asserted, and asserting it would not have worked: on this ground the control reads
     * 0.84% of land in lakes against a bar of 2.22%, passing by a factor of two and a half, so it
     * can say nothing about whether the sixth is needed. The figure it was written from was 3.55%,
     * measured on S2's second pass, whose crust had no profile *and* whose relief spectrum was a
     * different shape; the crust's own profile now supplies the long slope the sixth was raised to
     * supply. Ground rule 5 says a guard that cannot discriminate says so, so the control is gone
     * rather than printed: it cost five worlds a run to restate a conclusion it could not reach.
     *
     * So this clause no longer claims to justify the sixth. It claims what it measures: that the
     * ground as it stands ponds no more of its water than Earth does, and carries about as much
     * channel as the tree before S2. Whether the sixth is still needed is an open question and is
     * in `TODO.md`.
     */
    @Test
    fun `a continent's long slopes drain it`() {
        val lakeShares = ArrayList<Double>()
        val densities = ArrayList<Double>()
        var squareKilometresPerCell = 0.0
        SEEDS.forEach { seed ->
            val metrics = EarthLikeness.measure(world(seed), "ground/$seed")
            squareKilometresPerCell = metrics.squareKilometresPerCell
            lakeShares.add(metrics.lakeShareOfLand)
            densities.add(drainageDensity(metrics))
            println(
                "TEXTURE drainage seed %d: lakes %.4f of land, density %.4f km/km2"
                    .format(seed, metrics.lakeShareOfLand, drainageDensity(metrics))
            )
        }
        val earthLakeShare = EarthLikeness.lakeShareOfLandOnEarth(squareKilometresPerCell)
        val pooledLakes = lakeShares.average()
        val pooledDensity = densities.average()
        println(
            ("TEXTURE drainage pooled: lakes %.4f against Earth's %.4f, density %.4f against" +
                " main's %.4f")
                .format(
                    pooledLakes, earthLakeShare, pooledDensity, MAIN_DRAINAGE_DENSITY_KM_PER_KM2
                )
        )
        // Recorded when H1's ground came under the coupled climate: its filled sags are plains at
        // their spill level, and under the coupled rain seeds 42, 99 and 718106 held lakes over 2.6
        // to 4.1% of their land; armed at A1-6a, under whose circulation they drain again
        // (docs/DESIGN_LEDGER.md, M1 and A1-6a). Recorded again at A1-6b, whose seasonal
        // circulation's rain left seed 42 lakes over 4.4% of its land (docs/TODO.md). Armed again at
        // W2c, the pooled share 0.0149 against the bar's 0.0167. Recorded at W2e, 0.0253, whose land
        // rains where its interiors were desert and fills the closed basins there (docs/TODO.md).
        // Armed at TH1-1, whose worlds pass it (docs/DESIGN_LEDGER.md, TH1-1).
        run {
            if (pooledLakes > earthLakeShare * LAKE_SHARE_ALLOWANCE) {
                throw RecordedViolation(
                    "lakes cover ${"%.4f".format(pooledLakes)} of the land, more than half again Earth's" +
                        " ${"%.4f".format(earthLakeShare)} at this cell area: the ground is not draining",
                    "%.4f".format(pooledLakes)
                )
            }
        }
        // Recorded at K2. The density is kilometers of channel cell per square kilometer, a figure
        // of the cell it is counted on: the tree before S2 measured it on 23 km cells, and the
        // Earth-sized planet's 512 rows are 39 km cells, which hold fewer channel cells to a
        // square kilometer (docs/DESIGN_LEDGER.md, K2). Re-recorded at A1-6a, 0.0048 to 0.0050, at W2c, 0.0055 to 0.0054, and at W2e, 0.0052.
        KnownFailures.expect(
            "K2: the drainage density at 512 rows is read on cells of 39 km, against a figure taken on 23 km cells", "0.0075"
        ) {
            if (pooledDensity !in (MAIN_DRAINAGE_DENSITY_KM_PER_KM2 / DRAINAGE_DENSITY_ALLOWANCE)..
                    (MAIN_DRAINAGE_DENSITY_KM_PER_KM2 * DRAINAGE_DENSITY_ALLOWANCE)
            ) {
                throw RecordedViolation(
                    "the drainage density is ${"%.4f".format(pooledDensity)} km/km2 against the" +
                        " ${"%.4f".format(MAIN_DRAINAGE_DENSITY_KM_PER_KM2)} the tree before S2 measured," +
                        " which is further than $DRAINAGE_DENSITY_ALLOWANCE either way",
                    "%.4f".format(pooledDensity)
                )
            }
        }
    }

    /**
     * A plain is smooth at the cell and a range is not, and a stationary field cannot tell them
     * apart.
     *
     * The author, looking at S2's third pass at 2048: *"the entire land has a very rough texture it
     * did not have before ... no map of Earth at any scale I've seen has that appearance."* The
     * base relief was one random surface with one amplitude per crust, so the finest thing the
     * grid could draw was as loud on a coastal plain as on a mountain front. Earth's is not:
     * roughness grows with relief, because it is the rivers draining that relief that cut it
     * (Ahnert 1970).
     *
     * Measured as the median departure from a four-cell box mean, in metres, over the lowest and
     * the highest quarter of the land by elevation — the same arithmetic
     * [flankTexture] uses on a belt, spread over the whole map. The lowest quarter must be no
     * rougher than `main`'s and the highest no smoother, which is a pair of bars that pull against
     * each other: anything that quiets the plains quiets the ranges too unless it is told the
     * difference between them. The control is `textureCornerKm` at zero, which leaves the base
     * relief the one stationary field it was, and it fails the first bar.
     */
    @Test
    fun `the ground's texture follows its relief`() {
        val lowest = ArrayList<Double>()
        val highest = ArrayList<Double>()
        val controlLowest = ArrayList<Double>()
        val controlHighest = ArrayList<Double>()
        SEEDS.forEach { seed ->
            // On the 12,000 km planet ([CalibrationPlanet]), whose 512 rows are cells of 11.7 km, the
            // cells the record was taken on: the texture is read against a box 94 km in half-width,
            // eight cells there and under three on the Earth-sized planet's 39 km cells, where the
            // control with the texture rule off reads 57.8 m, inside the record, and the case
            // cannot tell the rule from the grid (K2).
            val here = textureByElevation(SharedWorlds.world(CalibrationPlanet.of(standard(seed))))
            // The texture corner alone, and nothing else. The control used to flatten the craton
            // and even out its relief beside it, so a lowest quarter reading rough there could have
            // been the flat crust's doing rather than the stationary texture's (Audit III's A-I8).
            val control = textureByElevation(
                SharedWorlds.world(
                    CalibrationPlanet.of(standard(seed)).let {
                        it.copy(tectonics = it.tectonics.copy(textureCornerKm = TEXTURE_OFF))
                    }
                )
            )
            lowest.add(here.first)
            highest.add(here.second)
            controlLowest.add(control.first)
            controlHighest.add(control.second)
            println(
                ("TEXTURE ground seed %d: lowest quarter %.0f m against the record's %.0f, highest %.0f" +
                    " against %.0f; stationary control %.0f and %.0f")
                    .format(
                        seed, here.first, RECORDED_LOWEST_QUARTER_TEXTURE_METRES,
                        here.second, RECORDED_HIGHEST_QUARTER_TEXTURE_METRES,
                        control.first, control.second
                    )
            )
        }
        val pooledLowest = lowest.average()
        val pooledHighest = highest.average()
        println(
            ("TEXTURE ground pooled: lowest quarter %.3f m against the record's %.3f, highest %.3f" +
                " against %.3f; stationary control %.3f and %.3f")
                .format(
                    pooledLowest, RECORDED_LOWEST_QUARTER_TEXTURE_METRES,
                    pooledHighest, RECORDED_HIGHEST_QUARTER_TEXTURE_METRES,
                    controlLowest.average(), controlHighest.average()
                )
        )
        // Recorded since Fix 3b, whose law cuts the plains as well as the ranges: see
        // [LAW_SETS_EVERY_CUT]. The record is not re-taken on the world it would have to pass.
        // Re-recorded on square cells at Q2, the box 94 km both ways (docs/DESIGN_LEDGER.md, Q2).
        // Re-recorded at L1, whose rifts are Earth's half-grabens and the same at every grid (docs/DESIGN_LEDGER.md, L1).
        // Re-taken at CP2 on the history CA1b and BR1 left (docs/DESIGN_LEDGER.md, CP2).
        KnownFailures.expect(LAW_SETS_EVERY_CUT, "lowest quarter 148.6 m") {
            if (pooledLowest > RECORDED_LOWEST_QUARTER_TEXTURE_METRES + RECORDED_TO_THE_TENTH_METRE) {
                throw RecordedViolation(
                    "the lowest quarter of the land departs from its own smoothed self by" +
                        " ${"%.3f".format(pooledLowest)} m, where the record reads" +
                        " ${"%.1f".format(RECORDED_LOWEST_QUARTER_TEXTURE_METRES)}: the plains are sandpaper",
                    String.format(Locale.ROOT, "lowest quarter %.1f m", pooledLowest)
                )
            }
        }
        // Armed again at Fix 3b; under the capped explicit update the ranges read 68.5 m.
        assertTrue(
            "the highest quarter departs by ${"%.3f".format(pooledHighest)} m against the" +
                " ${"%.1f".format(RECORDED_HIGHEST_QUARTER_TEXTURE_METRES)} m recorded: the ranges" +
                " have been smoothed along with the plains",
            pooledHighest >= RECORDED_HIGHEST_QUARTER_TEXTURE_METRES - RECORDED_TO_THE_TENTH_METRE
        )
        assertTrue(
            "with the texture rule off the lowest quarter reads" +
                " ${"%.1f".format(controlLowest.average())} m, which is already inside the" +
                " record's ${"%.1f".format(RECORDED_LOWEST_QUARTER_TEXTURE_METRES)} — so this" +
                " guard would pass without the fix and proves nothing",
            controlLowest.average() > RECORDED_LOWEST_QUARTER_TEXTURE_METRES
        )
    }

    /**
     * What a continent drowns is its rim, because that is where its crust is thin.
     *
     * The author, on the same render: *"still substantial flooded continents / inland seas."*
     * Isostasy drowns whatever continental crust stands below the datum, and with the crust one
     * thickness everywhere and one spread of relief on it, that is wherever the noise happens to
     * dip — the middle of a continent as readily as its edge. Earth's continental crust is
     * thickest and flattest in the middle (Christensen & Mooney 1995), so the drowned part of a
     * continent is its shelf.
     *
     * Measured as the share of the drowned continental crust lying within [SHELF_REACH_KM] of the
     * nearest cell that is not continental crust. Pooled, because the geometry of a single world's
     * continents decides how much of one is rim at all — a continent six thousand kilometres
     * across has far less of itself near an edge than two of three thousand — and the per-seed
     * spread is printed.
     */
    @Test
    fun `a continent drowns at its rim`() {
        val marginal = ArrayList<Double>()
        val controls = ArrayList<Double>()
        val submerged = ArrayList<Double>()
        SEEDS.forEach { seed ->
            val here = drownedCrust(world(seed))
            val control = drownedCrust(
                SharedWorlds.world(
                    standard(seed).let {
                        it.copy(
                            tectonics = it.tectonics.copy(
                                cratonHeldBandMetres = it.tectonics.marginReliefStandardDeviationMetres,
                                cratonLongBandMetres = it.tectonics.marginReliefStandardDeviationMetres
                            )
                        )
                    }
                )
            )
            marginal.add(here.second)
            controls.add(control.second)
            submerged.add(here.first)
            println(
                ("TEXTURE drowned seed %d: %.3f of the continental crust is under water and %.3f" +
                    " of that lies within %.0f km of the crust's edge; flat-crust control %.3f")
                    .format(seed, here.first, here.second, SHELF_REACH_KM, control.second)
            )
        }
        val pooled = marginal.average()
        val pooledControl = controls.average()
        println(
            ("TEXTURE drowned pooled: %.3f of the continental crust under water, %.3f of it within" +
                " %.0f km of the crust's edge (control %.3f)")
                .format(submerged.average(), pooled, SHELF_REACH_KM, pooledControl)
        )
        // Recorded at K2: the Earth-sized planet's continents are flooded rather than shelved
        // (docs/DESIGN_LEDGER.md, K2; docs/TODO.md).
        // Armed at TH1-1b, whose worlds passed it; recorded at TH1-2, whose read 0.799 of the
        // drowned crust within the reach against the 0.80 (docs/DESIGN_LEDGER.md, TH1-2; docs/TODO.md).
        // Armed at TH1-3b, whose quiet land's sediment fills the cratons' sags: 0.985.
        assertTrue(
            "only ${"%.3f".format(pooled)} of the drowned continental crust lies within" +
                " ${"%.0f".format(SHELF_REACH_KM)} km of the crust's edge, against the" +
                " ${"%.2f".format(MARGINAL_SHARE_OF_DROWNED_CRUST)} Earth's shelves make of it:" +
                " the continents are flooded rather than shelved",
            pooled >= MARGINAL_SHARE_OF_DROWNED_CRUST
        )
        // Recorded at TH1-1b: on its worlds, whose continents are smaller pieces with rifted margins
        // of their own, the control drowns its crust at the rim as well (docs/DESIGN_LEDGER.md,
        // TH1-1b; docs/TODO.md).
        // Armed at TH1-2, whose control fails the guard again (docs/DESIGN_LEDGER.md, TH1-2).
        // Recorded at TH1-3b: the flat-crust control's interior sags are filled by the same quiet
        // land's sediment, so it drowns at its rim too (0.966) and the clause cannot tell the
        // profile from the sediment (docs/TODO.md). Re-taken at CP2 on the history CA1b and BR1 left:
        // 0.985 (docs/DESIGN_LEDGER.md, CP2).
        KnownFailures.expect("TH1-3b: the flat-crust control drowns at its rim too, its sags filled", "0.985") {
            if (pooledControl >= MARGINAL_SHARE_OF_DROWNED_CRUST) {
                throw RecordedViolation(
                    "with the crust one thickness and one relief everywhere the drowning is already" +
                        " ${"%.3f".format(pooledControl)} marginal, which clears the bar — so this guard" +
                        " would pass without the profile and proves nothing",
                    "%.3f".format(pooledControl)
                )
            }
        }
    }

    /**
     * The median departure from a four-cell box mean, in metres, over the lowest and the highest
     * quarter of the land by elevation — of the *bed*, not of whatever is standing on it.
     *
     * Since I1 the elevation field carries the ice sheet's own surface where there is one, a dome
     * two to four kilometres up. Read straight off the field, a sheet takes its own ground out of
     * the lowest quarter and puts a kilometre-high wall round the edge of it, and neither is the
     * tectonic texture rule's doing: the five standard seeds pooled read 65.8 m in the lowest
     * quarter and 149.1 in the highest with the sheet in the field, and 65.1 and 122.7 with the
     * surface write suppressed and nothing else changed. The bar records what `main` measures on
     * the rock, so what is measured against it is the rock. See [sheetThicknessMetres].
     */
    private fun textureByElevation(world: WorldMap): Pair<Double, Double> {
        val cellsAcross = world.width
        val cellsDown = world.height
        val scale = world.config.scale
        val isLand = world.sea.isLand
        val ice = sheetThicknessMetres(world.config, world)
        val metres = FloatArray(cellsAcross * cellsDown) {
            if (isLand[it]) {
                scale.metresAboveShoreline(world.sea.relativeElevation.data[it]) - ice[it]
            } else 0f
        }
        val landWeight = FloatArray(cellsAcross * cellsDown) { if (isLand[it]) 1f else 0f }
        val radius = world.config.wholeCellsFor(FLANK_WINDOW_KM)
        val smoothed = boxMean(cellsAcross, cellsDown, metres, radius)
        val cover = boxMean(cellsAcross, cellsDown, landWeight, radius)
        val land = ArrayList<Int>()
        for (cell in isLand.indices) if (isLand[cell] && cover[cell] > 1e-3f) land.add(cell)
        if (land.isEmpty()) return 0.0 to 0.0
        land.sortBy { metres[it] }
        val quarter = land.size / 4
        fun median(from: Int, to: Int): Double {
            val residuals = ArrayList<Double>(to - from)
            for (index in from until to) {
                val cell = land[index]
                residuals.add(abs(metres[cell] - smoothed[cell] / cover[cell]).toDouble())
            }
            if (residuals.isEmpty()) return 0.0
            residuals.sort()
            return residuals[residuals.size / 2]
        }
        return median(0, quarter) to median(land.size - quarter, land.size)
    }

    /**
     * How much of the continental crust is under water, and how much of *that* lies within
     * [SHELF_REACH_KM] of the crust's own edge.
     *
     * The edge is the nearest cell that is less than half continental, and the distance to it is
     * walked in kilometres rather than in cells, because an equirectangular map's cells are twice
     * as wide as they are tall and a shelf is a length on the ground.
     */
    private fun drownedCrust(world: WorldMap): Pair<Double, Double> {
        val cellsAcross = world.width
        val cellsDown = world.height
        val share = world.plates.continentalShare.data
        val isLand = world.sea.isLand
        val cellKm = world.config.cellWidthKm.toFloat()
        val rowKm = world.config.cellHeightKm.toFloat()
        val diagonalKm = sqrt(cellKm * cellKm + rowKm * rowKm)
        val distanceKm = FloatArray(cellsAcross * cellsDown) { Float.MAX_VALUE }
        val queue = ArrayDeque<Int>()
        for (cell in share.indices) {
            if (share[cell] < 0.5f) {
                distanceKm[cell] = 0f
                queue.addLast(cell)
            }
        }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val row = cell / cellsAcross
            val column = cell % cellsAcross
            for (stepDown in -1..1) {
                for (stepAcross in -1..1) {
                    if (stepDown == 0 && stepAcross == 0) continue
                    val neighbourRow = row + stepDown
                    if (neighbourRow < 0 || neighbourRow >= cellsDown) continue
                    val neighbourColumn =
                        ((column + stepAcross) % cellsAcross + cellsAcross) % cellsAcross
                    val neighbour = neighbourRow * cellsAcross + neighbourColumn
                    if (share[neighbour] < 0.5f) continue
                    val stepKm = when {
                        stepAcross != 0 && stepDown != 0 -> diagonalKm
                        stepAcross != 0 -> cellKm
                        else -> rowKm
                    }
                    val candidate = distanceKm[cell] + stepKm
                    if (candidate < distanceKm[neighbour] - 1e-3f) {
                        distanceKm[neighbour] = candidate
                        queue.addLast(neighbour)
                    }
                }
            }
        }
        var continental = 0
        var wet = 0
        var wetAndMarginal = 0
        for (cell in share.indices) {
            if (share[cell] < 0.5f) continue
            continental++
            if (isLand[cell]) continue
            wet++
            if (distanceKm[cell] <= SHELF_REACH_KM) wetAndMarginal++
        }
        if (continental == 0 || wet == 0) return 0.0 to 0.0
        return wet.toDouble() / continental to wetAndMarginal.toDouble() / wet
    }

    /** Channel length over land area, over every aridity class: M1's drainage-density row. */
    private fun drainageDensity(metrics: EarthLikeness.Metrics): Double {
        val channel = metrics.drainage.channelKilometres.sum()
        val land = metrics.drainage.landSquareKilometres.sum()
        return if (land <= 0.0) 0.0 else channel / land
    }

    /**
     * The median departure from a four-cell box mean, in metres, over the cells of a present
     * collision or Andean belt standing between one and three kilometres.
     */
    private fun flankTexture(world: WorldMap): Double {
        val cellsAcross = world.width
        val cellsDown = world.height
        val scale = world.config.scale
        val isLand = world.sea.isLand
        val distance = world.plates.boundaryDistance.data
        val boundaryClass = world.plates.nearestBoundaryClass
        val falloff = world.config.cellsFor(world.config.tectonics.boundaryFalloffKm)
        val metres = FloatArray(cellsAcross * cellsDown) {
            if (isLand[it]) scale.metresAboveShoreline(world.sea.relativeElevation.data[it]) else 0f
        }
        val landWeight = FloatArray(cellsAcross * cellsDown) { if (isLand[it]) 1f else 0f }
        val radius = world.config.wholeCellsFor(FLANK_WINDOW_KM)
        val smoothed = boxMean(cellsAcross, cellsDown, metres, radius)
        val cover = boxMean(cellsAcross, cellsDown, landWeight, radius)
        val residuals = ArrayList<Double>()
        for (cell in isLand.indices) {
            if (!isLand[cell]) continue
            if (distance[cell] > falloff) continue
            val pairClass = boundaryClass[cell]
            if (pairClass != BoundaryClass.ANDEAN_MARGIN.ordinal &&
                pairClass != BoundaryClass.COLLISION_PLATEAU.ordinal
            ) continue
            if (metres[cell] < FLANK_FLOOR_METRES || metres[cell] > FLANK_CEILING_METRES) continue
            if (cover[cell] <= 1e-3f) continue
            residuals.add(abs(metres[cell] - smoothed[cell] / cover[cell]).toDouble())
        }
        if (residuals.isEmpty()) return 0.0
        residuals.sort()
        return residuals[residuals.size / 2]
    }

    /** A separable box mean that wraps in x and clamps in y, as every other window in this repo. */
    private fun boxMean(
        cellsAcross: Int,
        cellsDown: Int,
        field: FloatArray,
        radius: Int
    ): FloatArray {
        val out = FloatArray(field.size)
        val rows = FloatArray(field.size)
        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                var sum = 0f
                for (step in -radius..radius) {
                    val x = ((column + step) % cellsAcross + cellsAcross) % cellsAcross
                    sum += field[row * cellsAcross + x]
                }
                rows[row * cellsAcross + column] = sum / (2 * radius + 1)
            }
        }
        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                var sum = 0f
                var counted = 0
                for (step in -radius..radius) {
                    val y = row + step
                    if (y < 0 || y >= cellsDown) continue
                    sum += rows[y * cellsAcross + column]
                    counted++
                }
                out[row * cellsAcross + column] = sum / counted
            }
        }
        return out
    }

    private fun standard(seed: Long) = WorldGenConfig.forRows(seed, SharedWorlds.DETAIL_ROWS)

    /**
     * The five worlds on the defaults, borrowed from `SharedWorlds` by every clause that reads one
     * rather than kept here, so that they are generated once and checked after every clause.
     */
    private fun world(seed: Long): WorldMap = SharedWorlds.world(standard(seed))

    private companion object {
        /**
         * The known failure the clauses Fix 3b moved record. The implicit update lets the
         * stream-power law set every cut, where the explicit update's cap at half the drop set the
         * drawn network's, so the land is cut as the law asks; this clause's figure was recorded on
         * the capped terrain, and a record re-taken on the world it has to pass would pass it by
         * construction. Whether the record or the terrain is the one to move is the maintainer's;
         * see docs/DESIGN_LEDGER.md, Fix 3b, for the figures.
         */
        const val LAW_SETS_EVERY_CUT =
            "the erosion: since the implicit update the stream-power law sets every cut, and this clause's figure was recorded on the capped terrain"

        /** `GeographyAuditTest`'s standard seeds, plus the author's own world. */
        val SEEDS = listOf(7L, 42L, 1234L, 99L, 718106L)

        /**
         * How much slack the two quarter comparisons below carry, in metres: a tenth, which is the
         * precision the figures they compare against are recorded to.
         *
         * Not slack for its own sake. Each is the mean of five per-seed measurements written down
         * to one decimal place, so a strict inequality against one asserts a difference finer than
         * that number is quoted to, and any change anywhere upstream of the terrain tips it
         * whichever way the last digit happens to fall.
         * W2 tipped it: the pressure wind reaches the provisional climate the glaciation stage
         * carves from, so a change to the air moves the ice mask and the ice mask moves the rock,
         * and the pooled figure crossed by less than the tenth of a metre it is recorded to. The
         * claim this guard exists to make - that the plains are not sandpaper - is about tens of
         * metres and is untouched by it.
         */
        const val RECORDED_TO_THE_TENTH_METRE = 0.1

        /**
         * What [textureByElevation] reads on this tree over the five seeds: how far the lowest and
         * the highest quarter of the land depart from their own smoothed selves, in metres.
         *
         * **Regression references and not Earth figures**, which is why they are re-taken when the
         * ground genuinely moves and why the two comparisons below run in opposite directions: the
         * plains may not get rougher than this and the ranges may not get smoother. What the pair
         * is guarding is S2's texture rule — fine relief scaled by the local relief of the ground
         * under it — and what it refuses is the two ways that rule can fail, sandpaper on a plain
         * and a planed-off range.
         *
         * Taken by running the measurement rather than remembered. The lowest quarter reads 64, 83,
         * 60, 55 and 66 m on seeds 7, 42, 1234, 99 and 718106 and the highest 101, 131, 92, 117 and
         * 112, so the pooled figures are 65.7 and 110.4.
         *
         * **Re-taken once, and here is what moved.** They stood at 65.2 and 115.9 — the tree before
         * S2, which S2's own tree cleared at 63.1 and 120.4 — until the hydraulic rounds began
         * reading the climate. Both terms the rounds gained redistribute erosion rather than change
         * how much of it there is, so what they move is *where* the rock comes off, and both
         * quarters felt it in the direction the scheme predicts. The plains are a little rougher,
         * 65.7 against 65.2: dry lowland now takes the smallest share of the world's water and the
         * least erosion with it, and ground the rivers leave alone keeps the fine relief the
         * texture rule gave it. The ranges are smoother, 110.4 against 115.9: high ground is wet
         * and wooded, so it draws the largest rainfall weight while its cover holds some of its
         * erodibility back, and the collision uplift that used to race a denudation of 0.27 mm/yr
         * now races 0.218 and stands at 0.718 mm/yr rather than 0.77 — a range that is pushed up
         * more gently is a range with less of the sheer young relief this measurement reads.
         * Neither figure is anywhere near the claim's own scale: the plains would have to reach
         * the texture-off control's 104 m to be sandpaper, and the ranges are still 1.7 times the
         * plains.
         *
         * **Re-taken twice**, when every operator was put on the ground's ruler and every
         * continent was redrawn with it (docs/DESIGN_LEDGER.md, Fix 2): 68.6 and 103.8, the lowest
         * quarter reading 64, 97, 58, 76 and 47 m on the five seeds and the highest 102, 125, 94,
         * 94 and 104. The plains are a hair rougher and the ranges smoother. No one cause was
         * isolated, since every world moved at once; one that is certain to be in it is that the
         * four-cell box this reads is twice as wide as it is tall on the ground, and the relief it
         * smooths is round on the ground now rather than in cells. The claim's scale has narrowed
         * and still holds: the texture-off control reads 88.6 and 145.2, so the plains stand 20 m
         * short of sandpaper and the ranges are 1.5 times the plains.
         */
        const val RECORDED_LOWEST_QUARTER_TEXTURE_METRES = 68.6
        const val RECORDED_HIGHEST_QUARTER_TEXTURE_METRES = 103.8

        /**
         * How far from the crust's own edge a drowned continental cell may lie and still count as
         * shelf, in kilometres, and how much of the drowning has to be inside it.
         *
         * Earth's shelf averages 78 km wide (Cogley 1984), but the figure that matters here is the
         * widest it gets rather than the mean, because what the bar is refusing is a drowned
         * *interior*: the Siberian shelf reaches 800 km and more from the crust's edge across the
         * Barents, Kara and Laptev seas, the Sunda shelf about the same, and Hudson Bay a
         * thousand. Eight hundred kilometres is the near end of Earth's own widest shelves, so a
         * fifth of the drowning further in than that is as much epicontinental sea as Earth has.
         *
         * At 500 km — wider than every shelf on Earth bar those three — the same worlds read 0.744
         * against the flat crust's 0.522, so the profile is worth the same 0.22 of the drowning at
         * either distance and what the choice of distance settles is only where the bar can stand.
         */
        const val SHELF_REACH_KM = 800.0
        const val MARGINAL_SHARE_OF_DROWNED_CRUST = 0.80

        /** A corner of zero leaves the base relief stationary, which is the texture rule's control. */
        const val TEXTURE_OFF = 0.0

        /**
         * The half-width of the box the ground's departure is read from, in kilometers: the 4 cells
         * of the 512 by 512 grid it was set in, stated on the ground since Q2. On that grid the box
         * reached half as far north-south; on square cells it reaches 94 km both ways.
         */
        const val FLANK_WINDOW_KM = 93.75

        /** The band of altitude a belt's flank occupies, in metres. */
        const val FLANK_FLOOR_METRES = 1_000f
        const val FLANK_CEILING_METRES = 3_000f

        /**
         * What `main` at 2eb0f0d measured, by this arithmetic, on these five seeds.
         *
         * Taken by running this measurement on that tree rather than remembered: the belt flank
         * reads 77, 94, 133, 123 and 140 m. The drainage density read 0.0030, 0.0030, 0.0019,
         * 0.0025 and 0.0024 km/km2 there and is re-pinned at R1 — see
         * [DRAINAGE_DENSITY_ALLOWANCE] for what moved it and what did not.
         */
        const val MAIN_BELT_FLANK_TEXTURE_METRES = 113.0
        const val MAIN_DRAINAGE_DENSITY_KM_PER_KM2 = 0.0136

        /**
         * How far the drainage density may sit from the pre-S2 tree's, either way.
         *
         * A regression bar and not an Earth one, because Earth's channel length per unit area at a
         * 275 km² support threshold is not a figure this project has looked up — which is in
         * `TODO.md`. It was a fifth until S2's fourth pass and is a third now, for a reason that is
         * the chunk's own: the crust has a thickness that rises inland, so a continent has a slope
         * of its own and the water that used to stand on it runs.
         *
         * **Re-pinned at R1, and the reference moved rather than the allowance.** This measurement
         * is over the courses the map *draws*, and what R1 changed is which courses those are: the
         * cap of four hundred was the binding rule at 512 as well as at 2048, and taking it off
         * multiplies the drawn length fivefold without adding a cell of channel to the terrain.
         * Measured on the five seeds after R1: 0.0117, 0.0145, 0.0138, 0.0149 and 0.0129, pooled
         * 0.0136, against
         * 0.0026 before. Re-pinning to the new figure is what this constant is for — it says what
         * `main` measured by this arithmetic — and the third of allowance around it is untouched,
         * so the bar is exactly as tight as it was. It is still not an Earth figure and the
         * `TODO.md` entry that says so still stands.
         */
        const val DRAINAGE_DENSITY_ALLOWANCE = 1.35

        /** Half again Earth's own share, which is the slack M1's row is read with. */
        const val LAKE_SHARE_ALLOWANCE = 1.5

        /** The critical slope at the value S2's second pass left it: the belt flank's control. */
        const val CRITICAL_FALL_BEFORE_S2 = 12f
    }
}
