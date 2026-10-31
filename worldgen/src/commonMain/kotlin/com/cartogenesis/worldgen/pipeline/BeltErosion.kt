package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.LongMinHeap
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The belts' recent history as the plate stage hands it to the erosion, one entry per map cell:
 * what tectonics did to the crust over the exposure window, km of thickness, thickening positive;
 * what the orogens' wear took over it, km; and when its thickening began, Myr ago, -1 where none
 * did ([PlateResult.windowTectonicKm]); and the window's length, Myr.
 */
class BeltWindow(
    val tectonicKm: FloatField,
    val wearKm: FloatField,
    val onsetMyrAgo: FloatField,
    val windowMyr: Double
)

/**
 * What the replay did, in cubic meters of rock, and where the rock went; and the meters each cell
 * lost, for the guards that ask how much of a belt's relief survived.
 *
 * The books close: what the rivers cut leaves the belts at their outlets, into the sea or onto the
 * land beyond them, where the foreland's own rivers take it on ([exportedToSeaCubicMeters],
 * [exportedToLandCubicMeters], the second with what a hollow inside a belt holds); what the
 * hillslopes shed onto the ground beside the belts stays there ([shedBesideCubicMeters]). The
 * replay cuts rock and lays none: the rounds that follow it lay the spoil of their own four million
 * years.
 *
 * The crust's side of the books, on the ground: [lossCubicMeters] is everything the rivers and the
 * slopes took off by the last round, the rock the crust answers, and [reboundCubicMeters] how much
 * the ground rose under it, the rise its planet-wide mean would have made included, so a crust
 * answering as Airy's columns do gives back the crust's share of the mantle's density of what went.
 * [datumRiseMeters] is that planet-wide rise, which the bend leaves to the datum: every cell of the
 * map stands that much lower than a rebound with it would put it, the replay's sea with them.
 */
internal class BeltReplay(
    val rounds: Int,
    val beltCells: Int,
    val upliftedCubicMeters: Double,
    val cutCubicMeters: Double,
    val exportedToSeaCubicMeters: Double,
    val exportedToLandCubicMeters: Double,
    val shedBesideCubicMeters: Double,
    val erodedMeters: FloatArray,
    val lossCubicMeters: Double,
    val reboundCubicMeters: Double,
    val datumRiseMeters: Double
) {
    companion object {
        val NOTHING = BeltReplay(0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, FloatArray(0), 0.0, 0.0, 0.0)
    }
}

/**
 * The state a round of the replay ends on, after the crust has answered it, as [BeltErosion.roundWatch]
 * is handed it: the replay's own arrays, one entry per map cell, to be read and never written.
 *
 * [surface] is the ground and [opening] the ground the window opened on, after the belts were
 * lowered to it, both in the height field's units. [upliftedMeters] is the rock the belts have
 * risen by so far, [lossMeters] everything the rivers and the slopes have taken off (the rock the
 * crust answers this round) and [reboundMeters] the ground's rise under it, its planet-wide mean
 * [datumRiseMeters] left out; [shorelineHeight] is the sea the round's rivers reached, the
 * window's opening sea [openingShorelineHeight] lowered by that mean. [beltCells] lists the cells
 * the replay raises and cuts.
 */
internal class ReplayRound(
    val round: Int,
    val rounds: Int,
    val surface: FloatArray,
    val opening: FloatArray,
    val upliftedMeters: FloatArray,
    val lossMeters: FloatArray,
    val reboundMeters: FloatArray,
    val datumRiseMeters: Double,
    val shorelineHeight: Float,
    val openingShorelineHeight: Float,
    val beltCells: IntArray
)

