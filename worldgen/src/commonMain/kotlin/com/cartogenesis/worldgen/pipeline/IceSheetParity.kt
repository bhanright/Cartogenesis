package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The synthetic sheet every [IceSheetAccelerator] is held to the processor on, and the measure of
 * how far a device's answer sits from [IceSheet]'s own.
 *
 * One fixture for both devices: the desktop's `GpuIceSheetTest` asserts on it, and the browser's
 * `?selftest` page, which is the only place a browser's device can be reached, reports on it. A
 * synthetic bed and mask rather than a generated world, because the seam takes arrays, so what is
 * measured is the arithmetic and not the pipeline that feeds it; and the same one on both, so the
 * two devices' figures are comparable. Built from [kotlin.random.Random], whose generator is the
 * same on every platform, so the JVM and the browser build the same bed to the bit.
 *
 * [cellsAcross] by [cellsDown] cells, 256 by 128 square ones, with the default settings: a bed of
 * uniform noise over the lower 40% of the ruler, frozen north of the first third and south of the
 * second, and one frozen cell in twenty left off the sheet so its margins are ragged. The frozen
 * thirds reach both poles, so the flow's steps across them, where the ground's tables matter most,
 * are in the fixture; the device is handed the world's own [frame], as a world hands it.
 */
class IceSheetParity private constructor() {

    private val config = WorldGenConfig.forRows(seed = FIXTURE_SEED, rows = ROWS)
    val cellsAcross = config.width
    val cellsDown = config.height
    private val cellCount = cellsAcross * cellsDown

    private val random = Random(NOISE_SEED)
    val bedRelative = FloatArray(cellCount) { random.nextFloat() * BED_SHARE_OF_RULER }
    private val frozen = BooleanArray(cellCount) { cell ->
        val row = cell / cellsAcross
        row < cellsDown / 3 || row > cellsDown * 2 / 3
    }
    val onTheSheet = BooleanArray(cellCount) {
        frozen[it] && random.nextFloat() > SHARE_LEFT_OFF_THE_SHEET
    }
    val metresPerFieldUnit = config.scale.highestLandMetres
    val frame = GroundFrame.of(config)
    val cellSpanKm = sqrt(config.squareKilometresPerCell).toFloat()
    private val marginCells = IceSheet.marginCells(config, frozen)
    private val nearestKm = IceSheet.nearestMarginKm(config, frozen, marginCells)

    /**
     * One dome for the whole fixture, Vialov's over its farthest ice under Antarctica's snow at
     * [FIXTURE_SURFACE_C], handed to every margin cell, which is what a world hands the device.
     */
    private val dome = IceSheet.domeMetres(
        nearestKm.max(), IceSheet.EARTH_SHEET_ACCUMULATION_MM, FIXTURE_SURFACE_C,
        config.climate.lapseRateCPerKm, config.isostasy.iceDensity, config.isostasy.gravity
    )
    val domeMetresOfMargin = FloatArray(cellCount) { if (marginCells[it]) dome else 0f }
    val divideKmOfMargin = FloatArray(cellCount) { if (marginCells[it]) nearestKm.max() else 0f }
    val margin = IceSheet.marginDistanceKm(
        config, frozen, marginCells, bedRelative, metresPerFieldUnit, domeMetresOfMargin, divideKmOfMargin,
        cellSpanKm, nearestKm
    )

    /** The processor's thickness, in metres, per cell: the reference. */
    val processorThicknessMetres = IceSheet.profile(
        margin, bedRelative, onTheSheet, domeMetresOfMargin, divideKmOfMargin, metresPerFieldUnit, cellSpanKm
    )

    /** The processor's flow receiver per cell, -1 where none is lower: the reference. */
    val processorFlowReceiver = IceSheet.flowReceivers(
        frame, bedRelative, processorThicknessMetres, onTheSheet, metresPerFieldUnit
    )

    /**
     * The bed after the stage's cuts, in the elevation field's units: [bedRelative] lowered on
     * [SHARE_CUT] of the cells by up to [DEEPEST_CUT_SHARE_OF_RULER], as a scour basin or an outlet
     * lowers it, and raised on [SHARE_RAISED] of them by up to [HIGHEST_TILL_SHARE_OF_RULER], as
     * till at a snout raises it. Drawn after everything above, so the profile's fixture is the one
     * it always was.
     */
    val bedAfterCutsRelative = FloatArray(cellCount) { cell ->
        val draw = random.nextFloat()
        val amount = random.nextFloat()
        when {
            draw < SHARE_CUT -> bedRelative[cell] - amount * DEEPEST_CUT_SHARE_OF_RULER
            draw < SHARE_CUT + SHARE_RAISED -> bedRelative[cell] + amount * HIGHEST_TILL_SHARE_OF_RULER
            else -> bedRelative[cell]
        }
    }

