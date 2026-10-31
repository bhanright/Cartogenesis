package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.LongMinHeap
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.SeaConfig
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldScale

/** Where the shoreline sits, which cells are land, and how far each cell stands from the water. */
data class SeaLevelResult(
    /**
     * The height the shoreline sits at, in the height field's own 0..1 units — the same units
     * `ErosionResult.height` is in, not [relativeElevation]'s. A cell at or above it is land; a
     * cell below it is water.
     *
     * Since S2 that field is an absolute altitude, so this converts to metres through
     * `WorldScale.altitudeAtField` and comes back near zero: how far it sits from zero is how far
     * the world's water volume is from the one the crust's own levels imply, which `UnitsTest`
     * measures.
     */
    val shorelineHeight: Float,
    /** One entry per cell, row-major, true where that cell is land. */
    val isLand: BooleanArray,
    /**
     * Elevation relative to the shoreline, on the land's half of the world's ruler above it and
     * the sea's half below: 1 is `WorldScale.highestLandMetres` up and -1 is `deepestOceanMetres`
     * down. This is what climate, rivers and rendering all work from.
     *
     * A declaration rather than a normalisation since S2. Before it, each half was divided by the
     * range that particular world happened to occupy, so +1 meant "as high as this world goes" and
     * a constant read through `WorldScale.metresAboveShoreline` was only approximately the depth it
     * said. Now no cell need reach either end — a world whose tallest mountain is four kilometres
     * tops out at 0.67 — and every constant means the same metres on every seed.
     */
    val relativeElevation: FloatField,
    /** How many entries of [isLand] are true. */
    val landCellCount: Int,
    /**
     * The sediment's compacted thickness over each cell's bedrock as the basins and margins laid it,
     * meters, row-major, less what a later cut took off it: an outlet breached through a sill, the
     * ice's carving. Empty where nothing was laid. Read by the routing surface, which buries the
     * relief finer than a cell under it ([ChannelFrame.routingSea]).
     */
    val fillThicknessMetres: FloatArray = FloatArray(0)
)

/**
 * Step 3 of the pipeline: choose the height the shoreline sits at, and split the world around it.
 *
 * The shoreline is the level at which the ocean's basins hold the planet's water
 * ([WorldGenConfig.oceanWaterKm3]; [levelHolding]), so the share of the surface the sea covers is
 * an outcome of the water and the ground. Before the cut the sediment the land shed is laid on the
 * margins and in the basins ([SedimentFill]); after it, rules each with its own switch in [SeaConfig]
 * and its own function below: water the ocean cannot reach becomes land
 * ([markUnreachableWaterAsLand]), a basin drowned that way has its outlet cut
 * ([drainDrownedBasins]), and the drowned valleys and the graded shores move the coast.
 *
 * The background — what each rule is modelling, what it was measured against, and what was tried
 * and reverted on the way — is in `GEOGRAPHY.md` and in [SeaConfig]'s own documentation. See
 * docs/DESIGN_LEDGER.md, B1, B2, H5 and H5b.
 */
object SeaLevelStage {

    /**
     * Bins used to *bracket* the shoreline before [thresholdAtRank] resolves it exactly. The width
     * of a bin decides only how many cells the second pass has to sort, never the answer.
     */
    private const val HISTOGRAM_BINS = 4096

    /**
     * The smallest span the shoreline-relative normalisation is allowed to divide by.
     *
     * [SeaLevelResult.relativeElevation] divides a cell's distance from the shoreline by the range
     * available on its own side of it, and a world of uniform height — which the tests build —
     * would divide by zero. Flooring the divisor gives such a world a field of zeroes rather than
     * a field of NaN.
     */
    private const val MIN_RANGE = 1e-6f

    /**
     * The most times the sediment is laid again against the stand its last laying gave
     * ([layAndCut]). A ceiling: each laying moves the stand back by a third to nearly all of the last
     * one's move the other way, and laid halfway between the two each round takes it under
     * [relaidShorelineMetres] in a few (docs/DESIGN_LEDGER.md, TH1-3 and TH1-3c).
     */
    private const val MAX_RELAYING_ROUNDS = 6

    /**
     * How far the stand may move under a laying before the sediment is laid again against it, in
     * meters: a tenth of the shelf break's depth, the most a shelf may stand off the depth it was
     * built to and still be that shelf.
     */
    private const val RELAID_SHORELINE_METRES = 13.0

    /**
     * How far the stand may move under a laying before the sediment is laid again: no more than
     * [RELAID_SHORELINE_METRES], and no more than a filled plain rises across one of [config]'s
     * cells (`SeaConfig.filledPlainMetresPerKm`), so a coast across a filled plain stands within a
     * cell of where the plain was laid to meet it.
     */
    private fun relaidShorelineMetres(config: WorldGenConfig): Double =
        minOf(RELAID_SHORELINE_METRES, config.sea.filledPlainMetresPerKm * config.cellWidthKm)

