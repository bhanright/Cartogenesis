package com.cartogenesis.cartography

import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ErosionAccelerator
import com.cartogenesis.worldgen.pipeline.ErosionResult
import com.cartogenesis.worldgen.pipeline.ThermalLimits
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * A stored erosion stage has to come back exactly, and has to rebuild exactly the world it came from.
 *
 * This is the guarantee that let a world generated on the graphics card be pinned down at all. A
 * save has carried every stage since the container format, so nothing reaches the seam today — see
 * [TerrainSnapshot], which says so — and it is tested anyway, because the day something does reach
 * it, what it hands back has to be the stage and not an approximation of one.
 */
class TerrainSnapshotTest {

    @Test
    fun `every float survives the round trip`() = runTest(timeout = 10.minutes) {
        // Includes the values most likely to be mangled by a careless encoding.
        val heights = floatArrayOf(
            0f, -0f, 1f, -1f, 0.5f, 1e-8f, -1e-8f, 3.4e38f, -3.4e38f,
            Float.MIN_VALUE, Float.MAX_VALUE, 0.1f, 0.2f, 0.3f, 123.456f, -987.654f
        )
        // The same values in every field, each read back in its own order so a field restored
        // from another field's text would not pass.
        val erosion = ErosionResult(
            height = FloatField(4, 4, heights),
            seaDeliveryMetres = FloatField(4, 4, heights.reversedArray()),
            lakeDeliveryMetres = FloatField(4, 4, FloatArray(16) { heights[(it + 5) % 16] }),
            provisionalOceanShare = 0.72645307f
        )
        // Through the text it would travel as, and back.
        val json = Json.encodeToString(TerrainSnapshot.serializer(), TerrainSnapshot.of(erosion, WorldGenConfig(width = 4, height = 4)))
        val restored = Json.decodeFromString(TerrainSnapshot.serializer(), json).restore()

        // Raw bits, not equality: this must be exact, and it should also carry the sign of a
        // negative zero rather than quietly normalizing it.
        assertBitsEqual("heights", erosion.height.data, restored.height.data)
        assertBitsEqual("sea delivery", erosion.seaDeliveryMetres!!.data, restored.seaDeliveryMetres!!.data)
        assertBitsEqual("lake delivery", erosion.lakeDeliveryMetres!!.data, restored.lakeDeliveryMetres!!.data)
        assertEquals(erosion.provisionalOceanShare.toRawBits(), restored.provisionalOceanShare.toRawBits())
    }

    @Test
    fun `a stage that laid no sediment comes back laying none`() {
        // Deposition off leaves both deliveries null, which the sea stage reads as nothing to lay;
        // a field of zeros in their place is a different world's books, so the null survives.
        val restored = TerrainSnapshot.of(ErosionResult(FloatField(2, 2, FloatArray(4) { it.toFloat() })), WorldGenConfig(width = 2, height = 2)).restore()
        assertNull(restored.seaDeliveryMetres)
        assertNull(restored.lakeDeliveryMetres)
        assertBitsEqual("heights", floatArrayOf(0f, 1f, 2f, 3f), restored.height.data)
    }

    private fun assertBitsEqual(field: String, expected: FloatArray, actual: FloatArray) {
        assertEquals(expected.size, actual.size, "$field changed length")
        for (i in expected.indices) {
            assertEquals(
                expected[i].toRawBits(), actual[i].toRawBits(),
                "$field float $i did not survive: ${expected[i]} became ${actual[i]}"
            )
        }
    }

