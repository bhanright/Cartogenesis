package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whether the drawn sky is a sky rather than a wash, and whether the map survives it.
 *
 * Five claims, and each has a control:
 *
 *  - **The masses are broken, and thin at their edges.** A cloud fraction painted straight on would
 *    veil every pixel of a cloudy region by the same amount. [CloudMasses] thresholds it against a
 *    noise and reads the depth past the threshold as the cloud's thickness, so a cloudy region comes
 *    out part solid, part thin and part clear — which is what the first test measures, at two stated
 *    covers, against the flat wash that fails every bar.
 *  - **The noise closes round the cylinder**, or every export carries a seam down its left edge.
 *  - **The desert guard still holds.** F13's promise is that no desert cell reads green in any
 *    style, and a cloud is not a tint: it sits over the ground rather than changing what the ground
 *    is. So the promise is re-measured with the weather on, at the desert cells the cloud has left
 *    clear, which is where the ground itself is still on the page.
 *  - **Two styles draw nothing.** The pen has no wash and the colour-blind ramp is a measured
 *    promise; both must come out pixel-identical with the switch on, and every other style must not.
 *  - **The season follows the view**, and the year is the mean of its two halves.
 */
class CloudDrawingTest {

    private companion object {
        /** The gallery's world, at the size these guards measure on. See [TestWorlds]. */
        val WORLD: WorldMap get() = TestWorlds.gallery

        /** A pixel at half thickness or more is inside a mass; below a hundredth of it is clear. */
        const val INSIDE_A_MASS = 0.5f
        const val CLEAR_SKY = 0.01f

        /**
         * The two covers the breakup is measured at, each read over a tenth-wide band of cells.
         *
         * A clear-ish sky and a cloudy one, so the measurement is "at *this* much cover, this much
         * of the paper takes cloud" rather than a share pooled over every cloudy cell on the map,
         * which says more about how the world's cover happens to be distributed than about the
         * drawing.
         */
        const val CLEARISH_SKY = 0.30f
        const val CLOUDY_SKY = 0.70f
        const val BAND_HALF_WIDTH = 0.05f

        /**
         * What each of those must come out at.
         *
         * The bars are the drawing's own claim and a flat wash is the control that fails every one
         * of them. Painted straight on, the thickness at a cell *is* its cover, so every pixel of a
         * 0.70 sky reads 0.70 — a hundred per cent of the paper inside a mass and not a scrap of
         * clear sky in it, past [CLOUDY_THICK_MOST] and short of [CLOUDY_CLEAR_LEAST] — and every
         * pixel of a 0.30 sky reads 0.30, which is nought per cent inside a mass but also nought
         * per cent clear, short of [CLEARISH_CLEAR_LEAST]. The lower bound at 0.70 is the other
         * direction: a drawing that had lost the field, or thinned it to nothing, would fail there.
         */
        const val CLEARISH_THICK_MOST = 0.05
        const val CLEARISH_CLEAR_LEAST = 0.60
        const val CLOUDY_THICK_LEAST = 0.25
        const val CLOUDY_THICK_MOST = 0.75
        const val CLOUDY_CLEAR_LEAST = 0.03

        /** Below this the world has no desert worth measuring and the guard would pass vacuously. */
        const val MIN_DESERT_CELLS = 500

        /** And this many desert cells must be under clear sky for the F13 re-measurement to mean it. */
        const val MIN_GAP_CELLS = 100
    }

    private fun readsGreen(colour: Int): Boolean {
        val red = (colour shr 16) and 0xFF
        val green = (colour shr 8) and 0xFF
        val blue = colour and 0xFF
        return green > red && green > blue
    }

    private fun desertCells(world: WorldMap): List<Int> {
        val cells = ArrayList<Int>()
        for (i in 0 until world.width * world.height) {
            if (!world.sea.isLand[i]) continue
            if (world.rivers.lakes.isLake(i)) continue
            if (world.climate.biome[i] == Biome.DESERT) cells.add(i)
        }
        return cells
    }

    /** How much of the paper is inside a mass, and how much of it is clear, at one cover. */
    private class Breakup(val cells: Int, val thick: Double, val clear: Double)

