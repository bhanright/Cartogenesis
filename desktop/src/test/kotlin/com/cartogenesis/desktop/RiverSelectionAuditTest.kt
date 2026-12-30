package com.cartogenesis.desktop

import com.cartogenesis.cartography.MapRasterizer
import com.cartogenesis.cartography.MapScale
import com.cartogenesis.cartography.MapSheet
import com.cartogenesis.cartography.MapStyle
import com.cartogenesis.cartography.MapView
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.RiverSelection
import com.cartogenesis.cartography.SheetGeometry
import com.cartogenesis.worldgen.model.WorldScale
import com.cartogenesis.ui.MapImage
import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * X1c at the size the author looks at his worlds: how much river ink 969495 draws at 2048.
 *
 * The per-merge guards are `RiverSelectionTest` in `:cartography`, which measures the same things
 * at 512. This is here for the two the author's report is about — the world he generated, and
 * whether one pane draws the same map from a 512 world, a 1024 world and a 2048 world — and for
 * the pictures, which are the only way to judge whether drawing Earth's ink leaves a map somebody
 * would want to look at.
 *
 * In the audit tier for the reason `GeneralisationRenderTest` beside it is: four worlds, three of
 * them above 512, is minutes of generation before a pixel is drawn. One world is held alive at a
 * time and reduced to its figures before the next is generated (T4's row records what three whole
 * 2048 worlds did to a hosted runner).
 */
class RiverSelectionAuditTest {

    private companion object {
        /** The author's world, on the application's defaults, at the size he generated it. */
        const val AUTHORS_SEED = 969495L
        const val AUTHORS_SIDE = 2048

        /** A laptop's pane, across, the whole world fitted into it. */
        const val PANE_PIXELS_ACROSS = 900f

        /** The window the eastern peninsula's comb of short coastal courses is looked at in. */
        const val CROP = 640

        /** The four standard seeds, drawn at the grid the web and the phone default to. */
        val STANDARD_SEEDS = listOf(7L, 42L, 1234L, 99L)

        /** The standard four and the two the ice chunks are read on: the six audited seeds. */
        val AUDITED_SEEDS = STANDARD_SEEDS + listOf(718106L, 59758L)

        /** See `RiverSelectionTest`: the same figure, for the same reason. */
        const val ACROSS_RESOLUTIONS_BAND = 0.05

        /**
         * The three marks of the density scale the pictures are drawn at, sparsest first.
         *
         * The two ends and the default: a quarter of Earth's ink, Earth's ink, and every course
         * the sheet's scale allows, which is what F14 drew.
         */
        val MARKS = listOf(
            "sparsest" to RiverSelection.INK_STEPS.first,
            "atlas" to RiverSelection.EARTH_DENSITY_STEP,
            "every" to RiverSelection.EVERY_COURSE_STEP
        )
    }

    private val outputDir = File("build/x1c-renders")

    /** The sheet a whole world of [rows] rows of square cells is shown on in the pane. */
    private fun paneSheet(rows: Int): MapSheet =
        MapSheet.onScreen(PANE_PIXELS_ACROSS / SheetGeometry.of(WorldScale(), 2 * rows, rows).widthPixels)

    /**
     * One seed at [rows] rows of square cells, twice as many across: the sizes here are named by
     * their rows, and each one's sheet is the sheet the same name had on a grid as many cells tall
     * as wide.
     */
    private fun world(seed: Long, rows: Int): WorldMap =
        WorldGenerationEngine.generateBlocking(WorldGenConfig.forRows(seed = seed, rows = rows))

