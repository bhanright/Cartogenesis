package com.cartogenesis.desktop

import com.cartogenesis.cartography.MapRasterizer
import com.cartogenesis.cartography.MapView
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.ui.MapImage
import com.cartogenesis.worldgen.SharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The wind and current layers, rendered and measured.
 *
 * Rendering them is the only way to tell whether the arrow density reads as a flow field or as
 * noise, so this writes the PNGs out. The assertions cover the parts that can be checked without
 * looking: that arrows exist, that they sit on water for currents, and that the wind arrows
 * actually reverse across the circulation belts rather than all pointing one way.
 */
@ExtendWith(SharedWorldsCheck::class)
class FlowLayerTest {

    private val outputDir = File("build/maps")

    @Test
    fun `flow layers render and point the right ways`() {
        outputDir.mkdirs()
        val world = SharedWorlds.world(WorldGenConfig.forRows(seed = 42L, rows = 512))

        val currents = MapRasterizer.overlay(world, RenderOptions(view = MapView.CURRENTS))
        val winds = MapRasterizer.overlay(world, RenderOptions(view = MapView.WIND))

        assertTrue(currents.flow.size > 100, "too few current arrows: ${currents.flow.size}")
        assertTrue(winds.flow.size > 100, "too few wind arrows: ${winds.flow.size}")

        // Currents are sampled on water only, so every arrow must land on a sea cell.
        val onLand = currents.flow.count { arrow ->
            val i = arrow.y.toInt() * world.width + arrow.x.toInt()
            world.sea.isLand[i]
        }
        assertTrue(onLand == 0, "$onLand current arrows drawn over land")

        // Wind is easterly in the tropics and westerly in mid-latitudes; if the belts were not
        // being read, every arrow would share a sign.
        val eastward = winds.flow.count { it.directionX > 0 }
        assertTrue(
            eastward > winds.flow.size / 10 && eastward < winds.flow.size * 9 / 10,
            "wind arrows do not reverse across belts: $eastward of ${winds.flow.size} eastward"
        )

        // Under the westerlies, 40 to 50 degrees in either hemisphere, the currents run east as the
        // wind does: the wind-driven flow between the subtropical and subpolar gyres. Before the
        // ocean's circulation was rebuilt every gyre turned against its wind and these arrows
        // pointed west.
        for (hemisphere in listOf(1f, -1f)) {
            val westerlies = currents.flow.filter { arrow ->
                val latitude = ClimateStage.latitudeOf(arrow.y.toInt(), world.height) * hemisphere
                latitude in 40f..50f
            }
            val windArrows = winds.flow.filter { arrow ->
                val latitude = ClimateStage.latitudeOf(arrow.y.toInt(), world.height) * hemisphere
                latitude in 40f..50f
            }
            val currentEast = westerlies.sumOf { it.directionX.toDouble() } / westerlies.size
            val windEast = windArrows.sumOf { it.directionX.toDouble() } / windArrows.size
            println("FLOW 40-50 ${if (hemisphere > 0) "north" else "south"}: current arrows' mean eastward component %.3f, wind's %.3f over %d and %d arrows"
                .format(currentEast, windEast, westerlies.size, windArrows.size))
            assertTrue(windEast > 0.0 && currentEast > 0.0,
                "under the westerlies the currents point ${"%.3f".format(currentEast)} east where the wind points ${"%.3f".format(windEast)}")
        }

        // The march's slant is clamped to one row a column, which on square cells is the grid's
        // diagonal; arrows drawn from it stand exactly there wherever the clamp binds. A bearing
        // spread over the circle falls within DIAGONAL_TOLERANCE of one of the four diagonals
        // with a chance of 4 * 2 * tolerance / 2 pi, under a tenth of a percent, so a share ten
        // times that is already the clamp and not the wind.
        val onTheDiagonal = winds.flow.count {
            abs(abs(atan2(it.directionY, it.directionX)) - EIGHTH_TURN) < DIAGONAL_TOLERANCE ||
                abs(abs(atan2(it.directionY, it.directionX)) - 3 * EIGHTH_TURN) < DIAGONAL_TOLERANCE
        }
        println("FLOW winds: $onTheDiagonal of ${winds.flow.size} arrows on the grid's diagonal")
        assertTrue(
            onTheDiagonal <= winds.flow.size * MOST_DIAGONAL_SHARE,
            "$onTheDiagonal of ${winds.flow.size} wind arrows stand on the grid's diagonal"
        )

        val fastest = currents.flow.maxOf { it.strength }
        val moving = currents.flow.count { it.strength > 0.25f }
        println(
            "FLOW currents: ${currents.flow.size} arrows, " +
                "${moving * 100 / currents.flow.size}% above quarter speed, peak $fastest"
        )
        println("FLOW winds: ${winds.flow.size} arrows, $eastward eastward")

        // Arrows have to be unit length, or the barb geometry skews with speed.
        val badLength = currents.flow.count {
            abs(it.directionX * it.directionX + it.directionY * it.directionY - 1f) > 1e-3f
        }
        assertTrue(badLength == 0, "$badLength current arrows are not unit vectors")

        listOf(MapView.CURRENTS to "currents", MapView.WIND to "wind").forEach { (view, name) ->
            val bitmap = MapImage.toBitmap(world, RenderOptions(view = view))
            val data = Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!
            File(outputDir, "seed42-$name.png").writeBytes(data.bytes)
            bitmap.close()
        }
        println("FLOW wrote ${outputDir.absolutePath}")
    }

    private companion object {
        /** A diagonal's bearing from the east, in radians. */
        val EIGHTH_TURN = (PI / 4).toFloat()

        /** How near a diagonal an arrow's bearing counts as on it, in radians: about 0.06 degrees. */
        const val DIAGONAL_TOLERANCE = 1e-3f

        /** Ten times the share of arrows a spread of bearings puts on a diagonal. See the clause. */
        const val MOST_DIAGONAL_SHARE = 0.01f
    }
}