    /**
     * The most passes [drainDrownedBasins] makes over the drowned basins' outlets.
     *
     * A ceiling rather than a count: the loop stops as soon as a pass finds nothing left to cut,
     * which on most seeds is well inside it, and a pass that finds nothing costs nothing beyond one
     * priority flood. What the ceiling is for is the case that does not stop quickly — a sill
     * standing high above the shoreline, which the outflow takes down by one stream-power bite per
     * pass exactly as a knickpoint retreats over successive floods.
     *
     * Eight at H5b, which measured the retreat stopping by the seventh pass on the largest drowned
     * basin it had. Sixteen since S1 gave the sea's stand its true depth: a lowstand of 120 m is
     * twice the drop seed 718106 was getting while the same setting was read against that world's
     * own land relief, so the tract the sea comes back over is deeper, its sill higher, and the
     * retreat has further to go.
     *
     * Sixteen is again where the retreat stops rather than where a guard turns green, and this
     * time the curve was printed. On seed 718106 at 512 the pass removes 0.60, 0.34, 0.22, 0.14,
     * 0.089, 0.057, 0.038, 0.025, 0.016, 0.011, 0.0070, 0.0047, 0.0032, 0.0022, 0.0016 and 0.0012
     * of the height field per pass — a geometric retreat at about 0.65 a pass, which never reaches
     * zero and is a thousandth of the first pass by the sixteenth. Run to forty instead, the
     * largest drowned basin comes out at the same 0.3515% of the land it does at sixteen. Not
     * more, because each pass that does find something is a priority flood and a D8 route over the
     * whole grid.
     *
     * The 2.0 line re-derived the same eight to ten over the same span, for its own reason: the
     * breach there stopped measuring a sill that runs level to the water as having no gradient, so
     * a notch that never cut now cuts and the retreat has more to remove per pass. That reason
     * survives this merge and the ten does not, because it was read against a lowstand of the old
     * shallow depth. A pass that cuts more can only shorten the retreat, and the loop leaves early
     * when a pass finds nothing, so sixteen still bounds it.
     * See docs/DESIGN_LEDGER.md, H5b, S1 and F22, for the pass-by-pass figures.
     */
    internal const val MAX_POST_CUT_OUTLET_PASSES = 16

    /**
     * The percentile cut on its own, without the three rules that [apply] runs on top of it.
     *
     * [seaLevelFraction] is the share of the planet's surface to put under water, clamped to 0..1:
     * of its area on the sphere, each cell weighing the cosine of its row's latitude, and not of the
     * map's cells, which count a polar sea several times over (see [shorelineForFraction]).
     * [lowstandShareOfField] then drops the shoreline below where the percentile puts it, as a
     * fraction of the height field's whole range; at zero the arithmetic is the plain percentile
     * cut, to the last bit.
     *
     * Of the *field*, and not of the land's relief above the shoreline, which is what it was until
     * S1. The shoreline is a level in the height field and moving it is neither a height above the
     * water nor a depth below it, so the ruler it takes is the field's own —
     * `WorldScale.reliefSpanMetres`. The old form multiplied by a measured range that is 0.25 of
     * the field on one seed and 0.59 on another, so the same setting was a different lowstand on
     * every world and at every grid; this one is 120 m everywhere.
     *
     * The hydraulic rounds call this once per round to find the base level they grade to, and
     * handing them a lower one is what lets a valley continue below today's shoreline. See
     * [SeaConfig.lowstandMetres] and docs/DESIGN_LEDGER.md, H5 and S1.
     *
     * Named apart from [apply] rather than overloading it: a caller that wanted the whole stage
     * and reached the two-float form by accident would silently lose the enclosure rule, the
     * drowned basins' outlets and the shelf. A whole-stage entry point is `apply`; a partial one
     * says which part it does.
     */
    fun percentileCut(
        height: FloatField,
        seaLevelFraction: Float,
        scale: WorldScale,
        lowstandShareOfField: Float = 0f
    ): SeaLevelResult {
        val submergedFraction = seaLevelFraction.coerceIn(0f, 1f)
        val todaysShoreline = shorelineForFraction(height, submergedFraction)
        val shorelineHeight = todaysShoreline - lowstandShareOfField

        return landAndWaterAt(height, shorelineHeight, scale)
    }

    /**
     * Land, water and the shoreline-relative field, for a shoreline already decided.
     *
     * The two halves of [SeaLevelResult.relativeElevation] are divided by the two halves of the
     * *declared* ruler — `highestLandMetres` above the water and `deepestOceanMetres` below it,
     * each as a share of the height field — and not by the range this particular world happens to
     * occupy. That is only possible since S2: isostasy gives the field an absolute vertical scale,
     * so `+1` means six kilometres up on every seed rather than "as high as this world happens to
     * go", and `WorldScale.metresAboveShoreline` is exactly true instead of approximately so.
     *
     * What it costs is that no cell need reach 1 or -1, which is the honest answer — a world whose
     * tallest mountain is four kilometres has a tallest mountain of four kilometres. What it buys
     * is that every constant read through the ruler means the same depth everywhere: the shelf
     * break really is at 1,000 m, the navigable depth really is where it says, and the hypsometric
     * curve is a measurement rather than a normalisation. See `UnitsTest`.
     */
    private fun landAndWaterAt(
        height: FloatField,
        shorelineHeight: Float,
        scale: WorldScale
    ): SeaLevelResult {
        val cellCount = height.data.size
        val isLand = BooleanArray(cellCount)
        val relativeElevation = FloatField(height.width, height.height)

        val landHalfOfField = scale.landHalfOfField.coerceAtLeast(MIN_RANGE)
        val seaHalfOfField = scale.seaHalfOfField.coerceAtLeast(MIN_RANGE)

        var landCellCount = 0
        for (cell in 0 until cellCount) {
            val groundHeight = height.data[cell]
            if (groundHeight >= shorelineHeight) {
                isLand[cell] = true
                landCellCount++
                relativeElevation.data[cell] = (groundHeight - shorelineHeight) / landHalfOfField
            } else {
                relativeElevation.data[cell] = (groundHeight - shorelineHeight) / seaHalfOfField
            }
        }

        return SeaLevelResult(shorelineHeight, isLand, relativeElevation, landCellCount)
    }

