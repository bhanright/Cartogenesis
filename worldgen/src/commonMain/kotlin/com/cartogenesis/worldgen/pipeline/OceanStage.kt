package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.StageNotices
import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.FastMarchingDistance
import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldScale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class OceanResult(
    /** The surface current's eastward component, in meters a second; zero on land. */
    val velocityX: FloatField,
    /** Its southward component, in meters a second, rows running south as the map's do; zero on land. */
    val velocityY: FloatField,
    /** Sea-surface temperature in degrees Celsius. */
    val temperature: FloatField,
    /**
     * How much warmer or colder the water is than the average for its latitude.
     *
     * This is the number that matters downstream: a coast is mild or arid because of how its water
     * compares to the same latitude elsewhere, not its absolute temperature.
     */
    val anomaly: FloatField
)

/**
 * Step 5b: wind-driven surface currents, and the sea temperature they carry.
 *
 * The currents are solved, not drawn: Stommel's balance between the curl of the wind's stress, the
 * change of the Coriolis parameter with latitude and friction under the wind-driven layer, inside
 * whatever basins the coasts make ([OceanCirculation]). The heat is then carried by those currents,
 * mixed by eddies and relaxed toward each latitude's temperature ([OceanHeat]). Every figure is a
 * physical one derived from the planet — its radius through [WorldScale], its rotation through
 * [WorldScale.ROTATION_RATE_PER_S] — and both problems are solved on a grid sized by the physics
 * ([solveGrid]) rather than by the map, so a world of another size gets the circulation its own
 * physics gives, and a map of another size gets the same ocean.
 *
 * See docs/DESIGN_LEDGER.md, G3, H4 and the ocean's circulation row.
 */
object OceanStage {

    /**
     * The neutral drag coefficient of the sea surface for a 10 m wind of 4 to 11 meters a second
     * (Large and Pond 1981, *J. Phys. Oceanogr.* 11, 324-336). [PressureWind.BELT_SPEED_MPS] is
     * taken as a representative 10 m wind inside that range: it is the zonal-mean surface wind of
     * the belts' centers, an assumption rather than a measured 10 m wind.
     */
    private const val DRAG_COEFFICIENT = 1.2e-3

    /** Density of sea water at the surface, in kilograms a cubic meter. */
    private const val SEAWATER_DENSITY_KG_PER_M3 = 1025.0

    /**
     * The depth of the wind-driven layer, in meters, whose mean velocity the stream function is.
     *
     * The subtropical gyres' main thermocline lies at 500 to 1,000 m (Luyten, Pedlosky and Stommel
     * 1983, *J. Phys. Oceanogr.* 13, 292-309), and the wind-driven transport is carried above it.
     * The shallow end, because what this layer's velocity is for is carrying the surface water's
     * heat, and the surface water moves with the upper part of the layer.
     */
    private const val WIND_DRIVEN_LAYER_DEPTH_M = 500.0

    /**
     * Earth's mean radius, in meters: only to derive figures from Earth's measurements, this
     * stage's [BOTTOM_DRAG_PER_S] and `OceanHeat.BAROCLINIC_WAVE_SPEED_M_PER_S`.
     */
    internal const val EARTH_MEAN_RADIUS_M = 6.371e6

    /** The latitude the Gulf Stream's width below is read at: the Florida Current and Cape Hatteras. */
    private const val GULF_STREAM_LATITUDE_DEGREES = 30.0

    /**
     * The e-folding width of a western boundary current, in meters: half of the roughly 100 km
     * over which the Gulf Stream's surface speed falls away from its core off Florida and Cape
     * Hatteras (Stommel 1965, *The Gulf Stream*; Halkin and Rossby 1985, *J. Phys. Oceanogr.* 15,
     * 1439-1452).
     */
    private const val GULF_STREAM_WIDTH_M = 50_000.0

    /**
     * The linear bottom-drag rate `r` of the wind-driven layer, per second.
     *
     * Stommel's layer is `δ_S = r/β`, so Earth's own western boundary current gives `r`: β at 30
     * degrees on Earth, `2Ω cos φ / a` = 1.98e-11 per meter-second, times [GULF_STREAM_WIDTH_M], is
     * 9.9e-7 per second, a spin-down time `1/r` of 11.7 days. Friction is a property of the water
     * and not of the planet's size, so this figure is carried to any world unchanged and its layer
     * width comes out of that world's own β.
     */
    val BOTTOM_DRAG_PER_S: Double = 2.0 * WorldScale.ROTATION_RATE_PER_S *
        cos(GULF_STREAM_LATITUDE_DEGREES * PI / 180.0) / EARTH_MEAN_RADIUS_M * GULF_STREAM_WIDTH_M

    /**
     * τ, the time the sea surface takes to relax to its latitude's temperature, in seconds.
     *
     * The energy balance's own mixed layer over its own surface exchange, one ruler for both:
     * 2.0e8 J/m²/K over 25 W/m²/K is 8.0e6 s, 93 days. This is a slab relaxing against air held
     * fixed, not a derived damping time of the coupled air and sea; Frankignoul and Hasselmann's
     * (1977, *Tellus* 29, 289-305) damping of sea-surface anomalies, two to six months, brackets it.
     */
    val RELAXATION_SECONDS: Double =
        EnergyBalance.MIXED_LAYER_HEAT_CAPACITY_J_PER_M2_C / EnergyBalance.SURFACE_EXCHANGE_W_PER_M2_C

    /**
     * How many cells of the solve grid span the narrowest Stommel layer.
     *
     * Two. The layer's velocity profile is `exp(-x/δ_S)`, and a central difference over a spacing Δ
     * reads it `sinh(q)/q` too fast, `q = Δ/δ_S`: 17.5% at one cell a layer, 4.2% at two. Two keeps
     * the boundary current's speed, and so how far its water gets in τ, within a twentieth.
     */
    private const val CELLS_ACROSS_STOMMEL_LAYER = 2.0

    /** Meters in a kilometer. */
    private const val METERS_PER_KM = 1_000.0

    /** A share of a fine cell below which an overlap is taken for an edge merely touched. */
    private const val TOUCHING_SHARE = 1e-6

    /** How far, in solve cells, a map cell looks for water when no corner around it is water. */
    private const val NEAREST_WATER_REACH_CELLS = 2

    /**
     * A sea with its temperature but without its currents: the base sea-surface temperature by
     * latitude and nothing else, no gyres and a zero anomaly everywhere.
     *
     * For the provisional climate, which runs before the ice is carved and only to say where the
     * ice is. See docs/DESIGN_LEDGER.md, H2, for the measured cost and the measured difference.
     */
    internal fun withoutCurrents(config: WorldGenConfig, sea: SeaLevelResult): OceanResult =
        generate(config.copy(ocean = config.ocean.copy(enabled = false)), sea)

    /**
     * Solves the surface circulation for a world and carries its temperature around it.
     *
     * [sea] supplies the land mask the gyres close against. The result's velocities are in meters a
     * second, its temperature in degrees Celsius, and its anomaly in degrees away from the mean of
     * the open water near its latitude (see [buildAnomaly]). With `OceanConfig.enabled` off, every
     * velocity and every anomaly is zero and the temperature is the bare latitude profile.
     *
     * The wind over the sea is the dry atmosphere's over the sea's own anomaly: the two are solved
     * in rounds until the anomaly settles ([AIR_SEA_SETTLED_SHARE]), so the cold water the trades
     * raise and the warm water the gyres carry heat the air the stress is read from.
     *
     * A solve that fails, on the processor, fails the stage with an
     * [OceanCirculation.OceanSolveFailure]: the processor is the reference, and there is nothing
     * truer to fall back to.
     */
    fun generate(config: WorldGenConfig, sea: SeaLevelResult): OceanResult =
        generateOcean(config, sea, notices = null) { zonal, base, anomaly, start -> processorRound(config, sea, zonal, base, anomaly, start) }

    /**
     * The same ocean, relaxed on [accelerator] when the reader has graphics acceleration on.
     *
     * The accelerator is asked only for relaxation passes; the stencils that go in and the residuals
     * that decide when to stop are the processor's own, so the two paths differ in arithmetic and
     * nothing else. A device that declines gets the reference passes instead, unless the generation
     * has been cancelled, which is asked before every batch either way.
     *
     * A solve relaxed on the device that fails the processor's own check (see [generate]) is solved
     * again on the processor from the start, as a device that declines is: the device's passes are a
     * way to the reference answer, and when they do not reach it the reference is still there.
     *
     * A sea and air that run their [MAX_AIR_SEA_ROUNDS] and stop with the anomaly still moving say
     * so to [notices] when handed them; the ocean is the same either way.
     */
    suspend fun generate(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        accelerator: OceanAccelerator?,
        notices: StageNotices? = null
    ): OceanResult {
        // The one graphics switch the interface offers lives in the erosion section, and governs
        // every stage that can leave the processor rather than erosion alone.
        val device = if (config.erosion.acceleration == Acceleration.GPU) accelerator else null
        if (device != null) {
            try {
                return generateOcean(config, sea, notices) { zonal, base, anomaly, start -> deviceRound(config, sea, zonal, base, anomaly, start, device) }
            } catch (failure: OceanCirculation.OceanSolveFailure) {
                // Falls through to the processor's solve below.
            }
        }
        return generateOcean(config, sea, notices) { zonal, base, anomaly, start -> cancellableRound(config, sea, zonal, base, anomaly, start) }
    }

    /**
     * One round of the sea under the air over [seaSurfaceAnomalyC] ([generateOcean]), relaxed on the
     * processor. Each round is a function of its own so that its solves, a few hundred megabytes on
     * the solve grid whatever the map, are let go when it returns and never held beside the next's.
     */
    private fun processorRound(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        baseTemperature: FloatField,
        seaSurfaceAnomalyC: FloatArray?,
        start: SolveStart?
    ): Round {
        val (across, down) = solveGrid(config.scale)
        val solved = circulateUnder(config, sea, zonal, annualStress(config, sea, across, down, seaSurfaceAnomalyC), start) { stencil, values, passes ->
            OceanCirculation.relax(stencil, values, passes)
            values
        }
        return Round(onTheMap(config, sea, zonal, solved, FloatField(config.width, config.height, baseTemperature.data.copyOf())), SolveStart(solved.stream, solved.temperatureC, solved.heatByRelaxation))
    }

