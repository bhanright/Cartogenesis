package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.math.BoxBlur
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WildernessMode
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.naming.NameForge
import com.cartogenesis.worldgen.naming.NameKind
import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

/** A generated realm. Everything here is a starting point the user is free to overrule. */
@Serializable
data class Nation(
    val id: Int,
    val name: String,
    val capitalName: String,
    /** Cell the realm grew from. */
    val originCell: Int,
    val capitalCell: Int,
    /** Seeds this realm's naming style, so neighbours sound like different peoples. */
    val cultureSeed: Long,
    val cellCount: Int,
    /** Estimated people, from the carrying capacity of the land actually held. */
    val population: Long,
    /** Share of the realm's land in each biome, largest first. */
    val biomeShare: List<Pair<Biome, Float>>,
    val coastalCells: Int,
    val riverCells: Int,
    val neighbours: Set<Int>,
    /**
     * The country its people actually occupy, weighted by habitability rather than raw area. A
     * realm can be mostly ice by the map and still be a temperate farming nation in every way that
     * matters, so this - not [biomeShare] - is what the atlas describes it by.
     */
    val heartlandBiome: Biome,
    val government: String,
    val exports: List<String>,
    val imports: List<String>,
    val lore: String
) {
    val isLandlocked: Boolean get() = coastalCells == 0
    /** Largest share of territory by area. Often polar waste on a big realm. */
    val dominantBiome: Biome get() = biomeShare.firstOrNull()?.first ?: Biome.GRASSLAND
}

data class NationResult(
    /** Realm id per cell; [UNCLAIMED] for water and for wilderness beyond any realm's reach. */
    val nationId: IntArray,
    val nations: List<Nation>,
    /** Habitability 0..1 per cell - also what the atlas uses to talk about arable land. */
    val habitability: FloatField
) {
    companion object {
        const val UNCLAIMED = -1
    }
}

/**
 * Step 6: settle the world.
 *
 * Territory is handed out in whole drainage catchments rather than grown cell by cell. A catchment
 * is a piece of country that hangs together — one river system, one set of valleys — so a border
 * between two of them falls on a watershed without anything being told to put it there, and
 * cutting a large catchment along its own trunk river puts the rest of the borders on water.
 * [BasinPartition] makes the pieces and [BasinRealms] shares them out, weighted by how liveable
 * each one is.
 *
 * Two clean-up passes then run on the cells rather than the pieces: poor country can be released
 * as unclaimed wilderness, and a pocket of one realm stranded inside another is given to whichever
 * neighbour surrounds it.
 *
 * See docs/DESIGN_LEDGER.md, B2 and B3.
 */
object NationStage {

    /**
     * Highest ground, in `SeaLevelResult.relativeElevation` units, that habitability treats as
     * ordinary country, and the most of a cell's score high ground may take away.
     *
     * A slope is harder to farm and harder to hold the higher it goes, but never worthless: even
     * at the cap a mountain cell keeps 15% of its biome's score, because people do live in
     * mountains.
     */
    private const val ELEVATION_PENALTY_PER_UNIT = 1.1f
    private const val MAX_ELEVATION_PENALTY = 0.85f

    /**
     * What a drawable river is worth to the cell it runs through, added rather than multiplied.
     *
     * Fresh water is worth more than anything else on the habitability list, and it is worth it
     * even in country the biome score has already written off — which an added bonus says and a
     * multiplied one does not.
     */
    private const val RIVER_BONUS = 0.35f

    /**
     * Elevation above which a cell counts toward a realm's mountain share, in
     * `SeaLevelResult.relativeElevation` units. What the atlas means by "mountainous".
     */
    private const val HIGH_GROUND_ELEVATION = 0.4f

    /**
     * Floors on the catchment sizes, in cells of the grid, for the two shares in `NationsConfig`
     * that are expressed against the whole world's land.
     *
     * A share of a very small map rounds to nothing, and a partition into one-cell units is not a
     * partition. Both are a resolution guard rather than a modelling choice.
     */
    private const val SMALLEST_LARGE_BASIN = 16
    private const val SMALLEST_KEPT_BASIN = 4

    /**
     * Decorrelates the realm draw from every other stage's use of the world seed, so that changing
     * the realm count does not move the cultures or the landmarks.
     */
    private const val REALM_SEED_MULTIPLIER = 8191L
    private const val REALM_SEED_OFFSET = 17L

    /**
     * Times the enclave pass runs. Giving one pocket away can join two others into a piece worth
     * keeping, so the answer is not settled in one go; three is where it stops changing, and the
     * pass returns early the moment a round gives nothing away.
     */
    private const val ENCLAVE_PASSES = 3

    /**
     * How large the piece holding a realm's capital has to be, relative to that realm's largest
     * piece, for the capital to stay where it is.
     *
     * Written as the reciprocal: the piece must be at least a quarter of the largest. Wide enough
     * that a capital is not uprooted over a marginal difference, tight enough that a realm cannot
     * be governed from a sliver.
     */
    private const val CAPITAL_KEEP_SHARE = 4

    /**
     * Land neighbours a coastal cell needs before it counts as fully sheltered.
     *
     * Seven of the eight, since a cell with all eight is not on the coast at all. A crude
     * stand-in for a bay against a headland, but it is the one the grid actually knows.
     */
    private const val MOST_SHELTERING_NEIGHBOURS = 7f

    /**
     * Sea-surface anomaly, in degrees Celsius, at which the harbour and fishery terms reach their
     * full configured value.
     *
     * Six degrees is about as far as a strong current carries water from its latitude's own mean —
     * the Gulf Stream off Norway, the Humboldt off Peru — so it is the natural full scale.
     */
    private const val FULL_ANOMALY_C = 6f

