package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.model.WorldScale
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.CultureResult
import com.cartogenesis.worldgen.pipeline.LakeResult
import com.cartogenesis.worldgen.pipeline.NationResult

/**
 * Somewhere other than the CPU to draw the map's pixels.
 *
 * The same shape as [com.cartogenesis.worldgen.pipeline.ErosionAccelerator], and for the same
 * reason: [MapRasterizer.rasterize] is a pure function of a cell and its immediate neighbours, run
 * once per pixel, and at export sizes there are tens of millions of pixels. A 4096 export spends a
 * quarter of a minute on arithmetic that a graphics card does in a fraction of a second.
 *
 * The implementation lives with the front end that has the platform's graphics API. It is handed a
 * [RasterRecipe] rather than a [com.cartogenesis.worldgen.model.WorldMap], so it needs no knowledge
 * of the pipeline's types and no access to the palette's internals: the recipe is every colour,
 * every lever and every per-cell field the raster reads, flattened for upload.
 *
 * Returning null is a normal outcome, not an error path — no device, no driver, a grid that will not
 * fit — and the caller falls back to the CPU, which remains the reference. So is *declining*: an
 * accelerator that has not implemented some view or pass must return null for it rather than draw
 * something else.
 */
interface RasterAccelerator {

    /** Shown to the user, so it should name the actual device where that is knowable. */
    val name: String

    /**
     * Renders [recipe] and returns ARGB pixels, row-major, `width * height` long — the same buffer
     * [MapRasterizer.rasterize] would have returned — or null to fall back to the CPU.
     *
     * Not expected to match the CPU bit for bit. The colour arithmetic is integer and can be made
     * to agree exactly, but the hillshade is a square root and a divide, and hardware is under no
     * obligation to round either the way a JVM does. A channel out by one at a truncation boundary
     * is the expected difference; anything a person could see is a bug.
     *
     * Suspending for the same reason the erosion seam is: a WebGPU implementation hands back
     * promises for its device and for every read of a buffer, and Kotlin/Wasm cannot block on one.
     */
    suspend fun rasterize(recipe: RasterRecipe): IntArray?
}

/**
 * Which view a recipe draws.
 *
 * Deliberately not [MapView.ordinal]. A shader written against ordinals would keep compiling and
 * start lying the day someone reorders the enum; these numbers are fixed here, and the mapping in
 * [RasterRecipe.of] is an exhaustive `when`, so a new view breaks the build until it is given one.
 */
object RasterView {
    const val FANTASY = 0
    const val POLITICAL = 1
    const val CULTURES = 2
    const val ELEVATION = 3
    const val BIOMES = 4
    const val TEMPERATURE = 5
    const val RAINFALL = 6
    const val PLATES = 7
    const val CURRENTS = 8
    const val WIND = 9
    const val NORMALS = 10
}