    /** [processorRound], asking before every batch of passes whether the generation was cancelled. */
    private suspend fun cancellableRound(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        baseTemperature: FloatField,
        seaSurfaceAnomalyC: FloatArray?,
        start: SolveStart?
    ): Round {
        val (across, down) = solveGrid(config.scale)
        val solved = circulateUnder(config, sea, zonal, annualStress(config, sea, across, down, seaSurfaceAnomalyC), start) { stencil, values, passes ->
            currentCoroutineContext().ensureActive()
            OceanCirculation.relax(stencil, values, passes)
            values
        }
        return Round(onTheMap(config, sea, zonal, solved, FloatField(config.width, config.height, baseTemperature.data.copyOf())), SolveStart(solved.stream, solved.temperatureC, solved.heatByRelaxation))
    }

    /** [processorRound] relaxed on [device], which may decline a batch and give it back to the processor. */
    private suspend fun deviceRound(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        baseTemperature: FloatField,
        seaSurfaceAnomalyC: FloatArray?,
        start: SolveStart?,
        device: OceanAccelerator
    ): Round {
        val (across, down) = solveGrid(config.scale)
        val solved = circulateUnder(config, sea, zonal, annualStress(config, sea, across, down, seaSurfaceAnomalyC), start) { stencil, values, passes ->
            currentCoroutineContext().ensureActive()
            device.solve(stencil, values, passes)
                ?: run {
                    // A device that gave up because the generation was cancelled must not
                    // hand the rest of the solve to the processor: ask before falling back.
                    currentCoroutineContext().ensureActive()
                    OceanCirculation.relax(stencil, values, passes)
                    values
                }
        }
        return Round(onTheMap(config, sea, zonal, solved, FloatField(config.width, config.height, baseTemperature.data.copyOf())), SolveStart(solved.stream, solved.temperatureC, solved.heatByRelaxation))
    }

    /** One round's answer: the stage's result on the map, and where the next round's solves start. */
    private class Round(val result: OceanResult, val start: SolveStart)

    /**
     * The two solves on the solve grid, before anything is carried to the map: what the tests read
     * to hold the solves to their own tolerances and to the analytic answers.
     */
    internal class Circulation(
        val cellsAcross: Int,
        val cellsDown: Int,
        val cellWidthMeters: Double,
        val cellHeightMeters: Double,
        val isWater: BooleanArray,
        /** ψ, square meters a second. */
        val stream: FloatArray,
        val eastwardMps: FloatArray,
        val northwardMps: FloatArray,
        /** Degrees Celsius, zero on land. */
        val temperatureC: FloatArray,
        val flow: OceanCirculation.Solution,
        val heat: OceanCirculation.Solution,
        /** The year's mean wind stress on the sea, newtons a square meter, eastward and northward. */
        val stress: Stress,
        /**
         * The Ekman layer's vertical velocity at its base, meters a second, positive upward: the
         * divergence of its transport ([upwellingMps]). Zero on land, and everywhere with
         * `OceanConfig.upwelling` off.
         */
        val upwellingMps: FloatArray,
        /** Whether the heat was solved by [HEAT_RESCUE_PASSES]' relaxation alone, the cycle having failed it. */
        val heatByRelaxation: Boolean = false
    )

    private inline fun generateOcean(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        notices: StageNotices?,
        round: (ZonalClimate, FloatField, FloatArray?, SolveStart?) -> Round
    ): OceanResult {
        val cellsAcross = config.width
        val cellsDown = config.height
        val velocityX = FloatField(cellsAcross, cellsDown)
        val velocityY = FloatField(cellsAcross, cellsDown)
        val temperature = FloatField(cellsAcross, cellsDown)
        val anomaly = FloatField(cellsAcross, cellsDown)

        // The same energy balance the climate stage reads, solved again here rather than passed
        // in: this stage runs first, and a sea whose temperature came off a different curve from
        // the land's would put back the two rulers S1 spent a chunk removing.
        val zonal = ClimateStage.zonalClimate(config, sea)
        fillBaseTemperature(config, sea, zonal, temperature)
        if (!config.ocean.enabled) return OceanResult(velocityX, velocityY, temperature, anomaly)

        // The sea and the air over it, solved together: the first round's stress is the dry
        // atmosphere's over a sea at its latitudes' temperatures, and each round after reads the
        // atmosphere over the anomaly the round before left, whose shallow heating the cold water
        // cools and the warm water heats (BoundaryLayer), each round's solves starting from the last
        // round's answers.
        val area = rowAreas(down = config.height)
        var seaSurfaceAnomalyC: FloatArray? = null
        var made: OceanResult? = null
        var start: SolveStart? = null
        val changes = ArrayList<Double>()
        for (count in 0 until MAX_AIR_SEA_ROUNDS) {
            val solved = round(zonal, temperature, seaSurfaceAnomalyC, start)
            start = solved.start
            val result = solved.result
            made = result
            val change = seaSurfaceAnomalyC?.let { anomalyChangeShare(sea, area, config.width, it, result.anomaly.data) }
            if (change != null) changes += change
            seaSurfaceAnomalyC = result.anomaly.data
            if (change != null && change < AIR_SEA_SETTLED_SHARE) break
        }
        // Reported after the last round's solves, so a round that fails reports nothing and the
        // solve that replaces it speaks for itself.
        val lastChange = changes.lastOrNull()
        if (lastChange == null || lastChange >= AIR_SEA_SETTLED_SHARE) {
            notices?.unsettled(
                loop = "the sea and the air over it",
                cap = MAX_AIR_SEA_ROUNDS,
                capUnit = "rounds",
                measure = "the sea surface anomaly's change over the last round, as a share of its size",
                reached = lastChange ?: Double.NaN,
                settledBelow = AIR_SEA_SETTLED_SHARE
            )
        }
        roundListener?.invoke(changes)
        return checkNotNull(made)
    }

    /** Hears each world's air-sea rounds' changes ([anomalyChangeShare]), for the guards. */
    @kotlin.concurrent.Volatile
    internal var roundListener: ((List<Double>) -> Unit)? = null

    /**
     * The most rounds of the sea and the air over it a world solves: a ceiling and not a count,
     * twice the four the slowest standard world takes (`AirSeaEarthTest`). A world that takes them
     * all and has not settled keeps the last round's sea and says so to the stage's notices.
     */
    internal const val MAX_AIR_SEA_ROUNDS = 8

    /**
     * When the sea and the air have settled: a round moves the anomaly by under a hundredth of its
     * own size, about 0.006 C root mean square on the standard worlds, a fifteenth of the 0.09 to
     * 0.14 C each row's mean anomaly stands off zero by its own construction ([buildAnomaly]). The
     * loop's gain, each round's change over the one before, is about a tenth there, so the first
     * feedback round moves the anomaly by 6 to 10% and the next by under 2%.
     */
    internal const val AIR_SEA_SETTLED_SHARE = 0.01

    /** Each map row's area on the sphere, as `cos(latitude)`. */
    private fun rowAreas(down: Int): DoubleArray = DoubleArray(down) { cos(ClimateStage.latitudeOf(it, down) * PI / 180.0) }

    /**
     * How far the anomaly [next] moved from [last] (both degrees Celsius, row-major on the map), as
     * the area integral over the sea of the absolute change over that of [next]'s absolute value.
     */
    private fun anomalyChangeShare(sea: SeaLevelResult, rowArea: DoubleArray, cellsAcross: Int, last: FloatArray, next: FloatArray): Double {
        var moved = 0.0
        var size = 0.0
        for (cell in next.indices) {
            if (sea.isLand[cell]) continue
            val area = rowArea[cell / cellsAcross]
            moved += area * abs(next[cell] - last[cell])
            size += area * abs(next[cell])
        }
        return if (size > 0.0) moved / size else 0.0
    }

    /**
     * [solved] carried to the map's cells, over [baseTemperature], the bare latitude profile on the
     * water, with its anomaly built from it: the stage's result.
     */
    internal fun onTheMap(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        solved: Circulation,
        baseTemperature: FloatField
    ): OceanResult {
        val cellsDown = config.height
        val velocityX = FloatField(config.width, cellsDown)
        val velocityY = FloatField(config.width, cellsDown)
        val anomaly = FloatField(config.width, cellsDown)
        carryToMap(config, sea, solved, velocityX, velocityY, baseTemperature)
        val profileC = FloatArray(cellsDown) { row -> zonal.waterC(ClimateStage.latitudeOf(row, cellsDown), Season.ANNUAL) }
        buildAnomaly(config, sea, baseTemperature, profileC, anomaly)
        return OceanResult(velocityX, velocityY, baseTemperature, anomaly)
    }

    /** The circulation and its heat on the solve grid, under the year's stress. See [Circulation]. */
    internal inline fun circulate(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        relax: (OceanStencil, FloatArray, Int) -> FloatArray
    ): Circulation {
        val (across, down) = solveGrid(config.scale)
        return circulateUnder(config, sea, zonal, annualStress(config, sea, across, down), relax = relax)
    }

    /**
     * The most times the heat's solve is started again from where it stalled, a fresh shadow residual
     * each time ([circulateUnder]): a ceiling and not a count, three where the one stall measured
     * needed one, each start with the whole budget of iterations.
     */
    internal const val HEAT_SOLVE_RESTARTS = 3