/**
 * The young belts' rise and wear over the exposure window, before the hydraulic rounds cut the
 * last four million years of every land on the map (docs/DESIGN_LEDGER.md, TH1-2).
 *
 * A range dissected as Earth's are has been rising and wearing for tens of millions of years: its
 * rivers cut as the rock rose, their incision depending on the discharge they gathered, the rock
 * they met and the uplift they had to keep up with (Whipple, *Bedrock rivers and the geomorphology
 * of active orogens*, Annual Review of Earth and Planetary Sciences 32, 2004). Four million years of
 * today's uplift on today's belt cannot make that: the belt starts at its full height and the rivers
 * have a tenth of the time. Run longer at today's uplift, the rounds would keep raising the barrier
 * they were cutting. So the window is replayed: each belt is lowered to where its crust stood at the
 * window's start, raised again at the rate its own thickening came at, from when it began, and cut
 * as it rises, its drainage routed afresh every round, so a river older than the uplift can hold its
 * course across the rising belt where its incision keeps pace (an antecedent river) and a basin
 * the belt encloses spills and cuts its outlet.
 *
 * **The belts only.** The cells whose crust thickened in the window, by more than the history
 * marks a deformation by; everything else is held as it stands, and a belt's rivers leave it where
 * it meets that ground. The rain is the opening climate's and the water from beyond the belts is
 * the opening routing's: the drainage and the climate are refreshed by the rounds that follow, over
 * the whole map, as the brief allows.
 *
 * **The same laws as the rounds.** The stream-power law at the rounds' coefficient and time step,
 * spent by Braun and Willett's implicit update over the facet routing ([FlowRouting.facetReceiver])
 * on the depression-filled surface of the rivers' channels, the ground less the relief finer than
 * a cell they run under, its flats laid with the potential the rounds route over ([FlatRouting]),
 * as the rounds route ([ChannelFrame]), the lakes' floors not cut; every step on the ground each
 * row stands for; the slopes, the ground's, relaxed toward their critical fall by the rounds' own
 * sweeps, each exchange between two rows a volume on the ground ([BeltSlopes]).
 *
 * **The rock taken off is answered by the plate, every round.** The replay stands in for the
 * history's lumped wear, which thins the crust and lets the ground sink a seventh of what went, as
 * the plate stage stands every column; so the rock the replay takes off is answered as the rounds
 * answer theirs, by the plate's flexure on the sphere ([CrustRebound], [Isostasy.Flexure]) under
 * everything taken off so far, at the end of every round, since the mantle answers a load within
 * thousands of years and a round is hundreds of thousands. A belt worn down over its width rebounds
 * Airy's share of what went, the crust's density over the mantle's; a valley a cell wide is held up
 * by the plate's stiffness round it, on the ground and at every latitude alike; and the ground
 * beyond an unloading belt sags a little, the plate's moat. The bend's planet-wide mean is the
 * datum's, as it is in the rounds: the bend leaves it out, so the whole map stands that much lower
 * than an uncentered bend would put it, and the sea the replay's rivers reach is lowered with it, as
 * the sea stage's water would follow the solid surface down.
 *
 * **Nothing counted twice.** The plate stage's ground is the crust as it stands, its tectonics and
 * the history's lumped wear both in it. A belt starts the window lower by Airy's freeboard of what
 * tectonics added less what the wear took, rises by the freeboard of what tectonics added, the
 * rounds' own share of today's rate left for the rounds, and is worn by the rivers in place of the
 * history's wear: with no rivers it would end where the plate stage put it plus the wear's
 * freeboard.
 */
internal object BeltErosion {

    /**
     * Handed, every round of the replay while a probe or a guard is listening, the round and how
     * many belt cells its flood raised onto the fill's staircase: all of them, and those poleward
     * of [WATCHED_POLEWARD_DEGREES]. The replay routes those cells over the flats' potential, as
     * the rounds do, where the world asks for it (`WorldGenConfig.flatPotential`); over the
     * staircase a polar row's step east of a few kilometers read the staircase's rise as a slope
     * (docs/DESIGN_LEDGER.md, R2 ground magnitudes). Diagnostics only, and it changes nothing.
     */
    @Volatile
    internal var staircaseWatch: ((round: Int, raised: Int, raisedPoleward: Int) -> Unit)? = null

    /** The latitude [staircaseWatch] counts the raised cells poleward of, degrees. */
    internal const val WATCHED_POLEWARD_DEGREES = 60.0

    /**
     * Handed, at the end of every round of the replay while a guard is listening, the state the
     * round ends on ([ReplayRound]), so a guard can read the crust's answer round by round.
     * Diagnostics only, and it changes nothing.
     */
    @Volatile
    internal var roundWatch: ((ReplayRound) -> Unit)? = null

    private const val DEGREES_PER_HALF_TURN = 180.0

