package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.LandmarkKind
import com.cartogenesis.worldgen.pipeline.CultureResult
import com.cartogenesis.worldgen.pipeline.NationResult
import com.cartogenesis.worldgen.pipeline.River
import com.cartogenesis.worldgen.pipeline.SeaChannels
import kotlin.math.abs
import kotlin.math.sqrt

enum class MapView(val label: String) {
    FANTASY("Fantasy"),
    POLITICAL("Political"),
    CULTURES("Peoples"),
    ELEVATION("Elevation"),
    BIOMES("Biomes"),
    TEMPERATURE("Temperature"),
    // The calendar's July and January, and the rain of the half-years about them: one moment of
    // the planet each, the northern summer beside the southern winter, as an atlas draws a season.
    // The constants are the wire names a link carries and do not move with the labels.
    SUMMER_TEMPERATURE("Temperature, July"),
    WINTER_TEMPERATURE("Temperature, January"),
    RAINFALL("Rainfall"),
    SUMMER_RAINFALL("Rainfall, April to September"),
    WINTER_RAINFALL("Rainfall, October to March"),
    // "Tectonic plates" rather than "Plates", which in a list beside Rainfall and Winds reads as a
    // count of something. The enum constant is the wire name and does not move; see docs/CONVENTIONS.md.
    PLATES("Tectonic plates"),
    CURRENTS("Ocean currents"),
    WIND("Winds"),
    NORMALS("Normal map");

    /** Whether this view draws the land itself, and so should show standing water on it. */
    val showsTerrain: Boolean
        get() = this == FANTASY || this == POLITICAL || this == CULTURES ||
            this == ELEVATION || this == BIOMES

    /**
     * Whether the style chooses this view's colours outright.
     *
     * Narrower than [showsTerrain] by the two views that draw the land but are read against a
     * legend rather than for their looks: elevation means a height and biomes mean a vegetation,
     * and a style may rake their relief but must not repaint them. It is what decides where a
     * line-art style rules its water — a vignette across a temperature map's ocean would bury the
     * temperature.
     */
    val styled: Boolean
        get() = this == FANTASY || this == POLITICAL || this == CULTURES

    /**
     * Whether this view is about a flow field rather than the land. These carry direction arrows,
     * and suppress rivers, which would otherwise be mistaken for more of the same arrows.
     */
    val showsFlow: Boolean
        get() = this == CURRENTS || this == WIND
}

data class RenderOptions(
    val view: MapView = MapView.FANTASY,
    /**
     * How the finished map is drawn. Applies to the fantasy and political views; the diagnostic
     * views ignore it, because their colours carry meaning and a prettier ramp would make them lie.
     * [MapStyle.SATELLITE] by default, which is what the application opens on.
     */
    val style: MapStyle = MapStyle.SATELLITE,
    val showRivers: Boolean = true,
    /**
     * Which mark of [RiverSelection]'s density scale this sheet draws its rivers at.
     *
     * [RiverSelection.EARTH_DENSITY_STEP] is as much river line per square kilometre of land as a
     * published map at this sheet's scale draws; the marks below it thin toward a few trunks and
     * the top mark, [RiverSelection.EVERY_COURSE_STEP], removes the budget and draws every course
     * the scale allows. A setting of the drawing and not of the world, like [singleLamp] beside
     * it: turning it does not move a cell of ground, only the ink.
     */
    val riverInkStep: Int = RiverSelection.EARTH_DENSITY_STEP,
    val showCoastline: Boolean = true,
    val showHillshade: Boolean = true,
    /**
     * Light the relief from one lamp in the north-west instead of from the whole sky.
     *
     * The convention every shaded-relief map used before this one, kept because a reader may prefer
     * it and because it is the control the sky model is measured against. It is a setting of the
     * drawing rather than of the world: it lives in the panel beside the relief switch, never in a
     * save. See [ReliefShading].
     */
    val singleLamp: Boolean = false,
    /** Draws realm borders over whichever view is active, not just the political one. */
    val showBorders: Boolean = false,
    val showLandmarks: Boolean = false,
    val showLakes: Boolean = true,
    /**
     * Lines of latitude and longitude every [Graticule.DEGREES], with the edges figured.
     *
     * Off by default: a graticule is what turns a picture of a world into a chart of one, and most
     * readers want the picture first. See [Graticule].
     */
    val showGraticule: Boolean = false
) {
    /** The political view is realm colour — borders are implied by it and always drawn. */
    val bordersVisible: Boolean get() = showBorders || view == MapView.POLITICAL
}

/**
 * One straight run of a river: its two ends in cell coordinates, and how heavily it is stroked on
 * the sheet. The front end carries the ends onto the sheet through [MapOverlay.sheet] and strokes
 * the run there at [widthPixels], so the pen is the same width whichever way the river runs.
 *
 * A run is one cell long, so the stroke changes by a hair from run to run and the taper down a
 * river is drawn by the sequence rather than by any single segment. It is also why a confluence
 * needs no taper of its own: the step up to the trunk's width happens over a single cell, and a
 * round cap blends it.
 */
class RiverSegment(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    /** In the sheet's pixels, from [RiverPen]. */
    val widthPixels: Float
)

enum class GlyphShape { TRIANGLE, DIAMOND, SQUARE, CIRCLE }

/** A direction arrow for a flow field, standing at a point in cell coordinates. */
class FlowArrow(
    val x: Float,
    val y: Float,
    /**
     * Where the arrow points on the sheet, as a unit vector in sheet pixels: x eastward, y
     * southward. On the sheet rather than in cells, so an arrow drawn along it points where the
     * water or the air goes on the drawn map.
     */
    val directionX: Float,
    val directionY: Float,
    /** 0..1, so a platform can fade weak flow rather than drawing a forest of stubs. */
    val strength: Float,
    /** Per-arrow, because on the wind view the arrow colour is what distinguishes the belts. */
    val color: Int
)

/**
 * A landmark marker: where, in cell coordinates, what shape, what colour, and how big in sheet
 * pixels. Drawing it is the platform's job.
 */
class LandmarkGlyph(
    val x: Float,
    val y: Float,
    val radius: Float,
    val shape: GlyphShape,
    val fill: Int
)

/**
 * The vector work that sits on top of the raster, described rather than drawn.
 *
 * Keeping this as geometry means Android and desktop make the same decisions about which segments
 * to skip, how wide a river runs and which glyph a landmark gets — and differ only in which
 * drawing API executes it. It is also where generalisation happens: what is in here is what
 * survives at the scale the map is being seen at, so the front end draws all of it and decides none
 * of it. See [MapSheet].
 *
 * Two frames, and each thing says which it is in. What stands on the ground — the rivers, the
 * coast, the flow arrows' feet, the landmarks — is in cell coordinates, the frame the world was
 * traced in, and a front end carries each point onto the sheet through [sheet]. What belongs to the
 * paper — every pen width and glyph size, the graticule, the scale bar, an arrow's length — is in
 * the true-shape sheet's own pixels already, so ink is placed through the transform and never
 * stretched by it.
 */