    /**
     * Gauss-Seidel passes in each preconditioning of the heat's rescue ([circulateUnder]), the solve
     * by relaxation alone that takes over where the cycle fails: eight, four times the two the cycle
     * relaxes each way. On the three seas measured to fail the cycle (the 64-row worlds of the
     * link guard's settings, seeds 718106, 56433 and 127704), two passes a preconditioning took 390
     * to 483 iterations and 14.8 to 16.5 seconds, and eight took 98 to 119 iterations and 4.4 to 6.2
     * seconds, inside [OceanCirculation.MOST_CYCLES] with no restart.
     */
    internal const val HEAT_RESCUE_PASSES = 8

    /** The heat's solves in the order [circulateUnder] tries them, `true` for the rescue. */
    private val CYCLE_THEN_RESCUE = listOf(false, true)
    private val RESCUE_ONLY = listOf(true)

    /**
     * Where a round's two solves start: the stream function and the water's temperature an earlier
     * round left, on the solve grid, and whether that round's heat needed the rescue, so a round
     * after it does not spend the cycle's whole budget failing again first.
     */
    internal class SolveStart(val stream: FloatArray, val temperatureC: FloatArray, val heatByRelaxation: Boolean = false)

    /**
     * The circulation and its heat on the solve grid under a given [stress] on that grid, the
     * year's mean in [circulate] and whatever a guard asks for elsewhere. Both solves start from
     * [startFrom]'s answers where given, an earlier round's under a stress near this one, and stop at
     * the same tolerance either way.
     */
    internal inline fun circulateUnder(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        stress: Stress,
        startFrom: SolveStart? = null,
        relax: (OceanStencil, FloatArray, Int) -> FloatArray
    ): Circulation {
        val (across, down) = solveGrid(config.scale)
        val widthMeters = config.scale.worldWidthKm * METERS_PER_KM / across
        val heightMeters = worldHeightMeters(config.scale) / down
        val isWater = waterOn(config, sea, across, down)

        val flowLevels = OceanCirculation.levels(
            circulationStencil(config, curlForcing(stress, across, down, widthMeters, heightMeters), isWater, across, down),
            widthMeters, heightMeters, everyCellWater = true
        ) { coarseAcross, coarseDown, coarseWater ->
            circulationStencil(config, null, coarseWater, coarseAcross, coarseDown)
        }
        val flow = OceanCirculation.requireSolved(
            "the circulation",
            OceanCirculation.solveWithKrylovRescue(
                flowLevels, startFrom?.stream?.copyOf() ?: FloatArray(across * down), OceanCirculation.RESIDUAL_TOLERANCE, poleIsWall = true,
                bodies = null, relax
            ),
            OceanCirculation.RESIDUAL_TOLERANCE
        )
        val stream = flow.values
        val eastward = FloatArray(across * down)
        val northward = FloatArray(across * down)
        OceanCirculation.velocities(flowLevels.first(), stream, widthMeters, heightMeters, eastward, northward)

        val targetC = FloatArray(across * down)
        for (row in 0 until down) {
            val latitudeC = zonal.waterC(ClimateStage.latitudeOf(row, down), Season.ANNUAL)
            for (cell in row * across until (row + 1) * across) {
                if (isWater[cell]) targetC[cell] = latitudeC
            }
        }
        val floorMeters = floorDepthOn(config, sea, across, down)
        val risenC = subsurfaceTemperatures(config, zonal, stress, isWater, floorMeters, across, down, widthMeters)
        val upwelling = if (config.ocean.upwelling) {
            upwellingMps(stress, isWater, across, down, widthMeters, heightMeters)
        } else FloatArray(across * down)
        val renewal = renewal(zonal, upwelling, floorMeters, risenC, isWater, across, down)
        val entrainment = renewal.ratePerS
        val heatLevels = OceanCirculation.levels(
            OceanHeat.stencil(
                across, down, widthMeters, heightMeters, isWater, stream, targetC, RELAXATION_SECONDS, withTarget = true,
                diffusivityAt = { OceanHeat.diffusivity(it, config.scale.radiusMeters) },
                entrainmentPerS = entrainment, subsurfaceC = renewal.towardC
            ),
            widthMeters, heightMeters, everyCellWater = false
        ) { coarseAcross, coarseDown, coarseWater ->
            OceanHeat.stencil(
                coarseAcross, coarseDown,
                config.scale.worldWidthKm * METERS_PER_KM / coarseAcross, worldHeightMeters(config.scale) / coarseDown,
                coarseWater, resample(stream, across, down, coarseAcross, coarseDown),
                FloatArray(coarseAcross * coarseDown), RELAXATION_SECONDS, withTarget = false,
                diffusivityAt = { OceanHeat.diffusivity(it, config.scale.radiusMeters) },
                entrainmentPerS = coarseMean(entrainment, across, down, coarseAcross, coarseDown), subsurfaceC = null
            )
        }
        // BiCGSTAB's shadow residual is the one it starts with, and where the residual left loses
        // its overlap with it the iteration stalls short of the tolerance: on a world of 64 rows
        // whose tilt is twice Earth's the heat stood at 0.059 after the whole budget, and started
        // again from where it stalled, the residual left its new shadow, it settled in 89 more.
        // The rescue, for a sea the cycle cannot solve, and only there, so every sea the cycle
        // solves is the answer it was. The cycle's coarse grids are a correction the heat's operator
        // does not promise to take: on the link guard's 64-row world a current runs westward along
        // one row of solve cells against the polar coast for five hundred cells, its upstream
        // neighbor's weight 0.98 and each across the rows' 0.02, and there the cycle as an iteration
        // multiplies its residual by twenty to forty every twenty cycles at that row, with the
        // coarse water taken either way and with two grids as with seven; BiCGSTAB preconditioned by
        // it stalls at 0.86 and its restarts carry the residual to 981. Relaxation alone needs no
        // such promise: the operator exceeds its neighbors' weights by `1/τ` in every row, so
        // Gauss-Seidel on it converges, and as a preconditioner its own iteration's eigenvalues lie
        // inside the unit circle about one, which keeps the preconditioned operator off zero. From
        // the round's own start and not from where the cycle left it, which on that world was far
        // from any answer. One call of the solve for both, since each is written out in full where
        // it is called and a second would not fit the round's method.
        val heatBodies = OceanCirculation.waterBodies(isWater, across, down)
        var heatByRelaxation = false
        var heatSolved: OceanCirculation.Solution? = null
        for (rescue in if (startFrom?.heatByRelaxation == true) RESCUE_ONLY else CYCLE_THEN_RESCUE) {
            heatByRelaxation = rescue
            val levels = if (rescue) heatLevels.subList(0, 1) else heatLevels
            var solved: OceanCirculation.Solution? = null
            var restarts = 0
            while (true) {
                val from = solved?.values ?: startFrom?.temperatureC ?: targetC
                val next = OceanCirculation.solveByKrylov(
                    levels, from.copyOf(), OceanCirculation.RESIDUAL_TOLERANCE, poleIsWall = false, heatBodies,
                    singleGridPasses = if (rescue) HEAT_RESCUE_PASSES else OceanCirculation.PASSES_EACH_WAY, relax = relax
                )
                solved = next
                if (!(next.relativeResidual >= OceanCirculation.RESIDUAL_TOLERANCE && restarts < HEAT_SOLVE_RESTARTS &&
                        next.values.all { it.isFinite() })
                ) break
                restarts++
            }
            heatSolved = solved
            if (solved!!.relativeResidual < OceanCirculation.RESIDUAL_TOLERANCE && solved.values.all { it.isFinite() }) break
        }
        val heat = OceanCirculation.requireSolved("the sea's heat", checkNotNull(heatSolved), OceanCirculation.RESIDUAL_TOLERANCE)
        return Circulation(
            across, down, widthMeters, heightMeters, isWater, stream, eastward, northward, heat.values, flow, heat,
            stress, upwelling, heatByRelaxation
        )
    }

    /**
     * The grid both problems are solved on, as columns and rows: square cells on the ground at the
     * equator, two to the narrowest Stommel layer. The solve gives every row the equator's cell
     * width (`widthMeters`), where on the ground a cell is `cos(latitude)` of it; the latitude
     * correction is missing from the grid's metric.
     *
     * Sized by the physics and not by the map. The narrowest layer is `r/β` where β is largest, at
     * the equator, `2Ω/a`, so the rows are `π a / (r a / 4Ω)`, which is `4πΩ/r`: about 925 on any
     * planet that turns as Earth does, whatever its radius, since a larger planet has a wider
     * layer to resolve in proportion. Rounded up for the V-cycle, never coarser than asked.
     */
    internal fun solveGrid(scale: WorldScale): Pair<Int, Int> {
        val spacingMeters = narrowestStommelLayerMeters(scale) / CELLS_ACROSS_STOMMEL_LAYER
        val down = rowsForCycle(ceil(worldHeightMeters(scale) / spacingMeters).toInt())
        val across = (down / WorldScale.WORLD_HEIGHT_AS_SHARE_OF_WIDTH).roundToInt()
        return (across + (across and 1)) to down
    }

    /**
     * [rows] rounded up to a multiple of the power of two that halves it to at most sixteen, so the
     * V-cycle reaches a grid small enough to relax to convergence. Up, so the spacing is never
     * coarser than the one asked for; by at most one part in sixteen.
     */
    private fun rowsForCycle(rows: Int): Int {
        var step = 1
        while ((rows + step - 1) / step > OceanCirculation.COARSEST_ROWS * 2) step *= 2
        return (rows + step - 1) / step * step
    }

    /**
     * The narrowest Stommel layer anywhere, in meters: `r/β` where β is largest, at the equator,
     * `2Ω/a`. The subtropical gyres' western boundary currents reach the equator in this world's
     * belts, whose trades peak there.
     */
    fun narrowestStommelLayerMeters(scale: WorldScale): Double =
        BOTTOM_DRAG_PER_S / scale.planetaryVorticityGradientPerMeterSecond(0.0)