    /**
     * One pane, three grids: the figure the whole chunk turns on.
     *
     * The world is always drawn whole, so a 900-pixel pane showing a 512, a 1024 and a 2048 world
     * is the same 1:44 000 000 map three times over, and a rule that answers to the sheet's scale
     * has to put the same amount of ink on all three. A rule that keeps a share of the traced count
     * cannot: the three grids trace three networks.
     */
    @Test
    fun `one pane draws one map from three grids`() {
        val byMark = HashMap<Int, MutableMap<Int, Double>>()
        listOf(512, 1024, 2048).forEach { side ->
            val map = world(7L, side)
            val sheet = paneSheet(side)
            val chosen = RiverSelection.select(map, sheet)
            val denominator =
                MapScale.representativeFractionDenominator(SheetGeometry.of(map), sheet.pixelsPerSheetPixel)
            MARKS.forEach { (name, mark) ->
                val drawn = RiverSelection.drawnOn(map, sheet, mark)
                val kilometres = drawn.sumOf { RiverSelection.courseKilometres(map, it) }
                byMark.getOrPut(mark) { HashMap() }[side] = kilometres / chosen.landAreaSquareKm
                println(
                    "X1C PANE seed 7 at $side, $name: ${drawn.size} courses, " +
                        "${kilometres.round()} km, " +
                        "${(kilometres / chosen.landAreaSquareKm).sig()} km/km2 " +
                        "(${map.rivers.rivers.size} traced, ${chosen.tracedKilometres.round()} km, " +
                        "over ${(chosen.landAreaSquareKm / 1e6).oneDecimal()} M km2 of land, " +
                        "1:${(denominator / 1e6).oneDecimal()}M)"
                )
            }
        }

        MARKS.forEach { (name, mark) ->
            val densities = byMark.getValue(mark)
            val spread = (densities.values.max() - densities.values.min()) / densities.values.max()
            println(
                "X1C PANE $name over 512/1024/2048: " +
                    densities.toSortedMap().values.joinToString(", ") { it.sig() } +
                    " km/km2, a spread of ${(spread * 100).oneDecimal()}%"
            )
            if (mark == RiverSelection.EVERY_COURSE_STEP) {
                // The control, and the reason this chunk exists: the top of the scale is F14's
                // rule, and F14's rule is a share of whatever was traced.
                assertTrue(
                    spread > ACROSS_RESOLUTIONS_BAND,
                    "the top of the scale agreed across grids to ${(spread * 100).oneDecimal()}%, " +
                        "so this measurement cannot tell the two ends apart"
                )
            } else {
                // Reported rather than asserted: the application makes one grid
                // (docs/DESIGN_LEDGER.md, G1).
                com.cartogenesis.worldgen.CrossGridReport.report(
                    "one pane draws one map from three grids, at the $name mark",
                    spread <= ACROSS_RESOLUTIONS_BAND,
                    "one pane drew ${(spread * 100).oneDecimal()}% more ink from one grid than another"
                )
            }
        }
    }