    /**
     * Replays the belts of [window] on [surface], the plate stage's ground in the height field's
     * units, written in place: [presentUpliftMmPerYear] the rate the rounds raise each cell at (the
     * rounds' share the replay leaves them), [rainfallMm] and [coverDensity] the opening climate's,
     * [rockErodibility] each cell's factor on the bedrock's (one where null), [provisionalSeaLevel] the
     * share of the planet's ground under the opening sea, and [unresolvedRelief] the relief each
     * cell's channels run under, field units. The crust's flexure runs its per-cell passes on
     * [isostasyAccelerator] where one is handed in. [crustControl] answers the crust in place of the
     * plate ([CrustRebound]), and only a guard's control hands one in. Returns what the replay did
     * ([BeltReplay]).
     */
    suspend fun replay(
        config: WorldGenConfig,
        surface: FloatArray,
        window: BeltWindow,
        presentUpliftMmPerYear: FloatArray?,
        rainfallMm: FloatArray,
        coverDensity: FloatArray,
        rockErodibility: FloatArray?,
        provisionalSeaLevel: Float,
        shieldCut: Boolean,
        unresolvedRelief: FloatArray? = null,
        isostasyAccelerator: IsostasyAccelerator? = null,
        crustControl: CrustAnswer? = null
    ): BeltReplay {
        val erosion = config.erosion
        val scale = config.scale
        val cellsAcross = config.width
        val cellsDown = config.height
        val cellCount = cellsAcross * cellsDown
        val roundYears = scale.yearsPerHydraulicRound
        val roundMyr = roundYears / 1e6
        val mainMyr = erosion.hydraulicRounds * roundMyr
        val windowMyr = window.windowMyr
        val rounds = ((windowMyr - mainMyr) / roundMyr + ROUND_ROUNDING).toInt()
        if (rounds <= 0 || erosion.hydraulicRounds <= 0 || erosion.bedrockErodibilityPerYear <= 0f) return BeltReplay.NOTHING

        val isostasy = config.isostasy
        val freeboardMetersPerKm = (isostasy.mantleDensity - isostasy.continentalCrustDensity) / isostasy.mantleDensity * METERS_PER_KM
        val metersPerFieldUnit = scale.reliefSpanMetres
        val tectonic = window.tectonicKm.data
        val wear = window.wearKm.data
        val onset = window.onsetMyrAgo.data

        // The belts, and each one's rise: lowered to the window's start, then raised round by round.
        val belt = (0 until cellCount).filter { onset[it] >= 0f }.toIntArray()
        if (belt.isEmpty()) return BeltReplay.NOTHING
        val localOf = IntArray(cellCount) { -1 }
        belt.forEachIndexed { local, cell -> localOf[cell] = local }
        val beltCells = belt.size
        val risePerRoundField = FloatArray(beltCells)
        val firstRound = IntArray(beltCells)
        for (local in 0 until beltCells) {
            val cell = belt[local]
            surface[cell] -= freeboardMetersPerKm * (tectonic[cell] - wear[cell]) / metersPerFieldUnit
            val roundsShare = if (presentUpliftMmPerYear == null) 0.0 else presentUpliftMmPerYear[cell] * erosion.hydraulicRounds * roundYears / MILLIMETERS_PER_METER
            val riseMeters = freeboardMetersPerKm * tectonic[cell] - roundsShare
            // The first round whose start is no earlier than the onset, counted from the window's start.
            val first = ceil((windowMyr - onset[cell]) / roundMyr - ROUND_ROUNDING).toInt().coerceIn(0, rounds - 1)
            firstRound[local] = first
            risePerRoundField[local] = (riseMeters / (rounds - first) / metersPerFieldUnit).toFloat()
        }

        // The sea the belts' rivers reach, cut once on the ground as the window opens.
        val opening = SeaLevelStage.percentileCut(FloatField(cellsAcross, cellsDown, surface), provisionalSeaLevel, scale, 0f)
        val isLand = opening.isLand
        val openingShoreline = opening.shorelineHeight
        // Lowered every round by the bend's planet-wide mean, which the datum takes ([CrustRebound]).
        var shoreline = openingShoreline
        val landCells = opening.landCellCount.toFloat().coerceAtLeast(1f)
        val weights = FloatArray(cellCount)
        var rainSum = 0.0
        for (cell in 0 until cellCount) if (isLand[cell]) rainSum += rainfallMm[cell].toDouble()
        val rainMean = (rainSum / landCells).toFloat()
        for (cell in 0 until cellCount) weights[cell] = if (rainMean > 0f) rainfallMm[cell] / rainMean else 1f
        // The cover's shielding against its land mean, as the rounds take it, times the rock's own factor.
        val factor = FloatArray(cellCount)
        var coverSum = 0.0
        for (cell in 0 until cellCount) if (isLand[cell]) coverSum += (1f - COVER_SHIELDING * coverDensity[cell]).toDouble()
        val coverMean = (coverSum / landCells).toFloat()
        for (cell in 0 until cellCount) {
            val cover = if (shieldCut && coverMean > 0f) (1f - COVER_SHIELDING * coverDensity[cell]) / coverMean else 1f
            factor[cell] = cover * (rockErodibility?.get(cell) ?: 1f)
        }

        // The water reaching the belts from beyond them, routed once over the opening ground.
        val inflow = DoubleArray(beltCells)
        run {
            val field = FloatField(cellsAcross, cellsDown, opening.relativeElevation.data)
            val filled = FlowRouting.fillDepressions(cellsAcross, cellsDown, isLand, field)
            val directions = FlowRouting.flowDirections(
                cellsAcross, cellsDown, isLand, field, filled, config.seed, config.routingSteps,
                FlowRouting.smoothFieldLatticeColumns(config), config.facetRouting, config.flatPotential
            )
            val area = FlowRouting.accumulate(cellsAcross, cellsDown, isLand, filled, directions, opening.landCellCount, config.routingSteps) { weights[it] }
            for (cell in 0 until cellCount) {
                val receiver = directions[cell]
                if (receiver < 0 || localOf[cell] >= 0) continue
                val local = localOf[receiver]
                if (local >= 0) inflow[local] += area.data[cell].toDouble()
            }
        }

        // The ground just beyond the belts, which the slopes may shed onto.
        val frontier = ArrayList<Int>()
        val onFrontier = BooleanArray(cellCount)
        for (cell in belt) {
            forEachNeighbor(cellsAcross, cellsDown, cell) { neighbor ->
                if (localOf[neighbor] < 0 && !onFrontier[neighbor]) {
                    onFrontier[neighbor] = true
                    frontier.add(neighbor)
                }
            }
        }
        frontier.sort()
        val swept = (belt.toList() + frontier).toIntArray()

        val rates = HydraulicErosion.Rates(config, provisionalSeaLevel)
        // The replay routes on each row's own steps, as the rounds do, and its courant number reads
        // the same step to the receiver.
        val routingSteps = config.routingSteps
        val pondDepthField = HydraulicErosion.POND_DEPTH_METRES / metersPerFieldUnit
        val sweepsPerRound = (ErosionStage.sweepsFor(config) / erosion.hydraulicRounds.coerceAtLeast(1)).coerceAtLeast(1)
        val limits = ErosionStage.thermalLimits(config)
        // The courant coefficient is set for the shoreline-relative field the rounds route on; here
        // the drop is taken on the height field, whose land half is the relative field's unit.
        val courant = rates.courantCoefficient

        // The rivers' own surface: a land cell's ground less the relief its channels run under,
        // finer than a cell and no more than its height over the sea, on which the replay routes,
        // fills and cuts as the rounds do, so no channel is cut under the channel it drains into
        // ([ChannelFrame]). The sea's floor is its own.
        fun channelAt(cell: Int): Float =
            if (unresolvedRelief != null && isLand[cell] && surface[cell] > shoreline)
                surface[cell] - minOf(unresolvedRelief[cell], surface[cell] - shoreline)
            else surface[cell]

        val routing = DoubleArray(cellCount) { surface[it].toDouble() }
        // The flats' potential's inputs, over the whole grid as [FlatRouting.surfaceOf] reads them:
        // each swept cell's channel and its flood level, and which belt cells the flood ran over.
        // Only the swept cells are ever written or read: a raised cell's neighbors are all the belt's.
        val flatGround = if (config.flatPotential) FloatField(cellsAcross, cellsDown) else null
        val flatLevel = if (config.flatPotential) FloatField(cellsAcross, cellsDown) else null
        val flooded = BooleanArray(if (config.flatPotential) cellCount else 0)
        val latticeColumns = FlowRouting.smoothFieldLatticeColumns(config)
        val filled = FloatArray(beltCells)
        val receiver = IntArray(beltCells)
        val discharge = DoubleArray(beltCells)
        val flux = DoubleArray(beltCells)
        val donors = IntArray(beltCells)
        val runOrder = IntArray(beltCells)
        val erodedMeters = FloatArray(cellCount)
        val visited = BooleanArray(beltCells)
        val heap = LongMinHeap(beltCells.coerceAtLeast(16))
        // Each row's cell on the ground, so every volume the replay books is the ground's.
        val frame = GroundFrame.of(config)
        val rowAreaM2 = DoubleArray(cellsDown) { config.squareKilometresPerCell * SQUARE_METERS_PER_KM2 * frame.cosLatitude[it] }
        val slopes = BeltSlopes(cellsAcross, cellsDown, belt, localOf, swept, limits, erosion.rate, metersPerFieldUnit, rowAreaM2)

        // The crust answers whenever isostasy is on, whatever `IsostasyConfig.flexure` says of the
        // rounds: the replay stands in for the history's wear, which the plate stage always answers.
        val crust: CrustAnswer? = if (isostasy.enabled) crustControl ?: CrustRebound(config, isostasyAccelerator) else null
        val reference = if (crust != null) surface.copyOf() else FloatArray(0)
        val upliftedMeters = if (crust != null) FloatArray(cellCount) else FloatArray(0)
        val reboundMeters = if (crust != null) FloatArray(cellCount) else FloatArray(0)
        val lossMeters = if (crust != null) FloatArray(cellCount) else FloatArray(0)
        val answeredMeters = if (crust != null) FloatArray(cellCount) else FloatArray(0)
        var datumRiseMeters = 0.0

        var uplifted = 0.0
        var cut = 0.0
        var toSea = 0.0
        var toLand = 0.0
        var shed = 0.0

        for (round in 0 until rounds) {
            // The rock rises where the belt has begun to.
            for (local in 0 until beltCells) {
                if (round < firstRound[local]) continue
                val rise = risePerRoundField[local]
                val cell = belt[local]
                surface[cell] += rise
                if (upliftedMeters.isNotEmpty()) upliftedMeters[cell] += rise * metersPerFieldUnit
                uplifted += rise.toDouble() * metersPerFieldUnit * rowAreaM2[cell / cellsAcross]
            }
            for (cell in swept) routing[cell] = channelAt(cell).toDouble()

            // Every belt cell's spill level, by a priority flood from the cells where its water can
            // leave it: beside the sea, beside ground beyond the belt, or under the sea itself.
            visited.fill(false)
            for (local in 0 until beltCells) {
                val cell = belt[local]
                if (!isLand[cell] || surface[cell] <= shoreline) {
                    filled[local] = surface[cell]
                    visited[local] = true
                    heap.push(FlowRouting.encode(surface[cell], local))
                    continue
                }
                var edge = false
                forEachNeighbor(cellsAcross, cellsDown, cell) { neighbor -> if (localOf[neighbor] < 0) edge = true }
                if (cell / cellsAcross == 0 || cell / cellsAcross == cellsDown - 1) edge = true
                if (edge) {
                    filled[local] = channelAt(cell)
                    visited[local] = true
                    heap.push(FlowRouting.encode(filled[local], local))
                }
            }
            while (!heap.isEmpty()) {
                val local = FlowRouting.decodeIndex(heap.pop())
                val level = filled[local]
                forEachNeighbor(cellsAcross, cellsDown, belt[local]) { neighbor ->
                    val other = localOf[neighbor]
                    if (other >= 0 && !visited[other]) {
                        visited[other] = true
                        val channel = channelAt(neighbor)
                        filled[other] = if (channel <= level) level + FlowRouting.FLAT_GRADIENT_STEP else channel
                        heap.push(FlowRouting.encode(filled[other], other))
                    }
                }
            }
            for (local in 0 until beltCells) {
                val cell = belt[local]
                if (isLand[cell] && surface[cell] > shoreline) routing[cell] = filled[local].toDouble()
            }
            // Across the flats the flood raised, the potential the rounds route over and not the
            // flood's staircase ([FlatRouting]): a rise of [FlowRouting.FLAT_GRADIENT_STEP] a cell is
            // the flood's order and no slope, and read over a polar row's step east of a few
            // kilometers it was a steep one, so the replay's courses there ran along the rows.
            val routedOver = if (flatGround != null && flatLevel != null) {
                for (cell in swept) {
                    flatGround.data[cell] = channelAt(cell)
                    flatLevel.data[cell] = routing[cell].toFloat()
                }
                for (local in 0 until beltCells) {
                    val cell = belt[local]
                    flooded[cell] = isLand[cell] && surface[cell] > shoreline
                }
                FlatRouting.surfaceOf(cellsAcross, cellsDown, flooded, flatGround, flatLevel, config.seed, routingSteps, latticeColumns).heights
            } else {
                routing
            }
            staircaseWatch?.let { watch ->
                val polewardSine = sin(WATCHED_POLEWARD_DEGREES * PI / DEGREES_PER_HALF_TURN)
                var raised = 0
                var raisedPoleward = 0
                for (local in 0 until beltCells) {
                    val cell = belt[local]
                    if (!isLand[cell] || surface[cell] <= shoreline || filled[local] <= channelAt(cell)) continue
                    raised++
                    val sine = GroundFrame.sinLatitudeOfRow(cell / cellsAcross, cellsDown)
                    if (abs(sine) >= polewardSine) raisedPoleward++
                }
                watch(round, raised, raisedPoleward)
            }
            // Where each land cell's water goes: the facet rule over the filled ground.
            parallelChunks(0, beltCells) { from, to ->
                for (local in from until to) {
                    val cell = belt[local]
                    receiver[local] = if (!isLand[cell] || surface[cell] <= shoreline) -1
                    else FlowRouting.facetReceiver(cellsAcross, cellsDown, routedOver, cell % cellsAcross, cell / cellsAcross, routingSteps, config.seed)
                }
            }
            // The order the water runs in, every cell before the cell it drains to: counted from the
            // receivers themselves, not read off the flood, whose keys round two levels a few
            // hundred-millionths apart to one and may then pop a receiver after its donor.
            donors.fill(0)
            for (local in 0 until beltCells) {
                val down = receiver[local]
                if (down < 0) continue
                val downLocal = localOf[down]
                if (downLocal >= 0) donors[downLocal]++
            }
            var downstream = 0
            for (local in 0 until beltCells) if (donors[local] == 0) runOrder[downstream++] = local
            var walked = 0
            while (walked < downstream) {
                val down = receiver[runOrder[walked++]]
                if (down < 0) continue
                val downLocal = localOf[down]
                if (downLocal >= 0 && --donors[downLocal] == 0) runOrder[downstream++] = downLocal
            }
            // Water gathered from the top down, each cell's own over the ground it stands for, as the
            // inflow from beyond the belts was accumulated ([FlowRouting.accumulate]).
            for (local in 0 until beltCells) {
                val cell = belt[local]
                discharge[local] = weights[cell] * routingSteps.eastWestAt(cell / cellsAcross) + inflow[local]
                flux[local] = 0.0
            }
            for (index in 0 until downstream) {
                val local = runOrder[index]
                val down = receiver[local]
                if (down < 0) continue
                val downLocal = localOf[down]
                if (downLocal >= 0) discharge[downLocal] += discharge[local]
            }
            // The cut, from the outlets up: each cell toward the level its receiver now grades to.
            for (index in downstream - 1 downTo 0) {
                val local = runOrder[index]
                val cell = belt[local]
                val down = receiver[local]
                if (down < 0) continue
                val height = channelAt(cell)
                if (filled[local] - height > pondDepthField) continue
                val downLocal = localOf[down]
                // Channel to channel: the sea's surface, a lake's, or the receiver's channel as its
                // own cut left it, the receivers being cut first.
                val base = when {
                    !isLand[down] || surface[down] <= shoreline -> shoreline
                    downLocal >= 0 && filled[downLocal] - channelAt(down) > pondDepthField -> filled[downLocal]
                    else -> channelAt(down)
                }
                if (height <= base) continue
                val share = discharge[local] / landCells
                val courantNumber = courant * sqrt(share) * factor[cell] / routingSteps.between(cell, down, cellsAcross)
                val after = (base + (height - base).toDouble() / (1.0 + courantNumber)).toFloat()
                // The ground falls with its channel; its relief over the channel is unchanged.
                val ground = surface[cell]
                surface[cell] = if (ground == height) after else ground - (height - after)
                val lostMeters = (height - after) * metersPerFieldUnit
                erodedMeters[cell] += lostMeters
                cut += lostMeters.toDouble() * rowAreaM2[cell / cellsAcross]
                flux[local] += lostMeters.toDouble() * rowAreaM2[cell / cellsAcross]
            }
            // The spoil carried down to where it leaves the belts, or to the hollow or the sea inside
            // one that holds it.
            for (index in 0 until downstream) {
                val local = runOrder[index]
                val down = receiver[local]
                if (down < 0) {
                    val cell = belt[local]
                    if (!isLand[cell] || surface[cell] <= shoreline) toSea += flux[local] else toLand += flux[local]
                    continue
                }
                val downLocal = localOf[down]
                when {
                    downLocal >= 0 -> flux[downLocal] += flux[local]
                    !isLand[down] || surface[down] <= shoreline -> toSea += flux[local]
                    else -> toLand += flux[local]
                }
            }

            // The slopes, relaxed toward their critical fall by the rounds' own sweeps, each exchange
            // a volume on the ground.
            repeat(sweepsPerRound) { shed += slopes.sweep(surface) }

            // The crust answering everything the rivers and the slopes have taken so far: the rise
            // plus the rebound already given less the net change is the rock gone, and the plate's
            // answer to all of it replaces the answer given before, so a round that takes nothing
            // moves nothing.
            if (crust != null) {
                for (cell in 0 until cellCount) {
                    lossMeters[cell] = upliftedMeters[cell] + reboundMeters[cell] - (surface[cell] - reference[cell]) * metersPerFieldUnit
                }
                reboundMeters.copyInto(answeredMeters)
                datumRiseMeters = crust.answer(round, rounds, lossMeters, answeredMeters)
                for (cell in 0 until cellCount) {
                    surface[cell] += (answeredMeters[cell] - reboundMeters[cell]) / metersPerFieldUnit
                    reboundMeters[cell] = answeredMeters[cell]
                }
                shoreline = (openingShoreline - datumRiseMeters / metersPerFieldUnit).toFloat()
                roundWatch?.invoke(
                    ReplayRound(round, rounds, surface, reference, upliftedMeters, lossMeters, reboundMeters, datumRiseMeters, shoreline, openingShoreline, belt)
                )
            }
        }
        var lossVolume = 0.0
        var reboundVolume = 0.0
        if (crust != null) {
            for (row in 0 until cellsDown) {
                for (cell in row * cellsAcross until (row + 1) * cellsAcross) {
                    lossVolume += lossMeters[cell] * rowAreaM2[row]
                    reboundVolume += (reboundMeters[cell] + datumRiseMeters) * rowAreaM2[row]
                }
            }
        }
        return BeltReplay(rounds, beltCells, uplifted, cut, toSea, toLand, shed, erodedMeters, lossVolume, reboundVolume, datumRiseMeters)
    }