    private fun breakupAt(world: WorldMap, cover: Float, plan: CloudPlan): Breakup {
        val fraction = world.climate.cloudFraction.data
        var cells = 0
        var thick = 0
        var clear = 0
        for (i in fraction.indices) {
            if (abs(fraction[i] - cover) > BAND_HALF_WIDTH) continue
            cells++
            val thickness =
                CloudMasses.thickness(i % world.width, i / world.width, fraction[i], plan)
            if (thickness >= INSIDE_A_MASS) thick++
            if (thickness <= CLEAR_SKY) clear++
        }
        val denominator = cells.coerceAtLeast(1).toDouble()
        return Breakup(cells, thick / denominator, clear / denominator)
    }

    @Test
    fun `a cloudy sky is drawn as masses with clear air between them`() {
        val world = WORLD
        val plan = CloudPlan(world.width, world.config.nations.worldWidthKm)

        // The whole relation, for the record: how much of the paper takes cloud at each tenth of
        // cover. It has to climb, and it has to reach neither end.
        for (tenth in 1..9) {
            val at = breakupAt(world, tenth / 10f, plan)
            if (at.cells == 0) continue
            println(
                "CLOUDS at %.1f cover over %6d cells: %.1f%% inside a mass, %.1f%% clear".format(
                    tenth / 10f, at.cells, at.thick * 100, at.clear * 100
                )
            )
        }

        val clearish = breakupAt(world, CLEARISH_SKY, plan)
        val cloudy = breakupAt(world, CLOUDY_SKY, plan)
        assertTrue(
            clearish.cells > 1000 && cloudy.cells > 1000,
            "too few cells to measure: ${clearish.cells} clearish, ${cloudy.cells} cloudy"
        )
        assertTrue(
            clearish.thick <= CLEARISH_THICK_MOST,
            "a $CLEARISH_SKY sky came out ${"%.1f".format(clearish.thick * 100)}% inside a mass, " +
                "past $CLEARISH_THICK_MOST"
        )
        assertTrue(
            clearish.clear >= CLEARISH_CLEAR_LEAST,
            "a $CLEARISH_SKY sky left only ${"%.1f".format(clearish.clear * 100)}% of the paper " +
                "clear, which is a veil over everything rather than a mostly empty sky"
        )
        assertTrue(
            cloudy.thick >= CLOUDY_THICK_LEAST,
            "a $CLOUDY_SKY sky came out only ${"%.1f".format(cloudy.thick * 100)}% inside a mass"
        )
        assertTrue(
            cloudy.thick <= CLOUDY_THICK_MOST,
            "a $CLOUDY_SKY sky came out ${"%.1f".format(cloudy.thick * 100)}% inside a mass, which " +
                "is a slab rather than a field of them"
        )
        assertTrue(
            cloudy.clear >= CLOUDY_CLEAR_LEAST,
            "a $CLOUDY_SKY sky left only ${"%.1f".format(cloudy.clear * 100)}% of the paper clear"
        )
    }

    /**
     * The noise has to close on itself round the cylinder, or every export carries a seam.
     *
     * Measured as the drawn coverage on the last column against the first, at the same cloud
     * fraction, so what is compared is the noise alone: a lattice that did not wrap would leave the
     * two sides of the join uncorrelated and the mean difference near a third, which is what two
     * independent draws from 0..1 differ by.
     */
    @Test
    fun `the cloud noise wraps round the world`() {
        val world = WORLD
        val plan = CloudPlan(world.width, world.config.nations.worldWidthKm)
        var worst = 0f
        for (y in 0 until world.height) {
            val left = CloudMasses.noise(0, y, plan)
            // Column `width` is the seam: it is the first column again, one lap on, so the lattice
            // corner it reads has to be the corner column 0 reads.
            val join = CloudMasses.noise(world.width, y, plan)
            worst = maxOf(worst, abs(left - join))
        }
        println("CLOUDS worst noise difference across the seam: %.6f".format(worst))
        assertEquals(0f, worst, 1e-6f, "the cloud noise does not close round the cylinder")
    }