class MapOverlay(
    /** Where a cell lands on the sheet this overlay is drawn over. */
    val sheet: SheetGeometry,
    val rivers: List<RiverSegment>,
    /** How many separate rivers those segments belong to, after [RiverSelection.drawnOn]. */
    val riversDrawn: Int,
    /**
     * Where the lakes' open water lies, which a front end draws over the rivers: the rivers are
     * stroked everywhere but here.
     *
     * Runs of open-water cells along a row, four floats each — left, top, right, bottom — in cell
     * coordinates, so the lake a river is kept out of is exactly the lake the raster painted. A
     * river's course already ends at the shore ([trimmedAtTheShore]), but a stroke is wider than a
     * cell at the larger sheets, and where a river runs beside a lake or meets it at an angle the
     * side of its stroke crossed the shore; measured on seed 1 at 2048, two pixels in. Empty where
     * the view does not draw the lakes.
     */
    val openLakeWater: FloatArray,
    /**
     * The coast as polylines in cell coordinates, generalised for the sheet. Each is `x, y, x, y, …`
     * and a closed ring repeats its first point; see [Shoreline].
     */
    val coastline: List<FloatArray>,
    val landmarks: List<LandmarkGlyph>,
    /** Ocean or wind arrows, on the views that show them. */
    val flow: List<FlowArrow>,
    /**
     * How far a flow arrow may reach from its own point, in sheet pixels.
     *
     * Half the lattice pitch, so two neighbours drawn at full length meet nose to tail and no
     * further. A platform scales its whole arrow — shaft, head and barbs — off this one figure.
     */
    val flowArrowReachPixels: Float,
    /** The graticule, when the reader asked for one, in sheet pixels. */
    val graticule: Graticule?,
    /**
     * The scale bar, on a sheet that carries its own, in sheet pixels. See
     * [MapSheet.carriesScaleBar].
     */
    val scaleBar: PlacedScaleBar?,
    val riverColor: Int,
    /** The coast's ink, its alpha already carrying [MapStyle.coastlineStrength]. */
    val coastColor: Int,
    /** The coast's pen, in sheet pixels. */
    val coastWidth: Float,
    val graticuleColor: Int,
    /** The graticule's pen, in sheet pixels. */
    val graticuleWidth: Float,
    /** The style's own ink and paper, for the marks that are writing rather than geography. */
    val marginInk: Int,
    val marginPaper: Int,
    val glyphOutline: Int,
    val glyphOutlineWidth: Float
) {
    /** True when there is nothing to draw, so a front end can leave the raster alone. */
    val isEmpty: Boolean
        get() = rivers.isEmpty() && coastline.isEmpty() && landmarks.isEmpty() &&
            flow.isEmpty() && graticule == null && scaleBar == null
}

/**
 * Renders a world to a pixel buffer.
 *
 * No graphics toolkit involved: the result is plain ARGB in an IntArray, which every platform can
 * wrap in its own bitmap type. This is also the part that dominates render cost, so sharing it
 * means both platforms get the same output and the same performance work.
 */
object MapRasterizer {

    const val WILDERNESS = MapPalette.WILDERNESS
    const val BORDER = MapPalette.BORDER

    /*
     * The flat colours the diagnostic views use where a ramp would say nothing: the sea on a
     * rainfall map, the land on a currents map, and the land/sea pair the wind arrows are read
     * against. Named rather than written inline so a [RasterAccelerator] can be handed the same
     * numbers instead of a second copy of them.
     */
    internal const val RAINFALL_SEA = 0xFF20303C.toInt()
    internal const val CURRENTS_LAND = 0xFF3A3A32.toInt()
    internal const val WIND_LAND_LOW = 0xFF4A4638.toInt()
    internal const val WIND_LAND_HIGH = 0xFF9A9384.toInt()
    internal const val WIND_SEA = 0xFF16242F.toInt()

    /**
     * Draws the map on [accelerator] if it will take the job, and on the CPU if it will not.
     *
     * The CPU remains the reference: an accelerator that cannot describe a view, or cannot reach a
     * device, returns null and this falls through to [rasterize] with nothing lost but the speed.
     */
    suspend fun rasterize(
        world: WorldMap,
        options: RenderOptions,
        accelerator: RasterAccelerator?
    ): IntArray {
        if (accelerator != null) {
            val recipe = RasterRecipe.of(world, options)
            if (recipe != null) accelerator.rasterize(recipe)?.let { return it }
        }
        return rasterize(world, options)
    }

    /**
     * ARGB, one colour per cell, row-major, `world.width * world.height` long.
     *
     * One colour a cell and not a pixel of the sheet: [SheetGeometry.expand] copies each into the
     * pixels its cell covers on the true-shape sheet. The patterns the raster draws — hachures,
     * stipple, rulings, the hatch, dotted borders — are laid out on that sheet and asked at each
     * cell's own pixel of it ([EngravingPlan.sheetX]), so they keep their bearing and their pitch
     * once the cell is copied out; a mark running along a column is as wide as a cell.
     */
    fun rasterize(world: WorldMap, options: RenderOptions = RenderOptions()): IntArray {
        val cellsAcross = world.width
        val cellsDown = world.height
        val cellCount = cellsAcross * cellsDown
        val pixels = IntArray(cellCount)
        val sheet = SheetGeometry.of(world)

        val style = options.style
        val reliefDrawn = options.showHillshade && options.view != MapView.NORMALS
        // A line-art style never asks for the shaded relief, so it never pays for the pass: the
        // hachures read the same central differences a cell at a time.
        val relief = if (reliefDrawn && !style.lineArt) {
            ReliefShading.of(
                world.sea.relativeElevation, world.sea.isLand, options.singleLamp,
                world.config.cellWidthKm, world.config.cellHeightInCellWidths
            )
        } else null

        val lakes = world.rivers.lakes
        val showLakes = options.showLakes && options.view.showsTerrain

        // The engraving. The hachures replace the hillshade wherever the relief would have been
        // shaded, on every view, since how a style expresses relief has always been the style's
        // business. The water and the ice are only drawn where the style chooses the colours: a
        // diagnostic view's sea carries a temperature or an anomaly, and ruling it would bury the
        // thing it is there to show.
        val plan = if (style.lineArt) EngravingPlan(sheet) else null
        val engraveWater = style.lineArt && options.view.styled
        val shore = if (plan != null) {
            ShoreDistance.of(sheet, dryLandMask(world, showLakes))
        } else null
        val elevation = world.sea.relativeElevation

        // The two things only the fantasy view draws: the ramp modulated by the climate, and the
        // contours in the sea. The other views either mean something a legend explains (elevation,
        // biomes) or are about who holds the land rather than what it is, and repainting their
        // ground would make both harder to read.
        val painted = options.view == MapView.FANTASY
        val contoured = painted && style.isobathInk > 0f
        val isobathInterval =
            if (contoured) Isobaths.interval(world.config.scale) else 0f
        val flattestSlope =
            if (contoured) Isobaths.flattestSlope(world.config, cellsAcross, cellsDown) else 0f
        val isobathStencil = Isobaths.slopeStencil(world.config.cellWidthKm)
        val surface = if (painted && style.satellite) SatelliteGround.of(world) else null

        for (cell in 0 until cellCount) {
            val column = cell % cellsAcross
            val row = cell / cellsAcross
            val sheetX = column * sheet.pixelsPerCellAcross
            val sheetY = row * sheet.pixelsPerCellDown
            if (showLakes && lakes.isLake(cell)) {
                // Depth from how far the water surface sits above the ground beneath it, so a
                // deep basin reads darker than a shallow flood. The surface is the lake's own,
                // not the filled elevation: an endorheic lake stands below the brim the fill
                // raised its basin to, and reading the depth off the fill would draw a shallow
                // desert lake as if it were full to the rim.
                val depthAboveBed = lakes.surfaceAt(cell) - elevation.data[cell]
                var water = MapPalette.blend(
                    style.lake,
                    style.lakeDeep,
                    (depthAboveBed * DARKEST_LAKE_PER_UNIT_DEPTH).coerceIn(0f, 1f)
                )
                if (plan != null && engraveWater) {
                    water = MapPalette.blend(
                        water, style.coastline, Engraving.lakeWater(sheetY, shore!![cell], plan)
                    )
                }
                pixels[cell] = water
                continue
            }

            var color = if (surface != null && world.sea.isLand[cell]) {
                SatelliteGround.groundColor(surface, cell)
            } else {
                baseColor(
                    world, sheet, options.view, style, cell, isobathInterval, flattestSlope,
                    isobathStencil
                )
            }
            val isLand = world.sea.isLand[cell]
            if (plan != null && engraveWater && !isLand) {
                color = MapPalette.blend(
                    color, style.coastline, Engraving.coastalWater(shore!![cell], plan)
                )
            }
            if (reliefDrawn && isLand) {
                if (plan != null) {
                    // Ink rather than shading: the paper is left alone and strokes are laid down
                    // the slope, heavier where the ground is steeper, which is how a pen draws a
                    // mountain when it has no colour to draw it with.
                    // Read across the shore and at the poles as the shading is ([GroundDifference]).
                    val reachColumns = plan.gradientStencilColumns
                    val reachRows = plan.gradientStencilRows
                    val land = world.sea.isLand
                    val gradientX =
                        (GroundDifference.groundAt(elevation, land, column + reachColumns, row, true) -
                            GroundDifference.groundAt(elevation, land, column - reachColumns, row, true)) *
                            plan.gradientScaleAcross
                    val gradientY = GroundDifference.acrossTheRows(
                        GroundDifference.groundAt(elevation, land, column, row + reachRows, true) -
                            GroundDifference.groundAt(elevation, land, column, row - reachRows, true),
                        row, reachRows, cellsDown
                    ) * plan.gradientScaleDown
                    color = MapPalette.blend(
                        color,
                        style.coastline,
                        Engraving.hachure(
                            sheetX, sheetY, gradientX, gradientY,
                            world.config.cellHeightInCellWidths.toFloat(), plan, style.inkGain
                        )
                    )
                } else {
                    color = MapPalette.shade(color, style.relief(relief!![cell]))
                }
            }
            if (plan != null && engraveWater &&
                world.climate.biome[cell] == Biome.ICE_SHEET
            ) {
                color = MapPalette.blend(
                    color, style.coastline, Engraving.stipple(sheetX, sheetY, plan)
                )
            }
            pixels[cell] = color
        }

        if (options.showCoastline) drawCoastline(world, sheet, style, pixels)
        if (options.bordersVisible) drawBorders(world, style, plan, pixels)
        return pixels
    }