    /** Each of the eight neighbors of [cell], wrapping east-west and stopping at the poles. */
    private inline fun forEachNeighbor(cellsAcross: Int, cellsDown: Int, cell: Int, visit: (Int) -> Unit) {
        val column = cell % cellsAcross
        val row = cell / cellsAcross
        for (rowStep in -1..1) {
            val neighborRow = row + rowStep
            if (neighborRow < 0 || neighborRow >= cellsDown) continue
            for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                visit(neighborRow * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross)
            }
        }
    }

    /** [HydraulicErosion]'s cover shielding, the same half. */
    private const val COVER_SHIELDING = 0.5f

    /** Rounding only, so a window a whole number of rounds long counts all of them. */
    private const val ROUND_ROUNDING = 1e-9

    private const val METERS_PER_KM = 1_000f
    private const val MILLIMETERS_PER_METER = 1_000.0
    private const val SQUARE_METERS_PER_KM2 = 1e6
}

/**
 * The slopes' sweeps over the belts' replay: a belt cell steeper toward a neighbor than its critical
 * drop sheds toward it, as the rounds' thermal sweeps shed ([ErosionStage.thermalSweep]), and the
 * ground just beyond the belts, [swept]'s cells that are not [belt]'s, takes what is shed onto it
 * and sheds nothing. [localOf] is each map cell's place in [belt], -1 off it; [limits] the critical
 * drops ([ErosionStage.thermalLimits]); [rate] the share of the excess a sweep moves
 * (`ErosionConfig.rate`); [rowAreaM2] each row's cell on the ground, square meters; and
 * [metersPerFieldUnit] what a unit of the height field is worth, for the volume shed.
 *
 * The law gives each exchange a height, the giver's share of its excess. Between two cells of one
 * row that height leaves the one and lands on the other. Across rows the two cells' ground differs
 * by the cosines of their latitudes, so the exchange is a volume: the law's height times the
 * harmonic mean of the two cells' ground, and each side's height changes by that volume over its
 * own ground, which is the law's height times twice the other cell's ground over the pair's
 * ([exchangeShareNorth], [exchangeShareSouth]). That is the one volume that closes the drop between
 * the two by twice the law's height, as along a row, so every edge relaxes at the law's rate; and
 * with each share under two, no cell's exchanges close the drop to its steepest neighbor past level,
 * which is what the law's bound on the give is for ([MAX_SHARE_OF_STEEPEST_DROP]). The ground's
 * volume is kept to the floats' rounding. A height moved as it stands between rows of unequal ground
 * made or lost rock wherever a slope crossed a row, the more the nearer a pole, and the crust
 * answered it as a load.
 *
 * [volumeOnTheGround] false moves the law's height on both sides, as the replay did before; it is
 * only ever false in the guard's control that shows those moves not keeping the ground's volume.
 */