    private fun worldHeightMeters(scale: WorldScale): Double =
        scale.worldWidthKm * WorldScale.WORLD_HEIGHT_AS_SHARE_OF_WIDTH * METERS_PER_KM

    /**
     * Which cells of the solve grid are water: those every map cell they overlap is water.
     *
     * Conservative on purpose. The coast moves seaward by at most one solve cell, a few kilometers,
     * and in exchange a strip of land that is one map cell wide is always land on the solve grid
     * too, whichever grid is finer, so no current and no heat crosses it. A resampling of the coast
     * rather than a union of fixed blocks: the solve grid's cells do not line up with the map's.
     */
    internal fun waterOn(config: WorldGenConfig, sea: SeaLevelResult, across: Int, down: Int): BooleanArray {
        val cellsAcross = config.width
        val cellsDown = config.height
        val isWater = BooleanArray(across * down)
        val columnsPerCell = cellsAcross.toDouble() / across
        val rowsPerCell = cellsDown.toDouble() / down
        for (row in 0 until down) {
            val firstRow = floor(row * rowsPerCell + TOUCHING_SHARE).toInt()
            val lastRow = (ceil((row + 1) * rowsPerCell - TOUCHING_SHARE).toInt() - 1).coerceAtMost(cellsDown - 1)
            for (column in 0 until across) {
                val firstColumn = floor(column * columnsPerCell + TOUCHING_SHARE).toInt()
                val lastColumn = (ceil((column + 1) * columnsPerCell - TOUCHING_SHARE).toInt() - 1).coerceAtMost(cellsAcross - 1)
                var allWater = true
                for (mapRow in firstRow..lastRow) {
                    for (mapColumn in firstColumn..lastColumn) {
                        if (sea.isLand[mapRow * cellsAcross + mapColumn]) allWater = false
                    }
                }
                isWater[row * across + column] = allWater
            }
        }
        return isWater
    }

    /**
     * The circulation's problem on one grid: β per row and, on the finest grid, [forcing], the curl
     * of the stress over `ρ H` per cell ([curlForcing]); a coarse grid of the cycle has none.
     */
    private fun circulationStencil(
        config: WorldGenConfig,
        forcing: DoubleArray?,
        isWater: BooleanArray,
        across: Int,
        down: Int
    ): OceanStencil {
        val widthMeters = config.scale.worldWidthKm * METERS_PER_KM / across
        val heightMeters = worldHeightMeters(config.scale) / down
        val beta = DoubleArray(down) {
            config.scale.planetaryVorticityGradientPerMeterSecond(ClimateStage.latitudeOf(it, down).toDouble())
        }
        return OceanCirculation.stencil(
            across, down, widthMeters, heightMeters, isWater, beta, BOTTOM_DRAG_PER_S, forcing ?: DoubleArray(across * down)
        )
    }

    /** A wind stress on the solve grid, newtons a square meter, eastward and northward, per cell. */
    internal class Stress(val eastward: DoubleArray, val northward: DoubleArray)

    /**
     * The year's wind stress on the sea, on the solve grid, `rho_air C_D |W| W`: the climate's own
     * zonal-mean circulation in each calendar half ([HadleyCirculation], the surface wind the
     * boundary layer's pressure is built from), its stress averaged over the two halves, `|V| V` and
     * not the stress of the mean wind, so the trades of the winter cell and the summer cell each lay
     * their own stress; and with `ClimateConfig.pressureWinds` on, the stress the boundary layer's
     * own wind adds to it ([eddyStressOnMap]), read bilinearly from the map. The boundary layer reads
     * the energy balance's temperatures and no current, so the currents are not forced by a wind
     * their own warmth forced.
     */
    internal fun annualStress(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        across: Int,
        down: Int,
        seaSurfaceAnomalyC: FloatArray? = null
    ): Stress {
        val cellsAcross = config.width
        val cellsDown = config.height
        val eddy = if (config.climate.pressureWinds) eddyStressOnMap(config, sea, seaSurfaceAnomalyC) else null
        val eastward = DoubleArray(across * down)
        val northward = DoubleArray(across * down)
        val zonal = ClimateStage.zonalClimate(config, sea)
        val halves = listOf(true, false).map { julyHalf -> ClimateStage.beltWindOfRows(config, zonal, julyHalf, down) }
        val perHalf = PressureWind.AIR_DENSITY_KG_PER_M3 * DRAG_COEFFICIENT / halves.size
        parallelChunks(0, down) { startRow, endRow ->
            for (row in startRow until endRow) {
                var rowEastward = 0.0
                var rowNorthward = 0.0
                for (half in halves) {
                    val east = half.eastwardMps[row].toDouble()
                    val north = -half.southwardMps[row].toDouble()
                    val speed = sqrt(east * east + north * north)
                    rowEastward += perHalf * speed * east
                    rowNorthward += perHalf * speed * north
                }
                val mapRow = (row + 0.5f) * cellsDown / down - 0.5f
                for (column in 0 until across) {
                    val cell = row * across + column
                    eastward[cell] = rowEastward
                    northward[cell] = rowNorthward
                    if (eddy != null) {
                        val mapColumn = (column + 0.5f) * cellsAcross / across - 0.5f
                        eastward[cell] += sample(eddy.first, cellsAcross, cellsDown, mapColumn, mapRow)
                        northward[cell] += sample(eddy.second, cellsAcross, cellsDown, mapColumn, mapRow)
                    }
                }
            }
        }
        return Stress(eastward, northward)
    }

    /**
     * The stress the boundary layer's wind lays on the sea beyond its belts', on the map's grid,
     * newtons a square meter, eastward then northward: for each calendar half
     * `rho C_D (|V| V - |B| B)`, `V` the half's surface wind at the cell and `B` the half's
     * circulation there, and the mean of the two halves. Over open sea with no eddy pressure `V` is `B` and
     * this is zero, so it is the stress of the eddies alone, with the belts' wind it rides on.
     */
    private fun eddyStressOnMap(config: WorldGenConfig, sea: SeaLevelResult, seaSurfaceAnomalyC: FloatArray?): Pair<FloatArray, FloatArray> {
        val atmosphere = ClimateStage.atmosphere(config, sea, seaSurfaceAnomalyC)
        val cellsAcross = config.width
        val cellCount = cellsAcross * config.height
        val eastward = FloatArray(cellCount)
        val northward = FloatArray(cellCount)
        val perHalf = PressureWind.AIR_DENSITY_KG_PER_M3 * DRAG_COEFFICIENT * 0.5
        for (half in listOf(atmosphere.julyHalf, atmosphere.januaryHalf)) {
            parallelChunks(0, config.height) { startRow, endRow ->
                for (row in startRow until endRow) {
                    for (column in 0 until cellsAcross) {
                        val cell = row * cellsAcross + column
                        val beltEast = half.beltEastwardMps[cell].toDouble()
                        val beltNorth = -half.beltSouthwardMps[cell].toDouble()
                        val beltSpeed = sqrt(beltEast * beltEast + beltNorth * beltNorth)
                        val east = half.eastwardMps[cell].toDouble()
                        val north = -half.southwardMps[cell].toDouble()
                        val speed = sqrt(east * east + north * north)
                        eastward[cell] += (perHalf * (speed * east - beltSpeed * beltEast)).toFloat()
                        northward[cell] += (perHalf * (speed * north - beltSpeed * beltNorth)).toFloat()
                    }
                }
            }
        }
        return eastward to northward
    }

    /**
     * The circulation's right-hand side per cell, `curl_z τ / (ρ H)`, per second squared: the
     * stress's curl by central differences in meters, columns wrapping and the edge rows one-sided.
     */
    private fun curlForcing(stress: Stress, across: Int, down: Int, widthMeters: Double, heightMeters: Double): DoubleArray {
        val forcing = DoubleArray(across * down)
        val perDensityDepth = 1.0 / (SEAWATER_DENSITY_KG_PER_M3 * WIND_DRIVEN_LAYER_DEPTH_M)
        for (row in 0 until down) {
            val rowNorth = (row - 1).coerceAtLeast(0)
            val rowSouth = (row + 1).coerceAtMost(down - 1)
            val northToSouthMeters = (rowSouth - rowNorth) * heightMeters
            for (column in 0 until across) {
                val columnEast = if (column + 1 == across) 0 else column + 1
                val columnWest = if (column == 0) across - 1 else column - 1
                val dStressNorthDx = (stress.northward[row * across + columnEast] -
                    stress.northward[row * across + columnWest]) / (2.0 * widthMeters)
                // y runs north, and the row to the north is the one above.
                val dStressEastDy = (stress.eastward[rowNorth * across + column] -
                    stress.eastward[rowSouth * across + column]) / northToSouthMeters
                forcing[row * across + column] = (dStressNorthDx - dStressEastDy) * perDensityDepth
            }
        }
        return forcing
    }

    /**
     * `r`, the friction of the wind-driven surface layer on the water beneath it, per second:
     * (2 days)⁻¹ on a 50 m layer, Zebiak and Cane's (1987, *Mon. Wea. Rev.* 115, 2262-2278). It is
     * what keeps the layer's transport finite where `f` vanishes, so the equator needs no case of
     * its own.
     */
    internal const val SURFACE_LAYER_FRICTION_PER_S: Double = 1.0 / (2.0 * 86_400.0)

    /**
     * `h`, the depth of the mixed layer an upwelling entrains into, meters: the energy balance's own
     * fifty-meter slab ([EnergyBalance.MIXED_LAYER_DEPTH_M]).
     */
    internal const val MIXED_LAYER_DEPTH_M: Double = EnergyBalance.MIXED_LAYER_DEPTH_M