    /**
     * The whole stage on a world: the sediment its rounds delivered laid on its eroded ground
     * ([SedimentFill]), then the cut over that ground ([apply]).
     *
     * In the design review's order: the rounds graded to a provisional coast and delivered their sediment
     * against it; the sediment is laid here against the sea the planet's water holds on the eroded
     * ground; and the cut then finds the level the same water stands at over the finished ground,
     * which the laid sediment has raised, since every meter of it on the sea floor stands in for a
     * meter of water less what the mantle takes. The sediment is laid once more against that stand
     * where it moved the shoreline by more than [relaidShorelineMetres], so the shelves are cut
     * to the sea that is drawn and not to the one before the sediment was laid.
     */
    fun apply(erosion: ErosionResult, plates: PlateResult, config: WorldGenConfig): SeaLevelResult =
        layAndCut(erosion, plates, config).sea

    /**
     * [apply], keeping what the sediment's laying did, for the guards: the sea it ends with, the
     * laying that stands, the shoreline the planet's water held before any sediment was laid, and the
     * shoreline the laying that stands was laid against, in the height field's units.
     */
    internal class Laid(val sea: SeaLevelResult, val fill: SedimentFill.Result, val provisionalShorelineHeight: Float, val laidAgainstShorelineHeight: Float)

    internal fun layAndCut(erosion: ErosionResult, plates: PlateResult, config: WorldGenConfig): Laid {
        val provisional = oceanHoldingTheWater(erosion.height, config)
        // A first laying of the shelf alone finds where the laid sediment stands the sea; the wedge
        // is then laid whole against that stand, and again while its own stand moves the shoreline.
        // Each laying is against a level and the sea that level makes on the eroded ground the
        // sediment is laid on, not the sea the last laying's own ground made: a sag that laying
        // filled is a sag again under the next.
        val shelfOnly = SedimentFill.apply(config, erosion, plates, provisional.shorelineHeight, oceanMaskOf(provisional), withFront = false)
        var level = oceanHoldingTheWater(shelfOnly.height, config).shorelineHeight
        var fill = SedimentFill.apply(config, erosion, plates, level, seaAt(erosion.height, level, config))
        // The stand the sediment is laid against is the fixed point of this laying, and a laying
        // moves the stand back against its own move (a higher sea floods coastal lows the next laying
        // fills as plains, which hold less of the water), by a third of it on one world and by nearly
        // all of it on another. Each laying is halfway between the last level and the stand it gave,
        // and once two layings have put the fixed point between them, halfway between those: the
        // laying's answer jumps by a few meters as a river's mouth crosses a cell, so the bracket,
        // not the last move, is what says the level is found.
        val toleranceField = (relaidShorelineMetres(config) / config.scale.reliefSpanMetres).toFloat()
        var below = Float.NaN
        var above = Float.NaN
        for (round in 0 until MAX_RELAYING_ROUNDS) {
            val stand = oceanHoldingTheWater(fill.height, config).shorelineHeight
            val movedMetres = (stand - level) * config.scale.reliefSpanMetres
            SedimentFill.trace?.invoke("laying round $round moved the stand $movedMetres m")
            if (kotlin.math.abs(movedMetres) <= relaidShorelineMetres(config)) break
            if (stand > level) below = level else above = level
            level = if (below.isNaN() || above.isNaN()) (level + stand) / 2f else {
                if (above - below <= toleranceField) break
                (below + above) / 2f
            }
            fill = SedimentFill.apply(config, erosion, plates, level, seaAt(erosion.height, level, config))
        }
        val cut = apply(fill.height, config)
        return Laid(cut.copy(fillThicknessMetres = fillKept(cut, fill, config)), fill, provisional.shorelineHeight, level)
    }

    /**
     * The fill's thickness each cell of [cut] keeps: what [fill] laid there, less what the cut took
     * off a cell of land (an outlet breached through a sill), and never less than nothing. A cell the
     * cut left as it was reads its laid height at the cut's own rule, to the bit.
     */
    private fun fillKept(cut: SeaLevelResult, fill: SedimentFill.Result, config: WorldGenConfig): FloatArray {
        val landHalfOfField = config.scale.landHalfOfField.coerceAtLeast(MIN_RANGE)
        val height = fill.height.data
        val relative = cut.relativeElevation.data
        return FloatArray(fill.depositMetres.size) { cell ->
            val laid = fill.depositMetres[cell]
            if (laid <= 0f || !cut.isLand[cell]) return@FloatArray laid
            val asLaid = (height[cell] - cut.shorelineHeight) / landHalfOfField
            val takenMetres = config.scale.metresAboveShoreline(asLaid - relative[cell])
            if (takenMetres > 0f) (laid - takenMetres).coerceAtLeast(0f) else laid
        }
    }

    /** One entry per cell, true where [cut] puts the ocean. */
    private fun oceanMaskOf(cut: SeaLevelResult): BooleanArray = BooleanArray(cut.isLand.size) { !cut.isLand[it] }

