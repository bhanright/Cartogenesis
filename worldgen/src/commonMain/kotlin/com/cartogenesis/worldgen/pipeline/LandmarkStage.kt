package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.naming.NameForge
import com.cartogenesis.worldgen.naming.NameKind
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
enum class LandmarkKind(val label: String) {
    MONSTER_LAIR("Monster lair"),
    DUNGEON("Dungeon"),
    RUIN("Ruin"),
    HAZARD("Hazard"),
    RESOURCE("Resource"),
    WONDER("Natural wonder"),
    SANCTUARY("Sanctuary")
}

/**
 * Somewhere worth putting on a map for reasons other than politics. Generated, and every field is
 * meant to be overridable by the user.
 */
@Serializable
data class Landmark(
    val id: Int,
    val cell: Int,
    val kind: LandmarkKind,
    val name: String,
    /** The specific thing — which beast, which ore, which hazard. */
    val detail: String,
    /** True when it sits on land no realm claims, which is where most of these belong. */
    val inWilderness: Boolean
)

data class LandmarkResult(val landmarks: List<Landmark>)

/**
 * Step 7: stock the wild places.
 *
 * Sites are chosen for terrain that suits them — wyrms in the peaks, drowned things in the marsh,
 * ore where mountains meet — and biased hard toward country no realm has claimed, so the blank
 * spaces on the map become the interesting ones rather than merely empty.
 */
object LandmarkStage {

    /**
     * Decorrelates the site draw from the realm and culture draws, so that changing the realm
     * count does not move every lair on the map.
     */
    private const val SITE_SEED_MULTIPLIER = 6_700_417L
    private const val SITE_SEED_OFFSET = 91L

    /**
     * How much a site's score is jittered: three fifths of it at least, and up to two fifths
     * above it. Wide, because remoteness alone would put every site in the same waste.
     */
    private const val MIN_SITE_JITTER = 0.6f
    private const val SITE_JITTER_RANGE = 0.8f

    /**
     * Fraction of the natural spacing that sites are actually held apart by.
     *
     * At exactly the natural spacing the last few sites have nowhere left to go on a world whose
     * land is in awkward shapes, and the map comes up short of the count it was asked for.
     */
    private const val SPACING_SLACK = 0.8f

    /**
     * Elevation, in `SeaLevelResult.relativeElevation` units, above which a site counts as being
     * in the mountains — which is what puts the wyrms and the ore up there.
     */
    private const val HIGH_GROUND_ELEVATION = 0.45f

    /**
     * How far from a plate boundary a site counts as volcanic country, in kilometers: 140.625 km,
     * the 6 cell widths it was set as on the 512 grid, measured as the boundary distance is: in
     * equatorial cell widths, so east-west it reaches `cos(latitude)` of this on the ground and the
     * latitude correction is missing. docs/DESIGN_LEDGER.md, Q2.
     */
    private const val VOLCANIC_REACH_KM = 140.625

    /** Mean annual temperature, in degrees Celsius, below which a site counts as cold country. */
    private const val COLD_COUNTRY_C = 0f

    /**
     * Seeds the naming style landmarks share. One style for the whole world rather than one per
     * realm, because these places tend to predate whoever lives nearby.
     */
    private const val NAME_SEED_MULTIPLIER = 7717L
    private const val NAME_SEED_OFFSET = 4211L