internal class BeltSlopes(
    private val cellsAcross: Int,
    private val cellsDown: Int,
    private val belt: IntArray,
    private val localOf: IntArray,
    private val swept: IntArray,
    private val limits: ThermalLimits,
    private val rate: Float,
    private val metersPerFieldUnit: Float,
    private val rowAreaM2: DoubleArray,
    volumeOnTheGround: Boolean = true
) {
    private val giveRate = FloatArray(belt.size)
    private val next = FloatArray(swept.size)

    /**
     * Each row's share of the law's height in an exchange with the row north of it, and with the row
     * south: twice the other row's ground over the pair's. One where there is no such row, which
     * nothing reads, and on every row where the heights move as they stand.
     */
    private val exchangeShareNorth = FloatArray(cellsDown) { row ->
        if (!volumeOnTheGround || row == 0) 1f else exchangeShare(rowAreaM2[row], rowAreaM2[row - 1])
    }
    private val exchangeShareSouth = FloatArray(cellsDown) { row ->
        if (!volumeOnTheGround || row == cellsDown - 1) 1f else exchangeShare(rowAreaM2[row], rowAreaM2[row + 1])
    }

    /**
     * One sweep over [surface], the height field's units, written in place: every belt cell's give
     * worked out from the surface as it stands, then every swept cell's change. Returns the volume
     * shed onto the ground beyond the belts, cubic meters.
     */
    fun sweep(surface: FloatArray): Double {
        parallelChunks(0, belt.size) { from, to ->
            for (local in from until to) {
                val cell = belt[local]
                val here = surface[cell]
                var excess = 0f
                var steepest = 0f
                forEachNeighborWithLimit(cell) { neighbor, limit, _ ->
                    val drop = here - surface[neighbor]
                    if (drop > 0f) {
                        if (drop > steepest) steepest = drop
                        if (drop > limit) excess += drop - limit
                    }
                }
                giveRate[local] = if (excess <= limits.settledAt(cell / cellsAcross)) 0f
                else minOf(rate * excess, steepest * MAX_SHARE_OF_STEEPEST_DROP) / excess
            }
        }
        parallelChunks(0, swept.size) { from, to ->
            for (index in from until to) {
                val cell = swept[index]
                val here = surface[cell]
                val own = localOf[cell]
                var received = 0f
                var given = 0f
                forEachNeighborWithLimit(cell) { neighbor, limit, share ->
                    val incoming = surface[neighbor] - here
                    val giver = localOf[neighbor]
                    if (incoming > limit && giver >= 0) received += giveRate[giver] * (incoming - limit) * share
                    else if (-incoming > limit && own >= 0) given += giveRate[own] * (-incoming - limit) * share
                }
                next[index] = here - given + received
            }
        }
        var shed = 0.0
        for (index in swept.indices) {
            val cell = swept[index]
            if (localOf[cell] < 0) shed += (next[index] - surface[cell]).toDouble() * metersPerFieldUnit * rowAreaM2[cell / cellsAcross]
            surface[cell] = next[index]
        }
        return shed
    }

    /**
     * Each of the eight neighbors of [cell], wrapping east-west and stopping at the poles, with the
     * critical drop toward it as the thermal sweeps read it ([ErosionStage.thermalLimits]: the row's
     * own along it, and a diagonal's the pair of rows', so the cell that gives and the cell that
     * receives subtract one figure) and the cell's share of the law's height in an exchange with it.
     */
    private inline fun forEachNeighborWithLimit(cell: Int, visit: (neighbor: Int, limit: Float, share: Float) -> Unit) {
        val column = cell % cellsAcross
        val row = cell / cellsAcross
        for (rowStep in -1..1) {
            val neighborRow = row + rowStep
            if (neighborRow < 0 || neighborRow >= cellsDown) continue
            val share = when (rowStep) {
                -1 -> exchangeShareNorth[row]
                1 -> exchangeShareSouth[row]
                else -> 1f
            }
            for (columnStep in -1..1) {
                if (rowStep == 0 && columnStep == 0) continue
                val limit = when {
                    rowStep != 0 && columnStep != 0 -> limits.diagonalBetween(row, neighborRow)
                    rowStep != 0 -> limits.northSouth
                    else -> limits.eastWestAt(row)
                }
                visit(neighborRow * cellsAcross + (column + columnStep + cellsAcross) % cellsAcross, limit, share)
            }
        }
    }

    private companion object {
        /** The thermal sweeps' largest give, as [ErosionStage] holds it. */
        const val MAX_SHARE_OF_STEEPEST_DROP = 0.5f

        /** Twice [otherGround] over the pair's, [ownGround] the cell's own: the exchange's harmonic mean over the cell's own ground. */
        fun exchangeShare(ownGround: Double, otherGround: Double): Float = (2.0 * otherGround / (ownGround + otherGround)).toFloat()
    }
}

