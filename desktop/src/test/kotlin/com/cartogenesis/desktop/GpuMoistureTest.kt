package com.cartogenesis.desktop

import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.ErosionStage
import com.cartogenesis.worldgen.pipeline.ErosionTectonics
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureDevice
import com.cartogenesis.worldgen.pipeline.MoistureDeviceRun
import com.cartogenesis.worldgen.pipeline.MoistureDeviceSeason
import com.cartogenesis.worldgen.pipeline.MoistureLapBudget
import com.cartogenesis.worldgen.pipeline.MoistureMarch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The climate's moisture march on the graphics card, held to the processor's.
 *
 * **Parity.** On the standard seeds at 512 rows, and seed 42 at the application's 1,024 in the deep
 * tier (`:desktop:deepTest`, the climate's stage), the card's climate (every lap of its march on
 * the card, every other part of the run on the processor) is held to the processor's within
 * [PARITY_TOLERANCE] of the rain, on the measure the coupled loop
 * stops on: the area-weighted mean change of the annual rain over the land, and over the whole
 * planet, as a share of the mean rain. The worst cell is printed. The control is a world a degree
 * warmer marched on the processor, which the bound tells apart from the world it was made from.
 *
 * **Conservation.** The card's own ledger ([GpuMoisture.measuresBudget]): every crossing's water out
 * against its water in, and every lap's storage change against its sources less its rain, each
 * within the processor's bar ([CLOSURE_TOLERANCE], `MoistureClosureTest`'s), and no parcel below
 * zero, no tracer outside its water and no value not finite. The control is a march that loses a
 * ten thousandth of the condensate's rain at every crossing, which both closures catch (a hundred
 * thousandth trips the crossings' bar and not the laps', the condensate being a share of the rain).
 *
 * **Determinism.** One world marched twice on the card gives the same rain to the bit: the order
 * of the crossings is the processor's, and the rows of a column share nothing a race could move.
 *
 * **A march started where another settled.** The erosion's later weathers start from the one before
 * them (`ClimateStage.WarmStart`), and the cases above all start cold. One 512-row erosion runs with
 * the card watched ([WatchedCard]): each later weather is held to starting with the water the one
 * before it ended with, a settled march's and not a cold one's ([LEAST_START_SHARE]); to closing its
 * budget from its first lap, whose storage at the start is summed on the processor before the card
 * marches; and to raining what the processor rains from the same start on the same ground, within
 * [SAME_START_TOLERANCE]. The loop settles near the same rain
 * from any start, so the parity bound passes a card that drops the start and marches cold; the
 * control is that card, and the closure and the tighter bound each catch it.
 *
 * On a machine with no usable device every case here is skipped; a machine that has a device and
 * cannot compile the kernels fails.
 */
@ExtendWith(SharedWorldsCheck::class)
class GpuMoistureTest {