    /** The processor's thickness over the cut bed, in metres, per cell: the refill's reference. */
    val processorRefilledMetres = IceSheet.thicknessOverCutBed(
        processorThicknessMetres, bedRelative, bedAfterCutsRelative, metresPerFieldUnit
    )

    /**
     * Hands [device] the refill exactly as the glaciation stage would, over the processor's own
     * first thickness, so what is compared is the refill's arithmetic alone.
     */
    suspend fun askDeviceToRefill(device: IceSheetAccelerator): FloatArray? =
        device.thicknessOverCutBed(
            cellsAcross, cellsDown, processorThicknessMetres, bedRelative, bedAfterCutsRelative, metresPerFieldUnit
        )

    /**
     * The largest difference between [onTheDevice] and the processor's refill on any cell, as a
     * share of the processor's thickest refilled ice.
     */
    fun refillGapShare(onTheDevice: FloatArray): Float {
        var worstMetres = 0f
        var thickestMetres = 0f
        for (cell in 0 until cellCount) {
            val apart = abs(onTheDevice[cell] - processorRefilledMetres[cell])
            if (apart > worstMetres) worstMetres = apart
            if (processorRefilledMetres[cell] > thickestMetres) thickestMetres = processorRefilledMetres[cell]
        }
        return if (thickestMetres <= 0f) 0f else worstMetres / thickestMetres
    }

    /** Hands [device] this fixture exactly as the glaciation stage would hand it a world's. */
    suspend fun askDevice(device: IceSheetAccelerator): IceSheetAccelerator.Sheet? =
        device.sheet(
            cellsAcross, cellsDown, margin.distanceKm, margin.nearestCell, bedRelative, onTheSheet,
            domeMetresOfMargin, divideKmOfMargin, metresPerFieldUnit, frame, cellSpanKm
        )

    /** How far [onTheDevice] sits from the processor over the sheet's cells. */
    fun compare(onTheDevice: IceSheetAccelerator.Sheet): Gap {
        var sheetCells = 0
        var worstMetres = 0f
        var thickestMetres = 0f
        var receiversDiffering = 0
        for (cell in 0 until cellCount) {
            if (!onTheSheet[cell]) continue
            sheetCells++
            val apart = abs(onTheDevice.thicknessMetres[cell] - processorThicknessMetres[cell])
            if (apart > worstMetres) worstMetres = apart
            if (processorThicknessMetres[cell] > thickestMetres) {
                thickestMetres = processorThicknessMetres[cell]
            }
            if (onTheDevice.flowReceiver[cell] != processorFlowReceiver[cell]) receiversDiffering++
        }
        return Gap(sheetCells, worstMetres, thickestMetres, receiversDiffering)
    }

    /**
     * Every sheet cell whose receiver on [onTheDevice] differs from the processor's, with the fall
     * per kilometer toward each of the two, both read as [IceSheet.steepestDescent] reads them from
     * the processor's own thickness, so what is compared is the two devices' choice between the same
     * two slopes.
     */
    fun receiverDisagreements(onTheDevice: IceSheetAccelerator.Sheet): List<ReceiverDisagreement> {
        val surface = FloatArray(cellCount) { bedRelative[it] + processorThicknessMetres[it] / metresPerFieldUnit }
        fun slopeTo(cell: Int, receiver: Int): Float =
            if (receiver < 0) 0f
            else (surface[cell] - surface[receiver]) /
                frame.floatChordKm(frame.columnOf(cell), frame.rowOf(cell), frame.columnOf(receiver), frame.rowOf(receiver))
        val found = ArrayList<ReceiverDisagreement>()
        for (cell in 0 until cellCount) {
            if (!onTheSheet[cell]) continue
            val processor = processorFlowReceiver[cell]
            val device = onTheDevice.flowReceiver[cell]
            if (processor == device) continue
            found += ReceiverDisagreement(cell, processor, device, slopeTo(cell, processor), slopeTo(cell, device))
        }
        return found
    }

