package com.cartogenesis.cartography

import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * X1a's renders: the southern sheet of the reported world, whole and cropped, in the Atlas view
 * and as the ice on its own, beside two export-scale worlds and the four standard ones.
 *
 * A harness and not a guard, gated on `X1_RENDER` so the per-merge tier never pays for six
 * export-scale worlds. The label it is given — `before` or `after` — is the directory the pictures
 * land in, because the two sides of this comparison are two *builds* of the generator and not two
 * settings of one: what the chunk changes is which frozen ground the sheet's envelope stands over,
 * and the control for it is the tree the chunk branched from.
 *
 * The ice is drawn as the map carries it: the elevation the pipeline leaves, less the same world
 * with `GlaciationConfig.enabled` off, floored at nothing so the carving under the ice — which is
 * negative — drops out. That is the same quantity `I3RenderDump` drew and it is the one the eye
 * sees, rather than the stage's internal thickness array, which no module outside the generator
 * can reach. The two worlds are generated one after the other and only the bare world's elevation
 * is kept, so one whole export-scale world is in the heap at a time.
 */
class X1RenderDump {

    private companion object {
        /** The world the author reported, and the grid he reported it at. */
        const val REPORTED_SEED = 969495L
        const val REPORTED_SIDE = 2048

        /**
         * The crop, in cells: the southern sheet of the reported world, whose east edge runs
         * straight down x = 1228 from about y = 1440 to 1840 and whose south edge lies near
         * y = 1850. Pinned rather than found by a measure, because the window has to be the same
         * one in both builds or the two pictures are not a comparison.
         */
        const val CROP_X = 1060
        const val CROP_Y = 1400
        const val CROP_SIDE = 480

        /** The export-scale worlds drawn whole, and the per-merge ones. */
        val WHOLE_AT_EXPORT = listOf(718106L, 59758L)
        val WHOLE_AT_MERGE = listOf(7L, 42L, 1234L, 99L)
    }

    private val label: String get() = System.getenv("X1_RENDER") ?: "after"

    private val outputDir: File get() = File("../desktop/build/x1-crops/$label")

    @Test
    fun `dump the southern sheet, two export worlds and the four standard ones`() {
        assumeTrue(System.getenv("X1_RENDER") != null)
        outputDir.mkdirs()
        val atlas = RenderOptions(view = MapView.FANTASY, style = MapStyle.ATLAS)

        val reported = WorldGenConfig(
            seed = REPORTED_SEED, width = 512, height = 512
        ).atResolution(REPORTED_SIDE, REPORTED_SIDE)
        // The bare world first, and nothing of it kept but the ground: the ice is the difference
        // between the two elevation fields and the rest of a 2048 world is four million cells of
        // climate, rivers and realms that this harness never looks at.
        val bareGround = WorldGenerationEngine.generateBlocking(
            reported.copy(glaciation = reported.glaciation.copy(enabled = false))
        ).relativeElevation.data.copyOf()
        val world = WorldGenerationEngine.generateBlocking(reported)
        val ice = FloatArray(bareGround.size) {
            (world.relativeElevation.data[it] - bareGround[it]).coerceAtLeast(0f)
        }
        report(world, ice)
        write(rasterOf(world, atlas), "$REPORTED_SEED-$REPORTED_SIDE-atlas", cropped = true)
        write(greyscale(world, ice), "$REPORTED_SEED-$REPORTED_SIDE-ice", cropped = true)

        WHOLE_AT_EXPORT.forEach { seed ->
            val config = WorldGenConfig(seed = seed, width = 512, height = 512)
                .atResolution(REPORTED_SIDE, REPORTED_SIDE)
            write(
                rasterOf(WorldGenerationEngine.generateBlocking(config), atlas),
                "$seed-$REPORTED_SIDE-atlas", cropped = false
            )
        }
        WHOLE_AT_MERGE.forEach { seed ->
            val config = WorldGenConfig(seed = seed, width = 512, height = 512)
            write(
                rasterOf(WorldGenerationEngine.generateBlocking(config), atlas),
                "$seed-512-atlas", cropped = false
            )
        }
    }

    /** What the ice comes to on the reported world, so the pictures have figures beside them. */
    private fun report(world: WorldMap, ice: FloatArray) {
        var cells = 0
        var thickest = 0f
        for (cell in ice.indices) {
            if (ice[cell] <= 0f) continue
            cells++
            if (ice[cell] > thickest) thickest = ice[cell]
        }
        println(
            ("X1 RENDER $label: %d cells carry ice on the map, %.4f%% of land, thickest %.0f m")
                .format(
                    cells, 100f * cells / world.sea.landCellCount,
                    thickest * world.config.scale.highestLandMetres
                )
        )
    }

    private fun rasterOf(world: WorldMap, options: RenderOptions): BufferedImage {
        val pixels = MapRasterizer.rasterize(world, options)
        val image = BufferedImage(world.width, world.height, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, world.width, world.height, pixels, 0, world.width)
        return image
    }

    /** The ice on its own: black where there is none, white at the thickest on the map. */
    private fun greyscale(world: WorldMap, ice: FloatArray): BufferedImage {
        val image = BufferedImage(world.width, world.height, BufferedImage.TYPE_INT_RGB)
        var thickest = 0f
        for (value in ice) if (value > thickest) thickest = value
        if (thickest <= 0f) thickest = 1f
        for (cell in ice.indices) {
            val tone = (255f * (ice[cell] / thickest)).toInt().coerceIn(0, 255)
            image.setRGB(
                cell % world.width, cell / world.width, (tone shl 16) or (tone shl 8) or tone
            )
        }
        return image
    }

    private fun write(image: BufferedImage, name: String, cropped: Boolean) {
        ImageIO.write(image, "png", File(outputDir, "$name-whole.png"))
        if (cropped) {
            val crop = image.getSubimage(CROP_X, CROP_Y, CROP_SIDE, CROP_SIDE)
            ImageIO.write(crop, "png", File(outputDir, "$name-sheet.png"))
        }
        println("X1 RENDER $label wrote $name")
    }
}