    @Test
    fun `a stored terrain rebuilds the same world`() = runTest(timeout = 10.minutes) {
        val config = WorldGenConfig.forRows(seed = 234475L, rows = 128)
            .let { it.copy(erosion = it.erosion.copy(acceleration = Acceleration.GPU)) }

        // No accelerator, so this falls back to the CPU — which is exactly the situation of a GPU
        // world being opened on a machine that has none.
        val original = WorldGenerationEngine.generate(config)
        val snapshot = TerrainSnapshot.of(original.erosion, config)

        // Now rebuild from the snapshot rather than by eroding again, counting what the engine
        // still asks of the seam: a replay hands back the stage, it does not sweep.
        val stored = CountingAccelerator(StoredTerrain(snapshot))
        val reopened = WorldGenerationEngine.generate(config, accelerator = stored)

        // What the erosion stage hands the sea stage, bit for bit: the ground, the two deliveries
        // the sediment fill spends, and the provisional sea's share. A delivery that is absent on
        // one side and present on the other is a different world even where the other is zeros.
        val handedOn = ArrayList<String>()
        fun compare(name: String, before: FloatArray?, after: FloatArray?) {
            if ((before == null) != (after == null)) {
                handedOn.add("$name present on one side only")
                return
            }
            if (before == null || after == null) return
            val differing = before.indices.count { before[it].toRawBits() != after[it].toRawBits() }
            if (differing > 0) handedOn.add("$name at $differing of ${before.size} cells")
        }
        compare("erosion.height", original.erosion.height.data, reopened.erosion.height.data)
        compare("erosion.seaDeliveryMetres", original.erosion.seaDeliveryMetres?.data, reopened.erosion.seaDeliveryMetres?.data)
        compare("erosion.lakeDeliveryMetres", original.erosion.lakeDeliveryMetres?.data, reopened.erosion.lakeDeliveryMetres?.data)
        if (original.erosion.provisionalOceanShare.toRawBits() != reopened.erosion.provisionalOceanShare.toRawBits()) {
            handedOn.add(
                "erosion.provisionalOceanShare ${original.erosion.provisionalOceanShare} against " +
                    "${reopened.erosion.provisionalOceanShare}"
            )
        }

        // Every per-cell field a save carries, which is every field the sea stage and the river
        // stage read (the plates, the erosion, the sea, the climate) and every one they write, and
        // then the lists: the rivers, the lakes, the realms.
        val differingSections = differingCellsBySection(original, reopened)
        val firstDifference = WorldComparison.firstDifference(original, reopened)

        // And the drawn map: every style's raster on the fantasy view, every view's raster in the
        // default style, and the vectors laid over them.
        val drawn = ArrayList<String>()
        for (style in MapStyle.entries) {
            val options = RenderOptions(style = style)
            val differing = differingPixels(MapRasterizer.rasterize(original, options), MapRasterizer.rasterize(reopened, options))
            if (differing > 0) drawn.add("$style at $differing pixels")
        }
        for (view in MapView.entries) {
            val options = RenderOptions(view = view)
            val differing = differingPixels(MapRasterizer.rasterize(original, options), MapRasterizer.rasterize(reopened, options))
            if (differing > 0) drawn.add("the $view view at $differing pixels")
        }
        val overlayBefore = MapRasterizer.overlay(original)
        val overlayAfter = MapRasterizer.overlay(reopened)
        if (overlayBefore.riversDrawn != overlayAfter.riversDrawn || segmentsOf(overlayBefore) != segmentsOf(overlayAfter)) {
            drawn.add("the rivers, ${overlayBefore.riversDrawn} drawn against ${overlayAfter.riversDrawn}")
        }
        if (overlayBefore.coastline.map { it.toList() } != overlayAfter.coastline.map { it.toList() }) drawn.add("the coastline")
        if (!overlayBefore.openLakeWater.contentEquals(overlayAfter.openLakeWater)) drawn.add("the open lake water")

        // Everything measured before anything is asserted, so a red names every field that moved
        // and not only the first.
        println("SNAPSHOT handed on $handedOn")
        println("SNAPSHOT sections $differingSections")
        println("SNAPSHOT first difference $firstDifference")
        println("SNAPSHOT drawn $drawn")
        println("SNAPSHOT thermal batches asked of the seam ${stored.calls}")
        assertEquals(emptyList(), handedOn, "the restored erosion stage differs from the fresh one")
        assertEquals(emptyMap(), differingSections, "the restored world differs from the fresh one, cells by field")
        assertNull(firstDifference, "the restored world differs from the fresh one")
        assertEquals(emptyList(), drawn, "the restored world draws differently")
        assertEquals(0, stored.calls, "the replay still asked the seam for ${stored.calls} thermal batches")

        // And the same record handed to another seed's generation is not that world's stage: it
        // declines, and the rounds run on the other seed's own ground.
        val otherSeed = config.copy(seed = config.seed + 1)
        val elsewhere = CountingAccelerator(StoredTerrain(snapshot))
        val other = WorldGenerationEngine.generate(otherSeed, accelerator = elsewhere)
        assertTrue(elsewhere.calls > 0, "another seed's generation ran no thermal batch, so it took the record")
        assertTrue(
            original.erosion.height.data.indices.any {
                original.erosion.height.data[it].toRawBits() != other.erosion.height.data[it].toRawBits()
            },
            "another seed's generation came back with the recorded seed's ground"
        )
    }

    /** Each saved per-cell section on which [actual] differs from [expected], with how many cells. */
    private fun differingCellsBySection(expected: WorldMap, actual: WorldMap): Map<String, Int> {
        val cells = expected.width * expected.height
        val differing = LinkedHashMap<String, Int>()
        for (spec in WorldSections.SECTIONS) {
            val count = when (spec) {
                is FloatSection -> {
                    val before = spec.of(expected)
                    val after = spec.of(actual)
                    before.indices.count { before[it].toRawBits() != after[it].toRawBits() }
                }
                is IntSection -> {
                    val before = spec.of(expected)
                    val after = spec.of(actual)
                    before.indices.count { before[it] != after[it] }
                }
                is ByteSection -> {
                    val before = ByteArray(cells).also { spec.of(expected).copyInto(it, 0, 0, cells) }
                    val after = ByteArray(cells).also { spec.of(actual).copyInto(it, 0, 0, cells) }
                    before.indices.count { before[it] != after[it] }
                }
            }
            if (count > 0) differing[spec.name] = count
        }
        return differing
    }

    private fun differingPixels(before: IntArray, after: IntArray): Int =
        if (before.size != after.size) before.size else before.indices.count { before[it] != after[it] }

