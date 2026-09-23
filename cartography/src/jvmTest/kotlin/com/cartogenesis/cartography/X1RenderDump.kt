package com.cartogenesis.cartography

import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.awt.Image
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * X1a's Atlas renders: the southern sheet of the reported world, whole and cropped, 59758's
 * southern ice, whole and cropped, and 718106 and the four standard worlds whole.
 *
 * A harness and not a guard, gated on `X1_RENDER` so the per-merge tier never pays for the
 * export-scale worlds. The label it is given — `before` or `after` — is the directory the pictures
 * land in, because the two sides of this comparison are two *builds* of the generator and not two
 * settings of one. Set `X1_RENDER_SCOPE` to `sheets` to draw only the two cropped worlds.
 *
 * The ice on its own is drawn by `X1ThicknessDump` in the generator's own tests, off the stage's
 * thickness array. It is not drawn here as the elevation less a world without glaciation: that
 * difference carries the carving, the ice load's depression and every later stage's deposition as
 * well as the ice, and it drew a trough cut under the sheet as missing ice.
 */
class X1RenderDump {

    /** A world drawn whole, and optionally a window of it, in cells, drawn at [cropScale]. */
    private class Subject(
        val seed: Long,
        val side: Int,
        val crop: IntArray? = null,
        val cropScale: Int = 1
    )

    private companion object {
        /**
         * The reported world's southern sheet, whose east edge ran straight down x = 1228 from
         * about y = 1440 to 1840; and 59758's southern ice, drawn at twice its size. Pinned rather
         * than found by a measure, because the window has to be the same one in both builds or the
         * two pictures are not a comparison.
         */
        val SHEETS = listOf(
            Subject(969495L, 2048, intArrayOf(1060, 1400, 480, 480)),
            Subject(59758L, 2048, intArrayOf(760, 1580, 440, 320), cropScale = 2)
        )

        /** The rest: one more export-scale world and the four standard ones, whole. */
        val WHOLE = listOf(
            Subject(718106L, 2048),
            Subject(7L, 512),
            Subject(42L, 512),
            Subject(1234L, 512),
            Subject(99L, 512)
        )
    }

    private val label: String get() = System.getenv("X1_RENDER") ?: "after"

    private val outputDir: File get() = File("../desktop/build/x1-crops/$label")

    @Test
    fun `dump the two southern sheets, an export world and the four standard ones`() {
        assumeTrue(System.getenv("X1_RENDER") != null)
        outputDir.mkdirs()
        val atlas = RenderOptions(view = MapView.FANTASY, style = MapStyle.ATLAS)
        val subjects =
            if (System.getenv("X1_RENDER_SCOPE") == "sheets") SHEETS else SHEETS + WHOLE
        subjects.forEach { subject ->
            val config = WorldGenConfig(seed = subject.seed, width = 512, height = 512)
                .atResolution(subject.side, subject.side)
            val image = rasterOf(WorldGenerationEngine.generateBlocking(config), atlas)
            val name = "${subject.seed}-${subject.side}-atlas"
            ImageIO.write(image, "png", File(outputDir, "$name-whole.png"))
            subject.crop?.let { (x, y, width, height) ->
                val crop = image.getSubimage(x, y, width, height)
                ImageIO.write(scaled(crop, subject.cropScale), "png", File(outputDir, "$name-crop.png"))
            }
            println("X1 RENDER $label wrote $name")
        }
    }

    private fun rasterOf(world: WorldMap, options: RenderOptions): BufferedImage {
        val pixels = MapRasterizer.rasterize(world, options)
        val image = BufferedImage(world.width, world.height, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, world.width, world.height, pixels, 0, world.width)
        return image
    }

    /** Each cell drawn as a square of [factor] pixels, so a crop can be read cell by cell. */
    private fun scaled(image: BufferedImage, factor: Int): BufferedImage {
        if (factor == 1) return image
        val out = BufferedImage(
            image.width * factor, image.height * factor, BufferedImage.TYPE_INT_RGB
        )
        val graphics = out.createGraphics()
        graphics.drawImage(
            image.getScaledInstance(out.width, out.height, Image.SCALE_REPLICATE), 0, 0, null
        )
        graphics.dispose()
        return out
    }
}