    fun generate(
        config: WorldGenConfig,
        sea: SeaLevelResult,
        climate: ClimateResult,
        rivers: RiverResult,
        plates: PlateResult,
        nations: NationResult
    ): LandmarkResult {
        val landmarksConfig = config.landmarks
        if (landmarksConfig.count <= 0 || sea.landCellCount == 0) {
            return LandmarkResult(emptyList())
        }

        val cellsAcross = config.width
        val cellsDown = config.height
        val random = Random(config.seed * SITE_SEED_MULTIPLIER + SITE_SEED_OFFSET)

        val anyWilderness = (0 until cellsAcross * cellsDown).any {
            sea.isLand[it] && nations.nationId[it] == NationResult.UNCLAIMED
        }

        // Score every land cell once, then take the best sites with spacing between them.
        val scored = ArrayList<Pair<Int, Float>>()
        for (cell in 0 until cellsAcross * cellsDown) {
            if (!sea.isLand[cell]) continue
            val unclaimed = nations.nationId[cell] == NationResult.UNCLAIMED

            // Remoteness is the main draw. When the whole world is claimed there is no wilderness
            // to prefer, so fall back to whatever is least liveable.
            var score = if (unclaimed && anyWilderness) 1f else 0f
            score += (1f - nations.habitability.data[cell]) * landmarksConfig.remotenessBias
            score *= MIN_SITE_JITTER + SITE_JITTER_RANGE * random.nextFloat()
            if (!unclaimed && anyWilderness && landmarksConfig.wildernessOnly) continue
            scored.add(cell to score)
        }
        if (scored.isEmpty()) return LandmarkResult(emptyList())

        scored.sortByDescending { it.second }

        // Natural spacing for this many sites over this much land, pulled in a little so a world
        // that cannot quite fit them at arm's length still gets its full count. Not a share of
        // the map: it is set by the land and the count, so it is a length on the ground on square
        // cells, and it moves onto the ground for good when the count per world does (TODO.md).
        val spacingCells = kotlin.math.sqrt(
            sea.landCellCount.toDouble() / landmarksConfig.count
        ).toFloat() * SPACING_SLACK
        val chosen = ArrayList<Int>(landmarksConfig.count)
        for ((cell, _) in scored) {
            if (chosen.size >= landmarksConfig.count) break
            val column = cell % cellsAcross
            val row = cell / cellsAcross
            val clear = chosen.none { other ->
                // The map wraps east to west, so the shorter way round is the real distance.
                var across = abs(column - other % cellsAcross).toFloat()
                if (across > cellsAcross / 2f) across = cellsAcross - across
                val down = (row - other / cellsAcross).toFloat()
                across * across + down * down < spacingCells * spacingCells
            }
            if (clear) chosen.add(cell)
        }

        val volcanicReachCells = config.cellsFor(VOLCANIC_REACH_KM)
        val stemsTaken = HashSet<String>()
        val landmarks = chosen.mapIndexed { index, cell ->
            val kind = pickKind(random, cell, sea, climate, plates, volcanicReachCells)
            val detail = detailFor(random, kind, cell, sea, climate)
            Landmark(
                id = index,
                cell = cell,
                kind = kind,
                name = nameFor(config.seed, kind, detail, index, stemsTaken),
                detail = detail,
                inWilderness = nations.nationId[cell] == NationResult.UNCLAIMED
            )
        }
        return LandmarkResult(landmarks)
    }

    private fun pickKind(
        random: Random,
        cell: Int,
        sea: SeaLevelResult,
        climate: ClimateResult,
        plates: PlateResult,
        volcanicReachCells: Float
    ): LandmarkKind {
        val elevation = sea.relativeElevation.data[cell]
        val biome = climate.biome[cell]
        val volcanic = plates.boundaryDistance.data[cell] < volcanicReachCells

        // Weights per kind, nudged by what the ground is actually like. A `mutableMapOf` because
        // it iterates in insertion order on every platform, and the roll below walks it — a
        // HashMap's bucket order would draw a different kind on the JVM and in a browser.
        val weights = mutableMapOf(
            LandmarkKind.MONSTER_LAIR to 1.0f,
            LandmarkKind.DUNGEON to 0.8f,
            LandmarkKind.RUIN to 0.9f,
            LandmarkKind.HAZARD to 0.7f,
            LandmarkKind.RESOURCE to 0.9f,
            LandmarkKind.WONDER to 0.6f,
            LandmarkKind.SANCTUARY to 0.5f
        )
        if (elevation > HIGH_GROUND_ELEVATION) {
            weights[LandmarkKind.MONSTER_LAIR] = 2.0f
            weights[LandmarkKind.DUNGEON] = 1.6f
            weights[LandmarkKind.RESOURCE] = 1.8f
        }
        if (volcanic) weights[LandmarkKind.HAZARD] = 2.4f
        if (biome == Biome.DESERT || biome == Biome.ICE_SHEET) {
            weights[LandmarkKind.RUIN] = 2.0f
            weights[LandmarkKind.HAZARD] = 1.6f
        }
        if (biome == Biome.TROPICAL_RAINFOREST || biome == Biome.TEMPERATE_RAINFOREST) {
            weights[LandmarkKind.RUIN] = 1.8f
            weights[LandmarkKind.SANCTUARY] = 1.2f
        }

        val total = weights.values.sum()
        var roll = random.nextFloat() * total
        for ((kind, weight) in weights) {
            roll -= weight
            if (roll <= 0f) return kind
        }
        return LandmarkKind.RUIN
    }

    /** What a resource landmark can be, by the country it lies in; see [detailFor]. */
    private val HIGH_GROUND_RESOURCES = listOf("Iron", "Silver", "Mithral", "Gemstones", "Adamant")
    private val RAINFOREST_RESOURCES = listOf("Rare timber", "Spices", "Medicines")
    private val COLD_COUNTRY_RESOURCES = listOf("Furs", "Whale oil", "Amber")
    private val OTHER_RESOURCES = listOf("Salt", "Copper", "Fine clay", "Horses", "Gold placer")