    /** The ocean [shorelineHeight] makes on [height]: the ground below it that the largest body of water reaches. */
    private fun seaAt(height: FloatField, shorelineHeight: Float, config: WorldGenConfig): BooleanArray =
        oceanMaskOf(markUnreachableWaterAsLand(landAndWaterAt(height, shorelineHeight, config.scale), height, config.scale))

    /**
     * The cut over a ground already laid: the level that holds the water, the two rules that
     * decide which water is sea, and the two that decide what shape the shoreline is.
     *
     * In that order, and the order is the argument. The level that holds the planet's water in the
     * ocean alone ([oceanHoldingTheWater]) decides where the coastline is;
     * [markUnreachableWaterAsLand] and [drainDrownedBasins] decide which of the water below it the
     * ocean can actually reach; [DrownedValleys] and [LittoralGrading] move the shoreline itself,
     * and the valleys go first because the grading should be asked about a coast the grid can
     * hold rather than about the channels through it. Each runs as its [SeaConfig] switch asks.
     *
     * The shelf is not drawn here. It was a wedge of fixed width laid round every coast after the
     * cut until TH1-3; it is the margins' sediment now, laid before the cut by [SedimentFill] on
     * the ground this is handed (docs/DESIGN_LEDGER.md, B1 and TH1-3).
     */
    fun apply(height: FloatField, config: WorldGenConfig): SeaLevelResult =
        applyWithValleyBar(height, config, DrownedValleys.RESOLVED_SHARE_OF_A_CELL)

    /**
     * The same cut with [DrownedValleys]' bar moved, which only the diagnosis that asks what the
     * coast would measure with every drowned notch filled ever does. See that constant.
     */
    internal fun applyWithValleyBar(
        height: FloatField,
        config: WorldGenConfig,
        resolvedShareOfCell: Float
    ): SeaLevelResult {
        val seaConfig = config.sea
        // Today's stand, always: the lowstand belongs to the rounds that carved the terrain this is
        // cutting, not to the map that is drawn.
        // The basins the cut turns into land get their outlets cut, now that there is a shoreline
        // for them to be measured against. A basin whose outflow takes its sill under the water
        // joins the ocean and takes its share of the planet's water, so the cut is found once more
        // on the notched ground, the sea standing that much lower. Once: the cut that holds the
        // water has no slack, so every basin a round opened would ask for another, and each would
        // run the passes again over the same sills to cut them a little deeper, which is the
        // passes' own work and already bounded ([MAX_POST_CUT_OUTLET_PASSES]). A basin the lower
        // stand closes again is left at its own level.
        var drained =
            if (seaConfig.enclosedSeaIsLand) oceanHoldingTheWater(height, config)
            else landAndWaterAt(height, levelHolding(height, config.oceanWaterKm3, config), config.scale)
        if (seaConfig.enclosedSeaIsLand && seaConfig.postCutOutlet) {
            val (cut, notched) = drainDrownedBasins(drained, height, config)
            drained = if (notched == null) cut else oceanHoldingTheWater(notched, config)
        }
        // Then the two passes that decide what the coastline the map draws actually is. First the
        // drowned valleys the grid cannot hold: the lowstand cut a channel to every shore and the
        // transgression flooded all of them, and a channel a kilometre wide has no business filling
        // a cell twelve kilometres wide. Then the six thousand years since, in which the waves grade
        // the coasts that are low enough to be graded and leave the rest alone.
        //
        // The enclosure rule is not run again over what either of them leaves: both only ever turn
        // water into land, and neither will touch a cell whose filling would cut the water around it
        // in two, so no body of water can be enclosed by them. See [WaterTopology], and
        // `LittoralCoastTest`, which counts the bodies the ocean cannot reach on both sides.
        val resolved = DrownedValleys.apply(drained, height, config, resolvedShareOfCell)
        return LittoralGrading.apply(resolved, config)
    }

    /**
     * The cut at which the ocean holds the planet's water ([WorldGenConfig.oceanWaterKm3]), every
     * body of water it cannot reach marked land at its own level ([markUnreachableWaterAsLand]).
     *
     * Water the ocean cannot reach stands at the level its own basin's water balance gives it, a
     * lake or a dry floor, whatever its size: the Caspian's at -28 m, the Dead Sea's at -430, the
     * Qattara dry at -133. Left at the sea's level, a basin larger than any lake Earth has was drawn
     * as an enclosed sea, which on the history's worlds came to millions of square kilometers on a
     * craton's dips, studded with the craton's relief as islets (docs/DESIGN_LEDGER.md, TH1-1c). So
     * only the ocean holds the water, and it takes the lowest ground connected to it as it rises,
     * which is where Earth's epicontinental seas lie (Hudson Bay, the Baltic, the North Sea).
     */
    internal fun oceanHoldingTheWater(height: FloatField, config: WorldGenConfig): SeaLevelResult =
        markUnreachableWaterAsLand(
            landAndWaterAt(height, levelHolding(height, config.oceanWaterKm3, config), config.scale),
            height, config.scale
        )