/**
 * How the crust answers the rock the belts' replay has taken off, at the end of each of its rounds:
 * [CrustRebound], the plate's flexure, in every world; another only as a guard's control, which
 * reads the replay itself on an answer it exists to catch.
 */
internal fun interface CrustAnswer {
    /**
     * Writes into [reboundMeters], which holds the answer given the round before on entry (nothing
     * before the first), how far each cell's ground stands risen under [lossMeters] of rock taken
     * off by the end of [round] of [rounds], meters, one entry per cell; and returns the rise the
     * answer leaves to the datum, meters, which the replay's sea is lowered by.
     */
    suspend fun answer(round: Int, rounds: Int, lossMeters: FloatArray, reboundMeters: FloatArray): Double
}

/**
 * The crust's answer to the rock the belts' replay has taken off: the plate's flexure on the sphere
 * ([Isostasy.Flexure]) under the whole loss so far, as the rounds bend it under theirs.
 *
 * The loss is rock gone, so the load is its weight taken away, `-loss * rho_c * g`, and the ground
 * rises by the downward bend with its sign turned. Over a broad belt the plate gives back Airy's
 * share, the crust's density over the mantle's, at the flexure's zero frequency; a cut a cell wide
 * is held up by the plate's stiffness round it, a law of the plate and not a kernel laid in cells, so
 * the answer is the same on the ground at every latitude and on every grid. The per-cell passes of
 * the flexure run on [accelerator] where one is handed in, its transforms on the processor.
 */
