package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.naming.NameForge
import com.cartogenesis.worldgen.naming.NameKind
import com.cartogenesis.worldgen.pipeline.CultureStage
import com.cartogenesis.worldgen.pipeline.LandmarkKind
import com.cartogenesis.worldgen.pipeline.LandmarkStage
import com.cartogenesis.worldgen.pipeline.NationStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * No world names two realms, two capitals, two peoples or two landmarks' places alike, and a name
 * that collides with nothing is the one its seed always gave it.
 *
 * Over [SEEDS] worlds at the default counts, read off the naming functions alone: a name is a
 * function of the world's seed and the thing's place in its list, so no world need be generated.
 * Before names were checked against each other a landmark place-word repeated in 544 of these
 * 2,000 worlds, a capital in 5, a realm name and a people's in 1 each.
 */
class NameRepeatTest {

    @Test
    fun `no two realms or capitals share a name`() {
        val repeats = ArrayList<String>()
        for (seed in SEEDS) {
            val taken = HashSet<String>()
            val names = (0 until REALMS).flatMap { id ->
                NationStage.realmAndCapitalName(NationStage.cultureSeedOf(seed, id), taken).toList()
            }
            if (names.toSet().size < names.size) repeats += "seed $seed: $names"
            // Only the later of two colliding names is drawn again.
            val assigned = HashSet<String>()
            (0 until REALMS).forEach { id ->
                val cultureSeed = NationStage.cultureSeedOf(seed, id)
                val first = listOf(
                    NameForge.name(cultureSeed, NameKind.REALM, 0L),
                    NameForge.name(cultureSeed, NameKind.SETTLEMENT, 1L)
                )
                first.forEachIndexed { which, drawn ->
                    val given = names[id * 2 + which]
                    if (drawn !in assigned) assertEquals(drawn, given, "seed $seed realm $id renamed without a collision")
                    assigned += given
                }
            }
        }
        assertTrue(repeats.isEmpty(), "${repeats.size} worlds repeat a realm or capital name:\n" + repeats.take(5).joinToString("\n"))
    }

    @Test
    fun `no two peoples share a name`() {
        val repeats = ArrayList<String>()
        for (seed in SEEDS) {
            val taken = HashSet<String>()
            val names = (0 until PEOPLES).map { id -> CultureStage.peopleName(CultureStage.nameSeedOf(seed, id), taken) }
            if (names.toSet().size < names.size) repeats += "seed $seed: $names"
        }
        assertTrue(repeats.isEmpty(), "${repeats.size} worlds repeat a people's name:\n" + repeats.take(5).joinToString("\n"))
    }

    @Test
    fun `no two landmarks share a place-word`() {
        val kinds = LandmarkKind.entries
        val repeats = ArrayList<String>()
        for (seed in SEEDS) {
            val taken = HashSet<String>()
            val names = (0 until LANDMARKS).map { index ->
                val kind = kinds[index % kinds.size]
                LandmarkStage.nameFor(seed, kind, kind.label, index, taken)
            }
            val placeWords = names.map { placeWordOf(it) }
            if (placeWords.toSet().size < placeWords.size) repeats += "seed $seed: $names"
        }
        assertTrue(repeats.isEmpty(), "${repeats.size} worlds repeat a landmark's place-word:\n" + repeats.take(5).joinToString("\n"))
    }

    /**
     * The place-word of a landmark's name, read off the name as a reader would: what follows the
     * last "of", or else the first word ("Zuk Iron Workings", "Zuk Vale").
     */
    private fun placeWordOf(name: String): String =
        if (name.contains(" of ")) name.substringAfterLast(" of ") else name.substringBefore(' ')

    private companion object {
        val SEEDS = 0L until 2000L

        /**
         * The default counts of peoples and landmarks, and 16 realms rather than the 12 a default
         * world seeds, since the cap's splits and the schisms add realms after the seeding.
         */
        const val REALMS = 16
        const val PEOPLES = 8
        const val LANDMARKS = 28
    }
}