    /**
     * How much of the warm-harbour bonus an entirely exposed coast still gets, and how much the
     * rest of it is worth once the coast is fully sheltered.
     *
     * A warm current is worth something to any coast it washes; a sheltered one can also put a
     * port in it. The two sum to one, so a fully sheltered coast gets the whole configured bonus.
     */
    private const val EXPOSED_HARBOUR_SHARE = 0.45f
    private const val SHELTERED_HARBOUR_SHARE = 0.55f

    /**
     * Share of the world's runoff a cell must carry for habitability to treat it as being on a
     * river. See [drawableRiverFlow].
     *
     * A share of a world's total, which a planet of another size does not hold: what a settlement
     * wants is a discharge, and the same share of a planet three times as wide is nine times the
     * water. It cannot be restated at today's value without moving a world, since the world's
     * runoff differs from seed to seed, so it is in `TODO.md` with the other shares
     * (docs/DESIGN_LEDGER.md, K1).
     */
    private const val RIVERINE_FLOW_SHARE = 0.0006f

    /**
     * The floor under that threshold, in cells of [Runoff.FLOOR_MM]: a world with almost no rain
     * still has a few riverine cells rather than all of them, since a threshold of nothing is
     * passed by every cell.
     *
     * Two, which asked for water from above while every cell carried at least its own floor's.
     * Since C1b the discharge is the annual runoff, which carries no floor, and the figure is kept
     * as it stood so a desert world's realms do not move for the change of unit
     * (docs/DESIGN_LEDGER.md, C1b).
     */
    private const val MIN_RIVERINE_FLOOR_CELLS = 2

    /**
     * Radii for the two blurred copies [describe] judges a capital site on, in kilometers, so a
     * capital is chosen on the same real country at every resolution and on a planet of any size:
     * the hinterland it can be fed from, 187.5 km, and the ground it has to stand above to be
     * defensible, 125 km. The 64th and 96th of the 12,000 km world's width they were set as; read
     * as the whole cells inside each.
     */
    private const val HINTERLAND_RADIUS_KM = 187.5
    private const val RELIEF_RADIUS_KM = 125.0

    /**
     * The least land, in square kilometers, a realm left by [leaveWilderness] still counts as a
     * country on: the hinterland a capital is fed from, a disc of [HINTERLAND_RADIUS_KM], about
     * 110,000 km², the size of Iceland or Bulgaria.
     *
     * Smaller than that, a realm is a capital without the country this stage itself says a capital
     * needs around it. Measured on the ground rather than in cells, so the same realm survives or
     * is released on every grid; a share of the land would be the other way to state it, and was
     * not taken because a realm's need for country to feed its capital does not grow with the
     * planet's land.
     */
    private const val SMALLEST_REALM_KM2 = PI * HINTERLAND_RADIUS_KM * HINTERLAND_RADIUS_KM

    /** Smallest useful blur radius, so a small map still averages more than a single cell. */
    private const val MIN_BLUR_RADIUS = 2

    /**
     * Two, one short of [BoxBlur.PASSES_FOR_GAUSSIAN]. What these two blurs feed is a comparison
     * between neighbouring cells' scores, not a picture, so the square kernel's corners never
     * reach anything a reader sees.
     */
    private const val BLUR_PASSES = 2

    /**
     * What each thing is worth to a capital site, on one scale.
     *
     * Fresh water is the one non-negotiable and is worth more than a harbour; the hinterland comes
     * next, because a capital has to be fed; the coast is worth least, since a flat coastal bonus
     * of any size puts every coastal realm's capital on the shore. See [describe].
     */
    private const val CAPITAL_OWN_GROUND = 0.8f
    private const val CAPITAL_ON_RIVER = 0.45f
    private const val CAPITAL_ON_COAST = 0.18f
    private const val CAPITAL_HINTERLAND = 0.6f
    private const val CAPITAL_HEAD_OF_NAVIGATION = 0.10f
    private const val CAPITAL_DEFENSIBILITY = 2.5f

    /**
     * How far above its surroundings, in `SeaLevelResult.relativeElevation` units, a capital site
     * still gains from standing.
     *
     * A hill is defensible; a mountain is a different problem and not a better capital, so the
     * term is capped rather than left to run.
     */
    private const val MOST_USEFUL_RELIEF = 0.12f

    /**
     * Turns the world seed and a realm id into the seed its names and its atlas entry are drawn
     * from, so neighbouring realms sound like different peoples.
     *
     * A large prime for the world and a smaller one per realm, so that changing either the seed or
     * the realm count moves every realm's naming rather than shifting the same names along by one.
     */
    private const val CULTURE_SEED_MULTIPLIER = 1_000_003L
    private const val CULTURE_SEED_STRIDE = 7919L

    /** The same again for the prose, so a realm's name and its lore do not share a stream. */
    private const val ATLAS_SEED_MULTIPLIER = 17L
    private const val ATLAS_SEED_OFFSET = 3L

    /** Floor on the settled-biome weight, so a realm with no liveable ground divides by something. */
    private const val MIN_SETTLED_WEIGHT = 1e-4f