    /**
     * Where the engraving's distance field is seeded: land that is not under standing water.
     *
     * One field answers both questions the drawing asks of it. Out at sea it is the distance to the
     * coast, which the vignette's lines follow; inside a lake it is the distance to that lake's own
     * shore, which the water lines fade with — because a lake is surrounded by dry land, its cells
     * measure to their own bank and to nothing else.
     */
    internal fun dryLandMask(world: WorldMap, showLakes: Boolean): ByteArray {
        val land = world.sea.isLand
        val lakes = world.rivers.lakes
        return ByteArray(land.size) { cell ->
            if (land[cell] && !(showLakes && lakes.isLake(cell))) 1 else 0
        }
    }

    /**
     * The coast, the rivers, the graticule and the landmarks to lay over the raster, as geometry.
     *
     * [sheet] is what the drawing is for, and is the whole of the generalisation: on the whole
     * sheet — an export, or any offline render — every river the scale allows is drawn and the
     * coast keeps every bend it has; shown smaller than that, the smallest rivers go and the coast
     * is simplified to the tolerance the sheet can actually show. See [MapSheet].
     *
     * Every pen is sized against the width of the true-shape sheet, [SheetGeometry.widthPixels],
     * which is what the reader sees; sized against the grid's width, every pen would come out half
     * the share of the picture it was chosen to be.
     */
    fun overlay(
        world: WorldMap,
        options: RenderOptions = RenderOptions(),
        sheet: MapSheet = MapSheet.UNGENERALISED
    ): MapOverlay {
        val cellsAcross = world.width
        val geometry = SheetGeometry.of(world)
        val sheetWidthPixels = geometry.widthPixels
        val rivers = ArrayList<RiverSegment>()
        val skipInLakes = options.showLakes && options.view.showsTerrain
        val water = world.rivers.lakes

        val drawnRivers =
            if (options.showRivers && !options.view.showsFlow) {
                RiverSelection.drawnOn(world, sheet, options.riverInkStep)
            } else {
                emptyList()
            }

        // Which cells some course runs on through, for where each one stops: see
        // [RiverSelection.cellsRunThrough]. And the block that open sea fills, for the pools a
        // course crosses on its way down a drowned valley.
        val runThrough = if (drawnRivers.isEmpty()) BooleanArray(0) else RiverSelection.cellsRunThrough(world)
        val openSea = SeaChannels.openBlock(world.config)
        fun isOpenSea(cell: Int) = !world.sea.isLand[cell] &&
            !SeaChannels.isNarrow(world.sea.isLand, cellsAcross, cell, openSea.columns, openSea.rows)

        drawnRivers.forEach { river ->
            val course = trimmedAtTheShore(world, river, geometry, runThrough)
            for (vertex in 0 until course.vertexCount - 1) {
                val fromCell = river.cells[vertex]
                val toCell = river.cells[vertex + 1]
                val fromColumn = fromCell % cellsAcross
                val toColumn = toCell % cellsAcross
                val fromY = (fromCell / cellsAcross) + HALF_A_CELL
                val toY = (toCell / cellsAcross) + HALF_A_CELL
                val widthPixels =
                    RiverPen.widthPixels(river.widthRatio[vertex], sheetWidthPixels, world.config.scale.worldWidthKm)
                // The last drawn segment stops short of the water, so the round cap's outer
                // edge lands on the shoreline; [trimmedAtTheShore] says why.
                val reach =
                    if (vertex == course.vertexCount - 2) course.lastFraction else 1f

                // Inside open water the river *is* the lake. Drawing it would put a channel
                // across the surface — and these are exactly the segments that run uphill on
                // raw terrain, because the basin was raised to let the water out. A strip of
                // lake one cell wide is not open water and is drawn; see `LakeResult.openWater`.
                if (skipInLakes && water.isOpenWater(fromCell) && water.isOpenWater(toCell)) {
                    continue
                }
                // Nor across a pool of open sea in a drowned valley: the course runs on through it
                // to the coast (`SeaChannels.passage`), and the map draws the pool as water with its
                // own shore, so the line stops at the pool and starts again at its outlet, as it
                // does at a lake.
                if (isOpenSea(fromCell) && isOpenSea(toCell)) continue

                if (abs(toColumn - fromColumn) > cellsAcross / 2) {
                    // The river crosses the east-west seam. Drawing it as-is would streak a
                    // line back across the whole map, but dropping it leaves the river visibly
                    // stopping dead at the edge. Draw it twice instead, shifted a map-width
                    // each way, so it runs off one side and arrives on the other.
                    val toColumnAhead =
                        if (toColumn > fromColumn) toColumn - cellsAcross
                        else toColumn + cellsAcross
                    rivers.add(
                        RiverSegment(
                            fromColumn + HALF_A_CELL, fromY,
                            fromColumn + HALF_A_CELL + reach * (toColumnAhead - fromColumn),
                            fromY + reach * (toY - fromY), widthPixels
                        )
                    )
                    val fromColumnBehind =
                        if (toColumn > fromColumn) fromColumn + cellsAcross
                        else fromColumn - cellsAcross
                    rivers.add(
                        RiverSegment(
                            fromColumnBehind + HALF_A_CELL, fromY,
                            fromColumnBehind + HALF_A_CELL + reach * (toColumn - fromColumnBehind),
                            fromY + reach * (toY - fromY), widthPixels
                        )
                    )
                    continue
                }

                rivers.add(
                    RiverSegment(
                        fromColumn + HALF_A_CELL, fromY,
                        fromColumn + HALF_A_CELL + reach * (toColumn - fromColumn),
                        fromY + reach * (toY - fromY), widthPixels
                    )
                )
            }
        }

        // Flow arrows on a coarse lattice, so the density stays legible whatever the map
        // resolution. Square on the sheet rather than in cells: a lattice as many rows apart as
        // columns would stand twice as close north-south as east-west on the drawn map.
        val flow = ArrayList<FlowArrow>()
        var flowArrowReachPixels = 1f
        if (options.view.showsFlow) {
            val cellsDown = world.height
            val arrowsAcross =
                if (options.view == MapView.WIND) WIND_ARROWS_ACROSS else CURRENT_ARROWS_ACROSS
            val pitchColumns = (cellsAcross / arrowsAcross).coerceAtLeast(CLOSEST_ARROWS_CELLS)
            val pitchPixels = pitchColumns * geometry.pixelsPerCellAcross
            val pitchRows = (pitchPixels / geometry.pixelsPerCellDown).coerceAtLeast(1)
            flowArrowReachPixels = pitchPixels * HALF_A_CELL
            val cellWidthMetres = world.config.scale.cellWidthKm(cellsAcross) * METRES_PER_KM
            val cellHeightMetres = world.config.scale.cellHeightKm(cellsDown) * METRES_PER_KM
            var row = pitchRows / 2
            while (row < cellsDown) {
                var column = pitchColumns / 2
                while (column < cellsAcross) {
                    val cell = row * cellsAcross + column
                    if (options.view == MapView.CURRENTS) {
                        if (!world.sea.isLand[cell]) {
                            val eastwardMps = world.ocean.velocityX.data[cell]
                            val southwardMps = world.ocean.velocityY.data[cell]
                            val speedMps =
                                kotlin.math.sqrt(eastwardMps * eastwardMps + southwardMps * southwardMps)
                            if (speedMps > STILLEST_DRAWN_CURRENT_MPS) {
                                // A ground velocity is a different number of cells a second on
                                // each axis, so each is converted by its own cell's length.
                                flow.add(
                                    arrowOnTheSheet(
                                        column, row,
                                        (eastwardMps / cellWidthMetres).toFloat(),
                                        (southwardMps / cellHeightMetres).toFloat(),
                                        geometry, currentStrength(speedMps), CURRENT_ARROW_INK
                                    )
                                )
                            }
                        }
                    } else {
                        // The wind is a vector: a zonal direction and a slant across the latitude
                        // lines. Drawn as one arrow, so the three circulation cells read as the
                        // cells they are — trades spiralling in toward the equator, westerlies
                        // carrying poleward — rather than as three stripes of east and west.
                        //
                        // Drawn from the unclamped wind, converted per axis as the currents are:
                        // the march's slant is clamped to one row a column, which would set every
                        // arrow where the clamp binds on the grid's diagonal. A cell with no wind
                        // at all has no direction there, and takes the march's.
                        val eastwardMps = world.climate.windEastwardMps.data[cell]
                        val southwardMps = world.climate.windSouthwardMps.data[cell]
                        val calm = eastwardMps == 0f && southwardMps == 0f
                        val eastward =
                            if (calm) world.climate.windDirection[cell].toFloat()
                            else (eastwardMps / cellWidthMetres).toFloat()
                        val southward =
                            if (calm) world.climate.windMeridional.data[cell]
                            else (southwardMps / cellHeightMetres).toFloat()
                        // Inked by the march's zonal direction, which is the wind's own sign and
                        // calls a wind with no zonal part westerly, as the arrows always have.
                        val ink =
                            if (world.climate.windDirection[cell] > 0) WESTERLY_ARROW_INK
                            else EASTERLY_ARROW_INK
                        flow.add(
                            arrowOnTheSheet(
                                column, row, eastward, southward, geometry, WIND_ARROW_STRENGTH,
                                ink
                            )
                        )
                    }
                    column += pitchColumns
                }
                row += pitchRows
            }
        }

        val glyphs = ArrayList<LandmarkGlyph>()
        // Purely a fraction of the sheet, so a glyph covers the same share of the picture at every
        // size — unlike the river pen beside it, which is a share of the sheet with a floor.
        val glyphRadiusPixels =
            (sheetWidthPixels / GLYPH_RADII_ACROSS_MAP).coerceAtLeast(SMALLEST_GLYPH_PIXELS)
        if (options.showLandmarks && !options.view.showsFlow) {
            world.landmarks.landmarks.forEach { landmark ->
                glyphs.add(
                    LandmarkGlyph(
                        x = (landmark.cell % cellsAcross) + HALF_A_CELL,
                        y = (landmark.cell / cellsAcross) + HALF_A_CELL,
                        radius = glyphRadiusPixels,
                        shape = shapeFor(landmark.kind),
                        fill = options.style.glyph(colorFor(landmark.kind))
                    )
                )
            }
        }

        val coast =
            if (options.showCoastline) {
                // Round the open sea: a channel too narrow for two shores is drawn as the water
                // it is, and the coast runs across its mouth. See [NarrowSea].
                Shoreline.of(CoastLine.of(world), geometry, sheet)
            } else {
                emptyList()
            }

        return MapOverlay(
            sheet = geometry,
            rivers = rivers,
            riversDrawn = drawnRivers.size,
            openLakeWater =
                if (skipInLakes && rivers.isNotEmpty()) openWaterRuns(world) else FloatArray(0),
            coastline = coast,
            landmarks = glyphs,
            flow = flow,
            flowArrowReachPixels = flowArrowReachPixels,
            graticule =
                if (options.showGraticule) {
                    Graticule.of(geometry.widthPixels, geometry.heightPixels)
                } else null,
            scaleBar = if (sheet.carriesScaleBar) placedScaleBar(geometry) else null,
            riverColor = options.style.river,
            coastColor = withAlpha(options.style.coastline, options.style.coastlineStrength),
            coastWidth = coastPenPixels(sheetWidthPixels),
            graticuleColor = withAlpha(options.style.coastline, GRATICULE_INK_STRENGTH),
            graticuleWidth = RiverPen.HAIRLINE_PIXELS,
            marginInk = options.style.coastline,
            marginPaper = options.style.paper,
            glyphOutline = if (glyphs.isEmpty()) UNSTYLED_GLYPH_OUTLINE else options.style.coastline,
            glyphOutlineWidth =
                if (glyphs.isEmpty()) THINNEST_LINE_PIXELS
                else (glyphRadiusPixels * GLYPH_OUTLINE_SHARE_OF_RADIUS)
                    .coerceAtLeast(THINNEST_LINE_PIXELS)
        )
    }