    private companion object {
        /**
         * How far the card's climate may stand from the processor's, as a share of the mean annual
         * rain, over the land and over the whole planet: twice the coupled loop's own settling bar,
         * [MoistureMarch.CONVERGED_SHARE]. The loop stops when the year's rain has moved less than
         * that from one lap to the next, which leaves each run within about that of its fixed point
         * (at the bar, W2f's runs stopped 0.01 to 0.51% from theirs, docs/DESIGN_LEDGER.md); the
         * card and the processor march the same fixed point, so two runs, one on each, stand within
         * twice it of each other.
         */
        const val PARITY_TOLERANCE = 2.0 * MoistureMarch.CONVERGED_SHARE

        /**
         * How far a crossing's or a lap's water may stand from closing, as a share of its water in
         * or of its sources: a millionth, the processor's own bar (`MoistureClosureTest`).
         */
        const val CLOSURE_TOLERANCE = 1e-6

        /** The rows the standard worlds are held at, and the application's. */
        const val ROWS = 512
        const val APPLICATION_ROWS = 1024
        const val APPLICATION_SEED = 42L

        /**
         * The control's warming, degrees Celsius of global mean: a degree, against which the
         * rain moves by more than the loop's settling bar on every standard world.
         */
        const val CONTROL_WARMING_C = 1f

        /** The control's loss, as a share of the condensate's rain at each crossing. */
        const val CONTROL_LEAK_SHARE = 1e-4

        /**
         * How far the card's rain may stand from the processor's, on the same measure, where both
         * march the same ground from the same start: a five thousandth. Two such marches differ by
         * the rounding their laps carry on and not by where the loop stops: by 1e-6 of the rain in
         * this erosion and by 5e-6 to 4e-5 in the standard worlds' cold marches. A card that lost
         * part of its start settled 1.0e-3 to 3.0e-3 away (the eddies' memory of a reversal, a
         * layer's parcels or its bank, each dropped in turn), inside [PARITY_TOLERANCE]. The bound
         * is five times the one and a fifth of the other.
         */
        const val SAME_START_TOLERANCE = 2e-4

        /**
         * The least water a march may start with, as a share of what it ends with: a half. Two
         * weathers over nearly the same ground hold nearly the same water, and a cold march opens
         * with an eighth of it, which is what is handed on where the card's end was never read back.
         */
        const val LEAST_START_SHARE = 0.5

        /**
         * How far the water a march starts with may stand from the water the march before it ended
         * with, as a share of it: a millionth, since the banks are handed over in single precision,
         * each cell's within six parts in a hundred million.
         */
        const val HANDOVER_TOLERANCE = 1e-6

        val probed: GpuMoisture.Result by lazy { GpuMoisture.createOrNull() }

        /**
         * Each world's climate on the processor and on the card, the card's budget with it; made
         * once, and held as its few arrays rather than as the world, which the test worker's heap
         * does not hold several of beside a climate.
         */
        val runs = HashMap<Pair<Long, Int>, Run>()

        /** Every weather of one erosion marched on the card, made once ([erosionOnTheCard]). */
        var erosionMarches: List<March>? = null

        /**
         * The water [season] holds between two laps: each layer's bank and parcels, the condensate
         * banked at the turns and what the layers sent each other. Without what stands at the
         * reversals' faces, which a later march is not handed (`MoistureMarch.WaterInFlight`).
         */
        fun waterArrays(season: MoistureDeviceSeason): List<DoubleArray> {
            val parcels = listOf(season.boundary.eastParcel, season.boundary.westParcel, season.free.eastParcel, season.free.westParcel)
            return parcels.flatMap { listOf(it.vapor, it.cloud, it.falling) } +
                listOf(season.boundary.bank, season.free.bank, season.bankCloud, season.bankFalling, season.toFree, season.toBoundary)
        }

        /** Each half's water between two laps, July's first. */
        fun waterInFlight(run: MoistureDeviceRun): List<Double> =
            run.seasons.map { season -> waterArrays(season).sumOf { it.sum() } }
    }

    private class Run(
        val columns: Int,
        val rows: Int,
        val isLand: BooleanArray,
        val processor: FloatArray,
        val card: FloatArray,
        val budgets: List<MoistureLapBudget>
    )

    /** One weather's march as [WatchedCard] saw it: what it was handed, what it rained and, on the card, its budgets. */
    private class March(run: MoistureDeviceRun) {
        val columns = run.cellsAcross
        val rows = run.cellsDown

        /** Row-major. */
        val isLand = BooleanArray(run.cellCount) { run.julyHalf.surface[columnMajor(it)].toInt() == MoistureDeviceRun.LAND }

        /** Each half's water as the march opened and, where the card marched it, as it ended; July's first. */
        val waterAtStart = waterInFlight(run)
        var waterAtEnd = emptyList<Double>()

        /** A hash of the ground, the air, the wind and the water the march was handed. */
        val handed = run.seasons.fold(0) { hash, season ->
            val fields = listOf(season.boundaryCapMm, season.seaSurfaceHumidity, season.liftMps, season.groundReturnRate, season.boundary.stretch, season.free.stretch)
            (fields.map { it.contentHashCode() } + waterArrays(season).map { it.contentHashCode() } + season.surface.contentHashCode())
                .fold(hash) { running, next -> 31 * running + next }
        }

        /** Every lap's budget of both halves, where the card measured them. */
        val budgets = ArrayList<MoistureLapBudget>()

        /** The march's own arrays, which hold its last lap's rain once it has ended. */
        private val rain = run.seasons.flatMap { listOf(it.boundaryRainMm, it.freeRainMm) }

        /** The year's rain of the last lap, row-major, before the climate blurs it. */
        fun annualRainMm() = FloatArray(isLand.size) { cell ->
            val here = columnMajor(cell)
            rain.fold(0f) { sum, layer -> sum + layer[here] } / 2f
        }