    /**
     * The author's world: the figures, then the pictures.
     *
     * Six sheets of 969495 at 2048 — the pane's drawing and the export's, at the bottom of the
     * density scale, at its default and at its top — whole and cropped on the window with the most
     * river ink in it, which at 2048 is where the comb of short coastal courses the author
     * reported lives.
     */
    @Test
    fun `969495 at 2048, the pane's drawing and the export's, at three marks`() {
        outputDir.mkdirs()
        val map = world(AUTHORS_SEED, AUTHORS_SIDE)
        val options = RenderOptions(view = MapView.FANTASY, style = MapStyle.ATLAS)
        val ground = MapRasterizer.rasterize(map, options)
        val written = ArrayList<String>()

        listOf("pane" to paneSheet(AUTHORS_SIDE), "export" to MapSheet.UNGENERALISED)
            .forEach { (where, sheet) ->
                val chosen = RiverSelection.select(map, sheet)
                val wanted = RiverSelection.drawnRiverKmPerSquareKm(chosen.denominator)
                println(
                    "X1C AUTHOR $AUTHORS_SEED at $AUTHORS_SIDE, $where: " +
                        "1:${(chosen.denominator / 1e6).oneDecimal()}M, " +
                        "${chosen.drawnCount} of ${map.rivers.rivers.size} courses drawn, " +
                        "${chosen.drawnKilometres.round()} of ${chosen.tracedKilometres.round()} km " +
                        "over ${(chosen.landAreaSquareKm / 1e6).oneDecimal()} M km2 of land: " +
                        "${chosen.drawnKmPerSquareKm.sig()} km/km2 against Earth's ${wanted.sig()}, " +
                        "budget ${chosen.budgetKilometres.round()} km, " +
                        "crowding pitch ${chosen.crowdingPitchKm.round()} km"
                )
                MARKS.forEach { (name, mark) ->
                    val drawn = RiverSelection.drawnOn(map, sheet, mark)
                    val kilometres = drawn.sumOf { RiverSelection.courseKilometres(map, it) }
                    println(
                        "X1C AUTHOR $AUTHORS_SEED at $AUTHORS_SIDE, $where, $name " +
                            "(x${RiverSelection.inkScaleAt(mark)}): ${drawn.size} courses, " +
                            "${kilometres.round()} km, " +
                            "${(kilometres / chosen.landAreaSquareKm).sig()} km/km2, " +
                            "${(kilometres / chosen.drawnKilometres).oneDecimal()} times the " +
                            "atlas mark's ink, fullest crowding square " +
                            "${fullestSquare(map, drawn.map { it.cells.last() }, chosen.crowdingPitchKm)} " +
                            "on the lattice the selection enforces and " +
                            "${fullestOffsetSquare(map, drawn.map { it.cells.last() }, chosen.crowdingPitchKm)} " +
                            "on the same lattice half a pitch over"
                    )
                }
                // The top mark against F14's own arithmetic, which is what it is meant to be.
                val byTheLaw = RiverSelection.drawnByTheRadicalLaw(map.rivers.rivers, sheet)
                println(
                    "X1C AUTHOR $AUTHORS_SEED at $AUTHORS_SIDE, $where: the radical law on its own " +
                        "draws ${byTheLaw.size} courses, fullest crowding square " +
                        "${fullestSquare(map, byTheLaw.map { it.cells.last() }, chosen.crowdingPitchKm)}"
                )
                // The trunks below the law's courses come with them, however little they carry (C1).
                val top = RiverSelection.select(map, sheet, RiverSelection.EVERY_COURSE_STEP)
                val rivers = map.rivers.rivers
                val cut = byTheLaw.minOf(RiverSelection::peakWidthRatio)
                val wanted = HashSet<Int>()
                rivers.indices.filter { RiverSelection.peakWidthRatio(rivers[it]) >= cut }.forEach { course ->
                    var below = course
                    while (below != RiverSelection.NO_TRUNK) {
                        wanted += below
                        below = top.trunkOf[below]
                    }
                }
                println(
                    "C1 AUTHOR $AUTHORS_SEED at $AUTHORS_SIDE, $where: the top mark brings " +
                        "${wanted.size - byTheLaw.size} trunks the radical law alone leaves out"
                )
                assertEquals(
                    wanted, top.drawn.indices.filter { top.drawn[it] }.toSet(),
                    "the top of the scale on the author's $where is not the radical law's drawing and its trunks"
                )
                // The sparsest mark keeps the river carrying the most water, and its chain.
                val sparsest = RiverSelection.select(map, sheet, RiverSelection.INK_STEPS.first)
                var link = map.rivers.rivers.indices
                    .maxByOrNull { RiverSelection.peakWidthRatio(map.rivers.rivers[it]) }!!
                while (link != RiverSelection.NO_TRUNK) {
                    assertTrue(sparsest.drawn[link], "the sparsest $where lost the largest river")
                    link = sparsest.trunkOf[link]
                }
                println(floorReport(AUTHORS_SEED, AUTHORS_SIDE, where, map, sheet))
            }

        // Rule 8: the selection walks every cell of the grid once, to find out which course owns
        // the cell a tributary stops at, so it states its cost against the drawing it is part of.
        MapRasterizer.rasterize(map, options)
        var rasterMs = 0L
        repeat(3) { rasterMs += measureTimeMillis { MapRasterizer.rasterize(map, options) } }
        rasterMs /= 3
        var selectMs = 0L
        repeat(3) {
            selectMs += measureTimeMillis { RiverSelection.select(map, MapSheet.UNGENERALISED) }
        }
        selectMs /= 3
        var overlayMs = 0L
        repeat(3) {
            overlayMs += measureTimeMillis {
                MapRasterizer.overlay(map, options, MapSheet.UNGENERALISED)
            }
        }
        overlayMs /= 3
        println(
            "X1C COST $AUTHORS_SEED at $AUTHORS_SIDE: selection $selectMs ms, whole overlay " +
                "$overlayMs ms, raster $rasterMs ms — the selection is " +
                "${(100.0 * selectMs / (rasterMs + overlayMs)).oneDecimal()}% of drawing the sheet"
        )

        // The window with the most river ink under the old rule, which is where the comb is.
        val window = busiestWindow(map, options)
        listOf("pane" to paneSheet(AUTHORS_SIDE), "export" to MapSheet.UNGENERALISED)
            .forEach { (where, sheet) ->
                MARKS.forEach { (name, mark) ->
                    val bitmap =
                        MapImage.toBitmap(map, options.copy(riverInkStep = mark), ground, sheet)
                    written += write("$AUTHORS_SEED-$where-$name.png", bitmap)
                    written += write(
                        "$AUTHORS_SEED-$where-$name-peninsula.png",
                        crop(bitmap, window.first, window.second)
                    )
                    bitmap.close()
                }
            }
        written.forEach { println("X1C RENDER $it") }
    }