    /**
     * The level, in [height]'s own units, at which the water connected to the map's lowest cell
     * holds [waterKm3]; the top of the map's range when it cannot hold that much.
     *
     * A priority flood from the lowest cell (Barnes, Lehman and Mulla 2014) takes every cell in the
     * order of the lowest water level that reaches it, which is the order the ocean takes the
     * ground as it rises: a hollow joins when the water tops its sill, not when it tops its floor.
     * Below the level that reaches the next cell the ocean's volume is `level * area - sum(area *
     * ground)` over the cells already taken, linear in the level, so the level that holds the
     * water is solved exactly on the segment it falls in, with no bisection and no tolerance. Each
     * cell weighs its area on the sphere, the cosine of its row's latitude, scaled so the map's
     * cells add up to the planet's surface.
     *
     * The ocean is the water joined to the lowest cell: the deepest trench lies in it on every
     * world with an ocean, and [markUnreachableWaterAsLand] afterwards keeps the largest body,
     * which is the same body.
     */
    fun levelHolding(height: FloatField, waterKm3: Double, config: WorldGenConfig): Float {
        val cellsAcross = height.width
        val cellsDown = height.height
        val cellCount = cellsAcross * cellsDown
        val ground = height.data
        if (cellCount == 0) return 0f
        if (waterKm3 <= 0.0) return height.min()
        val rowAreaKm2 = rowAreasKm2(cellsAcross, cellsDown, config.scale.sphereAreaKm2)
        var lowest = 0
        for (cell in 1 until cellCount) if (ground[cell] < ground[lowest]) lowest = cell

        val reached = BooleanArray(cellCount)
        val reachLevel = FloatArray(cellCount)
        val heap = LongMinHeap(cellsAcross * 4)
        reached[lowest] = true
        reachLevel[lowest] = ground[lowest]
        heap.push(FlowRouting.encode(ground[lowest], lowest))
        // The water in the height field's units times square kilometers, which is what the running
        // sums below are kept in: a meter is 1 / reliefSpanMetres of the field, a cubic kilometer a
        // square kilometer a thousand meters deep.
        val waterFieldKm2 = waterKm3 * METRES_PER_KILOMETRE / config.scale.reliefSpanMetres
        var areaTakenKm2 = 0.0
        var groundTakenFieldKm2 = 0.0
        while (!heap.isEmpty()) {
            val cell = FlowRouting.decodeIndex(heap.pop())
            val level = reachLevel[cell]
            val areaKm2 = rowAreaKm2[cell / cellsAcross]
            areaTakenKm2 += areaKm2
            groundTakenFieldKm2 += areaKm2 * ground[cell]
            FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { next ->
                if (!reached[next]) {
                    reached[next] = true
                    val nextLevel = if (ground[next] > level) ground[next] else level
                    reachLevel[next] = nextLevel
                    heap.push(FlowRouting.encode(nextLevel, next))
                }
            }
            // The level that holds the water over the cells taken so far, if it lies no higher than
            // the level the next cell is reached at; otherwise that cell joins first.
            val holding = (waterFieldKm2 + groundTakenFieldKm2) / areaTakenKm2
            if (heap.isEmpty() || holding <= reachLevel[FlowRouting.decodeIndex(heap.peek())]) {
                return if (heap.isEmpty() && holding > height.max()) height.max() else holding.toFloat()
            }
        }
        return height.max()
    }

    /**
     * Each row's cell area on the sphere, km²: the cosine of the row's latitude, scaled so the map's
     * cells add up to [sphereAreaKm2].
     */
    private fun rowAreasKm2(cellsAcross: Int, cellsDown: Int, sphereAreaKm2: Double): DoubleArray {
        val weights = DoubleArray(cellsDown) { row ->
            kotlin.math.cos(kotlin.math.PI / 2 - (row + 0.5) / cellsDown * kotlin.math.PI)
        }
        val total = weights.sum() * cellsAcross
        return DoubleArray(cellsDown) { weights[it] * sphereAreaKm2 / total }
    }

    /**
     * The level cut on its own: land and water split at the level where the water joined to the
     * lowest cell holds [config]'s planet's water ([levelHolding]), every hollow below it water,
     * with none of the rules [apply] runs on top. The water's counterpart of [percentileCut].
     */
    fun levelCut(height: FloatField, config: WorldGenConfig): SeaLevelResult =
        landAndWaterAt(height, levelHolding(height, config.oceanWaterKm3, config), config.scale)

    /**
     * The share of the planet's surface the planet's water covers on [height], 0..1: the ocean
     * [oceanHoldingTheWater] finds there, before any of the stage's other rules. The provisional
     * sea the hydraulic rounds grade to ([ErosionStage]).
     */
    fun oceanShareHolding(height: FloatField, config: WorldGenConfig): Float =
        waterShare(oceanHoldingTheWater(height, config)).toFloat()

    /**
     * The share of the planet's surface [result] puts under the sea, 0..1, each cell weighing the
     * cosine of its row's latitude: the outcome of the planet's water on its ground, which the
     * application shows beside the water's setting.
     */
    fun oceanShareOfSurface(result: SeaLevelResult): Float = waterShare(result).toFloat()

    /**
     * The water [result]'s ocean holds, km³: every cell under the sea, its depth below the shoreline
     * times its area on [config]'s planet. What the guards hold against [WorldGenConfig.oceanWaterKm3].
     */
    fun oceanVolumeKm3(result: SeaLevelResult, config: WorldGenConfig): Double {
        val cellsAcross = result.relativeElevation.width
        val cellsDown = result.relativeElevation.height
        val rowAreaKm2 = rowAreasKm2(cellsAcross, cellsDown, config.scale.sphereAreaKm2)
        var volumeKm3 = 0.0
        for (cell in result.isLand.indices) {
            if (result.isLand[cell]) continue
            val depthMetres = -config.scale.metresBelowShoreline(result.relativeElevation.data[cell]).toDouble()
            if (depthMetres > 0.0) volumeKm3 += rowAreaKm2[cell / cellsAcross] * depthMetres / METRES_PER_KILOMETRE
        }
        return volumeKm3
    }