        private fun columnMajor(cell: Int) = (cell % columns) * rows + cell / columns
    }

    /** Thrown where a watched erosion asks for a weather past the last one wanted, so the rest of it is not run. */
    private class LastMarchSeen : RuntimeException()

    /**
     * The card with every march it is handed watched ([marches]), the opening weather's first. It
     * declines the march numbered [declined], which the processor then runs; it takes up the one
     * numbered [startedDry] without the water it was handed, as a card that never received it would;
     * and it ends the erosion at the first march past [last].
     *
     * The opening march is not measured. A measured march reads its water back after every lap, and
     * the application's reads it once, at the end, which is the reading the next weather starts from.
     */
    private class WatchedCard(
        private val gpu: GpuMoisture,
        private val declined: Int? = null,
        private val startedDry: Int? = null,
        private val last: Int? = null
    ) : MoistureAccelerator {
        val marches = ArrayList<March>()

        override val name get() = gpu.name
        override val measuresBudget get() = marches.isNotEmpty() && marches.size != declined

        override fun open(run: MoistureDeviceRun): MoistureDevice? {
            val number = marches.size
            if (last != null && number > last) throw LastMarchSeen()
            val march = March(run).also { marches += it }
            if (number == declined) return null
            val device = checkNotNull(if (number == startedDry) openedDry(run) else gpu.open(run)) { "the card declined march $number" }
            // A call that fails sends the whole march back to the processor, whose rain would then
            // be compared with itself, so here it fails the test.
            return object : MoistureDevice by device {
                override fun startLap(fixedFieldsChanged: Boolean) = succeeded(device.startLap(fixedFieldsChanged))
                override fun finishLap() = succeeded(device.finishLap())
                override fun readState() = succeeded(device.readState()).also { march.waterAtEnd = waterInFlight(run) }
                override fun budgetMeasured(budget: MoistureLapBudget) { march.budgets += budget }
                private fun succeeded(answer: Boolean) = answer.also { check(it) { "the card failed in march $number" } }
            }
        }

        /** Opens [run] on the card with no water in flight, and leaves the processor's own arrays as they were. */
        private fun openedDry(run: MoistureDeviceRun): MoistureDevice? {
            val arrays = run.seasons.flatMap { waterArrays(it) }
            val kept = arrays.map { it.copyOf() }
            arrays.forEach { it.fill(0.0) }
            return try {
                gpu.open(run)
            } finally {
                for ((array, water) in arrays.zip(kept)) water.copyInto(array)
            }
        }
    }

    /** The weathers of [APPLICATION_SEED]'s erosion at [ROWS] rows as [card] marched them, over the ground and the belts the engine erodes. */
    private fun erode(card: WatchedCard): List<March> {
        val world = SharedWorlds.world(configAt(APPLICATION_SEED, ROWS))
        try {
            runBlocking {
                ErosionStage.apply(onTheCard(world.config), world.plates.height, ErosionTectonics.of(world.plates), moistureAccelerator = card)
            }
        } catch (_: LastMarchSeen) {
            // Every march wanted has ended.
        }
        return card.marches
    }

    private fun erosionOnTheCard(gpu: GpuMoisture): List<March> =
        (erosionMarches ?: erode(WatchedCard(gpu)).also { erosionMarches = it })
            .also { assertTrue(it.size > 1, "the erosion ran ${it.size} weathers, so none started where another settled") }

    private fun deviceOrSkip(): GpuMoisture {
        val probe = probed
        probe.accelerator?.let {
            println("MOISTURE GPU device: ${it.name}")
            return it
        }
        if (GlContext.ensure().device != null) {
            throw AssertionError("this machine has an OpenGL context but no moisture accelerator: ${probe.unavailableBecause}")
        }
        skipWithoutDevice(probe.unavailableBecause)
    }

    private fun configAt(seed: Long, rows: Int): WorldGenConfig =
        if (rows <= ROWS) WorldGenConfig.forRows(seed, rows) else WorldGenConfig.forRows(seed, ROWS).atResolution(2 * rows, rows)

    private fun onTheCard(config: WorldGenConfig) = config.copy(erosion = config.erosion.copy(acceleration = Acceleration.GPU))