    /** [MapOverlay.openLakeWater]: each row's runs of open lake water, as left, top, right, bottom. */
    private fun openWaterRuns(world: WorldMap): FloatArray {
        val cellsAcross = world.width
        val open = world.rivers.lakes.openWater
        val runs = ArrayList<Float>()
        for (row in 0 until world.height) {
            var column = 0
            while (column < cellsAcross) {
                if (!open[row * cellsAcross + column]) {
                    column++
                    continue
                }
                val start = column
                while (column < cellsAcross && open[row * cellsAcross + column]) column++
                runs.add(start.toFloat())
                runs.add(row.toFloat())
                runs.add(column.toFloat())
                runs.add((row + 1).toFloat())
            }
        }
        return runs.toFloatArray()
    }

    /**
     * A flow arrow at the centre of the cell at [column], [row], pointing where a flow of
     * [eastward] columns and [southward] rows goes on the sheet.
     *
     * Both flows are handed over in the grid's own units — cells a second along each axis, or for
     * a calm cell's wind the march's slant in rows per column — so a step of the flow is that many
     * columns and rows, and on the sheet it is that many of each axis's pixels.
     */
    private fun arrowOnTheSheet(
        column: Int,
        row: Int,
        eastward: Float,
        southward: Float,
        geometry: SheetGeometry,
        strength: Float,
        ink: Int
    ): FlowArrow {
        val acrossPixels = eastward * geometry.pixelsPerCellAcross
        val downPixels = southward * geometry.pixelsPerCellDown
        val length = sqrt(acrossPixels * acrossPixels + downPixels * downPixels)
        return FlowArrow(
            column + HALF_A_CELL, row + HALF_A_CELL,
            acrossPixels / length, downPixels / length, strength, ink
        )
    }

