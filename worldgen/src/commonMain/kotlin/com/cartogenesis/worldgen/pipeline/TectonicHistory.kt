package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GaussianBlur
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.noise.GroundLattice
import com.cartogenesis.worldgen.noise.PerlinNoise
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * TH1 prototype: the crust made by a history rather than by whole plates.
 *
 * A supercontinent of cratons welded along old sutures is broken up along those sutures, its
 * pieces carried apart by rigid rotations on the sphere, the ocean floor made between them where
 * they part and consumed where a plate goes under another, arcs grown on the overriding plate,
 * continents stacked where they meet. The state lives on a coarse equirectangular grid of
 * [HISTORY_CELL_KM] cells and is advected semi-Lagrangian: each cell asks every plate where its
 * ground was one step ago. What comes out is laid on the map grid with the fine structure the
 * history's strike gives it.
 */
internal object TectonicHistory {

    // ---------------------------------------------------------------------------------- figures

    /** The history grid's cell on the ground: the scale of a rift segment, not of a valley. */
    private const val HISTORY_CELL_KM = 80.0
    /** Time step of the advection, Myr. */
    private const val STEP_MYR = 5.0
    /** When the supercontinent began to break up, Myr ago (Pangea: about 200). */
    private const val BREAKUP_MYR_AGO = 200.0
    /** The rifting events after the first, Myr ago: Gondwana's, the South Atlantic's, the Tasman's. */
    private val LATER_RIFTS_MYR_AGO = doubleArrayOf(150.0, 100.0)
    /** Planet radius in km for velocities. */
    private const val CONTINENTAL_THICKNESS_KM = 41f
    private const val CRATON_THICKNESS_KM = 41f
    private const val OCEANIC_THICKNESS_KM = 7.1f
    /** A fresh arc's crust, km: thinner than a continent's, so it stands as islands. */
    private const val ARC_THICKNESS_KM = 18f
    /** Arc crust added per step at the arc's axis under a fully coupled trench, km. */
    private const val ARC_GROWTH_KM_PER_STEP = 2.5
    /** The decay time of an orogen's excess crust, Myr (TectonicsConfig.orogenDecayTimeYears). */
    private const val OROGEN_DECAY_MYR = 345.0
    /** Crust thicker than this flows sideways under its own weight (Tibet, the Altiplano). */
    private const val FLOW_THICKNESS_KM = 58f

    class Result(
        val plates: List<Plate>,
        val plateId: IntArray,
        val continentalShare: FloatArray,
        /** Crust thickness beyond the standard continental column, km, signed. */
        val extraThicknessKm: FloatArray,
        val seafloorAgeMyr: FloatArray,
        /** 0 active .. 1 craton, the crustAge convention. */
        val crustAge: FloatArray,
        val upliftMmPerYear: FloatArray,
        /** Relief laid on the platform by the belts, metres. */
        val beltReliefMetres: FloatArray,
        val boundaryDistanceCells: FloatArray,
        val nearestBoundaryType: IntArray,
        val nearestBoundaryClass: IntArray,
        val shelfWidthKm: FloatArray
    )

