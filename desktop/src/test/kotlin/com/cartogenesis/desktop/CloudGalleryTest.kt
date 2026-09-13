package com.cartogenesis.desktop

import com.cartogenesis.cartography.MapRasterizer
import com.cartogenesis.cartography.MapStyle
import com.cartogenesis.cartography.MapView
import com.cartogenesis.cartography.RasterRecipe
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.ui.MapImage
import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.math.BoxBlur
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.CloudCover
import java.io.File
import kotlin.math.abs
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect

/**
 * The author's world at 2048 with the weather on, in three styles and three seasons, with three
 * details of each, written out to be looked at.
 *
 * A cloud field is a claim about appearance before it is a claim about climatology, and the only
 * instrument that settles the first is a person. `CloudCoverTest` holds the zonal profile to ISCCP
 * and `CloudDrawingTest` holds the drawing to being masses rather than a wash; this writes the
 * pictures those numbers are supposed to describe, at the render's own pixels so nothing is
 * resampled between the raster and the eye.
 *
 * The details are chosen by the world rather than by hand — the window holding the most
 * convergence, the most desert and the most storm track — so the same country comes out before
 * and after a change to the drawing.
 *
 * In the audit tier: a 2048 world is most of a minute of generation before a pixel is drawn.
 */
class CloudGalleryTest {

    @Test
    fun `the author's world at 2048, three styles and three seasons, with the clouds on`() {
        val dir = File("build/f25-crops").apply { mkdirs() }
        val world = WorldGenerationEngine.generateBlocking(WORLD)
        val windows = DETAILS.associate { it.name to densestWindow(world, it) }
        println("F25 718106 windows: $windows")
        println("F25 718106 ${coverSummary(world)}")

        SEASONS.forEach { (season, view) ->
            STYLES.forEach { style ->
                val options = RenderOptions(view = view, style = style, showClouds = true)
                val bitmap = MapImage.toBitmap(world, options)
                val whole = Image.makeFromBitmap(bitmap)
                val label = "718106-${style.name.lowercase()}-$season"
                write(File(dir, "$label-2048.png"), whole)
                DETAILS.forEach { detail ->
                    val corner = windows.getValue(detail.name)
                    write(
                        File(dir, "$label-${detail.name}.png"),
                        crop(whole, corner.first, corner.second)
                    )
                }
                whole.close()
                bitmap.close()
            }
        }

        // And the same sheet with the weather off, so the pair can be held side by side.
        val plain = MapImage.toBitmap(world, RenderOptions(style = MapStyle.ATLAS))
        val plainImage = Image.makeFromBitmap(plain)
        write(File(dir, "718106-atlas-clear-2048.png"), plainImage)
        DETAILS.forEach { detail ->
            val corner = windows.getValue(detail.name)
            write(
                File(dir, "718106-atlas-clear-${detail.name}.png"),
                crop(plainImage, corner.first, corner.second)
            )
        }
        plainImage.close()
        plain.close()

        val written = dir.listFiles()?.count { it.name.endsWith(".png") } ?: 0
        assertTrue(written >= 40, "only $written pictures were written to ${dir.absolutePath}")
        println("F25 wrote $written pictures to ${dir.absolutePath}")
    }