    /** The share of the planet's area [result] puts under water, each cell weighing its row's cosine of latitude. */
    private fun waterShare(result: SeaLevelResult): Double {
        val rows = result.relativeElevation.height
        val columns = result.relativeElevation.width
        var water = 0.0
        var total = 0.0
        for (row in 0 until rows) {
            val weight = kotlin.math.cos(kotlin.math.PI / 2 - (row + 0.5) / rows * kotlin.math.PI)
            total += weight * columns
            for (column in 0 until columns) if (!result.isLand[row * columns + column]) water += weight
        }
        return if (total > 0.0) water / total else 0.0
    }

    /** Metres in a kilometer, for the volumes this stage reckons in cubic kilometers. */
    private const val METRES_PER_KILOMETRE = 1_000.0

    /**
     * Water the ocean cannot reach is not sea: every body of water that is not the ocean becomes
     * land, at the height it already stands at.
     *
     * The percentile cut is a statement about the height field and nothing else, so every hollow
     * below it comes out as ocean whether or not a drop of ocean could get there — and near a coast
     * the hydraulic rounds leave a great many such hollows one cell across, each of which stops a
     * D8 river dead. This is the smallest thing that can be true about them: label the water, find
     * the ocean, mark the rest land. Nothing is raised, nothing is moved, and no coastline the
     * ocean actually touches changes by a cell. Where the water goes next is the river stage's
     * business — its depression fill raises each hollow to its lowest outlet and the water balance
     * decides whether it keeps a lake or dries to a playa, which is the right way round, because a
     * lake below sea level is a real landform.
     *
     * Three things here are load-bearing:
     *
     *  - **Eight-connectivity, wrapping in x.** Every neighbour walk in this generator is the
     *    eight-cell one and the map is a cylinder, so this has to be as well. It also decides the
     *    case that made an earlier attempt fail: a rift's gulfs hang off the ocean through sills
     *    that can be a single cell wide, and under four-connectivity a diagonal sill reads as
     *    closed, turning the whole chain of gulfs into lakes.
     *  - **The ocean is the largest body**, not the one touching some edge. The map has no edge in
     *    x and its poles are land as often as not.
     *  - **A converted cell's [SeaLevelResult.relativeElevation] is renormalised into the land's
     *    units** — negative, since it is below the shoreline, but scaled by the same relief its new
     *    neighbours are. Left in the sea's units it would look several times deeper or shallower
     *    than it is to the depression fill, which compares it against exactly those neighbours.
     *
     * Whatever its size. From H5 to TH1-1c a body larger than the Caspian was left as sea, and the
     * cut stayed where the percentile put it; the history's cratons then drowned under it as
     * enclosed seas of millions of square kilometers ([oceanHoldingTheWater]; docs/DESIGN_LEDGER.md,
     * H5 and TH1-1c).
     */
    private fun markUnreachableWaterAsLand(
        base: SeaLevelResult,
        height: FloatField,
        scale: WorldScale
    ): SeaLevelResult {
        val cellsAcross = height.width
        val cellsDown = height.height
        val cellCount = cellsAcross * cellsDown
        val waterCellCount = cellCount - base.landCellCount
        if (waterCellCount == 0) return base

        // Body id per water cell, -1 on land. One flood fill per body over an explicit stack: the
        // largest body is most of the map and recursion would not survive it.
        val bodyOfCell = IntArray(cellCount) { -1 }
        val frontier = IntArray(waterCellCount)
        val cellsInBody = ArrayList<Int>()
        var bodyCount = 0
        var oceanBody = -1
        var oceanCellCount = 0
        for (start in 0 until cellCount) {
            if (base.isLand[start] || bodyOfCell[start] >= 0) continue
            val body = bodyCount++
            var frontierSize = 0
            bodyOfCell[start] = body
            frontier[frontierSize++] = start
            var found = 0
            while (frontierSize > 0) {
                val cell = frontier[--frontierSize]
                found++
                FlowRouting.forEachNeighbour(
                    cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross
                ) { neighbour ->
                    if (!base.isLand[neighbour] && bodyOfCell[neighbour] < 0) {
                        bodyOfCell[neighbour] = body
                        frontier[frontierSize++] = neighbour
                    }
                }
            }
            cellsInBody.add(found)
            if (found > oceanCellCount) {
                oceanCellCount = found
                oceanBody = body
            }
        }
        if (bodyCount <= 1) return base

        val isLand = base.isLand.copyOf()
        val relativeElevation = base.relativeElevation.copy()
        val landHalfOfField = scale.landHalfOfField.coerceAtLeast(MIN_RANGE)
        var landCellCount = base.landCellCount
        for (cell in 0 until cellCount) {
            val body = bodyOfCell[cell]
            if (body < 0 || body == oceanBody) continue
            isLand[cell] = true
            landCellCount++
            relativeElevation.data[cell] =
                (height.data[cell] - base.shorelineHeight) / landHalfOfField
        }

        return SeaLevelResult(base.shorelineHeight, isLand, relativeElevation, landCellCount)
    }