    suspend fun generate(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        climate: ClimateResult,
        rivers: RiverResult,
        ocean: OceanResult
    ): NationResult {
        /*
         * Between the sweeps below. Settling realms is the second-longest stage at export sizes and
         * the last one a reader is likely to be waiting through, so a stop asked for while the
         * frontiers are being drawn is answered at the next sweep rather than at the end.
         */
        suspend fun stopIfAsked() = currentCoroutineContext().ensureActive()

        val cellsAcross = config.width
        val cellsDown = config.height
        val nationsConfig = config.nations
        val cellCount = cellsAcross * cellsDown

        val habitability = habitability(config, sea, climate, rivers, ocean)
        val nationId = IntArray(cellCount) { NationResult.UNCLAIMED }

        if (sea.landCellCount == 0 || nationsConfig.nationCount <= 0) {
            return NationResult(nationId, emptyList(), habitability)
        }

        val units = realmUnits(config, sea, rivers)
        stopIfAsked()
        val assignment = BasinRealms.assign(
            config, sea, units, habitability,
            Random(config.seed * REALM_SEED_MULTIPLIER + REALM_SEED_OFFSET)
        )
        assignment.realmOf.copyInto(nationId)
        val origins = assignment.origins
        if (origins.isEmpty()) return NationResult(nationId, emptyList(), habitability)
        checkRealmIds(nationId, origins.size, "BasinRealms.assign")

        // Wilderness first, enclaves second. Releasing poor ground can cut a realm into pieces,
        // and dissolving enclaves before that happened left the fragments it made behind.
        stopIfAsked()
        val keptRealms = if (nationsConfig.wilderness != WildernessMode.CLAIM_ALL_LAND) {
            leaveWilderness(config, sea, habitability, nationId, origins)
        } else {
            origins.indices.toList()
        }
        val capitals = keptRealms.mapTo(ArrayList()) { origins[it] }
        stopIfAsked()
        dissolveEnclaves(config, sea, habitability, nationId, capitals)
        checkRealmIds(nationId, capitals.size, "dissolveEnclaves")
        // What each realm is named by: the id it was assigned, so a realm keeps the name and the
        // atlas entry that id draws when a realm released before it closes the ids up. The realms
        // the enclave pass adds are named on from the assigned count, as they were numbered before
        // any realm could be released.
        val namedAs = keptRealms + (origins.size until origins.size + capitals.size - keptRealms.size)
        return NationResult(
            nationId,
            describe(config, sea, climate, rivers, habitability, nationId, capitals, namedAs),
            habitability
        )
    }

    /**
     * The catchments realms are handed out in: the land cut into units of at most
     * `NationsConfig.maxBasinShare` of its area, the large ones cut again along their trunk rivers
     * so some frontiers are rivers and not only divides, and the slivers under
     * `NationsConfig.minBasinShare` merged into a neighbour on their own landmass. Both shares are
     * of the land's area on the ground, and every unit that results is within the larger of them.
     */
    internal fun realmUnits(config: WorldGenConfig, sea: SeaLevelResult, rivers: RiverResult): BasinUnits {
        val nationsConfig = config.nations
        val landCells = sea.landCellCount
        val cellAreaKm2 = config.squareKilometresPerCell
        val largestKm2 =
            maxOf(landCells * nationsConfig.maxBasinShare.toDouble(), SMALLEST_LARGE_BASIN.toDouble()) *
                cellAreaKm2
        val smallestKm2 =
            maxOf(landCells * nationsConfig.minBasinShare.toDouble(), SMALLEST_KEPT_BASIN.toDouble()) *
                cellAreaKm2
        val catchments = BasinPartition.compute(config, sea, rivers, largestKm2)
        val banked = BasinPartition.splitAlongTrunks(
            config, sea, rivers, catchments,
            rivers.flowAccumulation.data.max() * nationsConfig.riverBorderShare
        )
        return BasinPartition.mergeSmall(config, sea, banked, smallestKm2, largestKm2)
    }

    /**
     * Fails where a bad realm id was written rather than where it lands.
     *
     * Every per-realm array in [describe] is sized by the capital list, so a cell holding an id
     * past the end of that list throws an array index error out of a counting loop that had
     * nothing to do with putting it there — `counts[owner]++`, hundreds of lines and two steps
     * away from whichever of [BasinRealms.assign] and [dissolveEnclaves] actually did it. That is
     * how this arrived as a bug report, and reading the stack told nobody anything.
     *
     * Two passes over the grid against a generation that has already done thousands is free, and
     * what it buys is a message that names the step. Checked rather than assumed because the two
     * candidates are a hundred lines apart and only one of them can be wrong at a time.
     */
    private fun checkRealmIds(nationId: IntArray, realmCount: Int, after: String) {
        for (cell in nationId.indices) {
            val realm = nationId[cell]
            if (realm == NationResult.UNCLAIMED || realm in 0 until realmCount) continue
            throw IllegalStateException(
                "NationStage: after $after, cell $cell holds realm id $realm, " +
                    "but the world has only $realmCount realms"
            )
        }
    }