    /**
     * The scale bar, tucked into the sheet's bottom-left corner clear of the margin figures, in
     * the sheet's own pixels.
     *
     * Above the row a graticule puts its longitude figures on and to the right of the column it
     * puts its latitudes in, so a sheet drawn with the graticule on and one drawn with it off put
     * the bar in the same place and neither writes anything over anything else. The bar is the
     * longest round distance that fits a quarter of the sheet's width at the sheet's one scale,
     * which is the scale along the equator, and its label says so ([MapScale.printedBarLabel]).
     */
    internal fun placedScaleBar(geometry: SheetGeometry): PlacedScaleBar {
        val figure = Graticule.labelHeightPixels(
            geometry.widthPixels.toFloat() * Graticule.DEGREES / DEGREES_OF_LONGITUDE
        )
        val bar = MapScale.longestBarThatFits(
            MapScale.kilometresPerPixel(geometry, 1f),
            geometry.widthPixels.toFloat()
        )
        return PlacedScaleBar(
            bar = bar,
            x = figure * MARGIN_FIGURES_CLEARED,
            y = geometry.heightPixels - figure * MARGIN_FIGURES_CLEARED,
            figureHeightPixels = figure,
            label = MapScale.printedBarLabel(bar)
        )
    }

    /**
     * How heavily the traced coast is stroked, in sheet pixels, on a sheet [sheetWidthPixels]
     * wide.
     *
     * The raster's one inked cell of coast on the sheet the stroke was matched on, so that
     * turning the stroke on sharpens the coast rather than doubling it; held as a share of the
     * sheet from there — the reasoning [RiverPen] gives for the river pen — so a plate twice as
     * large carries a coast twice as heavy, with a floor of one whole pixel because below that a
     * line is a gray suggestion rather than a coast. See [COAST_SHARE_OF_MAP_WIDTH].
     */
    internal fun coastPenPixels(sheetWidthPixels: Int): Float =
        (sheetWidthPixels * COAST_SHARE_OF_MAP_WIDTH).coerceAtLeast(1f)

    /** See [COAST_SHARE_OF_MAP_WIDTH]. */
    private const val COAST_MATCHED_SHEET_PIXELS = 2048

    /**
     * One pixel of a sheet [COAST_MATCHED_SHEET_PIXELS] wide: the sheet the pen was matched on
     * (docs/DESIGN_LEDGER.md, F14), where a cell was one pixel and the pen one cell.
     *
     * That sheet was the 2048-column world's, cells 5.9 km wide drawn a cell to a pixel. On square
     * cells a cell is one pixel of the sheet at every size and the same sheet is the 1024-row
     * world's, 2048 by 1024 cells of 5.9 km, so the match holds there to the pixel; on the 4096
     * pixels of a 2048-row world the pen is two pixels over a one-pixel coast, as a plate twice as
     * large carries it.
     */
    private const val COAST_SHARE_OF_MAP_WIDTH = 1f / COAST_MATCHED_SHEET_PIXELS

    /**
     * Half a cell, in cell coordinates: the offset from a cell's index to its centre.
     *
     * Everything the overlay describes is placed at cell *centres*, because that is where the
     * raster puts a cell's colour; a river drawn through cell corners would run half a cell north
     * and west of the water it is meant to be.
     */
    private const val HALF_A_CELL = 0.5f

    /**
     * How many arrows the wind and current lattices lay across the map.
     *
     * Wind is a smooth zonal field and says all it has to say in twenty-two arrows a row; the
     * currents turn round every gyre and need twice that again before the pattern reads. Packed
     * any tighter than this either becomes a carpet.
     */
    private const val WIND_ARROWS_ACROSS = 22
    private const val CURRENT_ARROWS_ACROSS = 48

    /**
     * How close two arrows may ever be, in cells.
     *
     * At six cells an arrow and its head still have a cell of paper round them. It only binds on a
     * small map: a 128 world would otherwise put the currents' forty-eight arrows two cells apart.
     */
    private const val CLOSEST_ARROWS_CELLS = 6

    /**
     * The slowest current that still gets an arrow, in metres a second: a millimetre, 86 metres a
     * day.
     *
     * A gyre's interior moves at a few millimetres a second (the Sverdrup flow), so this drops only
     * a gyre's dead centre and the corners of enclosed seas, where the direction is numerical noise:
     * an arrow there points somewhere definite and means nothing.
     */
    private const val STILLEST_DRAWN_CURRENT_MPS = 1e-3f

    /**
     * The current drawn at full strength, in metres a second: the Gulf Stream's core, the fastest
     * of Earth's great currents at the surface.
     */
    private const val FULL_STRENGTH_CURRENT_MPS = 1f

    /** Metres in a kilometre, for the cell lengths the arrows are converted by. */
    private const val METRES_PER_KM = 1_000.0

    /**
     * How strongly a current's arrow is drawn, 0 to 1, on a logarithmic scale from
     * [STILLEST_DRAWN_CURRENT_MPS] to [FULL_STRENGTH_CURRENT_MPS].
     *
     * Logarithmic because the currents span three decades of speed, a gyre's interior at
     * millimetres a second and its western boundary at a metre, and a linear fade would leave every
     * arrow but the boundary currents' invisible.
     */
    private fun currentStrength(speedMps: Float): Float =
        (kotlin.math.ln(speedMps / STILLEST_DRAWN_CURRENT_MPS) /
            kotlin.math.ln(FULL_STRENGTH_CURRENT_MPS / STILLEST_DRAWN_CURRENT_MPS)).coerceIn(0f, 1f)