internal class CrustRebound(config: WorldGenConfig, private val accelerator: IsostasyAccelerator?) : CrustAnswer {

    private val flexure = Isostasy.Flexure(config)
    private val pascalsPerMeterLost = config.isostasy.continentalCrustDensity * config.isostasy.gravity
    private val load = FloatArray(config.width * config.height)

    /** The whole loss's answer every round, whatever was given before: [answer] below. */
    override suspend fun answer(round: Int, rounds: Int, lossMeters: FloatArray, reboundMeters: FloatArray): Double =
        answer(lossMeters, reboundMeters)

    /**
     * Writes into [reboundMeters] how far each cell's ground rises under [lossMeters] of rock taken
     * off, meters, one entry per cell (positive where rock went, and not the same array), and returns
     * the rise the loss's planet-wide mean on the ground would have made, meters, which the bend
     * leaves out: the datum's ([Isostasy.Flexure.deflectionMetres]). A cell's rise with it in is its
     * entry plus the returned figure.
     */
    suspend fun answer(lossMeters: FloatArray, reboundMeters: FloatArray): Double {
        for (cell in load.indices) load[cell] = -lossMeters[cell] * pascalsPerMeterLost
        val uniformBendMeters = flexure.deflectionMetres(load, load, accelerator)
        for (cell in load.indices) reboundMeters[cell] = -load[cell]
        return -uniformBendMeters
    }
}