/**
 * Everything needed to draw one map, with nothing left to look up.
 *
 * Flat on purpose. Every colour is a packed ARGB int, every lever a float, and every per-cell field
 * a primitive array an upload can take as it stands — most of them the pipeline's own arrays,
 * handed over without copying. The three that are copies ([land], [biome], and the little colour
 * tables) are copies because the pipeline holds them as types no graphics API can read: a
 * `BooleanArray`, an array of enum objects, and a function of an id.
 *
 * The A and B of [scalarA], [indexA] and [colorsA] are the shader's own buffer names
 * (`ScalarA`, `IndexA`, `ColorsA` in `GpuRaster.SOURCE`) and stay as they are, so the two sides of
 * the upload can be read against each other line for line. What each slot carries depends on the
 * view rather than on its name, which is what the table below is for.
 *
 * The seasonal temperature and rainfall views collapse into one [RasterView] each, because they
 * differ only in which field lands in [scalarA]. Which fields are populated depends on the view:
 *
 * | view      | scalarA            | scalarB | indexA  | indexB         | biome |
 * |-----------|--------------------|---------|---------|----------------|-------|
 * | fantasy   | ground dryness     | ground coldness | - | -            | yes   |
 * | satellite | lowland, low bytes | lowland, top byte | surface | surface climate | zone byte |
 * | political | -                  | -       | realm   | -              | -     |
 * | peoples   | -                  | -       | people  | -              | -     |
 * | elevation | -                  | -       | -       | -              | -     |
 * | biomes    | -                  | -       | -       | -              | yes   |
 * | temperature | degrees C        | -       | -       | -              | -     |
 * | rainfall  | 0..1               | -       | -       | -              | -     |
 * | plates    | boundary distance  | -       | plate   | boundary class | -     |
 * | currents  | anomaly, degrees C | -       | -       | -              | -     |
 * | wind      | -                  | -       | -       | -              | -     |
 * | normals   | slope x            | slope y | -       | -              | -     |
 *
 * The satellite view also carries its surface's terrain in [colorsB], a packed word a cell
 * rather than a color table: the one int buffer that view leaves free. Its lowland word
 * ([SatelliteSurface.lowland]) rides in [scalarA] and [scalarB], its low three bytes and its top
 * byte, and [scalarB] carries the canopy word's two bytes ([SatelliteSurface.canopy]) above that
 * top byte, each float holding an integer under 2^24 and so exact; [colorsA] is [SatelliteGround.COLOR_TABLE], the
 * palette followed by the floats of its linear-light tables; and [biome] carries the surface's
 * zone byte ([SatelliteSurface.zone]) instead of a biome, on this view only: the satellite ground
 * reads no biome, and the slot's one other reader, the ice stipple, is a line-art style's.
 *
 * [elevation] and [land] are always present: the relief shading, the coastline pass and half the
 * views read them.
 *
 * Built by [of] from a world. The constructor is open only so that a test can put an accelerator
 * through a picture no generator would produce — a grid far larger than a world that fits in
 * memory, say — and not because anything else should be assembling one by hand.
 */