    /**
     * The surface layer's transport under a stress, square meters a second, eastward and northward:
     * the damped Ekman balance `M = τ (r - i f) / (ρ (r² + f²))` in complex form, with `r`
     * [SURFACE_LAYER_FRICTION_PER_S]. Where `f` is much larger than `r` this is Ekman's `τ/(ρf)`
     * to the right of the wind in the north and to the left in the south; on the equator it runs
     * down the wind at `τ/(ρr)`.
     */
    internal fun ekmanTransport(stressEast: Double, stressNorth: Double, latitudeDegrees: Double): Pair<Double, Double> {
        val coriolis = 2.0 * WorldScale.ROTATION_RATE_PER_S * sin(latitudeDegrees * PI / 180.0)
        val friction = SURFACE_LAYER_FRICTION_PER_S
        val perDensity = 1.0 / (SEAWATER_DENSITY_KG_PER_M3 * (friction * friction + coriolis * coriolis))
        return (friction * stressEast + coriolis * stressNorth) * perDensity to
            (friction * stressNorth - coriolis * stressEast) * perDensity
    }

    /**
     * The upward velocity at the Ekman layer's base, meters a second, per cell of the solve grid:
     * the divergence of [ekmanTransport], counted on the cells' faces. A face's transport is the
     * mean of the two cells' either side of it, and none crosses a face with land on either side or
     * a pole, so what the wind drives offshore along a coast rises in the water cells beside it,
     * exactly as much as leaves them. The coast's upwelling, the open ocean's and the equator's are
     * one law.
     */
    internal fun upwellingMps(
        stress: Stress,
        isWater: BooleanArray,
        across: Int,
        down: Int,
        widthMeters: Double,
        heightMeters: Double
    ): FloatArray {
        val eastward = DoubleArray(across * down)
        val northward = DoubleArray(across * down)
        for (row in 0 until down) {
            val latitude = ClimateStage.latitudeOf(row, down).toDouble()
            for (cell in row * across until (row + 1) * across) {
                val (east, north) = ekmanTransport(stress.eastward[cell], stress.northward[cell], latitude)
                eastward[cell] = east
                northward[cell] = north
            }
        }
        val upward = FloatArray(across * down)
        for (row in 0 until down) {
            for (column in 0 until across) {
                val cell = row * across + column
                if (!isWater[cell]) continue
                val eastCell = row * across + if (column + 1 == across) 0 else column + 1
                val westCell = row * across + if (column == 0) across - 1 else column - 1
                val outEast = if (isWater[eastCell]) (eastward[cell] + eastward[eastCell]) / 2.0 else 0.0
                val inWest = if (isWater[westCell]) (eastward[cell] + eastward[westCell]) / 2.0 else 0.0
                val outNorth = if (row > 0 && isWater[cell - across]) (northward[cell] + northward[cell - across]) / 2.0 else 0.0
                val inSouth = if (row + 1 < down && isWater[cell + across]) (northward[cell] + northward[cell + across]) / 2.0 else 0.0
                upward[cell] = ((outEast - inWest) / widthMeters + (outNorth - inSouth) / heightMeters).toFloat()
            }
        }
        return upward
    }

    /**
     * What the rising water does to the year's mean sea surface, per cell of the solve grid: the
     * rate it renews it, per second, [ratePerS], and the temperature it renews it toward, degrees
     * Celsius, [towardC], the heat equation's `R (T - T_toward)`; see [renewal].
     */
    internal class Renewal(val ratePerS: FloatArray, val towardC: FloatArray)

    /**
     * How the rising water renews the year's mean sea surface at each cell of the solve grid.
     *
     * **Only water from beneath counts.** Of the water rising into the mixed layer at `w⁺/h`, a
     * share `s` ([remoteShare] of the cell's accessible depth, [floorMeters]) comes from beneath it
     * at [risenC], and the rest is the column's own mixed layer, which renews the layer with itself
     * and changes nothing. So the renewal is `s w⁺/h` toward the risen water, and a sea whose floor
     * lies within the mixed layer has no term at all: a warm current's anomaly there is left as the
     * current made it. Water sinking out of the layer leaves at the layer's own temperature and
     * changes nothing either, so `w⁺` counts only rising.
     *
     * **Only the open months count; a closure.** The renewed water is the liquid mixed layer, and
     * where the sea freezes for part of the year it is open to the air only for the rest, the share
     * `o` of the year the energy balance's water is above the freezing point
     * ([ZonalClimate.openWaterShare]). In those months the layer relaxes toward its own open-month
     * water `T_open` ([ZonalClimate.openWaterC]) at `1/τ` and is renewed toward the risen water at
     * `e = s w⁺/h`, so it settles `eτ/(1 + eτ)` of the way from `T_open` to the risen water; the
     * ice months, whose surface is the ice's, are left as they were. The year's mean therefore
     * moves by `o eτ/(1 + eτ) (T_risen - T_open)`, and this is what the annual heat equation is
     * made to give: its renewal acts at the open share of the year's rate, `R = o e`, toward
     * `T_annual + (T_risen - T_open)(1 + oeτ)/(1 + eτ)`, whose steady state `Rτ/(1 + Rτ)` of the
     * way there is exactly that shift. So a year-round anomaly is damped only while the sea is
     * open, a sea frozen all year has no term, a sea never frozen has `R = e` toward the risen water
     * itself, and no sea is driven past what its open months allow: renewing the annual mean with
     * water at the freezing point at the year's full rate would warm a sea whose ice months sit
     * below it, and renewing it with the coldest month's water, the ice's surface, would cool it
     * through its ice.
     *
     * The closure assumes the open months relax at the same `τ` as the year and that the currents
     * carry the same anomaly all year, as the climate stage reads it; the seasons themselves are not
     * solved here.
     */
    internal fun renewal(
        zonal: ZonalClimate,
        upwellingMps: FloatArray,
        floorMeters: FloatArray,
        risenC: FloatArray,
        isWater: BooleanArray,
        across: Int,
        down: Int
    ): Renewal {
        val ratePerS = FloatArray(across * down)
        val towardC = FloatArray(across * down)
        for (row in 0 until down) {
            val latitude = ClimateStage.latitudeOf(row, down)
            val annualC = zonal.waterC(latitude, Season.ANNUAL).toDouble()
            val openShare = zonal.openWaterShare(latitude).toDouble()
            val openC = zonal.openWaterC(latitude).toDouble()
            for (cell in row * across until (row + 1) * across) {
                if (!isWater[cell]) continue
                val fromBeneathPerS = remoteShare(floorMeters[cell].toDouble()) *
                    maxOf(upwellingMps[cell].toDouble(), 0.0) / MIXED_LAYER_DEPTH_M
                val renewedInOpenMonths = fromBeneathPerS * RELAXATION_SECONDS
                ratePerS[cell] = (openShare * fromBeneathPerS).toFloat()
                // Written from the risen water so a sea that never freezes, whose open-month water
                // is its annual water to the bit, is renewed toward the risen water exactly.
                towardC[cell] = (risenC[cell] + (annualC - openC) +
                    (risenC[cell] - openC) * ((1.0 + openShare * renewedInOpenMonths) / (1.0 + renewedInOpenMonths) - 1.0)).toFloat()
            }
        }
        return Renewal(ratePerS, towardC)
    }

    /**
     * A rate per unit area on a coarse grid of the cycle: the mean of the fine cells each covers, as
     * a residual is carried down, so a coastal strip one fine cell wide keeps its total on every
     * grid, where a bilinear read would fall between its samples.
     */
    private fun coarseMean(fine: FloatArray, fineAcross: Int, fineDown: Int, coarseAcross: Int, coarseDown: Int): FloatArray {
        val coarse = OceanCirculation.restrict(DoubleArray(fine.size) { fine[it].toDouble() }, fineAcross, fineDown, coarseAcross, coarseDown)
        return FloatArray(coarse.size) { coarse[it].toFloat() }
    }

    /**
     * `T_sub`, the temperature of the water an upwelling brings up, degrees Celsius, at [latitude]:
     * the winter mixed layer's temperature at the latitude where that water's isopycnal outcrops
     * ([outcropLatitude]), from the energy balance's coldest month.
     *
     * **A closure, not a solved thermocline.** This generator's ocean has one layer and no vertical
     * structure, so the water beneath the mixed layer is not computed; what is prescribed is where it
     * came from. The ventilated thermocline (Luyten, Pedlosky and Stommel 1983, *J. Phys. Oceanogr.*
     * 13, 292-309) fills the subtropical gyre's upper thermocline with water that left the surface in
     * winter, poleward, at the latitude where its isopycnal meets the surface, and carried the winter
     * mixed layer's temperature down its pathway with it (Stommel 1979, *PNAS* 76, 3051-3055, the
     * mixed layer's "demon", is why it is the winter layer's). Mixing along the way is not modeled,
     * so the water arrives at its outcrop's temperature.
     *
     * **Density is temperature's alone**: salinity is taken to be uniform along each isopycnal's
     * path, so an isopycnal is an isotherm. On Earth salinity compensates part of the temperature on
     * many of these surfaces, so an isopycnal outcrops a little away from the isotherm's; the
     * closure's outcrop latitudes carry that error.
     *
     * [sourceDepthMeters] is the depth the water rises from, [UPWELLING_SOURCE_DEPTH_M] where the
     * sea is that deep; see [subsurfaceTemperatures] for a sea whose floor is shallower.
     */
    internal fun subsurfaceTemperatureC(
        zonal: ZonalClimate,
        latitude: Float,
        sourceDepthMeters: Double = UPWELLING_SOURCE_DEPTH_M
    ): Float = zonal.waterC(outcropLatitude(latitude, sourceDepthMeters), Season.WINTER)