    private class HPlate(val id: Int, var axisX: Double, var axisY: Double, var axisZ: Double, var radPerMyr: Double) {
        fun omega(): DoubleArray = doubleArrayOf(axisX * radPerMyr, axisY * radPerMyr, axisZ * radPerMyr)
        fun setOmega(w: DoubleArray) {
            val n = sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2])
            if (n < 1e-12) { axisX = 0.0; axisY = 0.0; axisZ = 1.0; radPerMyr = 0.0; return }
            axisX = w[0] / n; axisY = w[1] / n; axisZ = w[2] / n; radPerMyr = n
        }
    }

    /** Orogeny kinds recorded per cell. */
    private const val KIND_NONE = 0
    private const val KIND_SUTURE = 1      // an assembly collision, pre-history
    private const val KIND_COLLISION = 2   // a collision during the history
    private const val KIND_ANDEAN = 3
    private const val KIND_ARC = 4
    private const val KIND_RIFT = 5
    private const val KIND_TERRANE = 6     // an accreted terrane's suture

    private class Grid(val cols: Int, val rows: Int, val cellKm: Double) {
        val n = cols * rows
        val x = DoubleArray(n); val y = DoubleArray(n); val z = DoubleArray(n)
        init {
            for (r in 0 until rows) {
                val lat = PI / 2 - (r + 0.5) / rows * PI
                for (c in 0 until cols) {
                    val lon = (c + 0.5) / cols * 2 * PI
                    val i = r * cols + c
                    x[i] = cos(lat) * cos(lon); y[i] = cos(lat) * sin(lon); z[i] = sin(lat)
                }
            }
        }
        fun cellOf(px: Double, py: Double, pz: Double): Int {
            val lat = asin(pz.coerceIn(-1.0, 1.0))
            var lon = atan2(py, px); if (lon < 0) lon += 2 * PI
            val r = ((PI / 2 - lat) / PI * rows).toInt().coerceIn(0, rows - 1)
            val c = (lon / (2 * PI) * cols).toInt().let { if (it >= cols) it - cols else it }
            return r * cols + c
        }
        fun rowOf(i: Int) = i / cols
    }

    /** Rodrigues rotation matrix about unit axis by angle. Row-major 3x3. */
    private fun rotation(ax: Double, ay: Double, az: Double, angle: Double): DoubleArray {
        val c = cos(angle); val s = sin(angle); val t = 1 - c
        return doubleArrayOf(
            t * ax * ax + c, t * ax * ay - s * az, t * ax * az + s * ay,
            t * ax * ay + s * az, t * ay * ay + c, t * ay * az - s * ax,
            t * ax * az - s * ay, t * ay * az + s * ax, t * az * az + c
        )
    }

    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]
    )
    private fun norm(a: DoubleArray): DoubleArray {
        val n = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); return if (n < 1e-15) a else doubleArrayOf(a[0] / n, a[1] / n, a[2] / n)
    }

    private fun hash01(seed: Long, index: Long): Double {
        val gamma = 0x9E3779B97F4A7C15UL.toLong()
        var z = (seed xor (index * gamma)) + gamma
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        z = z xor (z ushr 31)
        return ((z ushr 11).toDouble()) / (1L shl 53).toDouble()
    }

    // ---------------------------------------------------------------------------------- state

    private class State(n: Int) {
        var plate = IntArray(n) { -1 }
        var continental = BooleanArray(n)
        var thick = FloatArray(n) { OCEANIC_THICKNESS_KM }
        /** Formation age of the crust, Myr ago at the present (ocean floor: when it was made). */
        var bornMyrAgo = FloatArray(n)
        /** When the crust was last deformed, Myr ago; NaN where never. */
        var orogenyMyrAgo = FloatArray(n) { Float.NaN }
        var kind = IntArray(n)
        /** Which craton or terrane a piece of continent is; -1 for ocean floor. */
        var terrane = IntArray(n) { -1 }
        /** When the margin here rifted, Myr ago; NaN where it never did. */
        var riftMyrAgo = FloatArray(n) { Float.NaN }
        fun copyInto(o: State) {
            plate.copyInto(o.plate); continental.copyInto(o.continental); thick.copyInto(o.thick)
            bornMyrAgo.copyInto(o.bornMyrAgo); orogenyMyrAgo.copyInto(o.orogenyMyrAgo); kind.copyInto(o.kind)
            terrane.copyInto(o.terrane); riftMyrAgo.copyInto(o.riftMyrAgo)
        }
    }

    // ---------------------------------------------------------------------------------- run

    fun run(config: WorldGenConfig): Result {
        val startedNanos = kotlin.time.TimeSource.Monotonic.markNow()
        val scale = config.scale
        val radiusKm = scale.radiusMeters / 1000.0
        // A power of two, nearest the cell asked for: the grid is a WorldGenConfig grid for the lattices.
        val cols = run { var p = 64; while (p * 2 <= scale.worldWidthKm / HISTORY_CELL_KM * 1.414) p *= 2; p }
        val grid = Grid(cols, cols / 2, scale.worldWidthKm / cols)
        val n = grid.n

        // Target continental crust, as a share of map cells, as `drawPlates` reads it.
        val landShare = (1f - config.seaLevel).coerceIn(0f, 1f)
        val dryShare = (1f - config.tectonics.continentalCrustSubmergedShare).coerceIn(0.05f, 1f)
        val targetShare = (landShare / dryShare).coerceIn(0.05f, 0.95f)

        // The crust's area is not conserved by the history (collisions stack it, arcs add it), so
        // the supercontinent's area is found by running the history twice: once at the target, and
        // once scaled by what the first run lost or gained, so the present crust meets the target.
        // The crust's area is not conserved by the history (collisions stack it, arcs add it), and
        // the history is chaotic in its starting area, so a correction does not converge. The
        // prototype runs three starting areas and keeps the one whose present crust lands nearest
        // the target; the build balances crust production against loss instead.
        var sim: Simulated? = null
        var bestMiss = Float.MAX_VALUE
        var firstShare = 0f
        for (factor in floatArrayOf(0.84f, 0.93f, 1.02f)) {
            val candidate = simulate(config, grid, radiusKm, targetShare, (targetShare * factor).coerceIn(0.05f, 0.9f))
            val share = candidate.state.continental.count { it }.toFloat() / n
            if (factor == 0.93f) firstShare = share
            val miss = abs(share - targetShare)
            if (miss < bestMiss) { bestMiss = miss; sim = candidate }
        }
        val chosen = sim!!
        val state = chosen.state
        val plates = chosen.plates
        val presentThickening = chosen.presentThickening
        val cratonTotal = chosen.cratonCount
        run {
            val live = state.plate.distinct().size
            val cont = state.continental.count { it }
            println("TH1-history plates=${plates.size} live=$live continentalCells=$cont of ${state.continental.size} firstShare=$firstShare target=$targetShare historyMs=${startedNanos.elapsedNow().inWholeMilliseconds}")
        }
        // ---- onto the map grid ------------------------------------------------------------------
        val mapStarted = kotlin.time.TimeSource.Monotonic.markNow()
        return toMap(config, grid, state, plates, presentThickening, radiusKm, cratonTotal).also {
            println("TH1-history toMapMs=${mapStarted.elapsedNow().inWholeMilliseconds}")
        }
    }

    private class Simulated(val state: State, val plates: ArrayList<HPlate>, val presentThickening: FloatArray, val cratonCount: Int)

    private fun simulate(config: WorldGenConfig, grid: Grid, radiusKm: Double, targetShare: Float, superShare: Float): Simulated {
        val scale = config.scale
        val cols = grid.cols
        val n = grid.n
        val random = Random(config.seed * 2654435761L + 17)
        var state = State(n)
        var next = State(n)
        val plates = ArrayList<HPlate>()

        // ---- the supercontinent: cratons in a cap, welded along sutures ------------------------
        val center = randomUnit(random, maxAbsLat = 35.0)
        val cratonCount = 14
        val microCount = 3
        // Craton seeds: rejection-sampled inside a cap holding about the target area.
        val capCos = 1.0 - 2.0 * superShare * 1.15
        val seeds = ArrayList<DoubleArray>()
        var guard = 0
        while (seeds.size < cratonCount && guard++ < 100_000) {
            val p = randomUnit(random, 90.0)
            if (p[0] * center[0] + p[1] * center[1] + p[2] * center[2] < capCos) continue
            val minSep = 0.5 * acos(capCos.coerceIn(-1.0, 1.0)) / sqrt(cratonCount.toDouble())
            if (seeds.any { angle(it, p) < minSep }) continue
            seeds.add(p)
        }
        val cratonRadius = DoubleArray(seeds.size) { 0.75 + 0.5 * random.nextDouble() }
        val shapeNoise = PerlinNoise(config.seed * 31 + 7)
        val shapeLattice = GroundLattice(config.copy(width = cols, height = cols / 2), 3_000.0)
        // How far inside the union of craton discs each cell lies, warped: the supercontinent is
        // the top of this field, cut to the area.
        val inside = DoubleArray(n)
        val nearestCraton = IntArray(n)
        val warpNoise = PerlinNoise(config.seed * 31 + 11)
        val warpLattice = GroundLattice(config.copy(width = cols, height = cols / 2), 2_500.0)
        for (i in 0 until n) {
            val r = grid.rowOf(i); val c = i % cols
            val wx = 0.25 * warpNoise.fbm(warpLattice.x(c), warpLattice.y(r), 3, warpLattice.period, warpLattice.period)
            val wy = 0.25 * warpNoise.fbm(warpLattice.x(c) + 31.7f, warpLattice.y(r) + 17.3f, 3, warpLattice.period, warpLattice.period)
            val p = norm(doubleArrayOf(grid.x[i] + wx, grid.y[i] + wy, grid.z[i] + 0.5 * (wx - wy)))
            var best = -1e9; var second = -1e9; var bestK = 0
            val typical = acos(capCos.coerceIn(-1.0, 1.0)) / sqrt(seeds.size.toDouble()) * 1.6
            for (k in seeds.indices) {
                val v = 1.0 - angle(p, seeds[k]) / (typical * cratonRadius[k])
                if (v > best) { second = best; best = v; bestK = k } else if (v > second) second = v
            }
            nearestCraton[i] = bestK
            inside[i] = best + 0.35 * shapeNoise.fbm(shapeLattice.x(c), shapeLattice.y(r), 4, shapeLattice.period, shapeLattice.period)
        }
        val superCut = thresholdForShare(inside, superShare.toDouble())
        for (i in 0 until n) {
            if (inside[i] < superCut) continue
            state.continental[i] = true
            state.terrane[i] = nearestCraton[i]
            state.thick[i] = CRATON_THICKNESS_KM
            state.bornMyrAgo[i] = (1500 + 1500 * hash01(config.seed, nearestCraton[i].toLong())).toFloat()
            state.plate[i] = 0
        }
        // The sutures that welded the cratons: a band either side of each craton boundary carries
        // an assembly orogen of its own age, older than the breakup.
        val sutureAge = DoubleArray(seeds.size * seeds.size) { 300.0 + 350.0 * hash01(config.seed xor 0x5A7E, it.toLong()) }
        markSutures(grid, state, sutureAge, seeds.size)

        // Microcontinents and plateaus out in the ocean: slivers that will dock as terranes.
        for (m in 0 until microCount) {
            val p = randomUnit(random, 70.0)
            if (angle(p, center) < acos(capCos.coerceIn(-1.0, 1.0)) * 1.15) continue
            val radius = (300.0 + 500.0 * random.nextDouble()) / radiusKm
            val elongation = 1.5 + 2.0 * random.nextDouble()
            val axis = norm(cross(p, randomUnit(random, 90.0)))
            for (i in 0 until n) {
                val q = doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])
                val d = angle(p, q); if (d > radius * elongation) continue
                // Distance measured short across an axis and long along it.
                val along = abs(q[0] * axis[0] + q[1] * axis[1] + q[2] * axis[2])
                val across = sqrt(max(0.0, d * d - along * along))
                if ((along / (radius * elongation)).let { it * it } + (across / radius).let { it * it } < 1.0) {
                    state.continental[i] = true
                    state.terrane[i] = seeds.size + m
                    state.thick[i] = 30f
                    state.bornMyrAgo[i] = (400 + 600 * random.nextDouble()).toFloat()
                }
            }
        }

        // ---- the ocean's plates: seeds spread over the ocean, moving toward the continent -------
        val oceanPlateCount = max(4, config.tectonics.plateCount(scale) - 7)
        val oceanSeeds = farthestOceanSeeds(grid, state, oceanPlateCount, random)
        plates.add(HPlate(0, 0.0, 0.0, 1.0, 0.0))
        // The supercontinent itself drifts slowly.
        run {
            val w = norm(randomUnit(random, 90.0))
            plates[0].setOmega(doubleArrayOf(w[0], w[1], w[2]).map { it * 8.0 / radiusKm }.toDoubleArray())
        }
        for (k in oceanSeeds.indices) {
            val s = oceanSeeds[k]
            val toward = norm(cross(doubleArrayOf(s[0], s[1], s[2]), center))
            val wobble = randomUnit(random, 90.0)
            val axis = norm(doubleArrayOf(toward[0] + 0.5 * wobble[0], toward[1] + 0.5 * wobble[1], toward[2] + 0.5 * wobble[2]))
            val speed = 40.0 + 50.0 * random.nextDouble()
            plates.add(HPlate(k + 1, axis[0], axis[1], axis[2], speed / radiusKm))
        }
        // Ocean cells to the nearest ocean seed, warped; microcontinents ride the plate they sit on.
        for (i in 0 until n) {
            if (state.plate[i] == 0) continue
            var best = Double.MAX_VALUE; var bestK = 0
            val q = doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])
            for (k in oceanSeeds.indices) {
                val d = angle(q, oceanSeeds[k]) * (0.9 + 0.2 * hash01(config.seed + k, (i / 7).toLong()))
                if (d < best) { best = d; bestK = k }
            }
            state.plate[i] = bestK + 1
            if (!state.continental[i]) {
                state.thick[i] = OCEANIC_THICKNESS_KM
                state.bornMyrAgo[i] = (BREAKUP_MYR_AGO + (best * radiusKm / 35.0).coerceAtMost(90.0)).toFloat()
            }
        }

        // ---- the history ---------------------------------------------------------------------
        val events = (doubleArrayOf(BREAKUP_MYR_AGO) + LATER_RIFTS_MYR_AGO).sortedDescending()
        var eventIndex = 0
        val steps = (BREAKUP_MYR_AGO / STEP_MYR).roundToInt()
        val trenchOverriding = IntArray(n) { -1 }
        val trenchRate = FloatArray(n)
        val presentThickening = FloatArray(n)
        val couplingNoise = PerlinNoise(config.seed * 131 + 5)
        val segmentCoupling = segmentField(grid, config.seed, radiusKm)
        val trenchSubducting = IntArray(n) { -1 }
        val targetPlates = config.tectonics.plateCount(scale)
        val couplingLattice = GroundLattice(config.copy(width = cols, height = cols / 2), 1_400.0)
        val stepCollisions = HashMap<Long, Int>()
        val weldedTo = IntArray(256) { it }

        for (step in 0 until steps) {
            val myrAgo = BREAKUP_MYR_AGO - step * STEP_MYR
            // Rifting events fire at the top of their step.
            while (eventIndex < events.size && events[eventIndex] >= myrAgo - 1e-6) {
                rift(grid, state, plates, events[eventIndex], eventIndex, config.seed, radiusKm, targetShare)
                eventIndex++
                if (eventIndex == 1) disperse(grid, state, plates, radiusKm, center)
            }

            // Advect: each cell asks each plate where its ground was a step ago.
            // Read the last step's trenches before they are cleared: slab pull, and the plate count.
            if (step > 0 && step % REORGANIZE_EVERY_STEPS == 0) {
                reorganize(grid, state, plates, trenchSubducting, radiusKm, config.seed + step)
                splitToCount(grid, state, plates, targetPlates, config.seed + step * 7L, radiusKm, myrAgo)
            }
            val inverse = plates.map { p -> rotation(p.axisX, p.axisY, p.axisZ, -p.radPerMyr * STEP_MYR) }
            trenchOverriding.fill(-1)
            trenchSubducting.fill(-1)
            trenchRate.fill(0f)
            val nextPlate = next.plate
            nextPlate.fill(-1)
            val collisionPairs = LongArray(n) { -1L }
            parallelChunks(0, grid.rows) { r0, r1 ->
                val candidatePlate = IntArray(plates.size)
                val candidateSource = IntArray(plates.size)
                for (r in r0 until r1) for (c in 0 until cols) {
                    val i = r * cols + c
                    var count = 0
                    for (p in plates.indices) {
                        val m = inverse[p]
                        val sx = m[0] * grid.x[i] + m[1] * grid.y[i] + m[2] * grid.z[i]
                        val sy = m[3] * grid.x[i] + m[4] * grid.y[i] + m[5] * grid.z[i]
                        val sz = m[6] * grid.x[i] + m[7] * grid.y[i] + m[8] * grid.z[i]
                        val s = grid.cellOf(sx, sy, sz)
                        if (state.plate[s] == p) { candidatePlate[count] = p; candidateSource[count] = s; count++ }
                    }
                    if (count == 0) { nextPlate[i] = -1; continue }
                    // Continental crust does not go down; among the continents the larger piece
                    // keeps the surface and the other is stacked under it. Among ocean floors the
                    // youngest, lightest, stays up.
                    var winner = 0
                    var continents = 0
                    for (k in 0 until count) if (state.continental[candidateSource[k]]) continents++
                    for (k in 1 until count) {
                        val a = candidateSource[winner]; val b = candidateSource[k]
                        val better = when {
                            state.continental[b] != state.continental[a] -> state.continental[b]
                            state.continental[b] -> state.thick[b] > state.thick[a] ||
                                (state.thick[b] == state.thick[a] && candidatePlate[k] < candidatePlate[winner])
                            else -> state.bornMyrAgo[b] < state.bornMyrAgo[a]
                        }
                        if (better) winner = k
                    }
                    val s = candidateSource[winner]
                    nextPlate[i] = candidatePlate[winner]
                    next.continental[i] = state.continental[s]
                    var thick = state.thick[s]
                    next.bornMyrAgo[i] = state.bornMyrAgo[s]
                    next.orogenyMyrAgo[i] = state.orogenyMyrAgo[s]
                    next.kind[i] = state.kind[s]
                    next.terrane[i] = state.terrane[s]
                    next.riftMyrAgo[i] = state.riftMyrAgo[s]
                    if (count > 1) {
                        if (continents >= 2) {
                            // Stacked: the crust of the plate that went under thickens this one.
                            for (k in 0 until count) {
                                if (k == winner) continue
                                val o = candidateSource[k]
                                if (state.continental[o]) {
                                    thick += state.thick[o]
                                    collisionPairs[i] = pairKey(candidatePlate[winner], candidatePlate[k])
                                }
                            }
                            next.orogenyMyrAgo[i] = myrAgo.toFloat()
                            next.kind[i] = if (state.terrane[candidateSource[winner]] >= seeds.size ||
                                (0 until count).any { it != winner && state.terrane[candidateSource[it]] >= seeds.size }
                            ) KIND_TERRANE else KIND_COLLISION
                        } else {
                            // Ocean floor went down here: a trench, overridden by the winner.
                            trenchOverriding[i] = candidatePlate[winner]
                            for (k in 0 until count) if (k != winner) trenchSubducting[i] = candidatePlate[k]
                            var closing = 0.0
                            for (k in 0 until count) if (k != winner) {
                                closing = max(closing, closingRate(plates[candidatePlate[winner]], plates[candidatePlate[k]], grid, i, radiusKm))
                            }
                            trenchRate[i] = closing.toFloat()
                        }
                    }
                    next.thick[i] = thick
                }
            }
            // The gaps the plates opened are new ocean floor, given to the nearest plate: a ridge
            // midway between the two.
            fillGaps(grid, next, myrAgo - STEP_MYR / 2)
            // Weld continents that have been colliding: the smaller piece takes the larger's motion
            // once their closing has slowed; until then each step halves it.
            stepCollisions.clear()
            for (i in 0 until n) if (collisionPairs[i] >= 0) stepCollisions.merge(collisionPairs[i], 1, Int::plus)
            for ((key, count) in stepCollisions.entries.sortedBy { it.key }) {
                if (count < 3) continue
                val a = (key ushr 20).toInt(); val b = (key and 0xFFFFF).toInt()
                val contact = (0 until n).filter { collisionPairs[it] == key }
                slowOrWeld(grid, plates, next, a, b, radiusKm, contact)
            }
            // Arcs and Andean thickening behind this step's trenches.
            growArcs(grid, next, plates, radiusKm, trenchOverriding, trenchRate, segmentCoupling, couplingNoise, couplingLattice, cols,
                myrAgo, if (step == steps - 1) presentThickening else null)
            // Crust thicker than its strength allows spreads; old orogens wear down.
            spreadAndWear(grid, next)
            if (step % 8 == 0 || step == steps - 1) {
                var area = 0; var volume = 0.0
                for (i in 0 until n) if (next.continental[i]) { area++; volume += next.thick[i] }
                println("TH1-step $step myrAgo=$myrAgo continentalCells=$area volumeKm=${volume.toLong()} live=${next.plate.distinct().size}")
            }
            // Age the ocean floor and swap.
            val swap = state; state = next; next = swap
            state.copyInto(next)
        }

        return Simulated(state, plates, presentThickening, seeds.size)
    }

    // ---------------------------------------------------------------------------------- pieces

    private fun randomUnit(random: Random, maxAbsLat: Double): DoubleArray {
        while (true) {
            val z = 2 * random.nextDouble() - 1
            val lon = 2 * PI * random.nextDouble()
            val lat = asin(z) * 180 / PI
            if (abs(lat) > maxAbsLat) continue
            val r = sqrt(1 - z * z)
            return doubleArrayOf(r * cos(lon), r * sin(lon), z)
        }
    }

    private fun angle(a: DoubleArray, b: DoubleArray): Double =
        acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0))

    private fun thresholdForShare(values: DoubleArray, share: Double): Double {
        val sorted = values.sortedArrayDescending()
        val index = (share * sorted.size).toInt().coerceIn(0, sorted.size - 1)
        return sorted[index]
    }

    private fun pairKey(a: Int, b: Int): Long = (min(a, b).toLong() shl 20) or max(a, b).toLong()

    /** The craton boundaries inside the supercontinent, marked as old sutures with their ages. */
    private fun markSutures(grid: Grid, state: State, sutureAge: DoubleArray, cratons: Int) {
        val cols = grid.cols
        val seedsMask = FloatArray(grid.n) { JumpFloodDistance.INFINITE }
        val label = IntArray(grid.n) { -1 }
        for (i in 0 until grid.n) {
            if (!state.continental[i]) continue
            val r = i / cols; val c = i % cols
            val right = r * cols + (c + 1) % cols
            val down = if (r + 1 < grid.rows) i + cols else -1
            for (o in intArrayOf(right, down)) {
                if (o < 0 || !state.continental[o]) continue
                val a = state.terrane[i]; val b = state.terrane[o]
                if (a != b && a in 0 until cratons && b in 0 until cratons) {
                    seedsMask[i] = 0f; label[i] = min(a, b) * cratons + max(a, b)
                }
            }
        }
        JumpFloodDistance.run(grid.cols, grid.rows, seedsMask, label, 1.0)
        for (i in 0 until grid.n) {
            if (!state.continental[i] || label[i] < 0) continue
            val dKm = seedsMask[i] * grid.cellKm
            if (dKm > 260.0) continue
            val age = sutureAge[label[i]]
            // The collision thickened a band some 250 km either side; what is left of it now is
            // spent at the end, by its age.
            state.thick[i] += (15.0 * exp(-dKm / 160.0) * exp(-(age - BREAKUP_MYR_AGO) / OROGEN_DECAY_MYR)).toFloat()
            state.orogenyMyrAgo[i] = age.toFloat()
            state.kind[i] = KIND_SUTURE
        }
    }

    private fun farthestOceanSeeds(grid: Grid, state: State, count: Int, random: Random): List<DoubleArray> {
        val seeds = ArrayList<DoubleArray>()
        val best = DoubleArray(grid.n) { Double.MAX_VALUE }
        val ocean = (0 until grid.n).filter { !state.continental[it] && abs(grid.z[it]) < 0.9 }
        var pick = ocean[random.nextInt(ocean.size)]
        repeat(count) {
            val p = doubleArrayOf(grid.x[pick], grid.y[pick], grid.z[pick])
            seeds.add(p)
            var far = pick; var farD = -1.0
            for (i in ocean) {
                val d = angle(p, doubleArrayOf(grid.x[i], grid.y[i], grid.z[i]))
                if (d < best[i]) best[i] = d
                val jittered = best[i] * (0.8 + 0.4 * random.nextDouble())
                if (jittered > farD) { farD = jittered; far = i }
            }
            pick = far
        }
        return seeds
    }

    /** km/Myr at which plate b closes on plate a at cell i (positive closing). */
    private fun closingRate(a: HPlate, b: HPlate, grid: Grid, i: Int, radiusKm: Double): Double {
        val wa = a.omega(); val wb = b.omega()
        val w = doubleArrayOf(wb[0] - wa[0], wb[1] - wa[1], wb[2] - wa[2])
        val p = doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])
        val v = cross(w, p)
        return sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) * radiusKm
    }

    private fun fillGaps(grid: Grid, next: State, madeMyrAgo: Double) {
        val dist = FloatArray(grid.n) { if (next.plate[it] >= 0) 0f else JumpFloodDistance.INFINITE }
        val label = IntArray(grid.n) { if (next.plate[it] >= 0) it else -1 }
        if (label.all { it >= 0 }) return
        JumpFloodDistance.run(grid.cols, grid.rows, dist, label, 1.0)
        for (i in 0 until grid.n) {
            if (next.plate[i] >= 0) continue
            val from = label[i]
            next.plate[i] = if (from >= 0) next.plate[from] else 0
            next.continental[i] = false
            next.thick[i] = OCEANIC_THICKNESS_KM
            next.bornMyrAgo[i] = madeMyrAgo.toFloat().coerceAtLeast(0f)
            next.orogenyMyrAgo[i] = Float.NaN
            next.kind[i] = KIND_NONE
            next.terrane[i] = -1
            next.riftMyrAgo[i] = Float.NaN
        }
        // Floor made during this step is up to a step old by its end; ages are kept as time of
        // making, so the present age is bornMyrAgo directly. New floor is "made now"; the clock
        // below moves every cell's making time back as the present approaches.
    }

    private fun slowOrWeld(grid: Grid, plates: List<HPlate>, state: State, a: Int, b: Int, radiusKm: Double, contact: List<Int>) {
        if (a == b) return
        val wa = plates[a].omega(); val wb = plates[b].omega()
        val rel = doubleArrayOf(wb[0] - wa[0], wb[1] - wa[1], wb[2] - wa[2])
        val relRate = sqrt(rel[0] * rel[0] + rel[1] * rel[1] + rel[2] * rel[2]) * radiusKm
        // Count each plate's continent to know which is the smaller.
        var areaA = 0; var areaB = 0
        for (i in state.plate.indices) if (state.continental[i]) { if (state.plate[i] == a) areaA++ else if (state.plate[i] == b) areaB++ }
        val (big, small) = if (areaA >= areaB) a to b else b to a
        val smallCells = state.plate.count { it == small }
        val smallContinent = min(areaA, areaB)
        if (smallContinent < 0.3 * smallCells) {
            // A terrane on an ocean plate: scraped off and welded to the continent it hit, while
            // its plate goes on going down (the trench steps outboard of it).
            var cx = 0.0; var cy = 0.0; var cz = 0.0
            for (i in contact) { cx += grid.x[i]; cy += grid.y[i]; cz += grid.z[i] }
            val center = norm(doubleArrayOf(cx, cy, cz))
            val reach = 1_200.0 / radiusKm
            for (i in state.plate.indices) {
                if (state.plate[i] != small || !state.continental[i]) continue
                if (angle(center, doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])) < reach) {
                    state.plate[i] = big
                    if (state.kind[i] == KIND_NONE) state.kind[i] = KIND_TERRANE
                }
            }
            return
        }
        // Two continents: the closing halves each step as the thickened crust between them
        // resists it, and once it is slower than the plates' own creep they move as one plate (a
        // collision is short: buoyant crust will not go down). Until then the belt is active.
        if (relRate < 10.0) {
            for (i in state.plate.indices) if (state.plate[i] == small) state.plate[i] = big
            plates[small].setOmega(plates[big].omega())
        } else {
            val wBig = plates[big].omega(); val wSmall = plates[small].omega()
            plates[small].setOmega(doubleArrayOf(
                wBig[0] + 0.5 * (wSmall[0] - wBig[0]), wBig[1] + 0.5 * (wSmall[1] - wBig[1]), wBig[2] + 0.5 * (wSmall[2] - wBig[2])
            ))
        }
    }

    /**
     * Behind every trench, on the overriding plate: on continental crust the arc and the
     * fold-and-thrust belt behind it thicken the crust, in proportion to how fast the plates close
     * and to how strongly this stretch of margin is coupled; on ocean floor an island arc grows.
     */
    private fun growArcs(
        grid: Grid, state: State, plates: List<HPlate>, radiusKm: Double, trenchOverriding: IntArray, trenchRate: FloatArray, segmentCoupling: FloatArray,
        couplingNoise: PerlinNoise, couplingLattice: GroundLattice, cols: Int,
        myrAgo: Double, presentThickening: FloatArray?
    ) {
        val dist = FloatArray(grid.n) { if (trenchOverriding[it] >= 0) 0f else JumpFloodDistance.INFINITE }
        val label = IntArray(grid.n) { if (trenchOverriding[it] >= 0) it else -1 }
        if (label.all { it < 0 }) return
        JumpFloodDistance.run(grid.cols, grid.rows, dist, label, 1.0)
        for (i in 0 until grid.n) {
            val t = label[i]; if (t < 0) continue
            val dKm = dist[i] * grid.cellKm
            if (dKm > 650.0) continue
            if (state.plate[i] != trenchOverriding[t]) continue
            val rate = trenchRate[t].toDouble()   // km/Myr = mm/yr
            if (rate <= 0.0) continue
            val r = i / cols; val c = i % cols
            val coupling = (0.75 * segmentCoupling[i] + 0.25 * (0.5 + 0.5 * couplingNoise.fbm(couplingLattice.x(c), couplingLattice.y(r), 3,
                couplingLattice.period, couplingLattice.period))).toDouble().coerceIn(0.0, 1.0)
            if (state.continental[i]) {
                // How fast the upper plate itself runs at its trench: an upper plate advancing on
                // its trench is shortened (the Andes, as South America drifts west), one pulling
                // away from it is stretched behind its arc (the Basin and Range, the Aegean).
                val pi = doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])
                val pt = doubleArrayOf(grid.x[t], grid.y[t], grid.z[t])
                val dot = pt[0] * pi[0] + pt[1] * pi[1] + pt[2] * pi[2]
                val toTrench = norm(doubleArrayOf(pt[0] - dot * pi[0], pt[1] - dot * pi[1], pt[2] - dot * pi[2]))
                val v = cross(plates[state.plate[i]].omega(), pi)
                val trenchward = (v[0] * toTrench[0] + v[1] * toTrench[1] + v[2] * toTrench[2]) * radiusKm
                // The arc some 230 km in, the thrust belt some 430: two crests across the margin.
                val arc = exp(-((dKm - 230.0) / 80.0).let { it * it })
                val thrust = exp(-((dKm - 430.0) / 110.0).let { it * it })
                val shape = 0.5 * arc + 0.5 * thrust
                val dThick = if (trenchward > 0.0) {
                    // Shortened by a coupled share of the advance, over a belt some 350 km wide,
                    // plus the arc's own magma on top of it.
                    val shorteningKm = (0.08 + 0.42 * coupling * coupling) * trenchward * STEP_MYR
                    (CONTINENTAL_THICKNESS_KM * shorteningKm / 350.0 * shape * 1.6 + 0.25 * arc * coupling).toFloat()
                } else {
                    // Stretched behind the arc, thinning by the same arithmetic.
                    val extensionKm = 0.35 * (-trenchward) * STEP_MYR
                    val behind = exp(-((dKm - 420.0) / 150.0).let { it * it })
                    (-state.thick[i] * extensionKm / 400.0 * behind + 0.25 * arc * coupling).toFloat()
                }
                state.thick[i] = (state.thick[i] + dThick).coerceAtLeast(20f)
                if (dThick > 0.3f || dThick < -0.6f) {
                    state.orogenyMyrAgo[i] = myrAgo.toFloat()
                    state.kind[i] = if (dThick > 0f) KIND_ANDEAN else KIND_RIFT
                }
                presentThickening?.let { it[i] += max(0f, dThick) / STEP_MYR.toFloat() }
            } else {
                // An island arc, a crest some 180 km behind its trench.
                // The arc's crust builds up step by step on the ocean floor it stands on, so only an
                // arc a trench has fed for some tens of millions of years becomes islands.
                val arc = exp(-((dKm - 180.0) / 60.0).let { it * it })
                state.thick[i] += (ARC_GROWTH_KM_PER_STEP * arc * coupling).toFloat()
                if (state.thick[i] >= ARC_THICKNESS_KM) {
                    state.continental[i] = true
                    state.orogenyMyrAgo[i] = myrAgo.toFloat()
                    state.kind[i] = KIND_ARC
                    state.terrane[i] = 10_000 + trenchOverriding[t]
                    if (state.bornMyrAgo[i] > myrAgo) state.bornMyrAgo[i] = myrAgo.toFloat()
                }
                presentThickening?.let { it[i] += (arc * coupling * rate * 0.01).toFloat() }
            }
        }
    }

    /** Lateral flow of over-thick crust, and the slow loss of every orogen's root. */
    private fun spreadAndWear(grid: Grid, state: State) {
        val cols = grid.cols
        val thick = state.thick
        val decay = exp(-STEP_MYR / OROGEN_DECAY_MYR).toFloat()
        for (i in 0 until grid.n) {
            if (!state.continental[i]) continue
            val base = if (state.terrane[i] in 0 until 1000) CRATON_THICKNESS_KM else CONTINENTAL_THICKNESS_KM
            if (thick[i] > base) thick[i] = base + (thick[i] - base) * decay
        }
        repeat(5) {
            val copy = thick.copyOf()
            for (i in 0 until grid.n) {
                if (!state.continental[i] || copy[i] <= FLOW_THICKNESS_KM) continue
                val r = i / cols; val c = i % cols
                val excess = (copy[i] - FLOW_THICKNESS_KM) * 0.35f
                val neighbors = intArrayOf(r * cols + (c + 1) % cols, r * cols + (c + cols - 1) % cols,
                    if (r > 0) i - cols else -1, if (r + 1 < grid.rows) i + cols else -1)
                var share = 0
                for (o in neighbors) if (o >= 0 && state.continental[o] && copy[o] < copy[i]) share++
                if (share == 0) continue
                thick[i] -= excess
                for (o in neighbors) if (o >= 0 && state.continental[o] && copy[o] < copy[i]) thick[o] += excess / share
            }
        }
    }

    /**
     * A rifting event: every continental plate large enough splits in two along the sutures
     * between its cratons, the two halves given motions apart. The crust either side of the new
     * rift is thinned, which is what makes a margin a margin.
     */
    private fun rift(
        grid: Grid, state: State, plates: ArrayList<HPlate>, myrAgo: Double, event: Int,
        seed: Long, radiusKm: Double, targetShare: Float
    ) {
        val cols = grid.cols
        val totalContinent = state.continental.count { it }.toDouble()
        val plateIds = state.plate.indices.filter { state.continental[it] }.map { state.plate[it] }.distinct().sorted()
        val minShare = when (event) { 0 -> 0.0; 1 -> 0.33; else -> 0.25 }
        for (p in plateIds) {
            val cells = state.plate.indices.filter { state.plate[it] == p && state.continental[it] }
            if (cells.size < totalContinent * minShare || cells.size < 40) continue
            if (event >= 2 && hash01(seed xor 0x4F1F7, (event * 64 + p).toLong()) > 0.55) continue
            // The cratons this plate carries and which of them touch along a suture.
            val terranes = cells.map { state.terrane[it] }.filter { it in 0 until 1000 }.distinct().sorted()
            if (terranes.size < 2) continue
            val contact = HashMap<Long, Int>()
            for (i in cells) {
                val r = i / cols; val c = i % cols
                val right = r * cols + (c + 1) % cols
                val down = if (r + 1 < grid.rows) i + cols else -1
                for (o in intArrayOf(right, down)) {
                    if (o < 0 || state.plate[o] != p || !state.continental[o]) continue
                    val a = state.terrane[i]; val b = state.terrane[o]
                    if (a != b && a in 0 until 1000 && b in 0 until 1000) contact.merge(pairKey(a, b), 1, Int::plus)
                }
            }
            if (contact.isEmpty()) continue
            // A random spanning tree over the contacts, then the cut that splits the cells most
            // evenly, weighted by chance: the rift follows a suture all the way through.
            val size = HashMap<Int, Int>(); cells.forEach { size.merge(state.terrane[it], 1, Int::plus) }
            val edges = contact.keys.sortedBy { hash01(seed + event * 7919L, it) }
            val parent = HashMap<Int, Int>(); terranes.forEach { parent[it] = it }
            fun root(x: Int): Int { var a = x; while (parent[a] != a) a = parent[a]!!; return a }
            val tree = ArrayList<Long>()
            for (e in edges) {
                val a = (e ushr 20).toInt(); val b = (e and 0xFFFFF).toInt()
                val ra = root(a); val rb = root(b)
                if (ra != rb) { parent[ra] = rb; tree.add(e) }
            }
            var bestCut = -1L; var bestScore = -1.0; var bestSide: Set<Int> = emptySet()
            for (cut in tree) {
                // The side of the tree on one end of the cut.
                val side = HashSet<Int>(); val start = (cut ushr 20).toInt(); side.add(start)
                var grew = true
                while (grew) {
                    grew = false
                    for (e in tree) {
                        if (e == cut) continue
                        val a = (e ushr 20).toInt(); val b = (e and 0xFFFFF).toInt()
                        if (a in side && b !in side) { side.add(b); grew = true }
                        if (b in side && a !in side) { side.add(a); grew = true }
                    }
                }
                val one = side.sumOf { size[it] ?: 0 }.toDouble()
                val balance = min(one, cells.size - one) / cells.size
                val score = balance * (0.6 + 0.4 * hash01(seed xor 0xC07, cut + event))
                if (score > bestScore) { bestScore = score; bestCut = cut; bestSide = side }
            }
            if (bestCut < 0 || bestScore < 0.12) continue
            // The new plate: the cut-off side, and the ocean floor nearer it than the rest.
            val newId = plates.size
            val parentPlate = plates[p]
            plates.add(HPlate(newId, 0.0, 0.0, 1.0, 0.0))
            for (i in state.plate.indices) {
                if (state.plate[i] == p && state.continental[i] && state.terrane[i] in bestSide) state.plate[i] = newId
            }
            // The plate's ocean floor goes with the continent it is nearer.
            val dist = FloatArray(grid.n) { JumpFloodDistance.INFINITE }
            val label = IntArray(grid.n) { -1 }
            for (i in 0 until grid.n) if ((state.plate[i] == p || state.plate[i] == newId) && state.continental[i]) { dist[i] = 0f; label[i] = state.plate[i] }
            JumpFloodDistance.run(grid.cols, grid.rows, dist, label, 1.0)
            for (i in 0 until grid.n) if (state.plate[i] == p && !state.continental[i] && label[i] == newId) state.plate[i] = newId
            // Motions apart, about the parent's.
            val ca = centroid(grid, state, p); val cb = centroid(grid, state, newId)
            val speedA = (12.0 + 18.0 * hash01(seed, (event * 31 + p).toLong())) / radiusKm
            val speedB = (15.0 + 30.0 * hash01(seed, (event * 31 + newId).toLong())) / radiusKm
            val poleA = norm(cross(cb, ca)); val poleB = norm(cross(ca, cb))
            val w0 = parentPlate.omega()
            val twistA = randomTwist(seed, newId * 3L + 1); val twistB = randomTwist(seed, newId * 3L + 2)
            parentPlate.setOmega(doubleArrayOf(
                w0[0] + speedA * (poleA[0] + twistA[0]), w0[1] + speedA * (poleA[1] + twistA[1]), w0[2] + speedA * (poleA[2] + twistA[2])
            ))
            plates[newId].setOmega(doubleArrayOf(
                w0[0] + speedB * (poleB[0] + twistB[0]), w0[1] + speedB * (poleB[1] + twistB[1]), w0[2] + speedB * (poleB[2] + twistB[2])
            ))
            // Thin the crust either side of the rift: a margin is stretched continent.
            val rDist = FloatArray(grid.n) { JumpFloodDistance.INFINITE }
            val rLabel = IntArray(grid.n) { -1 }
            for (i in 0 until grid.n) {
                if (!state.continental[i]) continue
                val pi = state.plate[i]; if (pi != p && pi != newId) continue
                val r = i / cols; val c = i % cols
                val nbs = intArrayOf(r * cols + (c + 1) % cols, r * cols + (c + cols - 1) % cols,
                    if (r > 0) i - cols else -1, if (r + 1 < grid.rows) i + cols else -1)
                for (o in nbs) if (o >= 0 && state.continental[o] && (state.plate[o] == p || state.plate[o] == newId) && state.plate[o] != pi) {
                    rDist[i] = 0f; rLabel[i] = i
                }
            }
            JumpFloodDistance.run(grid.cols, grid.rows, rDist, rLabel, 1.0)
            for (i in 0 until grid.n) {
                if (!state.continental[i] || rLabel[i] < 0) continue
                val dKm = rDist[i] * grid.cellKm
                if (dKm > 300.0) continue
                // Stretching factor falling from about four at the break to one inland.
                val beta = 1.0 + 3.0 * exp(-dKm / 65.0)
                state.thick[i] = (state.thick[i] / beta).toFloat()
                if (state.riftMyrAgo[i].isNaN()) state.riftMyrAgo[i] = myrAgo.toFloat()
                if (dKm < 120.0 && state.kind[i] != KIND_SUTURE) state.kind[i] = KIND_RIFT
            }
        }
        // A failed arm: one more suture per large plate thinned but not opened (an aulacogen).
    }

    private fun randomTwist(seed: Long, key: Long): DoubleArray {
        val a = hash01(seed xor 0x7A157, key) * 2 - 1
        val b = hash01(seed xor 0x7A158, key) * 2 - 1
        val c = hash01(seed xor 0x7A159, key) * 2 - 1
        return doubleArrayOf(0.2 * a, 0.2 * b, 0.2 * c)
    }

    private fun centroid(grid: Grid, state: State, plate: Int): DoubleArray {
        var sx = 0.0; var sy = 0.0; var sz = 0.0
        for (i in 0 until grid.n) if (state.plate[i] == plate && state.continental[i]) { sx += grid.x[i]; sy += grid.y[i]; sz += grid.z[i] }
        return norm(doubleArrayOf(sx, sy, sz))
    }

    /**
     * Slab pull: an ocean plate moves toward the trenches it goes down, faster the more of its
     * edge is sinking (Forsyth and Uyeda 1975).
     */
    private fun reorganize(grid: Grid, state: State, plates: List<HPlate>, trenchSubducting: IntArray, radiusKm: Double, seed: Long) {
        for (p in plates.indices) {
            var cells = 0; var continent = 0
            var sx = 0.0; var sy = 0.0; var sz = 0.0
            var tx = 0.0; var ty = 0.0; var tz = 0.0; var trench = 0
            for (i in 0 until grid.n) {
                if (state.plate[i] == p) {
                    cells++; if (state.continental[i]) continent++
                    sx += grid.x[i]; sy += grid.y[i]; sz += grid.z[i]
                }
                if (trenchSubducting[i] == p) { tx += grid.x[i]; ty += grid.y[i]; tz += grid.z[i]; trench++ }
            }
            if (cells == 0 || continent > 0.3 * cells || trench < 3) continue
            val c = norm(doubleArrayOf(sx, sy, sz)); val t = norm(doubleArrayOf(tx, ty, tz))
            val pole = norm(cross(c, t))
            // Faster the more of the plate's edge is sinking: trench cells against the plate's
            // perimeter, as the square root of its area stands for it.
            val slabShare = (trench / sqrt(cells.toDouble()) / 2.0).coerceIn(0.0, 1.0)
            val speed = (30.0 + 60.0 * slabShare) / radiusKm
            val old = plates[p].omega()
            plates[p].setOmega(doubleArrayOf(
                0.5 * old[0] + 0.5 * speed * pole[0], 0.5 * old[1] + 0.5 * speed * pole[1], 0.5 * old[2] + 0.5 * speed * pole[2]
            ))
        }
    }

    private const val REORGANIZE_EVERY_STEPS = 6

    /** After the first breakup, every continent also moves away from where the supercontinent stood. */
    private fun disperse(grid: Grid, state: State, plates: List<HPlate>, radiusKm: Double, center: DoubleArray) {
        for (p in plates.indices) {
            var continent = 0
            for (i in 0 until grid.n) if (state.plate[i] == p && state.continental[i]) continent++
            if (continent < 20) continue
            val c = centroid(grid, state, p)
            val pole = norm(cross(center, c))
            val speed = 32.0 / radiusKm
            val old = plates[p].omega()
            plates[p].setOmega(doubleArrayOf(old[0] + speed * pole[0], old[1] + speed * pole[1], old[2] + speed * pole[2]))
        }
    }

    /**
     * Keeps the planet's plate count: while there are fewer live plates than the planet's area asks
     * for, the largest mostly-oceanic plate is split in two along a warped bisector, the halves given
     * motions apart, so a new ridge opens (a ridge jump, a microplate).
     */
    private fun splitToCount(grid: Grid, state: State, plates: ArrayList<HPlate>, target: Int, seed: Long, radiusKm: Double, myrAgo: Double) {
        repeat(6) {
            val cells = IntArray(plates.size)
            for (i in 0 until grid.n) { val p = state.plate[i]; if (p >= 0) cells[p]++ }
            val live = cells.count { it > 0 }
            var big = 0
            for (p in plates.indices) if (cells[p] > cells[big]) big = p
            // Earth's largest plate, the Pacific, is a fifth of the surface (Bird 2003); a plate
            // past a quarter, or a planet short of plates, is split.
            if (live >= target && cells[big] < MAX_PLATE_SHARE * grid.n) return
            if (cells[big] < 400) return
            val members = (0 until grid.n).filter { state.plate[it] == big }
            // The plate's continents as separate pieces: a plate that welded several of them is
            // split along the ocean between them, which is where the next ocean opens.
            val piece = IntArray(grid.n) { -1 }
            val pieceSize = ArrayList<Int>()
            for (start in members) {
                if (!state.continental[start] || piece[start] >= 0) continue
                val id = pieceSize.size; var size = 0
                val stack = ArrayList<Int>(); stack.add(start); piece[start] = id
                while (stack.isNotEmpty()) {
                    val c = stack.removeAt(stack.size - 1); size++
                    val r = c / grid.cols; val col = c % grid.cols
                    for (o in intArrayOf(r * grid.cols + (col + 1) % grid.cols, r * grid.cols + (col + grid.cols - 1) % grid.cols,
                        if (r > 0) c - grid.cols else -1, if (r + 1 < grid.rows) c + grid.cols else -1)) {
                        if (o >= 0 && piece[o] < 0 && state.plate[o] == big && state.continental[o]) { piece[o] = id; stack.add(o) }
                    }
                }
                pieceSize.add(size)
            }
            val bigPieces = pieceSize.indices.filter { pieceSize[it] >= 0.02 * members.size }
            if (bigPieces.size < 2 && pieceSize.sum() > 0.3 * state.continental.count { it }) {
                // One welded continent holding the plate together: it rifts again along its sutures,
                // the youngest weakness it has (Wilson's reopening).
                val before = plates.size
                rift(grid, state, plates, myrAgo, 1, seed, radiusKm, 0f)
                if (plates.size > before) return@repeat
            }
            val newId = plates.size
            val pb: DoubleArray; val pc: DoubleArray
            if (bigPieces.size >= 2) {
                fun centroidOf(id: Int): DoubleArray {
                    var x = 0.0; var y = 0.0; var z = 0.0
                    for (i in members) if (piece[i] == id) { x += grid.x[i]; y += grid.y[i]; z += grid.z[i] }
                    return norm(doubleArrayOf(x, y, z))
                }
                val centroids = bigPieces.associateWith { centroidOf(it) }
                val first = bigPieces.maxByOrNull { pieceSize[it] }!!
                val second = bigPieces.maxByOrNull { angle(centroids.getValue(first), centroids.getValue(it)) }!!
                pb = centroids.getValue(first); pc = centroids.getValue(second)
                val group = IntArray(pieceSize.size) { id ->
                    val c = if (id in centroids) centroids.getValue(id) else null
                    if (c != null && angle(c, pc) < angle(c, pb)) 1 else 0
                }
                // Every cell of the plate goes with its nearest continent's group.
                val dist = FloatArray(grid.n) { JumpFloodDistance.INFINITE }
                val label = IntArray(grid.n) { -1 }
                for (i in members) if (piece[i] >= 0 && pieceSize[piece[i]] >= 0.02 * members.size) { dist[i] = 0f; label[i] = group[piece[i]] }
                JumpFloodDistance.run(grid.cols, grid.rows, dist, label, 1.0)
                plates.add(HPlate(newId, 0.0, 0.0, 1.0, 0.0))
                for (i in members) if (label[i] == 1) state.plate[i] = newId
            } else {
                val a = members[(hash01(seed, big.toLong()) * members.size).toInt().coerceIn(0, members.size - 1)]
                fun farthest(from: Int): Int {
                    val f = doubleArrayOf(grid.x[from], grid.y[from], grid.z[from])
                    return members.maxByOrNull { angle(f, doubleArrayOf(grid.x[it], grid.y[it], grid.z[it])) }!!
                }
                val b = farthest(a); val c = farthest(b)
                pb = doubleArrayOf(grid.x[b], grid.y[b], grid.z[b]); pc = doubleArrayOf(grid.x[c], grid.y[c], grid.z[c])
                plates.add(HPlate(newId, 0.0, 0.0, 1.0, 0.0))
                val warp = PerlinNoise(seed * 31 + big)
                for (i in members) {
                    // A continent is not cut by this split: its cells keep their plate.
                    if (state.continental[i]) continue
                    val q = doubleArrayOf(grid.x[i], grid.y[i], grid.z[i])
                    val w = 0.25 * warp.fbm((grid.x[i] * 3).toFloat() + 50f, (grid.y[i] * 3 + grid.z[i] * 2).toFloat() + 50f, 3, 1 shl 20, 1 shl 20)
                    if (angle(q, pc) + w < angle(q, pb)) state.plate[i] = newId
                }
            }
            val old = plates[big].omega()
            val speed = 20.0 / radiusKm
            val poleB = norm(cross(pc, pb)); val poleC = norm(cross(pb, pc))
            plates[big].setOmega(doubleArrayOf(old[0] + speed * poleB[0], old[1] + speed * poleB[1], old[2] + speed * poleB[2]))
            plates[newId].setOmega(doubleArrayOf(old[0] + speed * poleC[0], old[1] + speed * poleC[1], old[2] + speed * poleC[2]))
        }
    }

    /** The largest share of the planet one plate may hold before it splits: a quarter. */
    private const val MAX_PLATE_SHARE = 0.25

    /**
     * How strongly each stretch of a margin is coupled, 0..1, piecewise by segments a few hundred
     * kilometres long (a slab's tears and its flat and steep stretches), blended over a cell.
     */
    private fun segmentField(grid: Grid, seed: Long, radiusKm: Double): FloatArray {
        val spacingKm = 650.0
        val count = (4 * PI * radiusKm * radiusKm / (spacingKm * spacingKm)).toInt().coerceAtLeast(8)
        // Fibonacci points, jittered.
        val golden = PI * (3 - sqrt(5.0))
        val sx = DoubleArray(count); val sy = DoubleArray(count); val sz = DoubleArray(count); val value = FloatArray(count)
        for (k in 0 until count) {
            val z = 1 - 2 * (k + 0.5) / count
            val r = sqrt(1 - z * z)
            val t = golden * k + 0.9 * hash01(seed xor 0x5E6, k.toLong())
            sx[k] = r * cos(t); sy[k] = r * sin(t); sz[k] = z
            // Most segments ordinary, a few strongly coupled (flat slabs), a few decoupled.
            val u = hash01(seed xor 0x5E7, k.toLong())
            value[k] = when {
                u < 0.25 -> 0.12f      // decoupled: a steep, retreating slab
                u < 0.80 -> 0.55f      // ordinary
                else -> 1.0f           // flat slab: shortening carried far inland
            }
        }
        val out = FloatArray(grid.n)
        val bandWidth = 1.2 * spacingKm / radiusKm
        // Bucket the seeds by latitude band to keep the search short.
        parallelChunks(0, grid.rows) { r0, r1 ->
            for (row in r0 until r1) for (col in 0 until grid.cols) {
                val i = row * grid.cols + col
                var best = Double.MAX_VALUE; var bestK = 0
                val z = grid.z[i]
                for (k in 0 until count) {
                    if (abs(sz[k] - z) > bandWidth) continue
                    val d = 1 - (grid.x[i] * sx[k] + grid.y[i] * sy[k] + z * sz[k])
                    if (d < best) { best = d; bestK = k }
                }
                out[i] = value[bestK]
            }
        }
        val field = FloatField(grid.cols, grid.rows, out)
        GaussianBlur.apply(field, 0.45, 0.45)
        return field.data
    }

    // ---------------------------------------------------------------------------------- map

    private fun toMap(
        config: WorldGenConfig, grid: Grid, state: State, plates: List<HPlate>,
        presentThickening: FloatArray, radiusKm: Double, cratonCount: Int
    ): Result {
        val width = config.width; val height = config.height
        val cells = width * height
        val hc = grid.cols; val hr = grid.rows

        val sampleWarp = PerlinNoise(config.seed * 2207 + 19)
        val sampleLattice = GroundLattice(config, 320.0)
        val warpX = FloatArray(cells); val warpY = FloatArray(cells)
        for (row in 0 until height) for (column in 0 until width) {
            val cell = row * width + column
            warpX[cell] = 0.75f * sampleWarp.fbm(sampleLattice.x(column), sampleLattice.y(row), 3, sampleLattice.period, sampleLattice.period)
            warpY[cell] = 0.75f * sampleWarp.fbm(sampleLattice.x(column) + 41.3f, sampleLattice.y(row) + 9.1f, 3, sampleLattice.period, sampleLattice.period)
        }
        fun sample(field: FloatArray, column: Int, row: Int): Float {
            // Bilinear on the history grid, wrapping east-west, read through a warp of most of a
            // history cell.
            val cell = row * width + column
            val fx = (column + 0.5) * hc / width - 0.5 + warpX[cell]
            val fy = ((row + 0.5) * hr / height - 0.5 + warpY[cell]).coerceIn(0.0, hr - 1.0)
            val x0 = floor(fx).toInt(); val y0 = floor(fy).toInt().coerceAtMost(hr - 2).coerceAtLeast(0)
            val tx = (fx - x0).toFloat(); val ty = (fy - y0).toFloat()
            val xa = ((x0 % hc) + hc) % hc; val xb = (xa + 1) % hc
            val v00 = field[y0 * hc + xa]; val v10 = field[y0 * hc + xb]
            val v01 = field[(y0 + 1) * hc + xa]; val v11 = field[(y0 + 1) * hc + xb]
            return (v00 * (1 - tx) + v10 * tx) * (1 - ty) + (v01 * (1 - tx) + v11 * tx) * ty
        }

        // Continental share, smoothed by half a history cell before it is sampled.
        val share = FloatField(hc, hr, FloatArray(grid.n) { if (state.continental[it]) 1f else 0f })
        GaussianBlur.apply(share, 0.9, 0.9)
        val thickField = FloatField(hc, hr, FloatArray(grid.n) { if (state.continental[it]) state.thick[it] else CONTINENTAL_THICKNESS_KM })
        // Ocean floor's thickness does not enter: the mixture carries the oceanic column.
        GaussianBlur.apply(thickField, 0.55, 0.55)
        val oceanAge = FloatField(hc, hr, FloatArray(grid.n) { if (state.continental[it]) 0f else state.bornMyrAgo[it] })
        // The steps' isochrons and the advection's nearest-cell aliasing, smoothed over a cell.
        GaussianBlur.apply(oceanAge, 1.0, 1.0)
        // Present orogeny and its age.
        val orogenyAge = FloatArray(grid.n) { val a = state.orogenyMyrAgo[it]; if (a.isNaN()) 4000f else a }
        val orogenyField = FloatField(hc, hr, orogenyAge.copyOf()); GaussianBlur.apply(orogenyField, 0.8, 0.8)
        val thickening = FloatField(hc, hr, presentThickening.copyOf()); GaussianBlur.apply(thickening, 1.0, 1.0)

        // The structural strike: the direction of the nearest suture, trench or rift, as a
        // doubled angle so a line has no sense, smoothed.
        val strike = strikeField(grid, state)

        // Plate ids: each map cell takes the plate whose one-hot field is largest after the same
        // bilinear sampling, so a boundary is drawn between history cells rather than on them.
        val plateCount = plates.size
        val plateIdMap = IntArray(cells)
        val structureNoise = PerlinNoise(config.seed * 977 + 3)
        val plateLattice = GroundLattice(config, 600.0)
        val fineLattice = GroundLattice(config, 160.0)
        for (row in 0 until height) for (column in 0 until width) {
            val fx = (column + 0.5) * hc / width + 0.6 * structureNoise.fbm(plateLattice.x(column), plateLattice.y(row), 3, plateLattice.period, plateLattice.period)
            val fy = ((row + 0.5) * hr / height + 0.6 * structureNoise.fbm(plateLattice.x(column) + 13.1f, plateLattice.y(row) + 7.7f, 3, plateLattice.period, plateLattice.period)).coerceIn(0.0, hr - 0.001)
            val hcCol = ((floor(fx).toInt() % hc) + hc) % hc
            plateIdMap[row * width + column] = state.plate[floor(fy).toInt().coerceIn(0, hr - 1) * hc + hcCol].coerceAtLeast(0)
        }

        // Gabor-like oriented ridges: noise sampled in a frame turned to the local strike.
        val ridgeNoise = PerlinNoise(config.seed * 1543 + 29)
        val coastNoise = PerlinNoise(config.seed * 1543 + 31)
        val cellWidthKm = config.cellWidthKm; val cellHeightKm = config.cellHeightKm
        val worldKm = config.scale.worldWidthKm
        val continentalShare = FloatArray(cells)
        val extraThickness = FloatArray(cells)
        val seafloorAge = FloatArray(cells)
        val crustAge = FloatArray(cells)
        val uplift = FloatArray(cells)
        val beltRelief = FloatArray(cells)
        val strikeAngleOut = FloatArray(cells)
        parallelChunks(0, height) { r0, r1 ->
            for (row in r0 until r1) for (column in 0 until width) {
                val cell = row * width + column
                val sx = sample(strike.first, column, row); val sy = sample(strike.second, column, row)
                val theta = 0.5 * atan2(sy.toDouble(), sx.toDouble())
                val strength = sqrt(sx * sx + sy * sy).coerceIn(0f, 1f)
                strikeAngleOut[cell] = theta.toFloat()
                val eastKm = (column + 0.5) * cellWidthKm
                val southKm = (row + 0.5) * cellHeightKm
                // Coast grain: elongated along strike where there is a strike, round where not.
                val stretch = 1.0 + 2.5 * strength
                val coastWiggle = oriented(coastNoise, eastKm, southKm, theta, 420.0 * stretch, 420.0 / sqrt(stretch), 6, worldKm)
                var s = sample(share.data, column, row)
                val band = 4f * s * (1f - s)
                s = (s + 0.55f * band * coastWiggle + 0.12f * band * structureNoise.fbm(fineLattice.x(column), fineLattice.y(row), 5, fineLattice.period, fineLattice.period)).coerceIn(0f, 1f)
                continentalShare[cell] = s
                val thick = sample(thickField.data, column, row)
                extraThickness[cell] = thick - CONTINENTAL_THICKNESS_KM
                seafloorAge[cell] = sample(oceanAge.data, column, row).coerceIn(0f, 180f)
                val ageMyr = sample(orogenyField.data, column, row)
                crustAge[cell] = (ageMyr / 900f).coerceIn(0f, 1f)
                val rate = sample(thickening.data, column, row)
                uplift[cell] = (rate * 0.6f).coerceIn(0f, 1.5f)
                // Parallel ranges: ridges along strike, a few cells apart, loudest on young,
                // thick crust; their crests break where the along-strike noise sags.
                val youth = exp(-ageMyr / 120.0).toFloat()
                val excess = ((thick - CONTINENTAL_THICKNESS_KM) / 18f).coerceIn(0f, 1.5f)
                val ridges = oriented(ridgeNoise, eastKm, southKm, theta, 480.0, 85.0, 3, worldKm)
                val segments = 0.5f + 0.5f * oriented(ridgeNoise, eastKm + 7_000.0, southKm, theta, 900.0, 900.0, 2, worldKm)
                beltRelief[cell] = (1800.0 * youth * excess * strength.coerceAtLeast(0.3f) * ridges +
                    1400.0 * youth * excess * (segments - 0.5f)).toFloat()
            }
        }

        // Plates for the rest of the stage: drift from each plate's motion at its centroid.
        val plateList = (0 until plateCount).map { p ->
            val cx = centroidAll(grid, state, p)
            val w = plates[p].omega()
            val v = cross(w, cx)
            // East and south on the map at the centroid.
            val lon = atan2(cx[1], cx[0]); val lat = asin(cx[2].coerceIn(-1.0, 1.0))
            val east = doubleArrayOf(-sin(lon), cos(lon), 0.0)
            val north = doubleArrayOf(-sin(lat) * cos(lon), -sin(lat) * sin(lon), cos(lat))
            val ve = v[0] * east[0] + v[1] * east[1] + v[2] * east[2]
            val vn = v[0] * north[0] + v[1] * north[1] + v[2] * north[2]
            val speed = sqrt(ve * ve + vn * vn).coerceAtLeast(1e-12)
            val contCells = state.plate.indices.count { state.plate[it] == p && state.continental[it] }
            val allCells = state.plate.indices.count { state.plate[it] == p }
            Plate(
                id = p,
                seedX = (((lon / (2 * PI) + 1.0) % 1.0) * width).toInt().coerceIn(0, width - 1),
                seedY = ((0.5 - lat / PI) * height).toInt().coerceIn(0, height - 1),
                driftX = (ve / speed).toFloat(), driftY = (-vn / speed).toFloat(),
                type = if (contCells > 0.25 * allCells) PlateType.CONTINENTAL else PlateType.OCEANIC
            )
        }

        // Present boundaries on the map: relative motion of the two plates, from their rotations.
        val boundaryClass = IntArray(cells) { -1 }
        val boundaryType = IntArray(cells) { -1 }
        val bDist = FloatArray(cells) { JumpFloodDistance.INFINITE }
        val bLabel = IntArray(cells) { -1 }
        for (row in 0 until height) for (column in 0 until width) {
            val cell = row * width + column
            val p = plateIdMap[cell]
            val neighbors = intArrayOf(row * width + (column + 1) % width, row * width + (column + width - 1) % width,
                if (row > 0) cell - width else -1, if (row + 1 < height) cell + width else -1)
            var q = -1; var nx = 0.0; var ny = 0.0
            for ((k, o) in neighbors.withIndex()) {
                if (o < 0 || plateIdMap[o] == p) continue
                q = plateIdMap[o]
                when (k) { 0 -> nx += 1.0; 1 -> nx -= 1.0; 2 -> ny -= 1.0; 3 -> ny += 1.0 }
            }
            if (q < 0) continue
            val lat = PI / 2 - (row + 0.5) / height * PI
            val lon = (column + 0.5) / width * 2 * PI
            val pos = doubleArrayOf(cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat))
            val wp = plates[p].omega(); val wq = plates[q].omega()
            val v = cross(doubleArrayOf(wp[0] - wq[0], wp[1] - wq[1], wp[2] - wq[2]), pos)
            val east = doubleArrayOf(-sin(lon), cos(lon), 0.0)
            val north = doubleArrayOf(-sin(lat) * cos(lon), -sin(lat) * sin(lon), cos(lat))
            val ve = v[0] * east[0] + v[1] * east[1] + v[2] * east[2]
            val vs = -(v[0] * north[0] + v[1] * north[1] + v[2] * north[2])
            val nl = sqrt(nx * nx + ny * ny).coerceAtLeast(1e-9)
            val closing = (ve * nx + vs * ny) / nl * radiusKm
            val sliding = sqrt(max(0.0, (ve * ve + vs * vs) * radiusKm * radiusKm - closing * closing))
            val type = when {
                closing > 0.5 * sliding && closing > 3.0 -> BoundaryType.CONVERGENT
                -closing > 0.5 * sliding && -closing > 3.0 -> BoundaryType.DIVERGENT
                else -> BoundaryType.TRANSFORM
            }
            val here = continentalShare[cell] >= 0.5f
            val other = neighbors.firstOrNull { it >= 0 && plateIdMap[it] == q }?.let { continentalShare[it] >= 0.5f } ?: false
            val pairClass = when (type) {
                BoundaryType.CONVERGENT -> when {
                    here && other -> BoundaryClass.COLLISION_PLATEAU
                    !here && !other -> BoundaryClass.ISLAND_ARC
                    else -> BoundaryClass.ANDEAN_MARGIN
                }
                BoundaryType.DIVERGENT -> if (!here && !other) BoundaryClass.OCEAN_RIDGE else BoundaryClass.CONTINENTAL_RIFT
                BoundaryType.TRANSFORM -> BoundaryClass.TRANSFORM_FAULT
            }
            boundaryClass[cell] = pairClass.ordinal
            boundaryType[cell] = type.ordinal
            bDist[cell] = 0f; bLabel[cell] = cell
        }
        JumpFloodDistance.run(width, height, bDist, bLabel, config.cellHeightInCellWidths)
        val nearestClass = IntArray(cells) { if (bLabel[it] >= 0) boundaryClass[bLabel[it]] else -1 }
        val nearestType = IntArray(cells) { if (bLabel[it] >= 0) boundaryType[bLabel[it]] else -1 }

        // Shelf width by margin: narrow where the coast faces a convergent boundary close by,
        // broad and older-is-wider on a rifted margin.
        val activeNear = FloatArray(cells) { JumpFloodDistance.INFINITE }
        val activeLabel = IntArray(cells) { -1 }
        for (cell in 0 until cells) {
            if (boundaryType[cell] == BoundaryType.CONVERGENT.ordinal || boundaryType[cell] == BoundaryType.TRANSFORM.ordinal) {
                activeNear[cell] = 0f; activeLabel[cell] = cell
            }
        }
        JumpFloodDistance.run(width, height, activeNear, activeLabel, config.cellHeightInCellWidths)
        val riftAge = FloatField(hc, hr, FloatArray(grid.n) { val a = state.riftMyrAgo[it]; if (a.isNaN()) 0f else a })
        GaussianBlur.apply(riftAge, 1.5, 1.5)
        val shelfNoise = PerlinNoise(config.seed * 4111 + 1)
        val shelfLattice = GroundLattice(config, 700.0)
        val shelfWidth = FloatArray(cells)
        val sedimentFill = FloatArray(cells)
        for (row in 0 until height) for (column in 0 until width) {
            val cell = row * width + column
            val activeKm = activeNear[cell] * cellWidthKm
            val supply = exp(0.7 * shelfNoise.fbm(shelfLattice.x(column), shelfLattice.y(row), 3, shelfLattice.period, shelfLattice.period).toDouble())
            val passiveKm = 88.0 * sqrt((sample(riftAge.data, column, row) / 120.0).coerceIn(0.3, 2.5)) * supply
            val activeShare = exp(-activeKm / 350.0)
            shelfWidth[cell] = (31.0 * supply * activeShare + passiveKm * (1 - activeShare)).toFloat().coerceIn(5f, 800f)
            // The sediment a margin has had time and supply to lay down, metres: a few kilometres on an
            // old, fed passive margin, a few hundred on an active one whose trench takes the rest.
            val riftAgeMyr = sample(riftAge.data, column, row).toDouble()
            val passiveFill = 1_300.0 * sqrt((riftAgeMyr / 100.0).coerceIn(0.15, 2.0)) * supply
            sedimentFill[cell] = (300.0 * supply * activeShare + passiveFill * (1 - activeShare)).toFloat().coerceAtMost(3_000f)
        }

        // Rock erodibility, a factor in the erosion config's tenfold band of bedrock K: weak along
        // sutures and terrane edges (fractured, faulted), high in young belts (arc volcanics,
        // fold-belt sediments), low on old cratons.
        val weak = FloatField(hc, hr)
        for (i in 0 until grid.n) {
            if (!state.continental[i]) continue
            val r = i / hc; val c = i % hc
            val nbs = intArrayOf(r * hc + (c + 1) % hc, r * hc + (c + hc - 1) % hc, if (r > 0) i - hc else -1, if (r + 1 < hr) i + hc else -1)
            if (nbs.any { it >= 0 && state.continental[it] && state.terrane[it] != state.terrane[i] }) weak.data[i] = 1f
        }
        GaussianBlur.apply(weak, 0.6, 0.6)
        val rockErodibility = FloatArray(cells)
        for (row in 0 until height) for (column in 0 until width) {
            val cell = row * width + column
            val ageMyr = crustAge[cell] * 900f
            val youth = exp(-ageMyr / 80.0).toFloat()
            val cratonic = if (ageMyr >= 899f) 1f else 0f
            val weakness = sample(weak.data, column, row).coerceIn(0f, 1f)
            rockErodibility[cell] = (1f + 1.5f * youth + 2.0f * weakness) * (1f - 0.55f * cratonic)
        }

        TectonicHistoryProbe.last = TectonicHistoryProbe.Extra().also { extra ->
            extra.floats["rockErodibility"] = rockErodibility
            extra.floats["historyThicknessKm"] = FloatArray(cells) { extraThickness[it] + CONTINENTAL_THICKNESS_KM }
            extra.floats["orogenyMyrAgo"] = FloatArray(cells) { crustAge[it] * 900f }
            extra.floats["strikeRadians"] = strikeAngleOut
            extra.floats["shelfWidthKm"] = shelfWidth
            extra.floats["sedimentFillMetres"] = sedimentFill
            extra.floats["beltReliefM"] = beltRelief
            val kindMap = IntArray(cells); val terraneMap = IntArray(cells)
            for (row in 0 until height) for (column in 0 until width) {
                val hcCol = ((column + 0.5) * hc / width).toInt().coerceIn(0, hc - 1)
                val hcRow = ((row + 0.5) * hr / height).toInt().coerceIn(0, hr - 1)
                kindMap[row * width + column] = state.kind[hcRow * hc + hcCol]
                terraneMap[row * width + column] = state.terrane[hcRow * hc + hcCol]
            }
            extra.ints["orogenyKind"] = kindMap
            extra.ints["terrane"] = terraneMap
        }

        return Result(
            plates = plateList, plateId = plateIdMap, continentalShare = continentalShare,
            extraThicknessKm = extraThickness, seafloorAgeMyr = seafloorAge, crustAge = crustAge,
            upliftMmPerYear = uplift, beltReliefMetres = beltRelief,
            boundaryDistanceCells = bDist, nearestBoundaryType = nearestType, nearestBoundaryClass = nearestClass,
            shelfWidthKm = shelfWidth
        )
    }

    /**
     * Noise in a frame turned to the strike [theta], [alongKm] and [acrossKm] its wavelengths. The
     * frame cannot close round the planet, so the last [SEAM_BLEND_KM] before the antimeridian
     * fade into the same noise read one planet's width west, which is seamless and a little quieter.
     */
    private fun oriented(
        noise: PerlinNoise, eastKm: Double, southKm: Double, theta: Double,
        alongKm: Double, acrossKm: Double, octaves: Int, worldKm: Double
    ): Float {
        fun at(e: Double): Float {
            val along = e * cos(theta) + southKm * sin(theta)
            val across = -e * sin(theta) + southKm * cos(theta)
            return noise.fbm((along / alongKm).toFloat() + 5_000f, (across / acrossKm).toFloat() + 5_000f, octaves, 1 shl 20, 1 shl 20)
        }
        val here = at(eastKm)
        val fromEdge = worldKm - eastKm
        if (fromEdge > SEAM_BLEND_KM) return here
        val w = (1.0 - fromEdge / SEAM_BLEND_KM).toFloat()
        return here * (1 - w) + at(eastKm - worldKm) * w
    }

    private const val SEAM_BLEND_KM = 1_500.0

    private fun centroidAll(grid: Grid, state: State, plate: Int): DoubleArray {
        var sx = 0.0; var sy = 0.0; var sz = 0.0
        for (i in 0 until grid.n) if (state.plate[i] == plate) { sx += grid.x[i]; sy += grid.y[i]; sz += grid.z[i] }
        return norm(doubleArrayOf(sx, sy, sz + 1e-12))
    }

    /**
     * The doubled-angle strike of the nearest structure (a suture, a trench's arc, a rift), as two
     * fields on the history grid, smoothed; their length is how strongly a cell is organized.
     */
    private fun strikeField(grid: Grid, state: State): Pair<FloatArray, FloatArray> {
        val cols = grid.cols
        // Structural line cells: where the terrane changes inside continental crust, or where the
        // continent meets the ocean floor.
        val dist = FloatArray(grid.n) { JumpFloodDistance.INFINITE }
        val label = IntArray(grid.n) { -1 }
        val line = BooleanArray(grid.n)
        for (i in 0 until grid.n) {
            val r = i / cols; val c = i % cols
            val right = r * cols + (c + 1) % cols
            val down = if (r + 1 < grid.rows) i + cols else -1
            for (o in intArrayOf(right, down)) {
                if (o < 0) continue
                val edge = state.continental[i] != state.continental[o] ||
                    (state.continental[i] && state.continental[o] && state.terrane[i] != state.terrane[o])
                if (edge) { line[i] = true }
            }
        }
        for (i in 0 until grid.n) if (line[i]) { dist[i] = 0f; label[i] = i }
        JumpFloodDistance.run(grid.cols, grid.rows, dist, label, 1.0)
        // Tangent at each line cell from the line cells around it (principal axis).
        val tx = FloatArray(grid.n); val ty = FloatArray(grid.n)
        for (i in 0 until grid.n) {
            if (!line[i]) continue
            val r = i / cols; val c = i % cols
            var sxx = 0.0; var syy = 0.0; var sxy = 0.0
            for (dr in -2..2) for (dc in -2..2) {
                val rr = r + dr; if (rr < 0 || rr >= grid.rows) continue
                val o = rr * cols + ((c + dc) % cols + cols) % cols
                if (!line[o]) continue
                sxx += (dc * dc).toDouble(); syy += (dr * dr).toDouble(); sxy += (dc * dr).toDouble()
            }
            // Principal direction of the scatter: angle 0.5 atan2(2 sxy, sxx - syy).
            val doubled = atan2(2 * sxy, sxx - syy)
            tx[i] = cos(doubled).toFloat(); ty[i] = sin(doubled).toFloat()
        }
        val ox = FloatField(cols, grid.rows); val oy = FloatField(cols, grid.rows)
        for (i in 0 until grid.n) {
            val l = label[i]; if (l < 0) continue
            val dKm = dist[i] * grid.cellKm
            val weight = exp(-dKm / 700.0).toFloat()
            ox.data[i] = tx[l] * weight; oy.data[i] = ty[l] * weight
        }
        GaussianBlur.apply(ox, 2.0, 2.0); GaussianBlur.apply(oy, 2.0, 2.0)
        return ox.data to oy.data
    }
}