    /**
     * Whether the budget's floor binds anywhere the application draws: the six audited seeds at
     * 512, on the export and in the pane. The author's world at 2048 is printed by the case above,
     * which already holds it.
     *
     * The floor keeps the largest river and its trunks on every map by never letting the budget
     * fall below that chain. Where it binds at Earth's mark, the default is not X1c's selection to
     * the course, so this is printed on every audited world rather than argued.
     */
    @Test
    fun `where the largest river's floor binds, on the six audited seeds`() {
        AUDITED_SEEDS.forEach { seed ->
            val map = world(seed, 512)
            listOf("export" to MapSheet.UNGENERALISED, "pane" to paneSheet(512))
                .forEach { (where, sheet) -> println(floorReport(seed, 512, where, map, sheet)) }
        }
    }

    /**
     * One line: the largest river's chain against the budget Earth's figure sets at each finite
     * mark of the density scale on [sheet], and the marks where the chain is the longer.
     */
    private fun floorReport(seed: Long, side: Int, where: String, map: WorldMap, sheet: MapSheet): String {
        val chosen = RiverSelection.select(map, sheet)
        val rivers = map.rivers.rivers
        var link = rivers.indices.maxByOrNull { RiverSelection.peakWidthRatio(rivers[it]) }!!
        var chainKm = 0.0
        while (link != RiverSelection.NO_TRUNK) {
            chainKm += chosen.courseKilometres[link]
            link = chosen.trunkOf[link]
        }
        val earthKm = RiverSelection.drawnRiverKmPerSquareKm(chosen.denominator) *
            chosen.landAreaSquareKm
        val finiteMarks = RiverSelection.INK_STEPS.filter { RiverSelection.inkScaleAt(it).isFinite() }
        val binding = finiteMarks.filter { earthKm * RiverSelection.inkScaleAt(it) < chainKm }
        return "X1C FLOOR $seed at $side, $where: the largest river's chain is ${chainKm.round()} km " +
            "against Earth's budget of ${earthKm.round()} km at the default mark and " +
            "${(earthKm * RiverSelection.LEAST_INK_SCALE).round()} km at the bottom; the floor " +
            "binds at ${if (binding.isEmpty()) "no mark" else "marks $binding"}"
    }

    /** The four standard seeds at 512, at each of the scale's three marks, whole. */
    @Test
    fun `the four standard seeds at 512, at the bottom, the default and the top`() {
        outputDir.mkdirs()
        val written = ArrayList<String>()
        STANDARD_SEEDS.forEach { seed ->
            val map = world(seed, 512)
            val options = RenderOptions(view = MapView.FANTASY, style = MapStyle.ATLAS)
            val ground = MapRasterizer.rasterize(map, options)
            MARKS.forEach { (name, mark) ->
                val bitmap = MapImage.toBitmap(
                    map, options.copy(riverInkStep = mark), ground, MapSheet.UNGENERALISED
                )
                written += write("$seed-512-$name.png", bitmap)
                bitmap.close()
            }
        }
        written.forEach { println("X1C RENDER $it") }
    }