    /**
     * Where the isopycnal through [depthMeters] beneath [latitude] meets the surface, in degrees,
     * same hemisphere: Luyten, Pedlosky and Stommel's eastern-boundary geometry. The depth is the
     * upwelling's source depth, [UPWELLING_SOURCE_DEPTH_M], unless another is asked for.
     *
     * In their ventilated zone potential vorticity `f/h` is kept along each subducted layer's path
     * and the total depth of the moving layers is kept along it too, so the interface under a layer
     * that outcropped at `f_o` lies at depth `(1 - f/f_o) H` wherever `f` is, with `H` the moving
     * layers' depth at the eastern boundary, taken as this ocean's [WIND_DRIVEN_LAYER_DEPTH_M].
     * Water found at depth `D` therefore outcropped where `f_o = f / (1 - D/H)`: at 100 m under a
     * 500 m thermocline, 38.7 degrees beneath 30.
     *
     * The subtropical gyre's isopycnals outcrop no further poleward than the gyre does, which is
     * where the belts' Ekman pumping changes sign, [SurfaceBelts.WESTERLY_BELT_CENTRE_DEGREES]; water
     * whose isopycnal would outcrop beyond it is the edge's own winter water, and poleward of that
     * edge, in the subpolar gyre, upwelled water is the latitude's own winter water. The mapping is
     * continuous there. Toward the equator `f` vanishes and so does the mapping's reach: this
     * geometry has no equatorial thermocline, and the equator takes the second closure of
     * [subsurfaceTemperatures] instead.
     */
    internal fun outcropLatitude(latitude: Float, depthMeters: Double = UPWELLING_SOURCE_DEPTH_M): Float {
        val fromEquator = abs(latitude)
        val gyreEdge = SurfaceBelts.WESTERLY_BELT_CENTRE_DEGREES
        if (fromEquator >= gyreEdge) return latitude
        val outcropSine = sin(fromEquator * PI / 180.0) / (1.0 - depthMeters / WIND_DRIVEN_LAYER_DEPTH_M)
        val outcrop = if (outcropSine >= sin(gyreEdge * PI / 180.0)) gyreEdge.toDouble() else asin(outcropSine) * 180.0 / PI
        return (if (latitude < 0f) -outcrop else outcrop).toFloat()
    }

    /**
     * `D`, the depth the water a coastal or open-ocean upwelling brings up comes from, meters: 100,
     * near the middle of the 41 to 182 m Weeks, Losch and Tziperman's (2023, arXiv 2312.04706)
     * experiments span from weak wind and strong stratification to strong wind and weak
     * stratification, the dependence He and Mahadevan (2021, *J. Geophys. Res. Oceans* 126) scale.
     * One depth for every upwelling: the model has no stratification to vary it with.
     */
    internal const val UPWELLING_SOURCE_DEPTH_M = 100.0

    /**
     * `T_sub` for every cell of the solve grid, degrees Celsius, zero on land: the ventilated
     * thermocline's water ([subsurfaceTemperatureC]) everywhere, and on the equator the water under
     * a thermocline the trades tilt ([equatorialDeepShare]).
     *
     * **The equator, a second closure.** The eastern-boundary geometry has no equator: there `f`
     * vanishes and the water at the source depth is the equator's own. Earth's cold tongue is two
     * things together. The trades push the warm upper layer west, so the thermocline is deep in the
     * west and shallow in the east, and the east's upwelling reaches through it; and the water
     * beneath it is subtropical water the subtropical cells carried there, subducted in the trades
     * and fed to the equatorial thermocline (McCreary and Lu 1994, *J. Phys. Oceanogr.* 24,
     * 466-497). So on the equator the risen water is the warm layer's, the closure's own value
     * there, where the source depth lies inside the layer, and the subducted water's
     * ([subtropicalCellC]) where it lies beneath, blended by [equatorialDeepShare]. The equatorial
     * dynamics hold within the equatorial deformation radius `sqrt(c/2β)`, 4a's own
     * ([OceanHeat.deformationRadiusMeters] at the equator, 131 km at this generator's radius), so
     * the blend's weight falls off as a Gaussian of that width from the equator, and a planet of
     * another size has its own band.
     *
     * **The floor.** Upwelled water cannot come from below the sea floor ([floorDepthMeters], per
     * cell, the deepest water within the upwelling's reach, [floorDepthOn]). Where that is shallower
     * than [UPWELLING_SOURCE_DEPTH_M] the source depth is that depth, in the outcrop mapping and in
     * the equatorial blend alike; how much of the rising water comes from beneath the mixed layer at
     * all is the renewal's business ([renewal], [remoteShare]).
     *
     * **Liquid water.** The energy balance's coldest month is its sea surface, and where the sea
     * freezes that surface is the ice's, whose two meters' capacity lets it fall far below the
     * freezing point of sea water. The water beneath ice sits at that freezing point
     * ([EnergyBalance.SEA_FREEZING_C]), so no risen water is colder: a physical bound on liquid sea
     * water, which the outcrop's winter reaches only where the sea there freezes.
     */
    internal fun subsurfaceTemperatures(
        config: WorldGenConfig,
        zonal: ZonalClimate,
        stress: Stress,
        isWater: BooleanArray,
        floorDepthMeters: FloatArray,
        across: Int,
        down: Int,
        widthMeters: Double
    ): FloatArray {
        val subsurfaceC = FloatArray(across * down)
        val thermoclineDepth = equatorialThermoclineDepths(stress, isWater, across, down, widthMeters)
        val deepC = subtropicalCellC(zonal)
        val bandMeters = OceanHeat.deformationRadiusMeters(0.0, config.scale.radiusMeters)
        for (row in 0 until down) {
            val latitude = ClimateStage.latitudeOf(row, down)
            val fromEquatorMeters = latitude * config.scale.metersPerDegreeLatitude
            val equatorialWeight = exp(-0.5 * (fromEquatorMeters / bandMeters) * (fromEquatorMeters / bandMeters))
            for (column in 0 until across) {
                val cell = row * across + column
                if (!isWater[cell]) continue
                val floorMeters = floorDepthMeters[cell].toDouble()
                val sourceMeters = minOf(UPWELLING_SOURCE_DEPTH_M, floorMeters)
                val ventilatedC = subsurfaceTemperatureC(zonal, latitude, sourceMeters).toDouble()
                val thermocline = thermoclineDepth[column]
                val remoteC = if (thermocline.isNaN()) ventilatedC
                else ventilatedC + equatorialWeight * deepShareAt(thermocline.toDouble(), sourceMeters) * (deepC - ventilatedC)
                subsurfaceC[cell] = maxOf(remoteC.toFloat(), EnergyBalance.SEA_FREEZING_C)
            }
        }
        return subsurfaceC
    }

    /**
     * How much of the rising water can come from beneath the mixed layer, 0 to 1, over a floor
     * [floorMeters] deep: none where the floor is within the mixed layer, whose rising water is its
     * own; all of it where the floor lies at or below the source depth; and in proportion to how much
     * of the layer between the mixed layer's base and the source depth lies above the floor between
     * the two. Upwelled water cannot come from below the sea floor, and water from the column's own
     * mixed layer renews the layer with itself ([renewal]).
     */
    internal fun remoteShare(floorMeters: Double): Double =
        ((floorMeters - MIXED_LAYER_DEPTH_M) / (UPWELLING_SOURCE_DEPTH_M - MIXED_LAYER_DEPTH_M)).coerceIn(0.0, 1.0)

    /**
     * The deepest water an upwelling can draw on at every cell of the solve grid, meters, capped at
     * [UPWELLING_SOURCE_DEPTH_M]; zero on land.
     *
     * Upwelled water cannot come from below the sea floor, but over a shelf it does not come from
     * beneath the shelf either: the wind's offshore transport at the surface is fed by an onshore
     * flow along the bottom from the shelf's edge, and what surfaces at the coast is water that
     * climbed the shelf (Lentz and Chapman 2004, *J. Phys. Oceanogr.* 34, 2444-2457). So within
     * [SeaConfig.shelfWidthKm] of water at least the source depth deep, the water can rise from the
     * whole source depth whatever the floor beneath the cell; farther than that, the reach falls off
     * with the same length as an exponential, toward the cell's own floor. The bottom flow that
     * feeds the rise comes through connected water, so the distance is measured through the map's
     * water alone, in kilometers at the equator's cell width ([FastMarchingDistance]; east-west it
     * overstates the ground by `1 / cos(latitude)`, and the latitude correction is missing): a sea
     * behind an isthmus
     * however narrow is as far from the deep water as the way round it by sea. A sea that holds no
     * deep water within a shelf's width of it by water, an inland sea or a shallow gulf, rises from
     * no deeper than its own floor, and a basin whose floor is within the mixed layer brings up
     * nothing but its own water ([remoteShare]). Read bilinearly over the map's water cells alone,
     * so a coast does not make its water shallower.
     */
    internal fun floorDepthOn(config: WorldGenConfig, sea: SeaLevelResult, across: Int, down: Int): FloatArray {
        val cellsAcross = config.width
        val cellsDown = config.height
        val mapWater = BooleanArray(sea.isLand.size) { !sea.isLand[it] }
        val floorMeters = FloatArray(sea.isLand.size) { cell ->
            if (sea.isLand[cell]) 0f else -config.scale.metresBelowShoreline(sea.relativeElevation.data[cell])
        }
        val distanceToDeepKm = FloatArray(floorMeters.size) { cell ->
            if (mapWater[cell] && floorMeters[cell] >= UPWELLING_SOURCE_DEPTH_M) 0f else FastMarchingDistance.UNREACHED
        }
        FastMarchingDistance.run(
            cellsAcross, cellsDown, distanceToDeepKm, mapWater,
            config.scale.cellWidthKm(cellsAcross), config.scale.cellHeightKm(cellsDown)
        )
        val reachKm = config.sea.shelfWidthKm
        val accessibleMeters = FloatArray(floorMeters.size) { cell ->
            if (!mapWater[cell]) 0f else {
                val ownMeters = minOf(floorMeters[cell].toDouble(), UPWELLING_SOURCE_DEPTH_M)
                val distanceKm = distanceToDeepKm[cell].toDouble()
                val reach = if (distanceKm <= reachKm) 1.0 else exp(-(distanceKm - reachKm) / reachKm)
                (ownMeters + (UPWELLING_SOURCE_DEPTH_M - ownMeters) * reach).toFloat()
            }
        }
        val depth = FloatArray(across * down)
        for (row in 0 until down) {
            val mapRow = (row + 0.5f) * cellsDown / down - 0.5f
            for (column in 0 until across) {
                val mapColumn = (column + 0.5f) * cellsAcross / across - 0.5f
                val read = sampleWater(accessibleMeters, mapWater, cellsAcross, cellsDown, mapColumn, mapRow)
                depth[row * across + column] = if (read.isNaN()) 0f else read
            }
        }
        return depth
    }

