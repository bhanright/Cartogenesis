package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.NationResult
import com.cartogenesis.worldgen.pipeline.NationStage
import kotlinx.coroutines.runBlocking
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whether realms actually reach the whole world, and whether any one of them reaches too much of it.
 *
 * Both halves of this caught a real bug. Realms are built out of drainage catchments, and catchments
 * only ever border their neighbours on the same landmass — so the first version could not cross
 * water at all, and rendered an entire southern continent blank. Letting them cross for free then
 * produced the opposite: one realm island-hopped an archipelago and held most of the world.
 *
 * At [SharedWorlds.COARSE_ROWS]: a realm's share of the land and the realms' sizes against each
 * other are set by areas on the ground, not by the grid's detail.
 */
class RealmSpreadTest : BorrowsSharedWorlds() {

    @Test
    fun `every landmass is settled, and no realm swallows the world`() {
        val largestShares = ArrayList<Pair<Long, Double>>()
        listOf(42L, 7L, 1234L).forEach { seed ->
            val world = SharedWorlds.world(
                WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS)
            )
            val land = world.sea.isLand.count { it }
            val realmArea = HashMap<Int, Int>()
            for (i in world.nations.nationId.indices) {
                val r = world.nations.nationId[i]
                if (r == NationResult.UNCLAIMED || !world.sea.isLand[i]) continue
                realmArea[r] = (realmArea[r] ?: 0) + 1
            }
            val claimed = realmArea.values.sum()
            val largest = realmArea.values.maxOrNull() ?: 0

            println(
                "SPREAD seed %d: %d realms, %.0f%% of land claimed, largest holds %.0f%%".format(
                    seed, realmArea.size, claimed * 100.0 / land, largest * 100.0 / land
                )
            )

            // The default mode is to settle everything. Before realms could cross a strait this
            // sat around 87% on seed 42, with a whole continent unclaimed.
            assertTrue(
                claimed >= land * 0.999,
                "seed $seed left ${land - claimed} of $land land cells unclaimed"
            )
            // And no realm should be a world empire. The runaway version of this hit 60%; the bar
            // is the stage's own cap, `NationsConfig.maxRealmShare`, since a realm over it is split
            // until it is not. It was 40% until Audit III (its E-T10), which could not see the cap
            // failing anywhere between the two: seed 7's largest realm stood at 33.6%, because the
            // cap was enforced on the catchments and the enclave pass then gave the realm pieces
            // of its neighbours. Armed at chunk 6, which made that pass respect the cap.
            largestShares += seed to largest.toDouble() / land
        }
        val cap = WorldGenConfig().nations.maxRealmShare.toDouble()
        // Fix 3b's terrain had brought it under the cap on its own, where seed 1234's largest realm
        // held 29% (docs/DESIGN_LEDGER.md, Fix 3b); both sides armed it before they were merged.
        val over = largestShares.filter { it.second > cap }
        assertTrue(
            over.isEmpty(),
            "one realm holds more of the land than the stage's own cap of %.0f%%: %s".format(
                Locale.ROOT, cap * 100,
                over.joinToString { (seed, share) -> String.format(Locale.ROOT, "seed %d %.1f%%", seed, share * 100) }
            )
        )
    }

    @Test
    fun `realms are not riddled with enclaves`() {
        listOf(42L, 7L, 1234L).forEach { seed ->
            val world = SharedWorlds.world(
                WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS)
            )
            val w = world.width
            val h = world.height
            val id = world.nations.nationId

            // Every connected piece of every realm, walking land only.
            class Piece(val realm: Int, val size: Int, val touchesOtherRealmByLand: Boolean)
            val pieces = ArrayList<Piece>()
            val seen = BooleanArray(w * h)
            for (start in 0 until w * h) {
                if (seen[start] || !world.sea.isLand[start]) continue
                val realm = id[start]
                if (realm == -1) continue
                var size = 0
                var touches = false
                val stack = ArrayDeque<Int>()
                stack.addLast(start)
                seen[start] = true
                while (stack.isNotEmpty()) {
                    val c = stack.removeLast()
                    size++
                    val x = c % w
                    val y = c / w
                    for (dy in -1..1) {
                        val ny = y + dy
                        if (ny !in 0 until h) continue
                        for (dx in -1..1) {
                            val n = ny * w + ((x + dx + w) % w)
                            if (!world.sea.isLand[n]) continue
                            when {
                                id[n] == realm && !seen[n] -> { seen[n] = true; stack.addLast(n) }
                                id[n] != realm && id[n] != -1 -> touches = true
                            }
                        }
                    }
                }
                pieces.add(Piece(realm, size, touches))
            }

            // A realm's largest piece is its mainland, whichever order it was found in. Every other
            // piece you can walk out of into a neighbour is an enclave; pieces you cannot walk out
            // of are islands, which are a real thing and are left alone.
            val mainland = pieces.groupBy { it.realm }.mapValues { (_, ps) -> ps.maxOf { it.size } }
            val enclaves = pieces.filter {
                it.touchesOtherRealmByLand && it.size < mainland.getValue(it.realm) && it.size >= 12
            }

            println(
                "ENCLAVES seed %d: %d realms, %d pieces, %d inland enclaves (largest %d cells)".format(
                    seed, mainland.size, pieces.size, enclaves.size,
                    enclaves.maxOfOrNull { it.size } ?: 0
                )
            )
            // A handful of enclaves is true to life. A map speckled with them reads as noise.
            assertTrue(
                enclaves.size <= 3,
                "seed $seed has ${enclaves.size} realm fragments stranded inside other realms"
            )
        }
    }

    /**
     * The cap and the enclave rule together, on a hand-made map: realm H holds twenty columns of a
     * forty-row strip less a six-by-six piece of realm R inside it, whose mainland lies further
     * east. H taking the piece would pass the cap, and no other realm touches it.
     *
     * Before chunk 6 the enclave pass gave the piece to H regardless and H went over the cap; once
     * the pass respected the cap it left the piece where it was, an exclave of a realm it no longer
     * touches. The piece is now a realm of its own, with its capital on it, and no piece is
     * stranded and no realm over the cap.
     */
    @Test
    fun `a piece no neighbour can take within the cap becomes a realm of its own`() {
        val config = HandMadeWorlds.config()
        fun land(x: Int, y: Int) = y in 10..49
        val sea = HandMadeWorlds.sea(config, ::land) { x, y -> if (land(x, y)) 0.1f else -0.1f }
        fun inPiece(x: Int, y: Int) = x in 5..10 && y in 20..25
        val realmColumns = listOf(0..19, 20..35, 36..49, 50..63)
        val nationId = IntArray(config.width * config.height) { cell ->
            val x = cell % config.width
            val y = cell / config.width
            when {
                !land(x, y) -> NationResult.UNCLAIMED
                inPiece(x, y) -> 1
                else -> realmColumns.indexOfFirst { x in it }
            }
        }
        val origins = realmColumns.map { HandMadeWorlds.cellAt(config, (it.first + it.last) / 2 + if (it.first == 0) 6 else 0, 40) }.toMutableList()
        val habitability = FloatField(config.width, config.height)
        for (cell in habitability.data.indices) if (sea.isLand[cell]) habitability.data[cell] = 0.5f
        val capCells = config.nations.maxRealmShare * sea.landCellCount
        assertTrue(20 * 40 > capCells && 20 * 40 - 36 <= capCells, "the fixture's realm H is not the case: the cap is $capCells cells")

        runBlocking { NationStage.dissolveEnclaves(config, sea, habitability, nationId, origins) }

        val pieces = RealmPieces(config.width, config.height, sea.isLand, nationId, NationResult.UNCLAIMED)
        val held = nationId.filter { it != NationResult.UNCLAIMED }.groupingBy { it }.eachCount()
        val pieceRealm = nationId[HandMadeWorlds.cellAt(config, 7, 22)]
        println("PIECE WITHIN THE CAP realms hold $held; the piece is realm $pieceRealm; ${pieces.describe()}")
        assertEquals(0, pieces.stranded.size, "a piece was left stranded")
        assertTrue(held.values.all { it <= capCells }, "a realm went over the cap of $capCells cells: $held")
        assertEquals(realmColumns.size, pieceRealm, "the piece did not become a realm of its own")
        assertTrue(inPiece(origins[pieceRealm] % config.width, origins[pieceRealm] / config.width), "the new realm's capital is not on it")
    }

    /**
     * Realm A holds 400 cells of a coast beside realm B, its capital on them, and an island of 800
     * cells across the water. The capital's piece is over a quarter of the island, so the enclave
     * pass keeps it; the island touches no realm by land, so the pass never gave it away either.
     *
     * Before this case the island stayed A's, and A was a realm whose capital stood on a home half
     * the size of its colony: read by its largest piece, A lay overseas and its home was a piece
     * stranded beside B. That is seed 42 at 256 rows, a 1,450-cell home and a 3,089-cell island.
     * An island larger than the piece its realm is kept on, and of a smallest realm's size or more,
     * is now a realm of its own.
     */
    @Test
    fun `an island larger than its realm's home is a realm of its own`() {
        val config = HandMadeWorlds.config()
        fun coast(x: Int, y: Int) = x in 0..39 && y in 10..29
        fun island(x: Int, y: Int) = x in 0..49 && y in 40..55
        val sea = HandMadeWorlds.sea(config, { x, y -> coast(x, y) || island(x, y) }) { x, y ->
            if (coast(x, y) || island(x, y)) 0.1f else -0.1f
        }
        val nationId = IntArray(config.width * config.height) { cell ->
            val x = cell % config.width
            val y = cell / config.width
            when {
                island(x, y) -> 0
                coast(x, y) -> if (x < 20) 0 else 1
                else -> NationResult.UNCLAIMED
            }
        }
        val capitalOfA = HandMadeWorlds.cellAt(config, 10, 20)
        val origins = mutableListOf(capitalOfA, HandMadeWorlds.cellAt(config, 30, 20))
        val habitability = FloatField(config.width, config.height)
        for (cell in habitability.data.indices) if (sea.isLand[cell]) habitability.data[cell] = 0.5f

        runBlocking { NationStage.dissolveEnclaves(config, sea, habitability, nationId, origins) }

        val pieces = RealmPieces(config.width, config.height, sea.isLand, nationId, NationResult.UNCLAIMED)
        val islandRealm = nationId[HandMadeWorlds.cellAt(config, 25, 48)]
        println("ISLAND LARGER THAN HOME the island is realm $islandRealm; capitals $origins; ${pieces.describe()}")
        assertEquals(0, pieces.stranded.size, "a piece was left stranded")
        assertEquals(capitalOfA, origins[0], "realm A's capital moved off its home")
        assertEquals(0, nationId[capitalOfA], "realm A lost its home")
        assertEquals(2, islandRealm, "the island did not become a realm of its own")
        assertTrue(island(origins[islandRealm] % config.width, origins[islandRealm] / config.width), "the island realm's capital is not on it")
    }

    /**
     * Two pieces of realm R, twenty cells each, inside realm H, which holds 760 cells against a cap
     * of 768 and is the only realm either piece touches. Twenty is under the smallest realm, so a
     * piece may take H past the cap by less than that; but only in total. The first piece takes H
     * to 780, twelve over; the second would take it to 800, 32 over, which is past the allowance,
     * so it becomes a realm of its own.
     *
     * The allowance was checked piece by piece against nothing, so H took both and ended 32 cells
     * over a cap whose stated bound was under the smallest realm, 24 cells here.
     */
    @Test
    fun `small pieces cannot add up past the cap's allowance`() {
        val config = HandMadeWorlds.config()
        fun land(x: Int, y: Int) = y in 10..49
        val sea = HandMadeWorlds.sea(config, ::land) { x, y -> if (land(x, y)) 0.1f else -0.1f }
        fun inPiece(x: Int, y: Int) = (x in 3..6 && y in 15..19) || (x in 12..15 && y in 35..39)
        val realmColumns = listOf(0..19, 20..35, 36..49, 50..63)
        val nationId = IntArray(config.width * config.height) { cell ->
            val x = cell % config.width
            val y = cell / config.width
            when {
                !land(x, y) -> NationResult.UNCLAIMED
                inPiece(x, y) -> 1
                else -> realmColumns.indexOfFirst { x in it }
            }
        }
        val origins = realmColumns.map { HandMadeWorlds.cellAt(config, (it.first + it.last) / 2, 45) }.toMutableList()
        val habitability = FloatField(config.width, config.height)
        for (cell in habitability.data.indices) if (sea.isLand[cell]) habitability.data[cell] = 0.5f
        val capCells = config.nations.maxRealmShare * sea.landCellCount
        val smallestRealm = 24
        assertEquals(768f, capCells, "the fixture's cap")

        runBlocking { NationStage.dissolveEnclaves(config, sea, habitability, nationId, origins) }

        val pieces = RealmPieces(config.width, config.height, sea.isLand, nationId, NationResult.UNCLAIMED)
        val held = nationId.filter { it != NationResult.UNCLAIMED }.groupingBy { it }.eachCount()
        println("SMALL PIECES realms hold $held against a cap of $capCells; ${pieces.describe()}")
        assertEquals(0, pieces.stranded.size, "a piece was left stranded")
        val worstOver = held.values.maxOf { it - capCells }
        assertTrue(worstOver < smallestRealm, "a realm stands %.0f cells over the cap, against an allowance of under %d".format(worstOver, smallestRealm))
    }

    /**
     * No realm leaves a piece stranded in its neighbours, and no more realms sit landlocked inside
     * a single neighbour than did before chunk 6's cap. Counted with [RealmPieces] on the standard
     * seeds at 512: origin/main had no stranded piece and three realms landlocked inside one
     * neighbour (one each on seeds 7, 42 and 99). Realms inside one neighbour with a coast are
     * printed and not asserted: a country on a stretch of shore with one land neighbour is
     * Portugal, and on origin/main there were 15 of them over these four seeds.
     */
    @Test
    fun `no piece is stranded and no more realms are landlocked inside one neighbour`() {
        var stranded = 0
        var landlocked = 0
        for (seed in listOf(7L, 42L, 1234L, 99L)) {
            val world = SharedWorlds.world(WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS))
            val pieces = RealmPieces(world.width, world.height, world.sea.isLand, world.nations.nationId, NationResult.UNCLAIMED)
            println("PIECES seed $seed: ${pieces.describe()}")
            stranded += pieces.stranded.size
            landlocked += pieces.enclosedRealms.count { !it.touchesTheSea }
        }
        // Recorded at TH1-2, on whose worlds one piece was stranded at 256 rows; armed again at
        // TH1-2c, whose worlds strand none (docs/DESIGN_LEDGER.md, TH1-2c).
        assertEquals(0, stranded, "pieces stranded in other realms over the four standard seeds")
        // Recorded at L1's review round, once the rift valleys were Earth's width, at four realms
        // landlocked inside one neighbour against three; armed again at K1, whose square weather
        // and scour moved the realms back under it (docs/DESIGN_LEDGER.md, L1 and K1).
        assertTrue(
            landlocked <= ORIGIN_LANDLOCKED_INSIDE_ONE,
            "$landlocked realms landlocked inside one neighbour, against origin/main's $ORIGIN_LANDLOCKED_INSIDE_ONE"
        )
    }

    @Test
    fun `realms differ in size`() {
        val world = SharedWorlds.world(
            WorldGenConfig.forRows(42L, SharedWorlds.COARSE_ROWS)
        )
        val sizes = world.nations.nations.map { it.cellCount }.sortedDescending()
        assertTrue(sizes.size >= 6, "only ${sizes.size} realms")
        // A world of equal slabs looks designed. Largest against median is the plainest way to say
        // "these are not all the same country in different colours".
        val median = sizes[sizes.size / 2].toDouble()
        val spread = sizes.first() / median.coerceAtLeast(1.0)
        println("SIZES $sizes (largest/median %.1f)".format(spread))
        assertTrue(spread >= 3.0, "realm sizes are too uniform: largest/median $spread")
    }

    private companion object {
        /** origin/main's count over seeds 7, 42, 1234 and 99 at 512, taken at chunk 6. */
        const val ORIGIN_LANDLOCKED_INSIDE_ONE = 3
    }
}