class RasterRecipe(
    /** Columns of the grid, which is also the width of the raster in colours: one a cell. */
    val width: Int,
    /** Rows of the grid. */
    val height: Int,
    /**
     * How many pixels of the true-shape sheet a cell covers east-west and north-south
     * ([SheetGeometry]). The raster is still one colour a cell; these say where on the sheet a
     * cell asks its patterns — the hatch, the hachures, the stipple, the rulings, the dotted
     * border — and how wide a sheet pixel is when an isobath is held to its width.
     */
    val pixelsPerCellAcross: Int,
    val pixelsPerCellDown: Int,
    val view: Int,

    // ---- per-cell fields ----
    /** Elevation relative to the shoreline: positive on land, negative at sea. */
    val elevation: FloatArray,
    /**
     * [LAND] where the cell is land, [OPEN_SEA] at sea, and [NARROW_SEA] on sea that the coast
     * treats as a bank rather than a shore ([NarrowSea]). One byte a cell, so an upload can pack
     * four to a word; carried in this byte rather than a field of its own because the device has
     * no binding left to give it (see [shoreDistance]).
     */
    val land: ByteArray,
    /**
     * Biome ordinal per cell, as an index into [biomeColors]; on the satellite view the surface's
     * zone byte instead ([SatelliteSurface.zone]), read as an unsigned byte.
     */
    val biome: ByteArray?,
    val scalarA: FloatArray?,
    val scalarB: FloatArray?,
    /** An id per cell, negative where there is none, indexing [colorsA]. */
    val indexA: IntArray?,
    val colorsA: IntArray?,
    val indexB: IntArray?,
    val colorsB: IntArray?,
    /** Realm per cell, for the border pass. The same array as [indexA] on the political view. */
    val nation: IntArray?,
    /** Lake id per cell, [LakeResult.NO_LAKE] where there is no standing water. */
    val lakeId: IntArray?,
    /** Water-surface elevation per lake id. */
    val lakeSurface: FloatArray?,

    // ---- the style, unpacked ----
    val oceanRamp: IntArray,
    val landRamp: IntArray,
    /** The unstyled ramps the diagnostic views use, which ignore the style on purpose. */
    val plainOceanRamp: IntArray,
    val plainLandRamp: IntArray,
    /**
     * The water and the relief the political and peoples views read.
     *
     * The plain ramps for every style but the two that paint their own political ground — see
     * [MapStyle.ownsPoliticalGround]. Carried as two more ramps rather than as a flag, so the
     * device is still only looking colours up and the shader has no idea which style it is drawing.
     */
    val politicalOceanRamp: IntArray = plainOceanRamp,
    val politicalLandRamp: IntArray = plainLandRamp,
    /**
     * How many colours the realm set holds, or 0 where there is no declared set.
     *
     * Non-zero means each further turn of the cycle is hatched: see [MapStyle.hatched], of which
     * the shader's copy is the other half.
     */
    val realmSetSize: Int = 0,
    /** How far a hatch stroke is dragged toward [coastline]. */
    val hatchStrength: Float = MapStyle.HATCH_STRENGTH,
    val temperatureRamp: IntArray,
    val precipitationRamp: IntArray,
    val biomeColors: IntArray,
    /**
     * How much of each cell's ground is under a closed canopy, or null where nothing reads it.
     *
     * The world's own vegetation density, a field the size of the map rather than the table per
     * biome it was until W4: a density is a continuous function of the water balance and the
     * growing season, and a table could only give every cell of a biome the same answer. See
     * [ClimateTint.canopyAt].
     *
     * It shares a device binding with [shoreDistance] — see the note there — and the two are never
     * both present.
     */
    val vegetation: FloatArray?,
    val paper: Int,
    val biomeWash: Float,
    val biomeMuting: Float,
    /** How far the land ramp follows the climate. See [MapStyle.climateTint]. */
    val climateTint: Float,
    /**
     * How black the depth contours run, and how far apart they are as a fraction of the elevation
     * field's own range. See [Isobaths]. The interval depends on the world's metre scale, which is
     * why it travels rather than being a constant on the device, and so does the gradient below
     * which the floor is a plain and carries no contour at all.
     */
    val isobathInk: Float,
    val isobathInterval: Float,
    val isobathFlattestSlope: Float,
    /** How far the central difference that measures the floor's fall reaches, in cells. */
    val isobathSlopeStencil: Int,
    val lake: Int,
    val lakeDeep: Int,
    val coastline: Int,
    val coastlineStrength: Float,
    /**
     * The meters [elevation]'s 1 stands for on land and its -1 at sea, so the coast can put the
     * waterline between two cells by their altitudes as [CoastLine] does: the two halves of the
     * field are on different rulers, and a straight line through the raw field would put it in
     * another place.
     */
    val highestLandMeters: Float = WorldScale().highestLandMetres,
    val deepestOceanMeters: Float = WorldScale().deepestOceanMetres,
    val border: Int,
    val wilderness: Int,
    val reliefStrength: Float,
    val lineArt: Boolean,
    val inkGain: Float,
    /**
     * How big each mark of the engraving is, in sheet pixels, or null where the style does not
     * engrave. Built once here so neither path can derive a different pitch from the same grid.
     */
    val engraving: EngravingPlan? = null,
    /**
     * Euclidean distance in sheet pixels from every cell to the nearest dry land, or null where
     * nothing reads it.
     *
     * The engraving's coastal vignette and its ruled lake water are both drawn from it. Computed on
     * the processor and uploaded rather than recomputed on the device, for the same reason the
     * colour tables are: a distance field solved twice would put the vignette's lines a pixel apart
     * and the two pictures would no longer be the same picture.
     *
     * **It shares a device binding with [vegetation].** A compute shader is guaranteed only
     * sixteen shader-storage blocks by the OpenGL specification, `GpuRaster` declares sixteen, and
     * a seventeenth would compile on this machine's driver and fail on the next reader's — which
     * is a silent fall back to the processor for the rest of that reader's life. Both fields are
     * one float a cell, and they are never both live: the shore distance is built only for a
     * [lineArt] style, the vegetation only for a style whose [climateTint] is above zero, and the
     * only line-art style sets that tint to zero. The `init` block below refuses a recipe that
     * carries both rather than leaving the invariant as a remark.
     */
    val shoreDistance: FloatArray? = null,
    /**
     * Which entry of [biomeColors] is ice, so the engraving can stipple it, or -1 where the biome
     * is not uploaded.
     */
    val iceBiome: Int = -1,
    /** Whether the sea and the lakes are engraved. False on the views whose water carries data. */
    val engraveWater: Boolean = false,

    // ---- the fixed colours the diagnostic views carry ----
    val rainfallSea: Int,
    val currentsLand: Int,
    val windLandLow: Int,
    val windLandHigh: Int,
    val windSea: Int,
    val anomalyMid: Int,
    val anomalyWarm: Int,
    val anomalyCold: Int,

    // ---- which passes run ----
    val hillshade: Boolean,
    /** Light the relief from one lamp rather than from the sky. See [RenderOptions.singleLamp]. */
    val singleLamp: Boolean,
    /**
     * How far the relief's central differences are exaggerated. Scales with resolution, because
     * at four times the grid a step covers a quarter of the ground.
     */
    val slopeScale: Float,
    /**
     * Where the sky's horizon is sampled round a cell, on the ground: the offsets and distances
     * `ReliefShading` itself reads, worked out once so the shader samples the same cells. Its
     * reach scales with resolution too, and for the opposite reason: it measures the country
     * rather than the sheet.
     */
    val reliefHorizon: ReliefHorizon,
    /**
     * How tall a row is as a fraction of how wide a column is: what turns a difference down a
     * column into a slope on the ground, for the relief, the hachures and the plain under the
     * isobaths alike. See `ReliefShading`, drawn for the ground.
     */
    val cellHeightInCellWidths: Float,
    /**
     * The median illumination over ordinary country, which every lit cell is divided by.
     *
     * Carried rather than copied into the shader, and that is the whole point of it being here.
     * It is a *measurement* — see `ReliefShading.ORDINARY_GROUND` — so it moves whenever the
     * ground does, and it has moved five times: 0.936, 0.9318, 0.9582, 0.9421, 0.9473. Every one
     * of those was a change to a Kotlin constant that a second, identical constant in the GLSL had
     * to be talked into following, and at I1 it was not: the shader kept 0.9582 through two
     * re-derivations and `GpuRasterTest` found a third of the map two or three levels out. A
     * number that is re-measured cannot be written down twice, so now it is written down once and
     * handed over with the rest of the recipe.
     */
    val ordinaryGround: Float,
    val showLakes: Boolean,
    val showCoastline: Boolean,
    val showBorders: Boolean,
    /**
     * The sky the relief is lit under: how much of its light is diffuse, and how bright it is
     * along each of the eight bearings of the ground, east first and round through south.
     *
     * Carried for the reason [ordinaryGround] is: both come from `ReliefShading.HAZE`, which is
     * re-derived whenever the ground's contrast moves, and a shader that held its own copy would be
     * left behind by the first re-derivation. The processor's own figures, so the two agree to the
     * bit; [skyBrightnessTotal] is their sum as the processor takes it.
     */
    val skyDiffuseShare: Float = ReliefShading.DAYLIGHT.diffuseShare,
    val skyBrightness: FloatArray = ReliefShading.DAYLIGHT.brightness,
    val skyBrightnessTotal: Float = ReliefShading.DAYLIGHT.brightnessTotal,
    /**
     * Whether the fantasy view's land is painted from its surface ([MapStyle.satellite]).
     *
     * When it is, [indexA] carries [SatelliteSurface.composition], [indexB]
     * [SatelliteSurface.climate], [colorsB] [SatelliteSurface.terrain], [scalarA]
     * [SatelliteSurface.lowland], [vegetation] the living cover and [colorsA]
     * [SatelliteGround.COLOR_TABLE], and the figures below are the ones
     * [SatelliteGround.groundColor] unpacks the bytes with and where in the table its linear-light
     * tables start: handed over rather than written into the shader a second time, for the reason
     * [ordinaryGround] is.
     */
    val satellite: Boolean = false,
    val satelliteStreakContrast: Float = SatelliteGround.STREAK_CONTRAST,
    val satelliteSandStreak: Float = SatelliteGround.SAND_STREAK,
    val satelliteUnitPerByte: Float = SatelliteGround.UNIT_PER_BYTE,
    val satelliteUnitPerStreakByte: Float = SatelliteGround.UNIT_PER_STREAK_BYTE,
    val satelliteStreakZeroByte: Int = SatelliteGround.STREAK_ZERO_BYTE,
    val satelliteLinearSlot: Int = SatelliteGround.LINEAR_TABLE_SLOT,
    val satelliteStepSlot: Int = SatelliteGround.STEP_TABLE_SLOT,
    val satelliteClosurePerCover: Float = SatelliteGround.CLOSURE_PER_COVER,
    val satelliteOpenForestCover: Float = SatelliteGround.OPEN_FOREST_COVER,
    val satelliteTreesPerCover: Float = SatelliteGround.TREES_PER_COVER,
    /**
     * The share of a floodplain the river's woodland covers, the surface's own
     * ([SatelliteSurface.woodlandShareOfFloodplain]): the same float the processor multiplies by,
     * in the same order.
     */
    val satelliteWoodlandShareOfFloodplain: Float = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN,
    /**
     * The share of a floodplain the river's woodland covers where the year is arid, the surface's
     * own ([SatelliteSurface.aridWoodlandShareOfFloodplain]), carried as the humid share is.
     */
    val satelliteAridWoodlandShareOfFloodplain: Float = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN,
    /** The zone byte's zero and its unit per step ([SatelliteSurface.zone]), which [biome] carries on this view. */
    val satelliteZoneZeroByte: Int = SatelliteGround.ZONE_ZERO_BYTE,
    val satelliteUnitPerZoneByte: Float = SatelliteGround.UNIT_PER_ZONE_BYTE
) {

    init {
        require(vegetation == null || shoreDistance == null) {
            "vegetation and shoreDistance share one device binding and cannot both be uploaded"
        }
        require(pixelsPerCellAcross >= 1 && pixelsPerCellDown >= 1) {
            "a cell of $pixelsPerCellAcross x $pixelsPerCellDown sheet pixels"
        }
        require(
            engraving == null || (engraving.pixelsPerCellAcross == pixelsPerCellAcross &&
                engraving.pixelsPerCellDown == pixelsPerCellDown)
        ) { "the engraving was planned for another sheet than the one this recipe draws on" }
    }


    companion object {

        /** How a packed word splits between two floats: its low three bytes, and its top byte. */
        private const val LOW_THREE_BYTES = 0xFFFFFF
        private const val TOP_BYTE_SHIFT = 24

        /** Where the canopy word's two bytes sit in the second float: above the lowland word's top byte. */
        private const val CANOPY_SHIFT = 8

        /** The values [land] carries a cell as. The shader reads the same three numbers. */
        const val OPEN_SEA: Byte = 0
        const val LAND: Byte = 1
        const val NARROW_SEA: Byte = 2

        /**
         * The shading's own median, for a caller that builds a recipe by hand rather than through
         * [of] — `GpuRasterTest`'s synthetic world is the one there is.
         *
         * `ReliefShading` is internal to this module, so without this the one place outside it
         * that needs the figure would have to write the number down again, which is the habit
         * [ordinaryGround] exists to break.
         */
        val ORDINARY_GROUND: Float get() = ReliefShading.ordinaryGround

        /**
         * The relief's horizon for a grid whose cells are [cellWidthKm] wide and whose rows are
         * [cellHeightInCellWidths] as tall as its columns are wide, for a caller that builds a
         * recipe by hand, on the terms [ORDINARY_GROUND] is offered.
         */
        fun reliefHorizon(cellWidthKm: Double, cellHeightInCellWidths: Double): ReliefHorizon =
            ReliefHorizon.of(ReliefShading.opennessStep(cellWidthKm), cellHeightInCellWidths)

        /**
         * The relief's exaggeration over a central difference on cells [cellWidthKm] wide, for a
         * caller that builds a recipe by hand, on the same terms.
         */
        fun slopeScale(cellWidthKm: Double): Float = ReliefShading.slopeScale(cellWidthKm)

        /**
         * Describes what [MapRasterizer.rasterize] would draw, or null if this world and these
         * options cannot be described — which today means only a world missing a field the view
         * needs. The `when` over [MapView] is exhaustive, so a view added later stops the build
         * here rather than silently rendering as something else.
         */
        fun of(world: WorldMap, options: RenderOptions): RasterRecipe? {
            val cellsAcross = world.width
            val cellsDown = world.height
            val cellCount = cellsAcross * cellsDown
            val sheet = SheetGeometry.of(world)
            val style = options.style
            val view = options.view

            val land = ByteArray(cellCount)
            val isLand = world.sea.isLand
            val narrow = NarrowSea.of(world)
            for (cell in 0 until cellCount) {
                land[cell] = when {
                    isLand[cell] -> LAND
                    narrow[cell] -> NARROW_SEA
                    else -> OPEN_SEA
                }
            }

            var biomes: ByteArray? = null
            var scalarA: FloatArray? = null
            var scalarB: FloatArray? = null
            var indexA: IntArray? = null
            var colorsA: IntArray? = null
            var indexB: IntArray? = null
            var colorsB: IntArray? = null
            var vegetation: FloatArray? = null
            var woodlandShareOfFloodplain = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN
            var aridWoodlandShareOfFloodplain = SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN

            val viewId = when (view) {
                MapView.FANTASY -> {
                    biomes = biomeOrdinals(world)
                    // The climate's two per-cell numbers, computed here rather than on the device
                    // for the reason the colour tables are: an aridity index solved twice would be
                    // two slightly different deserts. The satellite surface is the same rule
                    // carried further: its wind traces and its drought are bytes before either
                    // path reads them.
                    if (style.satellite) {
                        val surface = SatelliteGround.of(world, options.seasonalCanopy)
                        indexA = surface.composition
                        indexB = surface.climate
                        colorsB = surface.terrain
                        vegetation = surface.cover
                        // The lowland word's low three bytes, and its top byte with the canopy
                        // word's two above it: each under 2^24, so a float carries each exactly.
                        scalarA = FloatArray(cellCount) { (surface.lowland[it] and LOW_THREE_BYTES).toFloat() }
                        scalarB = FloatArray(cellCount) {
                            ((surface.lowland[it] ushr TOP_BYTE_SHIFT) or (surface.canopy[it] shl CANOPY_SHIFT)).toFloat()
                        }
                        colorsA = SatelliteGround.COLOR_TABLE
                        // The biome's byte slot carries the zone byte on this style alone: the
                        // satellite ground never reads a biome, and the one other reader of the
                        // slot, the engraving's ice stipple, is drawn only by a line-art style.
                        biomes = ByteArray(cellCount) { surface.zone[it].toByte() }
                        woodlandShareOfFloodplain = surface.woodlandShareOfFloodplain
                        aridWoodlandShareOfFloodplain = surface.aridWoodlandShareOfFloodplain
                    } else if (style.climateTint > 0f) {
                        scalarA = ClimateTint.drynessField(world)
                        scalarB = ClimateTint.coldnessField(world)
                        vegetation = ClimateTint.canopyField(world)
                    }
                    RasterView.FANTASY
                }

                MapView.POLITICAL -> {
                    indexA = world.nations.nationId
                    colorsA = colourTable(indexA) { style.realm(it) }
                    RasterView.POLITICAL
                }

                MapView.CULTURES -> {
                    indexA = world.cultures.cultureId
                    colorsA = colourTable(indexA) { style.people(it) }
                    RasterView.CULTURES
                }

                MapView.ELEVATION -> RasterView.ELEVATION

                MapView.BIOMES -> {
                    biomes = biomeOrdinals(world)
                    RasterView.BIOMES
                }

                MapView.TEMPERATURE -> {
                    scalarA = world.climate.temperature.data
                    RasterView.TEMPERATURE
                }

                MapView.SUMMER_TEMPERATURE -> {
                    scalarA = world.climate.julyTemperature.data
                    RasterView.TEMPERATURE
                }

                MapView.WINTER_TEMPERATURE -> {
                    scalarA = world.climate.januaryTemperature.data
                    RasterView.TEMPERATURE
                }

                MapView.RAINFALL -> {
                    scalarA = world.climate.precipitation.data
                    RasterView.RAINFALL
                }

                MapView.SUMMER_RAINFALL -> {
                    scalarA = world.climate.julyHalfPrecipitation.data
                    RasterView.RAINFALL
                }

                MapView.WINTER_RAINFALL -> {
                    scalarA = world.climate.januaryHalfPrecipitation.data
                    RasterView.RAINFALL
                }

                MapView.PLATES -> {
                    scalarA = world.plates.boundaryDistance.data
                    indexA = world.plates.plateId
                    colorsA = colourTable(indexA) { MapPalette.plate(it) }
                    indexB = world.plates.nearestBoundaryClass
                    colorsB = colourTable(indexB) { MapPalette.boundaryClass(it) }
                    RasterView.PLATES
                }

                MapView.CURRENTS -> {
                    scalarA = world.ocean.anomaly.data
                    RasterView.CURRENTS
                }

                MapView.WIND -> RasterView.WIND

                MapView.NORMALS -> {
                    scalarA = world.terrain.normals.gradientX.data
                    scalarB = world.terrain.normals.gradientY.data
                    RasterView.NORMALS
                }
            }

            // The engraving reads the ice, so the biome goes up on every view it draws on rather
            // than only on the two that colour by it.
            val engraveWater = style.lineArt && view.styled
            if (engraveWater && biomes == null) biomes = biomeOrdinals(world)

            if (scalarA != null && scalarA.size != cellCount) return null
            if (scalarB != null && scalarB.size != cellCount) return null
            if (indexA != null && indexA.size != cellCount) return null
            if (indexB != null && indexB.size != cellCount) return null

            val showLakes = options.showLakes && view.showsTerrain
            val lakes = world.rivers.lakes
            val lakeId = if (showLakes) lakes.lakeId else null
            val lakeSurface = if (showLakes) {
                FloatArray(lakes.lakes.size) { lakes.lakes[it].surfaceElevation }
            } else null
            if (lakeId != null && lakeId.size != cellCount) return null

            val borders = options.bordersVisible
            val nation = if (borders) world.nations.nationId else null
            if (nation != null && nation.size != cellCount) return null

            return RasterRecipe(
                width = cellsAcross,
                height = cellsDown,
                pixelsPerCellAcross = sheet.pixelsPerCellAcross,
                pixelsPerCellDown = sheet.pixelsPerCellDown,
                view = viewId,
                elevation = world.sea.relativeElevation.data,
                land = land,
                biome = biomes,
                scalarA = scalarA,
                scalarB = scalarB,
                indexA = indexA,
                colorsA = colorsA,
                indexB = indexB,
                colorsB = colorsB,
                vegetation = vegetation,
                nation = nation,
                lakeId = lakeId,
                lakeSurface = lakeSurface,
                oceanRamp = style.oceanRamp,
                landRamp = style.landRamp,
                plainOceanRamp = MapPalette.plainOceanRamp,
                plainLandRamp = MapPalette.plainLandRamp,
                politicalOceanRamp =
                    if (style.ownsPoliticalGround) style.oceanRamp else MapPalette.plainOceanRamp,
                politicalLandRamp =
                    if (style.ownsPoliticalGround) style.landRamp else MapPalette.plainLandRamp,
                realmSetSize = style.realmRamp?.size ?: 0,
                temperatureRamp = MapPalette.temperatureRamp,
                precipitationRamp = MapPalette.precipitationRamp,
                biomeColors = IntArray(Biome.entries.size) { MapPalette.biome(Biome.entries[it]) },

                paper = style.paper,
                biomeWash = style.biomeWash,
                biomeMuting = style.biomeMuting,
                climateTint = if (view == MapView.FANTASY) style.climateTint else 0f,
                isobathInk = if (view == MapView.FANTASY) style.isobathInk else 0f,
                isobathInterval = Isobaths.interval(world.config.scale),
                isobathFlattestSlope =
                    Isobaths.flattestSlope(world.config, cellsAcross, cellsDown),
                isobathSlopeStencil = Isobaths.slopeStencil(world.config.cellWidthKm),
                lake = style.lake,
                lakeDeep = style.lakeDeep,
                coastline = style.coastline,
                coastlineStrength = style.coastlineStrength,
                highestLandMeters = world.config.scale.highestLandMetres,
                deepestOceanMeters = world.config.scale.deepestOceanMetres,
                border = style.border,
                wilderness = style.wilderness,
                reliefStrength = style.reliefStrength,
                lineArt = style.lineArt,
                inkGain = style.inkGain,
                engraving = if (style.lineArt) EngravingPlan(sheet) else null,
                shoreDistance = if (style.lineArt) {
                    ShoreDistance.of(sheet, MapRasterizer.dryLandMask(world, showLakes))
                } else null,
                // No ice to stipple where the slot carries the satellite's zone byte instead.
                iceBiome = if (biomes != null && !style.satellite) Biome.ICE_SHEET.ordinal else -1,
                engraveWater = engraveWater,
                rainfallSea = MapRasterizer.RAINFALL_SEA,
                currentsLand = MapRasterizer.CURRENTS_LAND,
                windLandLow = MapRasterizer.WIND_LAND_LOW,
                windLandHigh = MapRasterizer.WIND_LAND_HIGH,
                windSea = MapRasterizer.WIND_SEA,
                anomalyMid = MapPalette.ANOMALY_MID,
                anomalyWarm = MapPalette.ANOMALY_WARM,
                anomalyCold = MapPalette.ANOMALY_COLD,
                hillshade = options.showHillshade && view != MapView.NORMALS,
                singleLamp = options.singleLamp,
                slopeScale = ReliefShading.slopeScale(world.config.cellWidthKm),
                reliefHorizon = ReliefHorizon.of(
                    ReliefShading.opennessStep(world.config.cellWidthKm), world.config.cellHeightInCellWidths
                ),
                cellHeightInCellWidths = world.config.cellHeightInCellWidths.toFloat(),
                ordinaryGround = ReliefShading.ordinaryGround,
                showLakes = showLakes,
                showCoastline = options.showCoastline,
                showBorders = borders,
                satellite = view == MapView.FANTASY && style.satellite,
                satelliteWoodlandShareOfFloodplain = woodlandShareOfFloodplain,
                satelliteAridWoodlandShareOfFloodplain = aridWoodlandShareOfFloodplain
            )
        }

        private fun biomeOrdinals(world: WorldMap): ByteArray {
            val biome = world.climate.biome
            return ByteArray(biome.size) { cell -> biome[cell].ordinal.toByte() }
        }

        /**
         * One colour per id, so the shader looks a colour up rather than reproducing the palette's
         * hue arithmetic — which would be a second implementation of it, free to drift.
         *
         * Sized from the largest id actually present rather than from the list of realms, plates or
         * peoples, because an id out of range would read off the end of the table on the device,
         * where there is nothing to catch it.
         */
        private inline fun colourTable(ids: IntArray, colour: (Int) -> Int): IntArray {
            var highestId = 0
            for (id in ids) if (id > highestId) highestId = id
            return IntArray(highestId + 1) { id -> colour(id) }
        }
    }
}