    /**
     * What the sky costs: the field at 2048, and the raster with the toggle on, on both paths.
     *
     * The field is timed on the same 2048 world the pictures are drawn from, by calling
     * [CloudCover.field] with the inputs the climate stage hands it — the stage runs it twice, once
     * a season, so the figure below is halved of what a generation pays. The extra the march itself
     * carries is one write a cell a season and one more box blur a season, which is timed beside it.
     */
    @Test
    fun `what the sky costs at 2048`() {
        val world = WorldGenerationEngine.generateBlocking(WORLD)
        val cells = world.width * world.height
        val bands = FloatArray(world.height) { 1f + it.toFloat() / world.height }
        val moisture = FloatField(world.width, world.height)
        for (i in 0 until cells) moisture.data[i] = world.climate.precipitation.data[i]

        // Warm the JIT, then the measurement.
        repeat(2) {
            CloudCover.field(
                world.sea.isLand, moisture, world.climate.temperature,
                world.climate.precipitationMm, world.ocean.anomaly, bands
            )
        }
        val fieldMs = measureTimeMillis {
            CloudCover.field(
                world.sea.isLand, moisture, world.climate.temperature,
                world.climate.precipitationMm, world.ocean.anomaly, bands
            )
        }
        val blurMs = measureTimeMillis {
            BoxBlur.apply(moisture, radius = (world.width / 128).coerceAtLeast(1), passes = 2)
        }
        println("F25 cost: cloud field $fieldMs ms a season at 2048, the march's extra blur $blurMs ms")

        val clear = RenderOptions(style = MapStyle.ATLAS)
        val overcast = clear.copy(showClouds = true)
        MapRasterizer.rasterize(world, clear)
        MapRasterizer.rasterize(world, overcast)
        val cpuClearMs = measureTimeMillis { MapRasterizer.rasterize(world, clear) }
        val cpuCloudMs = measureTimeMillis { MapRasterizer.rasterize(world, overcast) }
        println("F25 cost: CPU raster 2048 ${cpuClearMs}ms clear, ${cpuCloudMs}ms with the sky")

        val found = GpuRaster.createOrNull()
        val gpu = found.accelerator
        if (gpu == null) {
            println("F25 cost: GPU unavailable here: ${found.unavailableBecause}")
            return
        }
        val clearRecipe = RasterRecipe.of(world, clear)!!
        val cloudRecipe = RasterRecipe.of(world, overcast)!!
        runBlocking {
            gpu.rasterize(clearRecipe)
            gpu.rasterize(cloudRecipe)
        }
        val gpuClearMs = measureTimeMillis { runBlocking { gpu.rasterize(clearRecipe) } }
        val gpuCloudMs = measureTimeMillis { runBlocking { gpu.rasterize(cloudRecipe) } }
        println("F25 cost: GPU raster 2048 ${gpuClearMs}ms clear, ${gpuCloudMs}ms with the sky")
    }

    /** What the field actually says on this world, so the pictures can be read against numbers. */
    private fun coverSummary(world: WorldMap): String {
        var desert = 0.0
        var desertCells = 0
        var tropicalSea = 0.0
        var tropicalSeaCells = 0
        for (i in 0 until world.width * world.height) {
            val cover = world.climate.cloudFraction.data[i].toDouble()
            val latitude = abs(ClimateStage.latitudeOf(i / world.width, world.height))
            if (world.sea.isLand[i] && world.climate.biome[i] == Biome.DESERT) {
                desert += cover
                desertCells++
            }
            if (!world.sea.isLand[i] && latitude < CONVERGENCE_DEGREES) {
                tropicalSea += cover
                tropicalSeaCells++
            }
        }
        return "mean cover: desert %.3f over %d cells, equatorial sea %.3f over %d".format(
            desert / desertCells.coerceAtLeast(1), desertCells,
            tropicalSea / tropicalSeaCells.coerceAtLeast(1), tropicalSeaCells
        )
    }