    /**     * Cuts the outlet of every basin the enclosure rule just made, on the far side of the cut.
     *
     * [markUnreachableWaterAsLand] hands the river stage a hollow whose floor lies below sea level
     * and whose rim is ordinary land, and the depression fill then raises the hollow to that rim —
     * which can be a great deal wider than the water that was there, because the ground around a
     * coastal saucer is low. Neither mechanism that sizes the other lakes can reach it: the in-round
     * notch runs while that ground is still under the provisional sea, so there is no lip to cut and
     * no outflow to cut with, and the water balance cannot drain a floor that is already below sea
     * level, because there is nowhere for the water to go.
     *
     * So this is the in-round breach again, on the same terms — [FlowRouting.spillways] over the
     * filled surface, stream power with `ErosionConfig.outletIncisionRatio` and the basin's whole
     * catchment as the discharge — with two differences that follow from *where* it runs rather than
     * from any change of mind about the physics:
     *
     *  - **Only the drowned basins.** A basin whose floor stands above the cut is the in-round
     *    notch's, was already worked by twelve rounds of it, and cutting it again here would drain
     *    the world's ordinary lakes a thirteenth time. The test is the basin's own floor.
     *  - **The notch may reach the waterline.** Inside the rounds the cut stops at the sea, which is
     *    the base level a river grades to. Here the water behind the sill stands *below* the sea and
     *    the river crossing the sill grades to that, so the basin's own floor is the limit. Where
     *    the outflow can take the sill under the waterline the basin joins the ocean at the next
     *    labelling and the map shows an arm of the sea with a narrow mouth; where it cannot, the
     *    basin keeps a lake below sea level.
     *
     * Two invariants hold this in its seam. The terrain the cut makes lives in
     * [SeaLevelResult.relativeElevation] and never in `ErosionResult.height`, which this stage is
     * handed and must not rewrite: erosion is a stage of its own with its own reuse guard and its
     * own section in a save, and a stage that edited its predecessor's result would be recomputed
     * away the next time anything upstream changed. And what the notch takes leaves the model, as
     * the closing breach's spoil does: there is no walk left to carry it downstream, and the
     * sediment ledger belongs to the hydraulic rounds, which closed two stages ago.
     *
     * Deterministic and re-runnable: the pass reads only the height field and the config, so
     * `WorldGenerationEngine`'s stage reuse gets the same answer as a fresh generation.
     *
     * See [SeaConfig.postCutOutlet], `GEOGRAPHY.md` and docs/DESIGN_LEDGER.md, H5b, for what this was
     * measured to do.
     *
     * Returns the cut as the outlets leave it, and the ground with their notches cut in it, a copy
     * of [height], or null where no notch was cut.
     */
    private fun drainDrownedBasins(
        enclosed: SeaLevelResult,
        height: FloatField,
        config: WorldGenConfig
    ): Pair<SeaLevelResult, FloatField?> {
        val cellsAcross = height.width
        val cellsDown = height.height
        val shorelineHeight = enclosed.shorelineHeight
        val scale = config.scale
        val landHalfOfField = scale.landHalfOfField.coerceAtLeast(MIN_RANGE)
        // The same rates the hydraulic rounds cut with, converted from the world's scale and this
        // grid: this pass is the outlet notch run once more on the far side of the cut, so it must
        // use the notch's own reach, gradient and stream power and not a second copy of them.
        val rates = HydraulicErosion.Rates(config, waterShare(enclosed).toFloat())

        var current = enclosed
        var workingHeight: FloatField? = null
        repeat(MAX_POST_CUT_OUTLET_PASSES) {
            if (current.landCellCount == 0) return current to workingHeight
            // A copy, because the breach lowers the surface it is handed along with the terrain and
            // the next pass takes its own from the re-cut.
            val relativeElevation = current.relativeElevation.copy()
            val isLand = current.isLand
            val filled = FlowRouting.fillDepressions(
                cellsAcross, cellsDown, isLand, relativeElevation
            )
            val flowDirections = FlowRouting.flowDirections(
                cellsAcross,
                cellsDown,
                isLand,
                relativeElevation,
                filled,
                config.seed,
                config.routingSteps,
                FlowRouting.smoothFieldLatticeColumns(config),
                config.facetRouting,
                config.flatPotential
            )
            // The land count and the land mask must agree, because every walk below sizes its
            // arrays by the one and fills them from the other; a mismatch would surface as an index
            // one past an array's end deep inside the routing, which is exactly how a 2048 run once
            // failed on a machine that was corrupting memory. One scan per pass names the fault
            // where it is instead.
            run {
                var counted = 0
                for (cell in isLand.indices) if (isLand[cell]) counted++
                check(counted == current.landCellCount) {
                    "the drowned-basin pass was handed $counted land cells under a count of ${current.landCellCount}"
                }
            }
            val catchmentArea = FlowRouting.accumulate(
                cellsAcross, cellsDown, isLand, filled, flowDirections, current.landCellCount, config.routingSteps
            ) { 1f }
            val spillways = FlowRouting.spillways(
                cellsAcross, cellsDown, isLand, relativeElevation.data, filled.data,
                flowDirections, rates.pondDepth
            )

            // A floor at or above zero stands above the shoreline in relative units, so that basin
            // belongs to the notch inside the rounds. Marking its spill rather than filtering the
            // arrays keeps this one specific set of basins rather than a renumbering of them.
            var drownedBasinCount = 0
            for (basin in 0 until spillways.count) {
                if (spillways.floor[basin] >= 0f) spillways.spill[basin] = -1
                else if (spillways.spill[basin] >= 0) drownedBasinCount++
            }
            if (drownedBasinCount == 0) return current to workingHeight

            val terrain = workingHeight ?: height.copy().also { workingHeight = it }
            val breached = HydraulicErosion.breach(
                config.erosion, rates, cellsAcross, spillways, isLand, relativeElevation.data,
                filled.data, flowDirections, catchmentArea.data,
                current.landCellCount.toFloat(), landHalfOfField, terrain.data,
                settled = null, load = null, belowSea = true
            )
            // Nothing left that the outflow can take off a sill: every basin still here is one the
            // water cannot open, and another pass would only cost a priority flood.
            if (breached.cells == 0) return current to workingHeight
            current = markUnreachableWaterAsLand(landAndWaterAt(terrain, shorelineHeight, scale), terrain, scale)
        }
        return current to workingHeight
    }