    /**
     * How much of the water rising at each column of the equator comes from beneath the
     * thermocline, 0 to 1, or NaN where the equator is land.
     *
     * The thermocline's depth `h` follows the trades' stress along each equatorial basin, from the
     * reduced-gravity balance `g' ∂h/∂x = τ_x / (ρ h)`: integrated from the basin's western shore,
     * `h² = H² + (2 / (ρ g')) (I(x) - I₀)`, with `I` the stress integrated eastward and `I₀` the
     * level set so the basin's warm layer keeps its volume, its mean `h` along the run being
     * [EQUATORIAL_THERMOCLINE_DEPTH_M], `H`. An easterly stress makes `I` fall eastward, and the
     * thermocline shoals toward the east; where `h²` would fall below zero the layer has surfaced,
     * and `h` is zero there, which the level is found with, so a surfaced end does not take volume
     * from the rest. The share drawn from
     * beneath is `(1 + tanh((D - h) / δ)) / 2`, with `D` [UPWELLING_SOURCE_DEPTH_M] and `δ`
     * [THERMOCLINE_HALF_THICKNESS_M]: a thermocline of finite thickness rather than a step, so the
     * cold tongue has no edge the grid could put there. A sea that runs round the world on the
     * equator has no western shore and no tilt, and its thermocline is `H` all the way round.
     */
    internal fun equatorialDeepShare(stress: Stress, isWater: BooleanArray, across: Int, down: Int, widthMeters: Double): FloatArray {
        val depths = equatorialThermoclineDepths(stress, isWater, across, down, widthMeters)
        return FloatArray(across) { column ->
            if (depths[column].isNaN()) Float.NaN else deepShareAt(depths[column].toDouble(), UPWELLING_SOURCE_DEPTH_M).toFloat()
        }
    }

    /** The equatorial thermocline's depth `h` at each column, meters, or NaN where the equator is land; see [equatorialDeepShare]. */
    internal fun equatorialThermoclineDepths(stress: Stress, isWater: BooleanArray, across: Int, down: Int, widthMeters: Double): FloatArray {
        val thermoclineMeters = FloatArray(across) { Float.NaN }
        val northRow = down / 2 - 1
        val southRow = down / 2
        val onEquator = BooleanArray(across) { isWater[northRow * across + it] && isWater[southRow * across + it] }
        val stressEast = DoubleArray(across) { (stress.eastward[northRow * across + it] + stress.eastward[southRow * across + it]) / 2.0 }
        val perStressLength = 2.0 / (SEAWATER_DENSITY_KG_PER_M3 * EQUATORIAL_REDUCED_GRAVITY_M_PER_S2)
        val firstLand = (0 until across).firstOrNull { !onEquator[it] }
        if (firstLand == null) {
            for (column in 0 until across) thermoclineMeters[column] = EQUATORIAL_THERMOCLINE_DEPTH_M.toFloat()
            return thermoclineMeters
        }
        var offset = 1
        while (offset <= across) {
            if (!onEquator[(firstLand + offset) % across]) { offset++; continue }
            val runStart = offset
            while (offset <= across && onEquator[(firstLand + offset) % across]) offset++
            val length = offset - runStart
            val integral = DoubleArray(length)
            var running = 0.0
            for (k in 0 until length) {
                val stressHere = stressEast[(firstLand + runStart + k) % across]
                integral[k] = running + stressHere * widthMeters / 2.0
                running += stressHere * widthMeters
            }
            val meanDepthSquared = EQUATORIAL_THERMOCLINE_DEPTH_M * EQUATORIAL_THERMOCLINE_DEPTH_M
            fun depthAt(k: Int, level: Double): Double = sqrt(maxOf(meanDepthSquared + perStressLength * (integral[k] - level), 0.0))
            // The level of `I` at which `h` is `H`, set so the run's mean `h` is `H`: raising it
            // lowers every `h`, so the mean falls monotonically from at least `H` at the least `I`
            // to at most `H` at the greatest, and halving that bracket finds it.
            var low = integral.min()
            var high = integral.max()
            repeat(LEVEL_HALVINGS) {
                val level = (low + high) / 2
                if ((0 until length).sumOf { depthAt(it, level) } / length > EQUATORIAL_THERMOCLINE_DEPTH_M) low = level else high = level
            }
            val level = (low + high) / 2
            for (k in 0 until length) thermoclineMeters[(firstLand + runStart + k) % across] = depthAt(k, level).toFloat()
        }
        return thermoclineMeters
    }

    /**
     * Halvings of the bracket [equatorialThermoclineDepths] searches for its level: 64 shrink it by
     * 2⁶⁴, past the 2⁵² a double resolves across its own width, so the level is found to a double's
     * precision and no halving is left to spare.
     */
    private const val LEVEL_HALVINGS = 64

    /**
     * The share of water rising from [sourceMeters] that comes from beneath a thermocline at
     * [thermoclineMeters]; see [equatorialDeepShare]. A floor shallower than the source depth lifts
     * the source with it, so over a floor above the thermocline little or nothing comes from beneath.
     */
    private fun deepShareAt(thermoclineMeters: Double, sourceMeters: Double): Double =
        (1.0 + tanh((sourceMeters - thermoclineMeters) / THERMOCLINE_HALF_THICKNESS_M)) / 2.0

    /**
     * The temperature of the water beneath the equatorial thermocline, degrees Celsius: subtropical
     * water the subtropical cells carried there (McCreary and Lu 1994), the winter mixed layer
     * where its isopycnal outcrops.
     *
     * A closure. The isopycnal is the one at the thermocline's base,
     * [EQUATORIAL_THERMOCLINE_BASE_M], the water that feeds the Equatorial Undercurrent and lies
     * beneath the whole of the transition the upwelling draws across; the subtropical cells take it
     * from beneath the latitude where the trades' own Ekman pumping into the thermocline is
     * strongest, [TRADE_SUBDUCTION_DEGREES]. Mapped through the ventilated thermocline's
     * eastern-boundary geometry ([outcropLatitude]; Luyten, Pedlosky and Stommel 1983), 200 m
     * beneath 15 degrees under a 500 m thermocline outcropped where `sin φ_o = sin 15° / 0.6`, at
     * 25.5 degrees, and the water arrives at that latitude's winter temperature. The isopycnal at
     * the source depth instead, 100 m beneath 15, outcropped at 18.9, too near the equator to be
     * the undercurrent's water: on Earth the water beneath the eastern thermocline lies some ten
     * degrees under the surface above it.
     */
    internal fun subtropicalCellC(zonal: ZonalClimate): Float =
        zonal.waterC(outcropLatitude(TRADE_SUBDUCTION_DEGREES, EQUATORIAL_THERMOCLINE_BASE_M), Season.WINTER)

    /**
     * Where the subtropical cells subduct, in degrees: where the trades' Ekman pumping is strongest,
     * half-way across the trade belt, 15. The belts' trade stress goes as `-cos²(3φ)`, whose
     * derivative, and so whose curl, is greatest in magnitude at `6φ = 90` degrees.
     */
    internal const val TRADE_SUBDUCTION_DEGREES = SurfaceBelts.TRADE_BELT_EDGE_DEGREES / 2f

    /**
     * The equatorial thermocline's mean depth, meters: 150, the mean depth of Zebiak and Cane's
     * (1987, *Mon. Wea. Rev.* 115, 2262-2278) reduced-gravity upper layer of the tropical Pacific.
     * A closure for a basin mean, which the trades then tilt: the warm layer's volume per meter of
     * the equator, which a tilt moves from east to west and does not change.
     */
    internal const val EQUATORIAL_THERMOCLINE_DEPTH_M = 150.0

    /**
     * `g'`, the reduced gravity across the equatorial thermocline, meters a second squared: `c²/H`,
     * 4a's first baroclinic wave speed ([OceanHeat.BAROCLINIC_WAVE_SPEED_M_PER_S], 2.64 m/s from
     * Chelton's equatorial deformation radius) over [EQUATORIAL_THERMOCLINE_DEPTH_M], 0.046. It is
     * the density contrast across the thermocline, 4.8 kg/m³ of sea water's 1,025, in the form a
     * one-layer model holds it; taken from the wave speed so the layer's waves and its tilt agree.
     */
    internal const val EQUATORIAL_REDUCED_GRAVITY_M_PER_S2: Double =
        OceanHeat.BAROCLINIC_WAVE_SPEED_M_PER_S * OceanHeat.BAROCLINIC_WAVE_SPEED_M_PER_S / EQUATORIAL_THERMOCLINE_DEPTH_M

    /**
     * Half the thermocline's thickness, meters: the `δ` of [equatorialDeepShare]'s `tanh`, 25, so
     * the transition from the warm layer's water to the subducted water spans about 50 m of source
     * depth. A stated transition, a third of [EQUATORIAL_THERMOCLINE_DEPTH_M], not a measured
     * thickness; it smooths the blend and sets how sharply the tongue's western edge falls off.
     */
    internal const val THERMOCLINE_HALF_THICKNESS_M = 25.0

    /**
     * The equatorial thermocline's base, meters: its mean depth [EQUATORIAL_THERMOCLINE_DEPTH_M]
     * and the whole transition beneath it, two of [THERMOCLINE_HALF_THICKNESS_M], 200.
     */
    internal const val EQUATORIAL_THERMOCLINE_BASE_M = EQUATORIAL_THERMOCLINE_DEPTH_M + 2 * THERMOCLINE_HALF_THICKNESS_M