    private fun write(file: File, image: Image) {
        file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    /** The detail at [left], [top], at the render's own pixels — no scaling anywhere. */
    private fun crop(whole: Image, left: Int, top: Int): Image {
        val bitmap = Bitmap().apply {
            allocPixels(ImageInfo.makeS32(DETAIL_WIDTH, DETAIL_HEIGHT, ColorAlphaType.PREMUL))
        }
        Canvas(bitmap).drawImageRect(
            whole,
            Rect.makeXYWH(
                left.toFloat(), top.toFloat(), DETAIL_WIDTH.toFloat(), DETAIL_HEIGHT.toFloat()
            ),
            Rect.makeWH(DETAIL_WIDTH.toFloat(), DETAIL_HEIGHT.toFloat())
        )
        val image = Image.makeFromBitmap(bitmap)
        bitmap.close()
        return image
    }

    /** Where a detail-sized window holds the most of what [detail] is looking for. */
    private fun densestWindow(world: WorldMap, detail: Detail): Pair<Int, Int> {
        var best = Pair(0, 0)
        var bestCount = -1
        var top = 0
        while (top + DETAIL_HEIGHT <= world.height) {
            var left = 0
            while (left + DETAIL_WIDTH <= world.width) {
                var count = 0
                var y = top
                while (y < top + DETAIL_HEIGHT) {
                    var x = left
                    while (x < left + DETAIL_WIDTH) {
                        if (detail.wanted(world, y * world.width + x)) count++
                        x += 4
                    }
                    y += 4
                }
                if (count > bestCount) {
                    bestCount = count
                    best = Pair(left, top)
                }
                left += SEARCH_STEP
            }
            top += SEARCH_STEP
        }
        return best
    }

    private class Detail(val name: String, val wanted: (WorldMap, Int) -> Boolean)

    private companion object {

        /** About 800 by 600, which is a detail a person can take in at once. */
        const val DETAIL_WIDTH = 800
        const val DETAIL_HEIGHT = 600

        /** How far the window slides between tries. */
        const val SEARCH_STEP = 100

        /** Within this of the equator is the convergence zone's own band. */
        const val CONVERGENCE_DEGREES = 10f

        /** And these two bracket the storm track, whose maximum is at 60. */
        const val STORM_TRACK_FROM = 45f
        const val STORM_TRACK_TO = 70f

        /**
         * Three of the twelve: the modern atlas, the aged chart, and the satellite view.
         *
         * Natural is here because it is the style the weather matters most to — a picture of a
         * planet from orbit with an empty sky is a picture of nothing that exists — and Vellum
         * because it is the hardest case, a pale cloud over a sea already the colour of paper.
         */
        val STYLES = listOf(MapStyle.ATLAS, MapStyle.NATURAL, MapStyle.VELLUM)

        /**
         * The two seasons, as the views that show them, and the year on the map a reader will
         * actually have up.
         *
         * The rainfall view for the seasons, so the sky and the rain under it are on the same sheet:
         * the whole claim of the field is that it is cloudy where it rains. The fantasy view for the
         * year, because that is the map the mark will usually be switched on over and the one whose
         * readability underneath is the thing to judge.
         */
        val SEASONS = listOf(
            "summer" to MapView.SUMMER_RAINFALL,
            "winter" to MapView.WINTER_RAINFALL,
            "annual" to MapView.FANTASY
        )

        val DETAILS = listOf(
            Detail("itcz") { world, cell ->
                !world.sea.isLand[cell] &&
                    abs(ClimateStage.latitudeOf(cell / world.width, world.height)) <
                    CONVERGENCE_DEGREES
            },
            Detail("desert") { world, cell -> world.climate.biome[cell] == Biome.DESERT },
            Detail("stormtrack") { world, cell ->
                val latitude = abs(ClimateStage.latitudeOf(cell / world.width, world.height))
                latitude in STORM_TRACK_FROM..STORM_TRACK_TO
            }
        )

        /**
         * The author's own world, at the size he exports at: 62% ocean, fourteen plates, twelve
         * realms, which is the same configuration `ClimateReliefGalleryTest` renders.
         */
        val WORLD: WorldGenConfig =
            WorldGenConfig(seed = 718106L, width = 512, height = 512, seaLevel = 0.62f)
                .let { base ->
                    base.copy(
                        tectonics = base.tectonics.copy(plateCount = 14),
                        nations = base.nations.copy(nationCount = 12)
                    )
                }
                .atResolution(2048, 2048)
    }
}