    /**
     * One cell the two devices route differently: its [processorReceiver] and [deviceReceiver], and
     * the fall per kilometer of the elevation field toward each, [processorSlope] and
     * [deviceSlope], both read by the processor.
     */
    class ReceiverDisagreement(
        val cell: Int,
        val processorReceiver: Int,
        val deviceReceiver: Int,
        val processorSlope: Float,
        val deviceSlope: Float
    ) {
        /** How far apart the two slopes are, as a share of the steeper: a tie's is a float's last bits. */
        val relativeGap: Float
            get() {
                val steeper = maxOf(kotlin.math.abs(processorSlope), kotlin.math.abs(deviceSlope))
                return if (steeper <= 0f) 0f else kotlin.math.abs(processorSlope - deviceSlope) / steeper
            }
    }

    /**
     * The ground the refill freezes when the ice flows by [receivers], a mask of every cell, so the
     * two devices' receivers can be held to the same refill.
     *
     * The fixture's sheet with every cell it leaves off bare: those are holes the sheet closes round,
     * each melting [HOLE_MELT_MM] a year against the [IceSheet.EARTH_SHEET_ACCUMULATION_MM] of snow
     * falling on the sheet, so some freeze over and some do not, and a receiver that moved delivery
     * from one hole to another would show.
     */
    fun refilledMaskWith(receivers: IntArray): BooleanArray {
        val frozenNow = onTheSheet.copyOf()
        val everywhereLand = BooleanArray(cellCount) { true }
        val balanceMm = FloatArray(cellCount) { if (onTheSheet[it]) IceSheet.EARTH_SHEET_ACCUMULATION_MM else -HOLE_MELT_MM }
        GlaciationStage.freezeEnclosedGround(
            frame, everywhereLand, frozenNow, balanceMm, bedRelative, onTheSheet, processorThicknessMetres,
            receivers, metresPerFieldUnit
        )
        return frozenNow
    }

    /**
     * A device's distance from the processor on the fixture: [worstThicknessMetres] is the largest
     * difference in thickness on any sheet cell, [thickestMetres] the processor's thickest ice, and
     * [receiversDiffering] how many of the [sheetCells] flow somewhere else.
     */
    class Gap(
        val sheetCells: Int,
        val worstThicknessMetres: Float,
        val thickestMetres: Float,
        val receiversDiffering: Int
    ) {
        /** The worst thickness difference as a share of the thickest ice. */
        val worstThicknessShare: Float
            get() = if (thickestMetres <= 0f) 0f else worstThicknessMetres / thickestMetres

        /** The receivers that differ as a share of the sheet's cells. */
        val receiversDifferingShare: Float
            get() = if (sheetCells == 0) 0f else receiversDiffering.toFloat() / sheetCells
    }

    companion object {
        /** The fixture, built afresh, with the processor's answer already worked out on it. */
        fun fixture(): IceSheetParity = IceSheetParity()

        /**
         * The world whose default settings the fixture borrows its scale, its ruler and its ice's
         * density from. Only the settings are read, so any seed would give the same fixture.
         */
        private const val FIXTURE_SEED = 718106L

        /**
         * Big enough for sheets of real width, small enough for a page to run on load: 128 rows of
         * square cells, 256 across, the width in cells of the 256 by 256 grid it was before.
         */
        private const val ROWS = 128

        /** The bed's noise, a seed of its own so the grid's seed does not move it. */
        private const val NOISE_SEED = 4242

        /** The bed stands anywhere between the waterline and this share of the ruler's top. */
        private const val BED_SHARE_OF_RULER = 0.4f

        /** One frozen cell in twenty left bare, so the margins are ragged, not straight rows. */
        private const val SHARE_LEFT_OFF_THE_SHEET = 0.05f

        /**
         * The cut bed's cells: a quarter lowered by up to a twentieth of the ruler, a few hundred
         * meters, as deep as the stage's scour and outlets cut, and one in twenty raised by up to
         * a hundredth, a till ridge's height, so the refill meets ice filled in, ice displaced and
         * ice displaced to nothing.
         */
        private const val SHARE_CUT = 0.25f
        private const val DEEPEST_CUT_SHARE_OF_RULER = 0.05f
        private const val SHARE_RAISED = 0.05f
        private const val HIGHEST_TILL_SHARE_OF_RULER = 0.01f

        /** The fixture's ice surface before its dome lifts it, degrees: a polar plateau's. */
        private const val FIXTURE_SURFACE_C = -30f

        /**
         * What a hole in the fixture's sheet melts a year, millimeters of water: about Greenland's
         * ablation zone's, a few hundred a year, enough that a hole fed by a short flow line stays
         * bare and one fed by a long one freezes over.
         */
        private const val HOLE_MELT_MM = 300f
    }
}