    /** A field on one grid read bilinearly at every cell center of another covering the same map. */
    private fun resample(field: FloatArray, fromAcross: Int, fromDown: Int, toAcross: Int, toDown: Int): FloatArray {
        val result = FloatArray(toAcross * toDown)
        for (row in 0 until toDown) {
            val fromRow = (row + 0.5f) * fromDown / toDown - 0.5f
            for (column in 0 until toAcross) {
                val fromColumn = (column + 0.5f) * fromAcross / toAcross - 0.5f
                result[row * toAcross + column] = sample(field, fromAcross, fromDown, fromColumn, fromRow)
            }
        }
        return result
    }

    /** A per-cell field bilinearly at a fractional position between cell centers; columns wrap, rows clamp. */
    private fun sample(field: FloatArray, cellsAcross: Int, cellsDown: Int, column: Float, row: Float): Float {
        val left = floor(column).toInt()
        val acrossBlend = column - left
        val westColumn = ((left % cellsAcross) + cellsAcross) % cellsAcross
        val eastColumn = if (westColumn + 1 == cellsAcross) 0 else westColumn + 1
        val clampedRow = row.coerceIn(0f, (cellsDown - 1).toFloat())
        val above = minOf(clampedRow.toInt(), cellsDown - 1)
        val below = minOf(above + 1, cellsDown - 1)
        val downBlend = clampedRow - above
        val top = field[above * cellsAcross + westColumn] * (1f - acrossBlend) + field[above * cellsAcross + eastColumn] * acrossBlend
        val bottom = field[below * cellsAcross + westColumn] * (1f - acrossBlend) + field[below * cellsAcross + eastColumn] * acrossBlend
        return top * (1f - downBlend) + bottom * downBlend
    }

    /**
     * The solve grid's currents and temperature on the map's cells: the currents read bilinearly,
     * zero on the map's land; the temperature read bilinearly over the water corners alone,
     * renormalized, and where none of the four is water, from the nearest water cell within
     * [NEAREST_WATER_REACH_CELLS]; failing that the cell keeps its latitude's temperature.
     */
    private fun carryToMap(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        solved: Circulation,
        velocityX: FloatField,
        velocityY: FloatField,
        temperature: FloatField
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        val across = solved.cellsAcross
        val down = solved.cellsDown
        for (row in 0 until cellsDown) {
            val gridRow = (row + 0.5f) * down / cellsDown - 0.5f
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                if (sea.isLand[cell]) continue
                val gridColumn = (column + 0.5f) * across / cellsAcross - 0.5f
                velocityX.data[cell] = sample(solved.eastwardMps, across, down, gridColumn, gridRow)
                velocityY.data[cell] = -sample(solved.northwardMps, across, down, gridColumn, gridRow)
                val carried = sampleWater(solved.temperatureC, solved.isWater, across, down, gridColumn, gridRow)
                if (!carried.isNaN()) temperature.data[cell] = carried
            }
        }
    }

    /**
     * A field defined on water, read bilinearly at a fractional position with the land corners
     * left out and the weights renormalized over the water ones; where all four are land, the
     * nearest water cell's value within [NEAREST_WATER_REACH_CELLS], by distance in cells; NaN
     * beyond that.
     */
    private fun sampleWater(field: FloatArray, isWater: BooleanArray, across: Int, down: Int, column: Float, row: Float): Float {
        val left = floor(column).toInt()
        val acrossBlend = column - left
        val westColumn = ((left % across) + across) % across
        val eastColumn = if (westColumn + 1 == across) 0 else westColumn + 1
        val clampedRow = row.coerceIn(0f, (down - 1).toFloat())
        val above = minOf(clampedRow.toInt(), down - 1)
        val below = minOf(above + 1, down - 1)
        val downBlend = clampedRow - above
        var sum = 0f
        var weight = 0f
        fun add(cell: Int, cornerWeight: Float) {
            if (!isWater[cell] || cornerWeight <= 0f) return
            sum += field[cell] * cornerWeight
            weight += cornerWeight
        }
        add(above * across + westColumn, (1f - acrossBlend) * (1f - downBlend))
        add(above * across + eastColumn, acrossBlend * (1f - downBlend))
        add(below * across + westColumn, (1f - acrossBlend) * downBlend)
        add(below * across + eastColumn, acrossBlend * downBlend)
        if (weight > 0f) return sum / weight
        var nearest = Float.NaN
        var nearestDistance = Float.MAX_VALUE
        val centerColumn = (column + 0.5f).toInt()
        val centerRow = (row + 0.5f).toInt()
        for (rowOffset in -NEAREST_WATER_REACH_CELLS..NEAREST_WATER_REACH_CELLS) {
            val candidateRow = centerRow + rowOffset
            if (candidateRow < 0 || candidateRow >= down) continue
            for (columnOffset in -NEAREST_WATER_REACH_CELLS..NEAREST_WATER_REACH_CELLS) {
                val candidateColumn = ((centerColumn + columnOffset) % across + across) % across
                val cell = candidateRow * across + candidateColumn
                if (!isWater[cell]) continue
                val distance = (candidateRow - row) * (candidateRow - row) +
                    (centerColumn + columnOffset - column) * (centerColumn + columnOffset - column)
                if (distance < nearestDistance) {
                    nearestDistance = distance
                    nearest = field[cell]
                }
            }
        }
        return nearest
    }

    /**
     * Fills [temperature] with the bare latitude profile over water, in degrees Celsius, leaving
     * land untouched.
     */
    internal fun fillBaseTemperature(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        zonal: ZonalClimate,
        temperature: FloatField
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        for (row in 0 until cellsDown) {
            val latitudeTemperatureC = zonal.waterC(ClimateStage.latitudeOf(row, cellsDown), Season.ANNUAL)
            for (column in 0 until cellsAcross) {
                if (!sea.isLand[row * cellsAcross + column]) {
                    temperature.data[row * cellsAcross + column] = latitudeTemperatureC
                }
            }
        }
    }

    /**
     * Fills [anomaly] with each water cell's departure, in degrees Celsius, from the mean
     * temperature of the open water near its latitude. Land is left at zero. [profileC] is the
     * energy balance's sea-surface temperature for each map row, the profile the heat relaxes to.
     *
     * The departure from the zonal mean and not from the latitude profile, so the energy balance's
     * own meridional transport, which is the ocean's and the air's together, is not counted a
     * second time: the anomaly moves heat along a latitude and leaves its mean close to where it
     * was.
     *
     * Close to, not exactly: the currents' own zonal mean, the water's mean departure from the
     * profile, is taken over a band of latitude rather than one row, a Gaussian whose standard
     * deviation is the heat's own length `sqrt(K τ)`: the distance the eddies spread the water's
     * heat in the time the air takes to reset it, 140 km at 45 degrees and, at this generator's
     * radius of 1,910 km, 320 km at the equator (see [OceanHeat.diffusivity] and
     * [RELAXATION_SECONDS]). The water's temperature cannot change
     * faster than that across latitude, so a one-row mean that does is the coastline's cells
     * entering and leaving the row, not the water: on 969495 at 2048 the one-row mean fell 0.1
     * degrees a row, against the water's own 0.04, over the five rows where fifty coastal cells
     * left, and that step ran straight across every ocean on the map as a line along the row.
     * Putting each row's mean back to zero would put the line back, since the step is what the
     * row's mean is made of, so it is not done. What it leaves, on seeds 7 and 42 at 512 and 1024
     * and on 969495 at 2048: each row's mean anomaly 0.09 to 0.14 degrees root mean square and at
     * most 0.32 to 0.64; and on the four standard worlds at 512 the whole ocean's, by area, 0.012 to
     * 0.015 below zero. `OceanCurrentTest` holds the heat those stand for under a chosen tolerance
     * of 2% of the energy balance's own transport: they carry 0.03 to 1.27% of it.
     *
     * Only the departure is averaged over the band, and the profile is added back row by row, so
     * the profile's curvature is not averaged into the reference: averaged whole, the temperature
     * itself put each row's mean 0.3 degrees root mean square off zero and the whole ocean's 0.1.
     */
    internal fun buildAnomaly(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        temperature: FloatField,
        profileC: FloatArray,
        anomaly: FloatField
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        val rowHeightMeters = worldHeightMeters(config.scale) / cellsDown
        val departureSumC = DoubleArray(cellsDown)
        val waterCells = IntArray(cellsDown)
        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                if (!sea.isLand[cell]) {
                    departureSumC[row] += temperature.data[cell] - profileC[row]
                    waterCells[row]++
                }
            }
        }
        for (row in 0 until cellsDown) {
            if (waterCells[row] == 0) continue
            val latitude = ClimateStage.latitudeOf(row, cellsDown).toDouble()
            val spreadMeters = sqrt(OceanHeat.diffusivity(latitude, config.scale.radiusMeters) * RELAXATION_SECONDS)
            val spreadRows = spreadMeters / rowHeightMeters
            val reachRows = ceil(ZONAL_MEAN_REACH_IN_SPREADS * spreadRows).toInt()
            var weightedSumC = 0.0
            var weightedCells = 0.0
            for (other in maxOf(0, row - reachRows)..minOf(cellsDown - 1, row + reachRows)) {
                val rowsAway = (other - row) / spreadRows
                val weight = exp(-0.5 * rowsAway * rowsAway)
                weightedSumC += weight * departureSumC[other]
                weightedCells += weight * waterCells[other]
            }
            val zonalMeanC = profileC[row] + (weightedSumC / weightedCells).toFloat()
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                if (!sea.isLand[cell]) anomaly.data[cell] = temperature.data[cell] - zonalMeanC
            }
        }
    }

    /**
     * How far, in standard deviations, [buildAnomaly]'s Gaussian band reaches: a normal curve
     * holds all but 0.27% of its weight within three.
     */
    private const val ZONAL_MEAN_REACH_IN_SPREADS = 3.0
}