    /**
     * Every resource a landmark can name, which a realm near one can sell ([Atlas.exports]): the
     * list the atlas's trade lines are checked against.
     */
    internal val RESOURCES: List<String> =
        HIGH_GROUND_RESOURCES + RAINFOREST_RESOURCES + COLD_COUNTRY_RESOURCES + OTHER_RESOURCES

    private fun detailFor(
        random: Random,
        kind: LandmarkKind,
        cell: Int,
        sea: SeaLevelResult,
        climate: ClimateResult
    ): String {
        val high = sea.relativeElevation.data[cell] > HIGH_GROUND_ELEVATION
        val biome = climate.biome[cell]
        val cold = climate.temperature.data[cell] < COLD_COUNTRY_C

        return when (kind) {
            LandmarkKind.MONSTER_LAIR -> when {
                high -> listOf("Dragon", "Griffon", "Roc", "Stone giant", "Wyvern")
                cold -> listOf("Frost wyrm", "Ice troll", "Winter wolves", "Yeti")
                biome == Biome.DESERT -> listOf("Sand wyrm", "Sphinx", "Basilisk", "Djinn")
                biome == Biome.TROPICAL_RAINFOREST -> listOf("Hydra", "Giant serpent", "Manticore")
                else -> listOf("Troll clan", "Chimera", "Direwolf pack", "Ogre warband")
            }.random(random)

            LandmarkKind.DUNGEON -> listOf(
                "Delving", "Barrow complex", "Sunken vault", "Catacombs", "Mine workings",
                "Undercity", "Warren"
            ).random(random)

            LandmarkKind.RUIN -> listOf(
                "Fallen city", "Broken tower", "Abandoned fortress", "Toppled colossus",
                "Buried temple", "Dead observatory"
            ).random(random)

            LandmarkKind.HAZARD -> when {
                cold -> listOf("Crevasse field", "Killing cold", "Shifting floes")
                biome == Biome.DESERT -> listOf("Shifting sands", "Poison springs", "Glass waste")
                high -> listOf("Rockfall country", "Sky-fire storms", "Sheer passes")
                else -> listOf("Sinkholes", "Sucking mire", "Blighted ground", "Wild magic")
            }.random(random)

            LandmarkKind.RESOURCE -> when {
                high -> HIGH_GROUND_RESOURCES
                biome == Biome.TROPICAL_RAINFOREST -> RAINFOREST_RESOURCES
                cold -> COLD_COUNTRY_RESOURCES
                else -> OTHER_RESOURCES
            }.random(random)

            LandmarkKind.WONDER -> when {
                high -> listOf("Thunder falls", "Cloud bridge", "Singing peak")
                cold -> listOf("Aurora field", "Glass glacier", "Frozen wave")
                else -> listOf("Great geyser", "Petrified forest", "Tidal arch", "Star crater")
            }.random(random)

            LandmarkKind.SANCTUARY -> listOf(
                "Hermitage", "Oracle", "Grove shrine", "Standing stones", "Monastery", "Wardstone"
            ).random(random)
        }
    }

    /**
     * The name of landmark [index] in the world of [worldSeed], a [kind] whose [detail] is the
     * specific thing found there, on a place-word [stemsTaken] does not already hold; the
     * place-word is added to it.
     *
     * Landmark names ignore realm cultures — these places tend to predate whoever lives nearby.
     * A place-word is the landmark's one proper name, so two landmarks on one, "Ruin of Zuk" and
     * "Zuk Iron Workings" a continent apart, read as one place listed twice: the later of them, in
     * index order, draws its place-word again. Real maps do repeat names, but these repeated in
     * about a quarter of worlds, because one style's short words are few. A wonder's or a
     * sanctuary's region name is built on the same stem its salt draws.
     */
    internal fun nameFor(
        worldSeed: Long,
        kind: LandmarkKind,
        detail: String,
        index: Int,
        stemsTaken: MutableSet<String>
    ): String {
        val cultureSeed = worldSeed * NAME_SEED_MULTIPLIER + NAME_SEED_OFFSET
        val salt = NameForge.firstUnused(stemsTaken, { NameForge.stem(cultureSeed, it) }) { attempt ->
            NameForge.retrySalt(index.toLong(), attempt)
        }
        // Anything phrased as "<something> of <place>" takes a bare stem. Using a full generated
        // name there appends a descriptor of its own and yields "Sunken vault of Expanse of Zuk".
        val stem = NameForge.stem(cultureSeed, salt)
        return when (kind) {
            LandmarkKind.MONSTER_LAIR, LandmarkKind.DUNGEON, LandmarkKind.RUIN ->
                "$detail of $stem"
            LandmarkKind.RESOURCE -> "$stem $detail Workings"
            LandmarkKind.HAZARD -> "The $detail of $stem"
            LandmarkKind.WONDER, LandmarkKind.SANCTUARY ->
                NameForge.name(cultureSeed, NameKind.REGION, salt)
        }
    }
}