    private fun run(gpu: GpuMoisture, seed: Long, rows: Int): Run = runs.getOrPut(seed to rows) {
        val world = SharedWorlds.world(configAt(seed, rows))
        val processor = ClimateStage.generate(world.config, world.sea, world.ocean).precipitationMm.data
        gpu.measuresBudget = true
        gpu.clearRecords()
        val card = try {
            ClimateStage.generate(onTheCard(world.config), world.sea, world.ocean, gpu).precipitationMm.data
        } finally {
            gpu.measuresBudget = false
        }
        Run(world.width, world.height, world.sea.isLand, processor, card, gpu.budgets.toList())
    }

    /**
     * The mean change from [reference] to [other] on a grid of [columns] by [rows], over the land
     * ([isLand]) and over the planet, each as a share of [reference]'s mean, by area.
     */
    private fun meanChanges(columns: Int, rows: Int, isLand: BooleanArray, reference: FloatArray, other: FloatArray): Pair<Double, Double> {
        var landRain = 0.0
        var landMoved = 0.0
        var rain = 0.0
        var moved = 0.0
        for (row in 0 until rows) {
            val weight = cos(ClimateStage.latitudeOf(row, rows) * PI / 180.0)
            for (column in 0 until columns) {
                val cell = row * columns + column
                val change = abs(other[cell] - reference[cell]).toDouble()
                rain += weight * reference[cell]
                moved += weight * change
                if (isLand[cell]) {
                    landRain += weight * reference[cell]
                    landMoved += weight * change
                }
            }
        }
        return landMoved / landRain to moved / rain
    }

    /**
     * The row whose mean rain moves the most from [reference] to [other], as a share of its own:
     * a fault of one row, where the wind turns or at a pole, is lost in the planet's mean.
     */
    private fun worstRow(columns: Int, rows: Int, reference: FloatArray, other: FloatArray): Pair<Int, Double> =
        (0 until rows).map { row ->
            var rain = 0.0
            var moved = 0.0
            for (cell in row * columns until (row + 1) * columns) {
                rain += reference[cell]
                moved += abs(other[cell] - reference[cell])
            }
            row to if (rain > 0.0) moved / rain else 0.0
        }.maxBy { it.second }

    private fun worstCell(reference: FloatArray, other: FloatArray): String {
        var worst = 0.0
        var at = 0
        for (cell in reference.indices) {
            val change = abs(other[cell] - reference[cell]).toDouble()
            if (change > worst) { worst = change; at = cell }
        }
        return "%.3f mm at cell %d (%.1f against %.1f)".format(worst, at, other[at], reference[at])
    }

    @Test
    fun `the card's rain is the processor's within the coupled loop's settling tolerance`() {
        val gpu = deviceOrSkip()
        for (seed in SharedWorlds.STANDARD_SEEDS) holdsParity(gpu, seed, ROWS)
    }

    @Test
    fun `at the application's grid the card's rain is the processor's and its budget closes`() {
        val gpu = deviceOrSkip()
        holdsParity(gpu, APPLICATION_SEED, APPLICATION_ROWS)
        closes(gpu, APPLICATION_SEED, APPLICATION_ROWS)
    }

    private fun holdsParity(gpu: GpuMoisture, seed: Long, rows: Int) {
        val climates = run(gpu, seed, rows)
        val (land, planet) = meanChanges(climates.columns, climates.rows, climates.isLand, climates.processor, climates.card)
        val (row, rowMoved) = worstRow(climates.columns, climates.rows, climates.processor, climates.card)
        println(
            "MOISTURE PARITY seed %d at %d rows: land %.2e, planet %.2e of the mean rain against %.2e; worst row %d at %.2e of its own; worst %s"
                .format(seed, rows, land, planet, PARITY_TOLERANCE, row, rowMoved, worstCell(climates.processor, climates.card))
        )
        assertTrue(rowMoved <= PARITY_TOLERANCE, "seed $seed at $rows rows: the card's rain on row $row stands %.2e from the processor's".format(rowMoved))
        assertTrue(land <= PARITY_TOLERANCE, "seed $seed at $rows rows: the card's land rain stands %.2e from the processor's".format(land))
        assertTrue(planet <= PARITY_TOLERANCE, "seed $seed at $rows rows: the card's rain stands %.2e from the processor's".format(planet))
    }

