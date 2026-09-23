package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.Test

/**
 * X1a's ice as the stage computes it: the sheet's thickness array drawn as grey, with the lakes the
 * river stage decided laid over it, on the reported world and on 59758, both at 2048.
 *
 * A harness and not a guard, in the audit tier by name. It draws the stage's own ice arrays,
 * [GlacialMass.iceThicknessMetres] and [GlacialMass.iceOverCarvingMetres] summed, which is all the
 * ice between the surface and the carved bed, and nothing derived from the elevation. The elevation a world ends with less the same world without
 * glaciation is *not* the thickness: it also carries every metre the stage carved, the ice load's
 * depression and whatever the later stages deposited, and a grey drawn from it shows the carving
 * as missing ice. The thickness is only reachable inside this module, which is why the picture is
 * drawn here rather than beside the Atlas renders in `X1RenderDump`.
 *
 * Grey is the thickness, white at the thickest ice on the crop's world; a lake cell with no ice
 * under it is blue, and one standing on a cell that carries sheet ice is red, which is the case
 * `LakesOffTheIceTest` asserts never happens. Set `X1_RENDER` to `before` or `after` for the
 * directory the pictures land in. One world is held at a time: each is reduced to the arrays the
 * picture reads before the next is generated.
 */
class X1ThicknessDump {

    /** A world and the window of it worth looking at, in cells. */
    private class Subject(
        val seed: Long,
        val cropX: Int,
        val cropY: Int,
        val cropWidth: Int,
        val cropHeight: Int
    )

    private companion object {
        const val SIDE = 2048

        /**
         * The reported world's southern sheet, the same window `X1RenderDump` crops; and 59758's
         * southern ice, the window the 59758 comparison was taken over.
         */
        val SUBJECTS = listOf(
            Subject(969495L, 1060, 1400, 480, 480),
            Subject(59758L, 760, 1580, 440, 320)
        )

        const val LAKE_ON_BARE_GROUND = 0x3A7FC0
        const val LAKE_ON_ICE = 0xE03030
    }

    private val label: String get() = System.getenv("X1_RENDER") ?: "after"

    private val outputDir: File get() = File("../desktop/build/x1-crops/$label")

    @Test
    fun `draw the sheet's thickness on the reported world and on 59758`() {
        outputDir.mkdirs()
        SUBJECTS.forEach { draw(it) }
    }

    private fun draw(subject: Subject) {
        val config = WorldGenConfig(seed = subject.seed, width = 512, height = 512)
            .atResolution(SIDE, SIDE)
        val lakeId: IntArray
        val landCells: Int
        val tally: GlacialMass
        run {
            val world = WorldGenerationEngine.generateBlocking(config)
            lakeId = world.rivers.lakes.lakeId.copyOf()
            val bed = SeaLevelStage.apply(world.erosion.height, config)
            landCells = bed.landCellCount
            val balance = ClimateStage.provisionalSnowBalance(
                config, bed, OceanStage.withoutCurrents(config, bed)
            )
            var mass: GlacialMass? = null
            runBlocking { GlaciationStage.apply(config, bed, balance, null) { mass = it } }
            tally = mass!!
        }
        // All the ice standing on the carved bed: the envelope and what fills the cut under it.
        val thickness = FloatArray(tally.iceThicknessMetres.size) {
            tally.iceThicknessMetres[it] + tally.iceOverCarvingMetres[it]
        }
        var carrying = 0
        var thickest = 0f
        var total = 0.0
        var lakeCellsOnIce = 0
        for (cell in thickness.indices) {
            if (thickness[cell] <= 0f) continue
            carrying++
            total += thickness[cell]
            if (thickness[cell] > thickest) thickest = thickness[cell]
            if (lakeId[cell] >= 0) lakeCellsOnIce++
        }
        println(
            ("X1 THICKNESS $label seed %d at %d: %d cells carry sheet ice, %.2f%% of land," +
                " thickest %.0f m, mean %.0f m; %d lake cells stand on sheet ice")
                .format(
                    subject.seed, SIDE, carrying, 100.0 * carrying / landCells, thickest,
                    if (carrying == 0) 0.0 else total / carrying, lakeCellsOnIce
                )
        )

        val image = BufferedImage(config.width, config.height, BufferedImage.TYPE_INT_RGB)
        val scale = if (thickest > 0f) thickest else 1f
        for (cell in thickness.indices) {
            val colour = when {
                lakeId[cell] >= 0 && thickness[cell] > 0f -> LAKE_ON_ICE
                lakeId[cell] >= 0 -> LAKE_ON_BARE_GROUND
                else -> {
                    val tone = (255f * thickness[cell] / scale).toInt().coerceIn(0, 255)
                    (tone shl 16) or (tone shl 8) or tone
                }
            }
            image.setRGB(cell % config.width, cell / config.width, colour)
        }
        val name = "${subject.seed}-$SIDE-thickness"
        ImageIO.write(image, "png", File(outputDir, "$name-whole.png"))
        ImageIO.write(
            image.getSubimage(subject.cropX, subject.cropY, subject.cropWidth, subject.cropHeight),
            "png", File(outputDir, "$name-crop.png")
        )
        println("X1 THICKNESS $label wrote $name")
    }
}