    /**
     * The top-left corner of the [CROP]-square window holding the most river ink there is.
     *
     * Measured at the top of the density scale, where every course is drawn, because the question
     * the crop answers is what the atlas mark *removed*, and a window chosen on what it kept would
     * never show that.
     */
    private fun busiestWindow(map: WorldMap, options: RenderOptions): Pair<Int, Int> {
        val rivers = MapRasterizer.overlay(
            map, options.copy(riverInkStep = RiverSelection.EVERY_COURSE_STEP), MapSheet.UNGENERALISED
        ).rivers
        var best = 0
        var at = (map.width - CROP) / 2 to (map.height - CROP) / 2
        var top = 0
        while (top <= map.height - CROP) {
            var left = 0
            while (left <= map.width - CROP) {
                val inside = rivers.count { segment ->
                    segment.fromX >= left && segment.fromX < left + CROP &&
                        segment.fromY >= top && segment.fromY < top + CROP
                }
                if (inside > best) {
                    best = inside
                    at = left to top
                }
                left += CROP / 4
            }
            top += CROP / 4
        }
        println("X1C crop window at ${at.first}, ${at.second} with $best river segments in it")
        return at
    }

    /** How many of [ends] fall in the fullest square of a [pitchKm] lattice on the ground. */
    private fun fullestSquare(
        map: WorldMap,
        ends: List<Int>,
        pitchKm: Double,
        offsetAcrossKm: Double = 0.0,
        offsetDownKm: Double = 0.0
    ): Int {
        val perSquare = HashMap<Long, Int>()
        ends.forEach { end ->
            val across = kotlin.math.floor((end % map.width * map.config.cellWidthKm + offsetAcrossKm) / pitchKm).toLong()
            val down = kotlin.math.floor((end / map.width * map.config.cellHeightKm + offsetDownKm) / pitchKm).toLong()
            val key = (down shl 32) or (across and 0xFFFFFFFFL)
            perSquare[key] = (perSquare[key] ?: 0) + 1
        }
        return perSquare.values.maxOrNull() ?: 0
    }

    /**
     * The fullest square on the lattice moved half a pitch across, down, or both: measured on the
     * lattice the selection enforces, the fullest square is small by construction, and whether the
     * ink is spread over the map rather than sorted into those squares shows only off it.
     */
    private fun fullestOffsetSquare(map: WorldMap, ends: List<Int>, pitchKm: Double): Int =
        listOf(0.5 to 0.0, 0.0 to 0.5, 0.5 to 0.5).maxOf { (across, down) ->
            fullestSquare(map, ends, pitchKm, across * pitchKm, down * pitchKm)
        }

    private fun write(name: String, bitmap: Bitmap): String {
        val data = Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!
        val file = File(outputDir, name)
        file.writeBytes(data.bytes)
        return file.absolutePath
    }

    /** A [CROP]-square window out of [bitmap] at 1:1, its top-left corner at [left], [top]. */
    private fun crop(bitmap: Bitmap, left: Int, top: Int): Bitmap {
        val source = bitmap.readPixels() ?: error("could not read the rendered map back")
        val window = Bitmap()
        window.allocPixels(ImageInfo.makeS32(CROP, CROP, ColorAlphaType.PREMUL))
        val bytes = ByteArray(CROP * CROP * 4)
        for (row in 0 until CROP) {
            val from = ((top + row) * bitmap.width + left) * 4
            source.copyInto(bytes, row * CROP * 4, from, from + CROP * 4)
        }
        window.installPixels(bytes)
        return window
    }

    private fun Double.round(): Long = this.roundToLong()

    private fun Double.oneDecimal(): String {
        val tenths = (this * 10.0).roundToLong()
        return "${tenths / 10}.${abs(tenths % 10)}"
    }

    private fun Double.sig(): String = "${(this * 1e6).roundToLong()}e-6"
}