    /**
     * How strongly a wind arrow is drawn.
     *
     * Flat, unlike a current's, because the strength a front end fades an arrow by is a *speed* and
     * the wind view carries direction rather than speed — the belts are told apart by the arrow
     * colours below. Short of 1 so the wind still reads as lighter than the strongest current.
     */
    private const val WIND_ARROW_STRENGTH = 0.85f

    /** Near-white, so a current reads over the whole anomaly ramp, warm end and cold. */
    private const val CURRENT_ARROW_INK = 0xFFF2F6FA.toInt()

    /** Cool for the eastward belts, warm for the westward, so the three cells read at a glance. */
    private const val WESTERLY_ARROW_INK = 0xFF7FC0F0.toInt()
    private const val EASTERLY_ARROW_INK = 0xFFF0A860.toInt()

    /**
     * How big a landmark marker is: how many of its radii fit across the map, and its floor in
     * output pixels.
     *
     * A hundred and ninety radii across the sheet puts about a dozen marker widths across a
     * continent, which is where a marker is a mark on the map rather than a symbol competing with
     * it. Purely a share of the width, unlike the river pen beside it: a marker stands for a thing
     * on the ground rather than being a stroke of the nib, so it grows with the sheet. The floor is
     * two pixels, below which a triangle and a diamond are the same four dots.
     */
    private const val GLYPH_RADII_ACROSS_MAP = 190f
    private const val SMALLEST_GLYPH_PIXELS = 2f

    /** A glyph's outline, as a share of its radius: heavy enough to read over a busy ground. */
    private const val GLYPH_OUTLINE_SHARE_OF_RADIUS = 0.28f

    /** The finest stroke a front end is ever asked for. Below one pixel a line is a grey hint. */
    private const val THINNEST_LINE_PIXELS = 1f

    /**
     * How fast a lake darkens with the water standing over its bed, per unit of relative
     * elevation.
     *
     * A twelfth of the height field's land range, which at the generator's default 6,000 m of
     * relief is 500 m of water: a lake that deep is drawn in [MapStyle.lakeDeep] outright and
     * everything shallower is somewhere between the two. Off the water *above the bed* rather than
     * off the filled surface, because an endorheic lake stands below the brim the fill raised its
     * basin to and reading the fill would draw a shallow desert lake as if it were full.
     */
    private const val DARKEST_LAKE_PER_UNIT_DEPTH = 12f

    /**
     * How far a realm's or a people's colour is let down toward the relief beneath it.
     *
     * Three tenths keeps the mountains showing through, so a political map still reads as a map of
     * somewhere rather than as a flat chart, and leaves seven tenths of the fill — which is what
     * `ClearStyleTest` measures the colour-blind set's separations over.
     */
    internal const val REALM_RELIEF_BLEED = 0.3f

    /**
     * Over how many cell widths of [config]'s grid the Plates view's color gives way to what the
     * nearest boundary builds: [PLATE_BOUNDARY_FADE_KM] on the ground, so the fade covers the same
     * country on every grid. Read by both rasters, the device's as a uniform.
     */
    internal fun plateBoundaryFadeCells(config: WorldGenConfig): Float =
        config.cellsFor(PLATE_BOUNDARY_FADE_KM)

    /**
     * How far from a plate boundary the Plates view is still colored by what the boundary builds,
     * in kilometers on the ground, so the view says which pair of crusts met rather than only
     * where they met.
     *
     * The twelve cells the view faded over while the fade was counted in cells, as the ground they
     * cover on the application's grid: twelve cells of 19.6 km.
     */
    private const val PLATE_BOUNDARY_FADE_KM = 235.0

    /** How firmly a realm border is inked over the ground it crosses, where the style has no pen. */
    private const val BORDER_INK_STRENGTH = 0.75f

    /**
     * How firmly the graticule is inked, against the coast's own strength.
     *
     * A graticule is a reference grid and not a feature: it has to be findable and must never be
     * mistaken for a coast or a border, so it is drawn in the same ink at a third of the weight.
     */
    private const val GRATICULE_INK_STRENGTH = 0.34f

    /** How many figure-heights in from the corner the scale bar sits. See [placedScaleBar]. */
    private const val MARGIN_FIGURES_CLEARED = 3.2f

    private const val DEGREES_OF_LONGITUDE = 360

    /**
     * The glyph outline on a map with no glyphs on it.
     *
     * Kept because [MapOverlay.glyphOutline] has always carried a value whether or not there were
     * landmarks to outline, and a front end may read it either way.
     */
    private const val UNSTYLED_GLYPH_OUTLINE = 0xFF241C14.toInt()

    /** [color] at [strength] of its opacity, for ink laid over a finished raster. */
    private fun withAlpha(color: Int, strength: Float): Int {
        val alpha = (255f * strength.coerceIn(0f, 1f)).toInt()
        return (color and 0x00FFFFFF) or (alpha shl 24)
    }

    /**
     * How much of a river's course to draw: every vertex up to [vertexCount], with the last
     * segment run only [lastFraction] of the way to its far end.
     */
    private class DrawnCourse(val vertexCount: Int, val lastFraction: Float)

    /**
     * A course cut back so that the ink stops at the shoreline instead of pooling beyond it.
     *
     * A traced course ends *in* the water: the last cell is the sea cell, or the open-water cell,
     * that the last cell on land drains into, kept so the line reaches the water rather than
     * stopping a step short of it. Drawn literally that puts the centre of the stroke a whole cell
     * past the coast, and the round cap that blends one cell-long segment into the next then adds
     * half a stroke on top of that. Under the five-pixel pen that preceded this the ink reached
     * about three pixels past the shoreline — a blob of river sitting on the open sea. See
     * docs/DESIGN_LEDGER.md, F15, for the per-seed figures.
     *
     * A round cap centred half a stroke back from the shore, on the other hand, is tangent to it:
     * the last pixel of the stroke is the shoreline pixel and the sea takes over with no seam. So
     * the course is walked back from the shore — which is the edge between the last cell on land
     * and the water, half a step past that cell's centre — until half a stroke has been given up,
     * and the stroke ends there. Every vertex closer than that goes, because a round cap at a
     * vertex within half a stroke of the shore would cross it just as the end cap did.
     *
     * A course that ends anywhere but the water the map draws is a tributary stopping on the trunk
     * it joins, on land or in a drowned valley too narrow to be drawn as sea, and is left whole.
     *
     * Walked in sheet pixels, which is what the pen is measured in: a step east is
     * [SheetGeometry.pixelsPerCellAcross] pixels of the sheet and a step south
     * [SheetGeometry.pixelsPerCellDown], so half a stroke is given up along the ground the river
     * actually crosses on the drawn map.
     */
    private fun trimmedAtTheShore(
        world: WorldMap,
        river: River,
        sheet: SheetGeometry,
        runThrough: BooleanArray
    ): DrawnCourse {
        val cells = river.cells
        val whole = DrawnCourse(cells.size, 1f)
        if (cells.size < 3) return whole
        val mouth = cells[cells.size - 1]
        val lastOnLand = cells.size - 2
        if (!RiverSelection.endsInDrawnWater(world, mouth, runThrough)) return whole

        val halfStrokePixels =
            RiverPen.widthPixels(river.widthRatio[lastOnLand], sheet.widthPixels, world.config.scale.worldWidthKm) / 2f
        val toTheShorePixels = stepPixels(cells[lastOnLand], mouth, sheet) / 2f
        if (toTheShorePixels >= halfStrokePixels) {
            // The stroke ends on the last step, between that cell's centre and the shoreline.
            return DrawnCourse(
                cells.size, (toTheShorePixels - halfStrokePixels) / (2f * toTheShorePixels)
            )
        }

        var owedPixels = halfStrokePixels - toTheShorePixels
        var vertex = lastOnLand
        while (vertex > 0) {
            val stepPixels = stepPixels(cells[vertex - 1], cells[vertex], sheet)
            if (owedPixels <= stepPixels) {
                return DrawnCourse(vertex + 1, (stepPixels - owedPixels) / stepPixels)
            }
            owedPixels -= stepPixels
            vertex--
        }
        // A course shorter than its own pen: leave it whole rather than draw a dot. It takes a
        // headwater-length reach carrying a trunk's water, which the widths make near impossible.
        return whole
    }