    @Test
    fun `control - a world a degree warmer is outside the parity bound`() {
        deviceOrSkip()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val world = SharedWorlds.world(configAt(seed, ROWS))
            val reference = ClimateStage.generate(world.config, world.sea, world.ocean).precipitationMm.data
            val warmer = world.config.copy(climate = world.config.climate.copy(globalMeanShiftC = world.config.climate.globalMeanShiftC + CONTROL_WARMING_C))
            val warmed = ClimateStage.generate(warmer, world.sea, world.ocean).precipitationMm.data
            val (land, planet) = meanChanges(world.width, world.height, world.sea.isLand, reference, warmed)
            println("MOISTURE PARITY control seed %d: a degree warmer moves the land's rain %.2e and the planet's %.2e".format(seed, land, planet))
            assertTrue(land > PARITY_TOLERANCE || planet > PARITY_TOLERANCE, "seed $seed: a world a degree warmer passed the parity bound")
        }
    }

    @Test
    fun `every crossing and every lap on the card close their budget`() {
        val gpu = deviceOrSkip()
        for (seed in SharedWorlds.STANDARD_SEEDS) closes(gpu, seed, ROWS)
    }

    private fun closes(gpu: GpuMoisture, seed: Long, rows: Int) {
        val budgets = run(gpu, seed, rows).budgets
        assertTrue(budgets.isNotEmpty(), "seed $seed at $rows rows: the card measured no laps")
        val worstCrossing = budgets.maxOf { it.worstCrossingImbalance }
        val worstLap = budgets.maxOf { abs(it.unaccounted) / it.sources }
        println(
            "MOISTURE CLOSURE seed %d at %d rows, %d laps of two halves: worst crossing %.2e of its water in, worst lap %.2e of its sources"
                .format(seed, rows, budgets.size / 2, worstCrossing, worstLap)
        )
        assertTrue(worstCrossing <= CLOSURE_TOLERANCE, "seed $seed at $rows rows: a crossing leaves %.2e of its water unaccounted".format(worstCrossing))
        assertTrue(worstLap <= CLOSURE_TOLERANCE, "seed $seed at $rows rows: a lap leaves %.2e of its sources unaccounted".format(worstLap))
        assertTrue(budgets.all { it.negativeParcels == 0 && it.tracerOutOfBounds == 0 && it.nonFinite == 0 }, "seed $seed at $rows rows: a guard tripped")
    }

    @Test
    fun `control - a march that loses a ten thousandth of the condensate's rain fails both closures`() {
        deviceOrSkip()
        val leaking = GpuMoisture.createLeakingForTheControl(CONTROL_LEAK_SHARE).accelerator
            ?: throw AssertionError("the leaking control's kernels would not compile")
        val world = SharedWorlds.world(configAt(APPLICATION_SEED, ROWS))
        leaking.measuresBudget = true
        ClimateStage.generate(onTheCard(world.config), world.sea, world.ocean, leaking)
        val worstCrossing = leaking.budgets.maxOf { it.worstCrossingImbalance }
        val worstLap = leaking.budgets.maxOf { abs(it.unaccounted) / it.sources }
        println("MOISTURE CLOSURE control, a leak of %.0e of the condensate's rain: worst crossing %.2e, worst lap %.2e".format(CONTROL_LEAK_SHARE, worstCrossing, worstLap))
        assertTrue(worstCrossing > CLOSURE_TOLERANCE, "a leaking crossing closed within the bar")
        assertTrue(worstLap > CLOSURE_TOLERANCE, "a leaking lap closed within the bar")
    }

    @Test
    fun `one world marched twice on the card gives the same rain to the bit`() {
        val gpu = deviceOrSkip()
        val world = SharedWorlds.world(configAt(APPLICATION_SEED, ROWS))
        val config = onTheCard(world.config)
        val first = ClimateStage.generate(config, world.sea, world.ocean, gpu).precipitationMm.data
        val second = ClimateStage.generate(config, world.sea, world.ocean, gpu).precipitationMm.data
        assertContentEquals(first, second, "the card's rain moved between two runs of one world")
        assertTrue(first.any { it > 0f }, "the world rained nowhere, so nothing was compared")
    }

    @Test
    fun `a march started where another settled starts on the card with its water and closes`() {
        val marches = erosionOnTheCard(deviceOrSkip())
        for ((before, march) in marches.zipWithNext()) {
            val number = marches.indexOf(march)
            val handover = march.waterAtStart.zip(before.waterAtEnd) { start, end -> abs(start - end) / end }
            val startShare = march.waterAtStart.zip(march.waterAtEnd) { start, end -> start / end }.min()
            val firstLap = march.budgets.filter { it.lap == 0 }.maxOf { abs(it.unaccounted) / it.sources }
            val worstLap = march.budgets.maxOf { abs(it.unaccounted) / it.sources }
            val worstCrossing = march.budgets.maxOf { it.worstCrossingImbalance }
            println(
                "MOISTURE WARM START march %d of seed %d's erosion, %d laps: starts with %.3f of the water it ends with, %.2e from the last one's end; first lap %.2e of its sources, worst %.2e, worst crossing %.2e"
                    .format(number, APPLICATION_SEED, march.budgets.size / 2, startShare, handover.max(), firstLap, worstLap, worstCrossing)
            )
            assertTrue(startShare >= LEAST_START_SHARE, "march $number starts with %.3f of the water it ends with, as a cold march does".format(startShare))
            assertTrue(handover.max() <= HANDOVER_TOLERANCE, "march $number starts %.2e from the water the one before it ended with".format(handover.max()))
            assertTrue(worstLap <= CLOSURE_TOLERANCE, "march $number: a lap leaves %.2e of its sources unaccounted".format(worstLap))
            assertTrue(worstCrossing <= CLOSURE_TOLERANCE, "march $number: a crossing leaves %.2e of its water unaccounted".format(worstCrossing))
            assertTrue(march.budgets.all { it.negativeParcels == 0 && it.tracerOutOfBounds == 0 && it.nonFinite == 0 }, "march $number: a guard tripped")
        }
    }

    @Test
    fun `a march started where another settled rains on the card what it rains on the processor`() {
        val gpu = deviceOrSkip()
        val onCard = erosionOnTheCard(gpu)
        for (number in 1 until onCard.size) {
            val processor = erode(WatchedCard(gpu, declined = number, last = number))[number]
            val card = onCard[number]
            assertEquals(processor.handed, card.handed, "march $number was handed another ground, air or water on the processor")
            val (land, planet) = meanChanges(card.columns, card.rows, card.isLand, processor.annualRainMm(), card.annualRainMm())
            val (row, rowMoved) = worstRow(card.columns, card.rows, processor.annualRainMm(), card.annualRainMm())
            println(
                "MOISTURE WARM START march %d of seed %d's erosion against the processor's: land %.2e, planet %.2e of the mean rain against %.0e; worst row %d at %.2e of its own"
                    .format(number, APPLICATION_SEED, land, planet, SAME_START_TOLERANCE, row, rowMoved)
            )
            assertTrue(maxOf(land, planet) <= SAME_START_TOLERANCE, "march $number: the card's rain stands %.2e from the processor's over the land and %.2e over the planet".format(land, planet))
            // A polar row's own rain is small and is read here before the climate's blur, so a row is
            // held to the bound the cold marches' rows are.
            assertTrue(rowMoved <= PARITY_TOLERANCE, "march $number: the card's rain on row $row stands %.2e from the processor's".format(rowMoved))
        }
    }

    @Test
    fun `control - a card that drops the water it is started with fails the closure and the same-start bound`() {
        val gpu = deviceOrSkip()
        val whole = erosionOnTheCard(gpu)[1]
        val dry = erode(WatchedCard(gpu, startedDry = 1, last = 1))[1]
        assertEquals(whole.handed, dry.handed, "the control was handed another ground, air or water")
        val firstLap = dry.budgets.filter { it.lap == 0 }.maxOf { abs(it.unaccounted) / it.sources }
        val (land, planet) = meanChanges(whole.columns, whole.rows, whole.isLand, whole.annualRainMm(), dry.annualRainMm())
        println(
            "MOISTURE WARM START control, the water dropped: first lap %.2e of its sources, %d laps against %d, land %.2e and planet %.2e of the mean rain"
                .format(firstLap, dry.budgets.size / 2, whole.budgets.size / 2, land, planet)
        )
        assertTrue(firstLap > CLOSURE_TOLERANCE, "a march that dropped its water closed its first lap")
        assertTrue(land > SAME_START_TOLERANCE && planet > SAME_START_TOLERANCE, "a march that dropped its water passed the same-start bound")
    }
}