    /**
     * The height below which [submergedFraction] of the planet's surface lies, by area on the sphere.
     *
     * The map's cells are a degree of longitude wide at every latitude, so a cell at sixty degrees is
     * half the ground of one at the equator and the map's rows near a pole count a sea many times
     * over. The tectonic history lays its crust on the sphere, a share of its area, and on the map's
     * cells that crust was a share that moved with its latitude: the same crust drew 0.35 of the
     * cells where it lay near the equator and 0.47 where it lay toward a pole, and the cut that put
     * the slider's share of cells under water landed hundreds of metres from the level the crust
     * floats at (docs/DESIGN_LEDGER.md, TH1-1b). Weighing each cell by its area, the slider asks for
     * the share of the planet the sea covers, which is what a share of an ocean is.
     */
    private fun shorelineForFraction(height: FloatField, submergedFraction: Float): Float {
        val rowWeights = DoubleArray(height.height) { row ->
            kotlin.math.cos(kotlin.math.PI / 2 - (row + 0.5) / height.height * kotlin.math.PI)
        }
        var total = 0.0
        for (weight in rowWeights) total += weight * height.width
        return thresholdAtWeight(height, rowWeights, submergedFraction * total)
    }

    /**
     * The height with [targetWeight] of the map's area below it, each cell weighing its row's
     * [rowWeights] — resolved exactly, not to the nearest histogram bin.
     *
     * The histogram only brackets the answer, and taking the bracketing bin's lower edge instead
     * leaves every cell *inside* that bin above water, so the land fraction overshoots by whatever
     * share of the map the bin holds. That share is not small: a sea-level cut lands, by its
     * nature, in a lump of ocean floor at a near-uniform depth, and the bracketing bin has measured
     * as much as 5% of the map. A second pass over the few hundred cells of that one bin picks the
     * height that puts exactly the right area below it, for one extra scan and an array a few
     * thousand long. See docs/DESIGN_LEDGER.md, B2.
     */
    private fun thresholdAtWeight(height: FloatField, rowWeights: DoubleArray, targetWeight: Double): Float {
        val lowest = height.min()
        val highest = height.max()
        if (highest - lowest <= 0f) return lowest
        if (targetWeight <= 0.0) return lowest

        val binsPerUnitHeight = (HISTOGRAM_BINS - 1) / (highest - lowest)
        fun binOf(value: Float) =
            ((value - lowest) * binsPerUnitHeight).toInt().coerceIn(0, HISTOGRAM_BINS - 1)

        val columns = height.width
        val histogram = DoubleArray(HISTOGRAM_BINS)
        for (cell in height.data.indices) histogram[binOf(height.data[cell])] += rowWeights[cell / columns]

        var weightBelowBracket = 0.0
        var bracketBin = HISTOGRAM_BINS - 1
        for (bin in 0 until HISTOGRAM_BINS) {
            if (weightBelowBracket + histogram[bin] >= targetWeight) {
                bracketBin = bin
                break
            }
            weightBelowBracket += histogram[bin]
        }

        var count = 0
        for (value in height.data) if (binOf(value) == bracketBin) count++
        if (count == 0) return highest
        // Each bracketed cell as its height's bits beside its index, so one sort orders them by
        // height and then by place, the same on every run.
        val bracket = LongArray(count)
        var written = 0
        for (cell in height.data.indices) {
            val value = height.data[cell]
            if (binOf(value) == bracketBin) bracket[written++] = (sortableBits(value).toLong() shl 32) or cell.toLong()
        }
        bracket.sort()
        // Everything strictly below the returned value is sea, so the value wanted is the first
        // whose cells below it already hold the area asked for.
        var below = weightBelowBracket
        for (entry in bracket) {
            val cell = (entry and 0xFFFFFFFFL).toInt()
            if (below >= targetWeight) return height.data[cell]
            below += rowWeights[cell / columns]
        }
        return height.data[(bracket.last() and 0xFFFFFFFFL).toInt()]
    }

    /** A float's bits arranged so that signed integer order is the floats' order. */
    private fun sortableBits(value: Float): Int {
        val bits = value.toRawBits()
        return if (bits < 0) bits xor 0x7FFFFFFF else bits
    }
}