    /**
     * Distance between two cells' centres on the true-shape sheet, in its pixels, across the
     * east-west seam if need be.
     */
    private fun stepPixels(from: Int, to: Int, sheet: SheetGeometry): Float {
        val cellsAcross = sheet.cellsAcross
        var columns = to % cellsAcross - from % cellsAcross
        if (columns > cellsAcross / 2) columns -= cellsAcross
        if (columns < -cellsAcross / 2) columns += cellsAcross
        val rows = to / cellsAcross - from / cellsAcross
        val acrossPixels = (columns * sheet.pixelsPerCellAcross).toFloat()
        val downPixels = (rows * sheet.pixelsPerCellDown).toFloat()
        return sqrt(acrossPixels * acrossPixels + downPixels * downPixels)
    }

    /** Shape carries the kind, so the map stays readable in greyscale and without a legend. */
    private fun shapeFor(kind: LandmarkKind): GlyphShape = when (kind) {
        LandmarkKind.MONSTER_LAIR, LandmarkKind.HAZARD -> GlyphShape.TRIANGLE
        LandmarkKind.RESOURCE -> GlyphShape.DIAMOND
        LandmarkKind.DUNGEON, LandmarkKind.RUIN -> GlyphShape.SQUARE
        LandmarkKind.WONDER, LandmarkKind.SANCTUARY -> GlyphShape.CIRCLE
    }

    private fun colorFor(kind: LandmarkKind): Int = when (kind) {
        LandmarkKind.MONSTER_LAIR -> 0xFFB4443A.toInt()
        LandmarkKind.HAZARD -> 0xFFD8862E.toInt()
        LandmarkKind.DUNGEON -> 0xFF4A3B63.toInt()
        LandmarkKind.RUIN -> 0xFF8C8175.toInt()
        LandmarkKind.RESOURCE -> 0xFFC8A63C.toInt()
        LandmarkKind.WONDER -> 0xFF3E9C8F.toInt()
        LandmarkKind.SANCTUARY -> 0xFFE8E2D0.toInt()
    }

    /**
     * The water on the two views that colour land by who holds it.
     *
     * Ordinarily the shared ocean ramp, because these views are about the land and their sea is
     * only the shape around it — and because a political map that changed colour with the style
     * would make twelve political maps out of one. Two styles are exceptions, and
     * [MapStyle.ownsPoliticalGround] says why.
     */
    private fun politicalSea(style: MapStyle, relative: Float): Int =
        if (style.ownsPoliticalGround) style.ocean(-relative) else MapPalette.ocean(-relative)

    /** The relief the realm colour is blended toward, from the same style-or-shared rule. */
    private fun politicalLand(style: MapStyle, relative: Float): Int =
        if (style.ownsPoliticalGround) style.land(relative) else MapPalette.land(relative)

    /**
     * The colour a cell starts as, before the relief, the air, the engraving and the coast.
     *
     * [isobathInterval] is the depth between contours as a fraction of the field's own range, or 0
     * on the views and styles that draw none, and [flattestSlope] the gradient below which the sea
     * floor is a plain and carries none.
     */
    private fun baseColor(
        world: WorldMap,
        sheet: SheetGeometry,
        view: MapView,
        style: MapStyle,
        cell: Int,
        isobathInterval: Float,
        flattestSlope: Float,
        isobathStencil: Int
    ): Int {
        val isLand = world.sea.isLand[cell]
        val relative = world.sea.relativeElevation.data[cell]
        val sheetX = (cell % world.width) * sheet.pixelsPerCellAcross
        val sheetY = (cell / world.width) * sheet.pixelsPerCellDown

        return when (view) {
            MapView.FANTASY ->
                if (!isLand) {
                    val water = style.ocean(-relative)
                    if (isobathInterval <= 0f) {
                        water
                    } else {
                        val contour = seaContour(
                            world, sheet, cell, -relative, isobathInterval, flattestSlope,
                            isobathStencil
                        )
                        MapPalette.blend(water, style.coastline, style.isobathInk * contour)
                    }
                } else {
                    // The hypsometric tint carries the shape and the climate bends it — a desert is
                    // sand at any height, frozen ground is pale, a wood is dark. On top of that goes
                    // the wash of biome colour the style has always had. How much of either gets
                    // through is most of what separates one style from another.
                    val biome = world.climate.biome[cell]
                    if (style.climateTint <= 0f) {
                        style.ground(relative, 0f, 0f, 0f, biome)
                    } else {
                        style.ground(
                            relative,
                            ClimateTint.drynessAt(world, cell),
                            ClimateTint.coldnessAt(world, cell),
                            ClimateTint.canopyAt(world, cell),
                            biome
                        )
                    }
                }

            MapView.POLITICAL -> {
                val owner = world.nations.nationId[cell]
                when {
                    !isLand -> politicalSea(style, relative)
                    owner == NationResult.UNCLAIMED -> style.wilderness
                    else -> MapPalette.blend(
                        style.realmFill(owner, sheetX, sheetY),
                        politicalLand(style, relative),
                        REALM_RELIEF_BLEED
                    )
                }
            }

            MapView.CULTURES -> {
                val people = world.cultures.cultureId[cell]
                when {
                    !isLand -> politicalSea(style, relative)
                    people == CultureResult.UNSETTLED -> style.wilderness
                    // The same bleed as the political map, so the two read as the same world seen
                    // two ways rather than as two unrelated charts.
                    else -> MapPalette.blend(
                        style.peopleFill(people, sheetX, sheetY),
                        politicalLand(style, relative),
                        REALM_RELIEF_BLEED
                    )
                }
            }

            MapView.ELEVATION ->
                if (isLand) MapPalette.land(relative) else MapPalette.ocean(-relative)

            MapView.BIOMES -> MapPalette.biome(world.climate.biome[cell])

            MapView.TEMPERATURE -> MapPalette.temperature(world.climate.temperature.data[cell])

            MapView.SUMMER_TEMPERATURE ->
                MapPalette.temperature(world.climate.julyTemperature.data[cell])

            MapView.WINTER_TEMPERATURE ->
                MapPalette.temperature(world.climate.januaryTemperature.data[cell])

            MapView.RAINFALL ->
                if (isLand) MapPalette.precipitation(world.climate.precipitation.data[cell])
                else RAINFALL_SEA

            MapView.SUMMER_RAINFALL ->
                if (isLand) MapPalette.precipitation(world.climate.julyHalfPrecipitation.data[cell])
                else RAINFALL_SEA

            MapView.WINTER_RAINFALL ->
                if (isLand) MapPalette.precipitation(world.climate.januaryHalfPrecipitation.data[cell])
                else RAINFALL_SEA

            MapView.PLATES -> {
                val plateColor = MapPalette.plate(world.plates.plateId[cell])
                // Toward the boundaries the plate colour gives way to what that boundary builds,
                // so the view says which pair of crusts met rather than only where they met.
                val awayFromBoundary = (world.plates.boundaryDistance.data[cell] /
                    plateBoundaryFadeCells(world.config)).coerceIn(0f, 1f)
                MapPalette.blend(
                    MapPalette.boundaryClass(world.plates.nearestBoundaryClass[cell]),
                    plateColor,
                    awayFromBoundary
                )
            }

            MapView.CURRENTS ->
                if (isLand) CURRENTS_LAND
                else MapPalette.temperatureAnomaly(world.ocean.anomaly.data[cell])

            // Land and sea have to stay apart, or the arrows sit on undifferentiated ground. The
            // belts themselves are carried by the arrow colours; tinting the ground as well only
            // costs the land/sea contrast the arrows are read against.
            MapView.WIND ->
                if (isLand) {
                    MapPalette.blend(
                        WIND_LAND_LOW, WIND_LAND_HIGH,
                        world.sea.relativeElevation.data[cell].coerceIn(0f, 1f)
                    )
                } else {
                    WIND_SEA
                }

            MapView.NORMALS -> {
                val normal =
                    world.terrain.normals.normalAt(cell % world.width, cell / world.width)
                // A normal runs -1..1 on each axis and a channel runs 0..255, which is what the
                // half-and-half is: the flat ground of an unlit normal map comes out mid-grey.
                argb(
                    ((normal[0] * 0.5f + 0.5f) * 255).toInt(),
                    ((normal[1] * 0.5f + 0.5f) * 255).toInt(),
                    ((normal[2] * 0.5f + 0.5f) * 255).toInt()
                )
            }
        }
    }