    @Test
    fun `no desert cell reads green under a gap in the cloud`() {
        val world = WORLD
        val plan = CloudPlan(world.width, world.config.nations.worldWidthKm)
        val fraction = world.climate.cloudFraction.data
        val desert = desertCells(world)
        assertTrue(
            desert.size >= MIN_DESERT_CELLS,
            "only ${desert.size} desert cells on this world, too few to measure"
        )

        // The ground is only on the page where the sky is clear, so the F13 promise is re-measured
        // there. A cloud is not a tint: it sits over the ground rather than changing what it is.
        val underAGap = desert.filter { cell ->
            CloudMasses.thickness(
                cell % world.width, cell / world.width, fraction[cell], plan
            ) <= CLEAR_SKY
        }
        assertTrue(
            underAGap.size >= MIN_GAP_CELLS,
            "only ${underAGap.size} desert cells were under clear sky, too few to measure"
        )

        MapStyle.entries.filter { it.drawsWeather }.forEach { style ->
            val drawn = MapRasterizer.rasterize(
                world, RenderOptions(style = style, showClouds = true)
            )
            val green = underAGap.count { readsGreen(drawn[it]) }
            println(
                "CLOUDS %-13s %d of %d desert cells under a gap read green".format(
                    style.label, green, underAGap.size
                )
            )
            assertTrue(
                green == 0,
                "$green of ${underAGap.size} desert cells read green in ${style.label} with the " +
                    "clouds on"
            )
        }
    }

    @Test
    fun `the two styles that draw no weather are untouched, and the rest are not`() {
        val world = WORLD
        MapStyle.entries.forEach { style ->
            val plain = MapRasterizer.rasterize(world, RenderOptions(style = style))
            val clouded = MapRasterizer.rasterize(
                world, RenderOptions(style = style, showClouds = true)
            )
            val moved = plain.indices.count { plain[it] != clouded[it] }
            val share = moved * 100.0 / plain.size
            println("CLOUDS %-13s %.1f%% of pixels moved".format(style.label, share))
            if (!style.drawsWeather) {
                assertEquals(
                    0, moved,
                    "${style.label} draws no weather but $moved pixels moved with the switch on"
                )
            } else {
                assertTrue(
                    share > 20.0,
                    "${style.label} moved only ${"%.1f".format(share)}% of its pixels, which is " +
                        "not a sky"
                )
            }
        }
    }

    /**
     * The season follows the view, so the summer's sky is over the summer's rainfall.
     *
     * The control is the pair of seasonal views drawn against each other: if the drawing ignored the
     * view and always took the annual field, the two would be identical wherever the ground is.
     */
    @Test
    fun `each seasonal view carries its own season's sky`() {
        val world = WORLD
        val summer = MapRasterizer.cloudField(world, MapView.SUMMER_RAINFALL)!!
        val winter = MapRasterizer.cloudField(world, MapView.WINTER_RAINFALL)!!
        val annual = MapRasterizer.cloudField(world, MapView.FANTASY)!!
        assertTrue(summer !== winter, "both seasons drew the same field")
        assertTrue(annual !== summer && annual !== winter, "a season's view drew the annual field")

        var worstSeasonalGap = 0f
        var worstAnnualGap = 0f
        for (i in annual.indices) {
            worstSeasonalGap = maxOf(worstSeasonalGap, abs(summer[i] - winter[i]))
            worstAnnualGap = maxOf(
                worstAnnualGap, abs(annual[i] - (summer[i] + winter[i]) * 0.5f)
            )
        }
        println(
            "CLOUDS worst summer-to-winter gap %.3f; annual against the mean of the two %.6f"
                .format(worstSeasonalGap, worstAnnualGap)
        )
        assertTrue(
            worstSeasonalGap > 0.2f,
            "the two seasons' skies never differ by more than $worstSeasonalGap, so the season " +
                "the view shows cannot be read off the drawing"
        )
        assertEquals(
            0f, worstAnnualGap, 1e-5f,
            "the annual sky is not the mean of the two seasons'"
        )
    }
}