    private fun segmentsOf(overlay: MapOverlay): List<List<Int>> = overlay.rivers.map { segment ->
        listOf(segment.fromX, segment.fromY, segment.toX, segment.toY, segment.widthPixels).map { it.toRawBits() }
    }

    /** Hands every call on to [inner], counting the thermal batches it was asked for. */
    private class CountingAccelerator(private val inner: ErosionAccelerator) : ErosionAccelerator by inner {
        var calls = 0

        override suspend fun erode(
            width: Int,
            height: Int,
            heights: FloatArray,
            limits: ThermalLimits,
            passes: Int,
            rate: Float
        ): FloatArray? {
            calls++
            return inner.erode(width, height, heights, limits, passes, rate)
        }
    }

    @Test
    fun `a stored terrain declines a grid it was not taken at`() = runTest(timeout = 10.minutes) {
        // Export re-runs at a larger size, where a snapshot of the working resolution has no
        // business being used. It must decline rather than stretch what it holds.
        val taken = WorldGenConfig(seed = 7L, width = 4, height = 4)
        val snapshot = TerrainSnapshot.of(ErosionResult(FloatField(4, 4)), taken)
        val stored = StoredTerrain(snapshot)

        assertNotNull(stored.recordedStage(taken))
        assertNull(stored.recordedStage(taken.copy(width = 8, height = 8)))
        // And it sweeps nothing on any grid: a record handed back as a thermal batch is the
        // replay that ran the rounds again over finished ground.
        val limits = ThermalLimits(eastWest = 9f, northSouth = 4.5f, diagonal = 10f, cellsDown = 4)
        assertNull(stored.erode(4, 4, FloatArray(16), limits, 1, 0.25f))
        assertNull(stored.erode(8, 8, FloatArray(64), limits, 1, 0.25f))
    }

    @Test
    fun `a stored terrain declines a world it was not taken from`() = runTest(timeout = 10.minutes) {
        // The grid alone does not say which world a record is: another seed, or any setting the
        // stage reads moved, at the same grid is another world, and the rounds must run for it.
        val taken = WorldGenConfig(seed = 7L, width = 4, height = 4)
        val stored = StoredTerrain(TerrainSnapshot.of(ErosionResult(FloatField(4, 4)), taken))

        assertNotNull(stored.recordedStage(taken))
        assertNull(stored.recordedStage(taken.copy(seed = 8L)), "another seed")
        assertNull(stored.recordedStage(taken.copy(erosion = taken.erosion.copy(hydraulicRounds = taken.erosion.hydraulicRounds + 1))), "the rounds")
        assertNull(stored.recordedStage(taken.copy(terrain = taken.terrain.copy(octaves = taken.terrain.octaves - 1))), "the terrain")
        assertNull(stored.recordedStage(taken.copy(tectonics = taken.tectonics.copy(historyLengthMyr = taken.tectonics.historyLengthMyr / 2))), "the history")
        assertNull(stored.recordedStage(taken.copy(sea = taken.sea.copy(lowstandMetres = taken.sea.lowstandMetres + 10f))), "the lowstand")
        assertNull(stored.recordedStage(taken.copy(climate = taken.climate.copy(globalMeanShiftC = taken.climate.globalMeanShiftC + 1f))), "the climate the rounds rain with")
        // The graphics switch says where the sweeps ran, not which world; and a section the stage
        // never reads, the realms', leaves the record standing.
        assertNotNull(stored.recordedStage(taken.copy(erosion = taken.erosion.copy(acceleration = Acceleration.GPU))))
        assertNotNull(stored.recordedStage(taken.copy(nations = taken.nations.copy(nationCount = taken.nations.nationCount + 1))))
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun `a snapshot that disagrees with its own grid is refused`() {
        // Four bytes where sixty-four were due: the old decode handed back a single height for a
        // sixteen-cell grid, and the stage that took it failed somewhere else entirely.
        assertFailsWith<IllegalArgumentException> { heightsOnly(4, 4, Base64.encode(ByteArray(4))).decode() }
        // And one stray byte past the last height, which the old decode dropped without a word.
        assertFailsWith<IllegalArgumentException> { heightsOnly(2, 2, Base64.encode(ByteArray(17))).decode() }
        assertFailsWith<IllegalArgumentException> { heightsOnly(0, 4, "").decode() }
        assertEquals(4, heightsOnly(2, 2, Base64.encode(ByteArray(16))).decode().size)
        // A delivery held to the grid as the heights are.
        val sixteenBytes = Base64.encode(ByteArray(16))
        assertFailsWith<IllegalArgumentException> {
            TerrainSnapshot(2, 2, sixteenBytes, Base64.encode(ByteArray(12)), sixteenBytes, 0, 1L, "").restore()
        }
        assertFailsWith<IllegalArgumentException> {
            TerrainSnapshot(2, 2, sixteenBytes, sixteenBytes, Base64.encode(ByteArray(20)), 0, 1L, "").restore()
        }
    }

    private fun heightsOnly(width: Int, height: Int, data: String) = TerrainSnapshot(width, height, data, null, null, 0, 1L, "")
}