    /**
     * How strongly this sea pixel takes the contour ink.
     *
     * The line's width is held in pixels of the sheet rather than in metres of depth, so the
     * arithmetic needs to know how fast the floor falls here — a central difference over [stencil]
     * cells each way, divided by the distance it spans, then put on the ground and carried to the
     * depth one pixel of the sheet covers. Over a stencil rather than between neighbours, for the
     * reason [Isobaths.slopeStencil] gives.
     *
     * Internal rather than private so that `IsobathTest` holds its own measurement to this one on a
     * generated world instead of trusting a copy of it.
     */
    internal fun seaContour(
        world: WorldMap,
        sheet: SheetGeometry,
        cell: Int,
        depth: Float,
        interval: Float,
        flattestSlope: Float,
        stencil: Int
    ): Float = seaContour(
        world.sea.relativeElevation, world.config.cellHeightInCellWidths,
        sheet.pixelsPerCellAcross, cell, depth, interval, flattestSlope, stencil, world.sea.isLand
    )

    /**
     * [seaContour] on a bare [elevation] field whose rows are [cellHeightInCellWidths] as tall as
     * its columns are wide, and whose columns are [pixelsPerCellAcross] pixels of the sheet wide:
     * what the raster draws, on a sea floor `IsobathTest` can make. The floor reads [isLand]'s land
     * at the waterline ([GroundDifference]); a null [isLand] is a floor with no shore.
     */
    internal fun seaContour(
        elevation: FloatField,
        cellHeightInCellWidths: Double,
        pixelsPerCellAcross: Int,
        cell: Int,
        depth: Float,
        interval: Float,
        flattestSlope: Float,
        stencil: Int,
        isLand: BooleanArray? = null
    ): Float {
        val cellsAcross = elevation.width
        val column = cell % cellsAcross
        val row = cell / cellsAcross
        val perCell = 1f / (2f * stencil)
        val eastward =
            (GroundDifference.groundAt(elevation, isLand, column + stencil, row, false) -
                GroundDifference.groundAt(elevation, isLand, column - stencil, row, false)) * perCell
        val southward = GroundDifference.acrossTheRows(
            GroundDifference.groundAt(elevation, isLand, column, row + stencil, false) -
                GroundDifference.groundAt(elevation, isLand, column, row - stencil, false),
            row, stencil, elevation.height
        ) * perCell
        // Per cell width of ground, both for whether the floor is a plain and, over the pixels a
        // cell width spans on the true-shape sheet, for the line's width there: a pixel of the
        // sheet is the same ground either way, so one slope on the ground serves both.
        val southwardOnTheGround = southward / cellHeightInCellWidths.toFloat()
        val slopeOnTheGround = sqrt(eastward * eastward + southwardOnTheGround * southwardOnTheGround)
        val slopePerPixel = slopeOnTheGround / pixelsPerCellAcross
        return Isobaths.ink(depth, slopePerPixel, slopeOnTheGround, interval, flattestSlope)
    }

    /**
     * Inks every cell, land and water alike, by its distance on the sheet to the shoreline
     * [CoastLine] traces round the open sea ([NarrowSea.banks]): a channel too narrow for two
     * shores is left as water, and the line runs across its mouth.
     */
    private fun drawCoastline(world: WorldMap, sheet: SheetGeometry, style: MapStyle, pixels: IntArray) {
        val cellsAcross = world.width
        val coast = CoastLine.of(world)
        for (cell in pixels.indices) {
            val ink = coast.inkAt(cell % cellsAcross, cell / cellsAcross, sheet.pixelsPerCellAcross, sheet.pixelsPerCellDown)
            if (ink > 0f) pixels[cell] = MapPalette.blend(pixels[cell], style.coastline, style.coastlineStrength * ink)
        }
    }

    /**
     * Marks a cell whenever the realm to its east or south differs. Only land-to-land transitions
     * count, so a realm's coastline is left to the coastline pass rather than being outlined twice.
     *
     * A [plan] means the style draws with a pen, and a pen draws a boundary as a dotted line: the
     * cells that qualify are broken up by [Engraving.borderDot] and the ones that survive take the
     * border colour outright rather than three quarters of it.
     */
    private fun drawBorders(
        world: WorldMap,
        style: MapStyle,
        plan: EngravingPlan?,
        pixels: IntArray
    ) {
        val cellsAcross = world.width
        val cellsDown = world.height
        val owner = world.nations.nationId
        val land = world.sea.isLand

        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                if (!land[cell]) continue
                val toTheEast = row * cellsAcross + (column + 1) % cellsAcross
                val toTheSouth =
                    if (row + 1 < cellsDown) (row + 1) * cellsAcross + column else cell

                val differs = (land[toTheEast] && owner[toTheEast] != owner[cell]) ||
                    (land[toTheSouth] && owner[toTheSouth] != owner[cell])
                if (!differs) continue
                if (plan == null) {
                    pixels[cell] =
                        MapPalette.blend(pixels[cell], style.border, BORDER_INK_STRENGTH)
                } else if (Engraving.borderDot(plan.sheetX(column), plan.sheetY(row), plan)) {
                    pixels[cell] = MapPalette.blend(pixels[cell], style.border, 1f)
                }
            }
        }
    }

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
}