    /**
     * Gives away any pocket of a realm that is stranded inside its neighbours.
     *
     * Growth is a race between realms, and a race leaves debris: ground reached late by a realm
     * whose route home was then taken by somebody else, or a fragment orphaned when a schism cut
     * the land between it and its capital. Each one renders as a speck of the wrong colour in the
     * middle of another country, and a map speckled with them reads as noise rather than history.
     *
     * Done on cells rather than on catchments, because that is where they actually appear: a
     * catchment cut along its trunk river can leave a bank in two pieces, so a partition that looks
     * whole at the unit level is not whole on the map. An earlier version worked on units and
     * removed almost none of them.
     *
     * Only pieces you can *walk* out of are given away. A realm's overseas islands touch no other
     * realm by land, and they stay — that is the difference between an accident and a colony —
     * unless one is larger than the piece the realm is kept on and large enough for a flag of its
     * own ([BasinRealms.smallestRealmCells]): that island becomes a realm of its own. Nor is the
     * piece holding a realm's capital ever given away, whatever its size.
     *
     * A piece goes to a neighbour only within `NationsConfig.maxRealmShare`, or, when it is smaller
     * than the smallest realm, within the cap plus less than the smallest realm counted over all
     * the pieces that neighbour takes; any other piece becomes a realm of its own, with its capital
     * appended to [origins]. So the pass never leaves a stranded piece behind and never takes a
     * realm a smallest realm or more past the cap. [nationId] is row-major, one
     * realm id per cell, and is rewritten in place.
     */
    internal suspend fun dissolveEnclaves(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        habitability: FloatField,
        nationId: IntArray,
        // Mutable, because a capital can move: see the keep rule below.
        origins: MutableList<Int>
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        val cellCount = cellsAcross * cellsDown
        val capitalCells = HashSet<Int>()
        origins.forEach { capitalCells.add(it) }
        val capCells = config.nations.maxRealmShare * sea.landCellCount
        val smallestRealm = BasinRealms.smallestRealmCells(sea.landCellCount)
        val realmCells = ArrayList<Int>()
        repeat(origins.size) { realmCells.add(0) }
        for (cell in nationId.indices) {
            if (sea.isLand[cell] && nationId[cell] != NationResult.UNCLAIMED) {
                realmCells[nationId[cell]] = realmCells[nationId[cell]] + 1
            }
        }

        // Repeated, because giving one pocket away can join two others into a piece worth keeping.
        repeat(ENCLAVE_PASSES) {
            currentCoroutineContext().ensureActive()
            // Every connected run of one realm's own land, numbered. A realm normally has one; the
            // extras are the islands, the exclaves and the debris this function is here to clear.
            val pieceOfCell = IntArray(cellCount) { -1 }
            val pieces = ArrayList<MutableList<Int>>()
            for (start in 0 until cellCount) {
                if (pieceOfCell[start] >= 0 || !sea.isLand[start]) continue
                val realm = nationId[start]
                if (realm == NationResult.UNCLAIMED) continue
                val pieceId = pieces.size
                val pieceCells = ArrayList<Int>()
                val toVisit = ArrayDeque<Int>()
                toVisit.addLast(start)
                pieceOfCell[start] = pieceId
                while (toVisit.isNotEmpty()) {
                    val cell = toVisit.removeLast()
                    pieceCells.add(cell)
                    val column = cell % cellsAcross
                    val row = cell / cellsAcross
                    for (rowStep in -1..1) {
                        val neighbourRow = row + rowStep
                        if (neighbourRow !in 0 until cellsDown) continue
                        for (columnStep in -1..1) {
                            val neighbour = neighbourRow * cellsAcross +
                                ((column + columnStep + cellsAcross) % cellsAcross)
                            if (pieceOfCell[neighbour] < 0 && sea.isLand[neighbour] &&
                                nationId[neighbour] == realm
                            ) {
                                pieceOfCell[neighbour] = pieceId
                                toVisit.addLast(neighbour)
                            }
                        }
                    }
                }
                pieces.add(pieceCells)
            }

            // What each realm keeps: its largest piece. A nation is its territory, so if the
            // capital is not on the territory, the capital moves — the capital's piece keeps its
            // status only when it is within [CAPITAL_KEEP_SHARE] of the largest, so a capital is
            // not uprooted over a marginal difference. Letting the capital's piece win outright
            // produced a nineteen-cell sovereign state whose real country had been given away.
            val largestPieceOfRealm = HashMap<Int, Int>()
            val largestPieceCells = HashMap<Int, Int>()
            pieces.forEachIndexed { pieceId, pieceCells ->
                val realm = nationId[pieceCells[0]]
                if (pieceCells.size > (largestPieceCells[realm] ?: -1)) {
                    largestPieceCells[realm] = pieceCells.size
                    largestPieceOfRealm[realm] = pieceId
                }
            }
            val keptPieceOfRealm = HashMap<Int, Int>()
            pieces.forEachIndexed { pieceId, pieceCells ->
                val realm = nationId[pieceCells[0]]
                if (pieceCells.none { it in capitalCells }) return@forEachIndexed
                val largest = largestPieceOfRealm[realm] ?: pieceId
                if (pieceId == largest ||
                    pieceCells.size * CAPITAL_KEEP_SHARE >= (largestPieceCells[realm] ?: 0)
                ) {
                    keptPieceOfRealm[realm] = pieceId
                } else {
                    keptPieceOfRealm[realm] = largest
                    // Best ground in the piece being kept. Scan order breaks ties, which is the
                    // same on every platform.
                    val movedCapital = pieces[largest].maxByOrNull { habitability.data[it] }
                        ?: return@forEachIndexed
                    capitalCells.remove(origins[realm])
                    origins[realm] = movedCapital
                    capitalCells.add(movedCapital)
                }
            }
            largestPieceOfRealm.forEach { (realm, pieceId) ->
                if (realm !in keptPieceOfRealm) keptPieceOfRealm[realm] = pieceId
            }

            var changed = false
            pieces.forEachIndexed { pieceId, pieceCells ->
                val realm = nationId[pieceCells[0]]
                if (keptPieceOfRealm[realm] == pieceId) return@forEachIndexed

                // Who is next door on foot, and how much of this pocket's edge each of them holds.
                val edgeHeldBy = HashMap<Int, Int>()
                pieceCells.forEach { cell ->
                    val column = cell % cellsAcross
                    val row = cell / cellsAcross
                    for (rowStep in -1..1) {
                        val neighbourRow = row + rowStep
                        if (neighbourRow !in 0 until cellsDown) continue
                        for (columnStep in -1..1) {
                            val neighbour = neighbourRow * cellsAcross +
                                ((column + columnStep + cellsAcross) % cellsAcross)
                            if (!sea.isLand[neighbour]) continue
                            val other = nationId[neighbour]
                            if (other != NationResult.UNCLAIMED && other != realm) {
                                edgeHeldBy[other] = (edgeHeldBy[other] ?: 0) + 1
                            }
                        }
                    }
                }
                // No land neighbours at all means an island, not an enclave, and it stays its
                // realm's colony. Not one larger than the piece the realm is kept on: the capital's
                // piece is kept against a larger one under [CAPITAL_KEEP_SHARE] because the larger
                // would be given away, and an island is not, so the realm would end with its
                // capital on a home smaller than its colony, the home reading as a stranded piece
                // of a realm that lies overseas. Such an island is a realm of its own, below, when
                // it is the size of the smallest realm, the least land given a flag when it has
                // nowhere else to go; a rock under that stays a colony, however small the home.
                // Ties go to the lower realm id: a HashMap's iteration order differs between the
                // JVM and Wasm, and "whichever came first" is not a tie-break, it is a coin toss.
                val keptCells = keptPieceOfRealm[realm]?.let { pieces[it].size } ?: 0
                if (edgeHeldBy.isEmpty() && (pieceCells.size <= keptCells || pieceCells.size < smallestRealm)) {
                    return@forEachIndexed
                }
                // A neighbour the piece would take past the realm cap is passed over for the next:
                // the cap is enforced on the catchments before this pass, and giving pieces away is
                // the one step after it that can grow a realm (docs/DESIGN_LEDGER.md, chunk 6,
                // E-T10). A piece no neighbour can take is not left where it is, an exclave of a
                // realm it no longer touches. One smaller than the smallest realm may still go to
                // the neighbour holding most of its edge, so long as that neighbour's whole excess
                // over the cap stays under the smallest realm: counted in total, so that two small
                // pieces cannot add up past it. Any other piece — the size of the smallest realm,
                // or one no neighbour can take within that allowance — becomes a realm of its own
                // with a capital on its best ground. So after this pass no piece is stranded and no
                // realm stands a smallest realm or more over the cap; a realm under the smallest
                // size is made only where a small piece has nowhere else to go.
                val byEdge = compareBy<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key }
                val host = edgeHeldBy.entries
                    .filter { realmCells[it.key] + pieceCells.size <= capCells }
                    .maxWithOrNull(byEdge)?.key
                    ?: edgeHeldBy.entries
                        .filter {
                            pieceCells.size < smallestRealm &&
                                realmCells[it.key] + pieceCells.size < capCells + smallestRealm
                        }
                        .maxWithOrNull(byEdge)?.key
                    ?: run {
                        val newRealm = origins.size
                        val capital = pieceCells.maxWith(
                            compareBy<Int> { habitability.data[it] }.thenByDescending { it }
                        )
                        origins.add(capital)
                        capitalCells.add(capital)
                        realmCells.add(0)
                        newRealm
                    }
                pieceCells.forEach { nationId[it] = host }
                realmCells[host] = realmCells[host] + pieceCells.size
                realmCells[realm] = realmCells[realm] - pieceCells.size
                changed = true
            }
            if (!changed) return
        }
    }

    /**
     * Gives the worst country back to nobody.
     *
     * Under the basin model every catchment is claimed by somebody, because a catchment is a
     * geographic fact rather than a statement about who lives there. That suits a map where the
     * borders are meant to look complete, and not one where the ice cap and the deep desert are
     * supposed to belong to no state — so when the user asks for wilderness, ground too poor to
     * settle is released.
     *
     * Released by habitability rather than by distance from a capital, which is the honest reason
     * such country is empty: nobody bothers with it, however near it happens to be.
     *
     * [nationId] is row-major, one realm id per cell, and is rewritten in place; [origins] is one
     * capital cell per realm, indexed by id. Returns the ids the realms that are left had in
     * [origins], in the order of their new ids, every one holding at least [SMALLEST_REALM_KM2] of
     * land.
     */
    internal fun leaveWilderness(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        habitability: FloatField,
        nationId: IntArray,
        origins: List<Int>
    ): List<Int> {
        val settleableFrom = config.nations.minSeedHabitability
        val capitals = origins.toHashSet()
        for (cell in nationId.indices) {
            if (!sea.isLand[cell]) continue
            // A capital is never wilderness, whatever the ground around it scores.
            if (cell in capitals) continue
            if (habitability.data[cell] < settleableFrom) nationId[cell] = NationResult.UNCLAIMED
        }

        // A realm whose land was nearly all too poor to settle keeps its capital and little else,
        // down to a single cell given a government, a census and an atlas entry. One left with
        // less than [SMALLEST_REALM_KM2] is released whole, and the realms after it are numbered
        // down so an id is still a realm's place in the list.
        val realmCells = IntArray(origins.size)
        for (cell in nationId.indices) {
            if (sea.isLand[cell] && nationId[cell] != NationResult.UNCLAIMED) realmCells[nationId[cell]]++
        }
        val kept = ArrayList<Int>(origins.size)
        val renumbered = IntArray(origins.size) { NationResult.UNCLAIMED }
        for (realm in origins.indices) {
            if (realmCells[realm] * config.squareKilometresPerCell < SMALLEST_REALM_KM2) continue
            renumbered[realm] = kept.size
            kept.add(realm)
        }
        if (kept.size < origins.size) {
            for (cell in nationId.indices) {
                if (nationId[cell] != NationResult.UNCLAIMED) nationId[cell] = renumbered[nationId[cell]]
            }
        }
        return kept
    }

    /**
     * How well people could live on each cell, 0..1, zero over water. Driven by biome, then nudged
     * by fresh water, by how punishing the terrain is, and — on the coast — by what the sea
     * offshore is doing.
     */
    private fun habitability(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        climate: ClimateResult,
        rivers: RiverResult,
        ocean: OceanResult
    ): FloatField {
        val cellsAcross = config.width
        val cellsDown = config.height
        val field = FloatField(cellsAcross, cellsDown)
        val drawableRiverFlow = drawableRiverFlow(sea, climate)

        for (cell in 0 until cellsAcross * cellsDown) {
            if (!sea.isLand[cell]) continue

            // What the ground itself is worth, before water, relief and the sea have their say.
            var score = when (climate.biome[cell]) {
                Biome.TEMPERATE_FOREST, Biome.GRASSLAND -> 1.0f
                // Wheat, olive and vine country, and the densest wet-rice country there is: two
                // of the most thickly settled landscapes on Earth, so neither may fall through to
                // the "some other biome" rate.
                Biome.MEDITERRANEAN -> 0.95f
                Biome.MONSOON_FOREST -> 0.9f
                Biome.TROPICAL_SEASONAL_FOREST, Biome.SAVANNA -> 0.85f
                Biome.TEMPERATE_RAINFOREST -> 0.75f
                Biome.SHRUBLAND -> 0.6f
                Biome.TROPICAL_RAINFOREST -> 0.5f
                Biome.TAIGA -> 0.4f
                Biome.TUNDRA -> 0.15f
                Biome.DESERT -> 0.12f
                Biome.ALPINE -> 0.08f
                Biome.ICE_SHEET -> 0.02f
                else -> 0.05f
            }

            // High ground is hard to farm and hard to hold.
            val elevation = sea.relativeElevation.data[cell]
            score *= (1f - (elevation * ELEVATION_PENALTY_PER_UNIT)
                .coerceIn(0f, MAX_ELEVATION_PENALTY))

            // Fresh water is worth more than anything else on this list.
            if (rivers.flowAccumulation.data[cell] >= drawableRiverFlow) {
                score = (score + RIVER_BONUS).coerceAtMost(1f)
            }

            field.data[cell] = score.coerceIn(0f, 1f)
        }

        if (config.ocean.enabled) applyCoastalValue(config, sea, field, ocean)
        return field
    }

    /**
     * What the water offshore is worth to the coast beside it.
     *
     * Two separate things, pulling opposite ways on temperature. A warm current gives an ice-free
     * harbour and a mild hinterland; a cold one gives fog and a short growing season. But cold
     * water rising over a shallow shelf is where the fish are, and a fishery will support a coast
     * whose own soil never could. So a warm coast is a better place to live and a cold shelf is a
     * better place to eat, and both end up on the map.
     *
     * Only the seaward cells get this, and it is applied after the main loop so the biome score it
     * modifies is already final.
     */
    private fun applyCoastalValue(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        field: FloatField,
        ocean: OceanResult
    ) {
        val cellsAcross = config.width
        val cellsDown = config.height
        val nationsConfig = config.nations
        // Below the shoreline, so it is read off the sea's half of the ruler.
        val navigableDepth = config.scale.depthShareOfMetres(nationsConfig.navigableDepthMetres)

        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                if (!sea.isLand[cell]) continue

                var anomalySumC = 0f
                var shelfUpwellingC = 0f
                var waterNeighbours = 0
                var landNeighbours = 0

                for (rowStep in -1..1) {
                    val neighbourRow = row + rowStep
                    if (neighbourRow !in 0 until cellsDown) continue
                    for (columnStep in -1..1) {
                        if (columnStep == 0 && rowStep == 0) continue
                        val neighbourColumn = (column + columnStep + cellsAcross) % cellsAcross
                        val neighbour = neighbourRow * cellsAcross + neighbourColumn
                        if (sea.isLand[neighbour]) {
                            landNeighbours++
                            continue
                        }
                        waterNeighbours++
                        val anomalyC = ocean.anomaly.data[neighbour]
                        anomalySumC += anomalyC
                        // Shelf, not open ocean: depth below sea level, small means shallow.
                        val depth = -sea.relativeElevation.data[neighbour]
                        if (anomalyC < 0f && depth < navigableDepth) {
                            shelfUpwellingC += -anomalyC
                        }
                    }
                }
                if (waterNeighbours == 0) continue

                val meanAnomalyC = anomalySumC / waterNeighbours
                // A bay ringed by land is sheltered; an exposed headland is not. Neighbouring land
                // count is a crude stand-in for that, but it is the one the grid actually knows.
                val shelter = (landNeighbours / MOST_SHELTERING_NEIGHBOURS).coerceIn(0f, 1f)
                val harbour = (meanAnomalyC / FULL_ANOMALY_C).coerceIn(-1f, 1f) *
                    nationsConfig.warmHarbourBonus *
                    (EXPOSED_HARBOUR_SHARE + SHELTERED_HARBOUR_SHARE * shelter)
                val fishery =
                    (shelfUpwellingC / waterNeighbours / FULL_ANOMALY_C).coerceIn(0f, 1f) *
                        nationsConfig.upwellingFisheryBonus

                field.data[cell] = (field.data[cell] + harbour + fishery).coerceIn(0f, 1f)
            }
        }
    }

    /**
     * The accumulated flow above which habitability counts a cell as being on a river — computed
     * from the rainfall rather than by re-tracing anything, and in the unit
     * [RiverResult.flowAccumulation] is in: [Runoff.annualRunoffMm], summed.
     *
     * A share of the world's own runoff, which is the rule `RiverStage` drew a channel by until R1
     * gave the channels a physical threshold. It is left here as habitability's own figure, under
     * its own name, rather than followed across: what a settlement wants is water it can drink and
     * carry a boat on, which is a question about discharge and not about whether the ground can cut
     * a channel, and the two answers part company exactly where R1 intends them to — on a bare
     * steep hillside, which now carries a channel and has never been a place to live. Wiring
     * habitability to the channel mask instead would move every realm on every map, so it is in
     * `TODO.md` as a difference to measure rather than made here as a rename.
     */
    private fun drawableRiverFlow(sea: SeaLevelResult, climate: ClimateResult): Float {
        // Summed in double: a 2048 world's land holds billions of millimetre-cells, past where a
        // float still counts a single cell's rain.
        var totalRunoffMm = 0.0
        for (cell in sea.isLand.indices) {
            if (sea.isLand[cell]) {
                totalRunoffMm += Runoff.annualRunoffMm(climate, cell)
            }
        }
        return (totalRunoffMm * RIVERINE_FLOW_SHARE).toFloat()
            .coerceAtLeast(MIN_RIVERINE_FLOOR_CELLS * Runoff.FLOOR_MM)
    }

    /**
     * Everything the atlas says about each realm, from the map it was given: area, coast, rivers,
     * neighbours, biome shares, a capital, a population and the prose.
     *
     * [origins] is one cell per realm, indexed by realm id, and every per-realm array below is
     * sized by it — which is what [checkRealmIds] exists to protect. A realm's capital is sought
     * only on the piece of its land that holds its origin, the piece [dissolveEnclaves] keeps for
     * it, so a realm is not governed from a colony across the water.
     *
     * [namedAs] is, per realm, the id its names, government and prose are drawn by: its own id
     * unless a realm before it was released.
     */
    internal fun describe(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        climate: ClimateResult,
        rivers: RiverResult,
        habitability: FloatField,
        nationId: IntArray,
        origins: List<Int>,
        namedAs: List<Int> = origins.indices.toList()
    ): List<Nation> {
        val cellsAcross = config.width
        val cellsDown = config.height
        val drawableRiverFlow = drawableRiverFlow(sea, climate)
        val squareKmPerCell = config.squareKilometresPerCell

        // Resources discovered near a realm are folded in later by the landmark stage; realms
        // start from what their own land yields.
        val resourcesNear = HashMap<Int, List<String>>()
        val counts = IntArray(origins.size)
        val coastal = IntArray(origins.size)
        val riverine = IntArray(origins.size)
        val capacity = DoubleArray(origins.size)
        val biomes = Array(origins.size) { HashMap<Biome, Int>() }
        val neighbours = Array(origins.size) { HashSet<Int>() }
        // Blurred copies, so a capital can be judged on the country around it rather than the
        // single cell it stands on: how much food its hinterland could grow, and whether it sits
        // above the surrounding ground or in a hollow.
        val hinterland = habitability.copy()
        BoxBlur.apply(
            hinterland,
            radius = config.cellsWithin(HINTERLAND_RADIUS_KM).coerceAtLeast(MIN_BLUR_RADIUS),
            passes = BLUR_PASSES
        )
        // Over land and sea together, so near a coast the sea floor pulls the mean down and a low
        // coastal cell reads as standing higher than it does. Measured against a mean over the
        // land alone and left, because that mean did not take capitals off the coast
        // (docs/DESIGN_LEDGER.md, chunk 6, finding 9).
        val smoothedElevation = sea.relativeElevation.copy()
        BoxBlur.apply(
            smoothedElevation,
            radius = config.cellsWithin(RELIEF_RADIUS_KM).coerceAtLeast(MIN_BLUR_RADIUS),
            passes = BLUR_PASSES
        )

        val bestCapital = FloatArray(origins.size) { -1f }
        val capitalCell = IntArray(origins.size) { -1 }
        // Biomes weighted by how liveable they are, so the heartland reflects where people are
        // rather than how much frozen waste the realm happens to enclose.
        val heartlandBiome = Array(origins.size) { HashMap<Biome, Float>() }
        val highGround = IntArray(origins.size)
        val homePiece = homePieces(cellsAcross, cellsDown, sea, nationId, origins)

        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                val owner = nationId[cell]
                if (owner == NationResult.UNCLAIMED) continue

                counts[owner]++
                biomes[owner][climate.biome[cell]] =
                    (biomes[owner][climate.biome[cell]] ?: 0) + 1
                capacity[owner] += habitability.data[cell].toDouble()
                heartlandBiome[owner][climate.biome[cell]] =
                    (heartlandBiome[owner][climate.biome[cell]] ?: 0f) + habitability.data[cell]
                if (sea.relativeElevation.data[cell] > HIGH_GROUND_ELEVATION) highGround[owner]++

                var touchesSea = false
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, column, row) { neighbour ->
                    if (!sea.isLand[neighbour]) touchesSea = true
                    val other = nationId[neighbour]
                    if (other != NationResult.UNCLAIMED && other != owner) {
                        neighbours[owner].add(other)
                    }
                }
                if (touchesSea) coastal[owner]++

                val onRiver = rivers.flowAccumulation.data[cell] >= drawableRiverFlow
                if (onRiver) riverine[owner]++

                // Why a capital ends up somewhere, in roughly the order history cares about.
                // Fresh water first: it is the one non-negotiable, and a river is worth more than
                // a harbour. Then the hinterland, since a capital needs land around it that can
                // feed the place. Then defensibility — high ground relative to its surroundings.
                // A harbour counts, but modestly: a flat bonus large enough to matter put every
                // coastal realm's capital on the shore, which no real map shows.
                var score = habitability.data[cell] * CAPITAL_OWN_GROUND
                if (onRiver) score += CAPITAL_ON_RIVER
                if (touchesSea) score += CAPITAL_ON_COAST
                score += hinterland.data[cell] * CAPITAL_HINTERLAND

                // The head of navigation, not the river mouth. Historically a capital sits where
                // boats coming upriver have to stop and unload — inland enough to be defensible
                // and out of the floodplain, but still reachable by water. Without this the best
                // score is always the river mouth, which put nearly every capital on the shore.
                if (onRiver && !touchesSea) score += CAPITAL_HEAD_OF_NAVIGATION

                val relief = sea.relativeElevation.data[cell] - smoothedElevation.data[cell]
                score += relief.coerceIn(0f, MOST_USEFUL_RELIEF) * CAPITAL_DEFENSIBILITY

                if (homePiece[cell] && score > bestCapital[owner]) {
                    bestCapital[owner] = score
                    capitalCell[owner] = cell
                }
            }
        }

        val namesTaken = HashSet<String>()
        return origins.indices.mapNotNull { id ->
            if (counts[id] == 0) return@mapNotNull null
            val realmCells = counts[id].toFloat()
            val cultureSeed = cultureSeedOf(config.seed, namedAs[id])
            val random = Random(cultureSeed * ATLAS_SEED_MULTIPLIER + ATLAS_SEED_OFFSET)

            val (name, capitalName) = realmAndCapitalName(cultureSeed, namesTaken)
            // Every tie among biomes goes to the lower ordinal. The tallies are hash maps keyed by
            // an enum, whose hash is the object's identity on the JVM and changes between program
            // starts, so a sort that left ties in iteration order listed tied biomes in a
            // different order on every run, and flipped the dominant biome where the top two tied.
            val shares = biomes[id].entries
                .sortedWith(
                    compareByDescending<Map.Entry<Biome, Int>> { it.value }
                        .thenBy { it.key.ordinal }
                )
                .map { it.key to it.value / realmCells }
            val heartland = heartlandBiome[id].entries
                .maxWithOrNull(
                    compareBy<Map.Entry<Biome, Float>> { it.value }
                        .thenByDescending { it.key.ordinal }
                )
                ?.key ?: shares.firstOrNull()?.first ?: Biome.GRASSLAND

            val population = (capacity[id] * squareKmPerCell *
                config.nations.peoplePerArableKm2).roundToLong()
            val coastalShare = coastal[id] / realmCells
            val riverShare = riverine[id] / realmCells
            val mountainShare = highGround[id] / realmCells
            val landlocked = coastal[id] == 0

            val government = Atlas.government(random, coastalShare, counts[id] * squareKmPerCell, neighbours[id].size)
            // Production follows people, not acreage — a realm whose bulk is polar waste still
            // makes its living off the temperate ground its farmers actually work.
            val settledShares = heartlandBiome[id].entries
                .sortedWith(
                    compareByDescending<Map.Entry<Biome, Float>> { it.value }
                        .thenBy { it.key.ordinal }
                )
                .let { entries ->
                    val weight = entries.sumOf { it.value.toDouble() }.toFloat()
                        .coerceAtLeast(MIN_SETTLED_WEIGHT)
                    entries.map { it.key to it.value / weight }
                }
            val exports = Atlas.exports(
                random, settledShares, coastalShare, riverShare, mountainShare,
                resourcesNear[id].orEmpty()
            )

            Nation(
                id = id,
                name = name,
                capitalName = capitalName,
                originCell = origins[id],
                capitalCell = capitalCell[id].takeIf { it >= 0 } ?: origins[id],
                cultureSeed = cultureSeed,
                cellCount = counts[id],
                population = population,
                biomeShare = shares,
                coastalCells = coastal[id],
                riverCells = riverine[id],
                neighbours = neighbours[id],
                heartlandBiome = heartland,
                government = government,
                exports = exports,
                imports = Atlas.imports(settledShares, coastalShare, mountainShare, exports),
                lore = Atlas.lore(
                    random, name, government, heartland, landlocked,
                    neighbours[id].size, population, capitalName
                )
            )
        }
    }

    /** The naming style of realm [id] in the world of [worldSeed]; see [CULTURE_SEED_MULTIPLIER]. */
    internal fun cultureSeedOf(worldSeed: Long, id: Int): Long =
        worldSeed * CULTURE_SEED_MULTIPLIER + id * CULTURE_SEED_STRIDE

    /**
     * A realm's name and its capital's, in the realm's own naming style [cultureSeed], neither of
     * them one [namesTaken] already holds; both are added to it.
     *
     * Realm and capital names are one set, because an atlas that lists one realm's capital under
     * another realm's name reads as an error, and a collision is an identical full name. Called in
     * id order, so a realm keeps the name its id has always given it unless a realm before it took
     * that name first, and then it is drawn again from its own style.
     */
    internal fun realmAndCapitalName(cultureSeed: Long, namesTaken: MutableSet<String>): Pair<String, String> {
        val name = NameForge.firstUnused(namesTaken, { it }) { attempt ->
            NameForge.name(cultureSeed, NameKind.REALM, NameForge.retrySalt(REALM_NAME_SALT, attempt))
        }
        val capitalName = NameForge.firstUnused(namesTaken, { it }) { attempt ->
            NameForge.name(cultureSeed, NameKind.SETTLEMENT, NameForge.retrySalt(CAPITAL_NAME_SALT, attempt))
        }
        return name to capitalName
    }

    /** The salts of a realm's two names in its own style, so the two are separate draws. */
    private const val REALM_NAME_SALT = 0L
    private const val CAPITAL_NAME_SALT = 1L

    /**
     * True on every cell of the run of land, joined over the eight neighbors and across the
     * east-west seam, that holds its realm's origin: the realm's home piece, which
     * [dissolveEnclaves] keeps. A realm whose origin is not on its own land, which neither
     * [BasinRealms.assign] nor [dissolveEnclaves] leaves, has all its land marked, so it is never
     * left without a capital. Row-major, one entry per cell.
     */
    private fun homePieces(
        cellsAcross: Int,
        cellsDown: Int,
        sea: SeaLevelResult,
        nationId: IntArray,
        origins: List<Int>
    ): BooleanArray {
        val home = BooleanArray(nationId.size)
        val homeless = BooleanArray(origins.size)
        val toVisit = ArrayDeque<Int>()
        origins.forEachIndexed { realm, origin ->
            if (origin !in nationId.indices || nationId[origin] != realm || !sea.isLand[origin]) {
                homeless[realm] = true
                return@forEachIndexed
            }
            home[origin] = true
            toVisit.addLast(origin)
            while (toVisit.isNotEmpty()) {
                val cell = toVisit.removeLast()
                FlowRouting.forEachNeighbour(cellsAcross, cellsDown, cell % cellsAcross, cell / cellsAcross) { neighbor ->
                    if (!home[neighbor] && sea.isLand[neighbor] && nationId[neighbor] == realm) {
                        home[neighbor] = true
                        toVisit.addLast(neighbor)
                    }
                }
            }
        }
        for (cell in nationId.indices) {
            val realm = nationId[cell]
            if (realm != NationResult.UNCLAIMED && homeless[realm]) home[cell] = true
        }
        return home
    }

}

