package com.cartogenesis.cartography

import com.cartogenesis.worldgen.ReachableState
import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.util.IdentityHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest

/**
 * Whether a save carries the whole world, judged by the world rather than by the writer.
 *
 * `WorldCodecTest`'s round trip compares the arrays [WorldSections.SECTIONS] names and the lists it
 * names by hand, so a field that a stage result gains and the writer is never told about, which the
 * reader then fills from a default or rebuilds from the settings, is compared by neither. This walks
 * every field reachable from the world by reflection, as [ReachableState] does for
 * `WorldFingerprintTest`, and holds the opened world to the saved one in every field, so a field is
 * held to the round trip the day it is added to a result.
 *
 * By value rather than by [ReachableState]'s digests, which also record which containers are the
 * same object: a generated world shares Kotlin's one empty list wherever a list is empty, and a
 * decoded one holds a list of its own at each, which is the same world.
 *
 * On the JVM, because the walk is reflection.
 */
class SaveCarriesEveryFieldTest {

    @Test
    fun `an opened save matches the saved world in every field the world holds`() = runTest(timeout = 10.minutes) {
        val world = GeneratedWorlds.at128Rows()
        roundTrip(world)
    }

    @Test
    fun `erosion edited after opening replays only the available history`() = runTest(timeout = 10.minutes) {
        val base = WorldGenConfig.forRows(seed = 99L, rows = 128)
        val config = base.copy(tectonics = base.tectonics.copy(historyLengthMyr = 20.0, exposureWindowMyr = 40.0))
        val restored = roundTrip(WorldGenerationEngine.generate(config))
        assertEquals(20.0, restored.plates.exposureWindowMyr)
        assertEquals(40.0, restored.config.tectonics.exposureWindowMyr)

        val edited = config.copy(erosion = config.erosion.copy(climateFeed = false))
        val reused = WorldGenerationEngine.generate(edited, previous = restored)
        assertSame(restored.plates, reused.plates)
        assertNotSame(restored.erosion, reused.erosion)
        val fresh = WorldGenerationEngine.generate(edited)
        assertNull(firstDifference(fresh, reused, "world", IdentityHashMap()))
    }

    @Test
    fun `a negative exposure window opens with no history to replay`() = runTest {
        val base = WorldGenConfig.forRows(seed = 99L, rows = 64)
        val config = base.copy(tectonics = base.tectonics.copy(exposureWindowMyr = -1.0))
        val restored = reopen(SyntheticWorlds.of(config))
        assertEquals(0.0, restored.plates.exposureWindowMyr)
    }

    private suspend fun reopen(world: WorldMap): WorldMap {
        // The document carries the world's own labels, so the labels are held to the round trip as
        // well rather than replaced by whatever a document happened to hold.
        val document = WorldDocument(
            id = "every-field",
            title = "Every Field",
            config = world.config,
            labels = world.labels,
            savedAt = 1L
        )
        return WorldCodec.decode(WorldCodec.encode(document, world)).world
    }

    private suspend fun roundTrip(world: WorldMap): WorldMap {
        val restored = reopen(world)
        val difference = firstDifference(world, restored, "world", IdentityHashMap())
        assertNull(
            difference,
            "the opened save differs from the saved world at $difference: a field the writer does not carry, or carries wrongly"
        )
        return restored
    }

    /** The path of the first field at which [saved] and [opened] differ, or null where they agree throughout. */
    private fun firstDifference(saved: Any?, opened: Any?, path: String, compared: IdentityHashMap<Any, Any>): String? {
        if (saved == null || opened == null) return if (saved == null && opened == null) null else path
        if (ReachableState.isValue(saved)) return if (sameValue(saved, opened)) null else path
        if (compared[saved] === opened) return null
        compared[saved] = opened
        return when (saved) {
            is FloatArray -> if (opened is FloatArray && saved.size == opened.size &&
                saved.indices.all { saved[it].toRawBits() == opened[it].toRawBits() }
            ) null else path
            is DoubleArray -> if (opened is DoubleArray && saved.size == opened.size &&
                saved.indices.all { saved[it].toRawBits() == opened[it].toRawBits() }
            ) null else path
            is IntArray -> if (opened is IntArray && saved.contentEquals(opened)) null else path
            is LongArray -> if (opened is LongArray && saved.contentEquals(opened)) null else path
            is ShortArray -> if (opened is ShortArray && saved.contentEquals(opened)) null else path
            is ByteArray -> if (opened is ByteArray && saved.contentEquals(opened)) null else path
            is CharArray -> if (opened is CharArray && saved.contentEquals(opened)) null else path
            is BooleanArray -> if (opened is BooleanArray && saved.contentEquals(opened)) null else path
            is Array<*> -> if (opened !is Array<*> || opened.size != saved.size) path else
                saved.indices.firstNotNullOfOrNull { firstDifference(saved[it], opened[it], "$path[$it]", compared) }
            is Set<*> -> if (opened is Set<*> && saved == opened) null else path
            is List<*> -> if (opened !is List<*> || opened.size != saved.size) path else
                saved.indices.firstNotNullOfOrNull { firstDifference(saved[it], opened[it], "$path[$it]", compared) }
            is Map<*, *> -> if (opened !is Map<*, *> || opened.keys != saved.keys) path else
                saved.keys.firstNotNullOfOrNull { firstDifference(saved[it], opened[it], "$path[$it]", compared) }
            is Lazy<*> -> if (opened !is Lazy<*>) path else firstDifference(saved.value, opened.value, "$path.value", compared)
            else -> if (opened.javaClass != saved.javaClass) path else {
                ReachableState.requireReadable(saved.javaClass, path)
                ReachableState.instanceFieldsOf(saved.javaClass).firstNotNullOfOrNull { field ->
                    firstDifference(field.get(saved), field.get(opened), "$path.${field.name}", compared)
                }
            }
        }
    }

    /** Floats by their raw bits, as the save writes them; every other value by equality. */
    private fun sameValue(saved: Any, opened: Any): Boolean = when (saved) {
        is Float -> opened is Float && saved.toRawBits() == opened.toRawBits()
        is Double -> opened is Double && saved.toRawBits() == opened.toRawBits()
        else -> saved == opened
    }
}
