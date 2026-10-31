package com.cartogenesis.cartography

import com.cartogenesis.worldgen.concurrent.parallelChunks
import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.CrustReworking
import com.cartogenesis.worldgen.pipeline.Runoff
import com.cartogenesis.worldgen.pipeline.VegetationDensity
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/**
 * What the ground of each land cell is made of, as a satellite would see it: how much living cover
 * stands on it and, where the cover is thin, which bare surface shows through.
 *
 * Every number here is read off a field the world already keeps, so the variety on the drawn map
 * is the world's own and not a noise laid over it:
 *
 *  - **Living cover** is the vegetation density, `ClimateResult.vegetationDensity`, mixed over the
 *    bare ground as a continuous share rather than a biome's step, and mixed as light mixes, in
 *    linear light: a cell half under forest reflects half the forest's light and half the
 *    ground's. In the grassland-woodland climates it is moved onto the relief, the **scarp
 *    woodland** of the breaks and escarpments the grass fires stop at, its regional mean kept
 *    ([scarpWoodlandCover]); in the boreal openings its open share is moss, shrub and open larch
 *    rather than grass.
 *  - **Weathering** follows the crust's age (`PlateResult.crustAgeMyr`, a craton's 1,500 Myr and
 *    more where nothing deformed it since) on dry ground: young ground pale cream, middle-aged ground pinkish buff, and only
 *    the oldest sand iron red. Where an orogeny reworked part of the crust's record, the protolith's
 *    part and the reworked part each weather by their own age and the two are mixed by the share
 *    reworked (`PlateResult.reworkedShare`), so a belt's stain fades across it as its reworking does. Desert sands redden as an iron-oxide coat grows on grains a
 *    stable dune holds still, so the red is a patch where old crust and a sand sea meet rather
 *    than the color of every shield.
 *  - **Dark stone** (hamada) is dry ground that sheds its sand: a high plateau or rough hill
 *    country, short of the slopes that are all rock.
 *  - **Dark rock** is ground too steep to hold soil, the active belts (crust deformed in the last
 *    few tens of millions of years, at altitude), dry slopes, and the alpine slopes between the tree line and
 *    the snow, where the warmest month is too cold for the cover to close; there the rock breaks
 *    through the cover as well as coloring the ground beneath it.
 *  - **Pale sand** is loose sediment on flat, dry ground: where the erosion stage lowered the
 *    ground less than its region (`PlateResult.height` less `ErosionResult.height`) or the ground
 *    stands in a basin, and where the prevailing wind carries it from uplands upwind that the
 *    erosion wore down more than their region.
 *  - **Pale washes** are the wadi floors, by the ground each drains, and the alluvial fans at the
 *    foot of rough ground.
 *  - **White salt** is the playa floor of a closed basin, `LakeResult.playa`, softened by a
 *    Gaussian a few kilometers across so a pan is not drawn as a block of cells.
 *  - **Wind streaks** are the terrain's own small relief averaged along the prevailing wind
 *    upwind of each cell, so they run with the wind and bend where it bends. They move the sand's
 *    share and the light over all the dry ground.
 *  - **Green corridors** follow the rivers through dry country, as wide as their discharge
 *    makes their valley floors (`RiverResult.flowAccumulation`) and no higher than those floors.
 *  - **Wet ground** is where the drainage gathers more water than the slope can carry away: a
 *    drainage proxy from the ground each cell drains and its runoff over its slope, with the
 *    floodplains along the trunk rivers, drawn where the canopy does not hide it ([lowlandOf]).
 *  - **Straw** is the open cover's cured grass where the drier half of the year brings little of
 *    its rain, and its dormant grass in the months too cool to grow but free of snow; **tundra**
 *    the moss, lichen and peat between the plants above the tree line.
 *  - **River woodland and floodplain forest** follow the floodplains in every climate: the gallery
 *    woodland on the woodland's share of the valley floor where the open ground would be bare, a
 *    share that rises with the drought, and in the tropics the floodplain's forest, lighter than
 *    the canopy about it, under the cover.
 *  - **Seasonal canopy** is the semi-deciduous forest of the rainforest's dry rim, lighter than the
 *    evergreen core, by the dry season's length; a switch ([SatelliteGround.SEASONAL_CANOPY_SHOWN])
 *    turns it off, leaving the canopy one shade.
 *  - **Snow and frost** are the share of the year a cell spends below freezing, from its warmest
 *    and coldest months, masked by a canopy that stands above the snow.
 *
 * Every length is on the ground: distances, slopes, areas and blurs read each row's own east-west
 * step from `GroundFrame`, so a feature near a pole is the size it is near the equator.
 *
 * The fields are worked out once on the processor and handed to both the processor's raster and
 * the graphics card as bytes, for the reason [ClimateTint]'s are: a drought or a wind trace solved
 * twice would be two slightly different deserts, while a byte is the same byte on both sides and
 * the color arithmetic in [groundColor] then agrees exactly.
 */
internal object SatelliteGround {

    /**
     * The surface of every cell of [world], packed for upload and for [groundColor].
     *
     * Sea cells carry zeros: the raster draws the water there and never asks. [seasonalCanopy] is
     * the switch on the seasonal canopy's tone ([SEASONAL_CANOPY_SHOWN]): off, its byte is zero in
     * every cell, which [groundColor] draws as the canopy's one shade to the bit.
     */
    fun of(world: WorldMap, seasonalCanopy: Boolean = SEASONAL_CANOPY_SHOWN): SatelliteSurface =
        of(world, Terms(seasonalCanopy = seasonalCanopy))

    /**
     * Which of the surface's terms are drawn, and at what strength: the product draws [Terms]'s
     * defaults, and the guards and the owner's renders draw a counterfactual with one term off or
     * deliberately broken, every byte that term reaches worked out again from it.
     *
     * [seasonalCanopy] is [SEASONAL_CANOPY_SHOWN]'s switch. [woodlandPerReliefMetre] is the scarp
     * woodland's slope ([WOODLAND_PER_RELIEF_METRE]; zero draws the climate's cover as it stands,
     * a negative one the term's sign flipped), [rebalanceScarpWoodland] whether its local mean is
     * taken off, and [scarpClimateGates] whether it is kept to the grassland's climates or laid on
     * every cell of its density band. [woodlandShareOfFloodplain] is
     * [WOODLAND_SHARE_OF_FLOODPLAIN], the share where the year is humid, and
     * [aridWoodlandShareOfFloodplain] is [ARID_WOODLAND_SHARE_OF_FLOODPLAIN], the share where it is
     * arid; the drawn share runs between them by the drought. At 1 both, the floodplain is wooded
     * and wet over all its share; the humid share at both ends draws the floodplain as it was
     * drawn before the riparian law, to the bit. [droughtOf], when given, replaces each land
     * cell's drought before the byte and the wet read it: a defective drought for the census's
     * control, never the product's. [borealOpenGround] lays [BOREAL_OPEN_GROUND] on the open boreal ground; it is off by
     * default until the fens and lakes of the open boreal are drawn. On Earth the boreal's
     * open ground is unmixed with fens and lakes darker than the forest (wetland 0.009, water
     * 0.004, closed forest 0.013), and the worlds' wet ground does not draw them yet, so the
     * lighter open ground only moved every boreal figure further from Earth's: the finest
     * bands, 62.5-125 / 125-250 / 250-500 km, and the dark share read 0.065 / 0.075 / 0.066 /
     * 0.100 at LT1b and 0.046 / 0.057 / 0.054 / 0.077 with the term on, against Earth's
     * 0.069-0.133 / 0.059-0.125 / 0.054-0.140 / 0.172-0.293. Off, the zone byte's boreal share
     * is zero and the surface is LT1c's without it, to the bit. And
     * [floodplainForestTropicalGate] keeps the floodplain forest to the tropics. [reliefOf], when
     * given, replaces each land cell's relief in meters before the law reads it: a defective
     * relief for the census's control, never the product's. [corridorStrength] is how a corridor
     * narrower than its floor is drawn ([CorridorStrength.AREA] as drawn), and
     * [corridorFloorCells] the floor in cells ([NARROWEST_DRAWN_CORRIDOR_CELLS] as drawn; zero
     * lays every corridor on its channel's own cells, the floor's census control); both reach the
     * floodplain, the riverbank and the wadis alike, through [corridors].
     */
    internal class Terms(
        val seasonalCanopy: Boolean = SEASONAL_CANOPY_SHOWN,
        val woodlandPerReliefMetre: Float = WOODLAND_PER_RELIEF_METRE,
        val rebalanceScarpWoodland: Boolean = true,
        val scarpClimateGates: Boolean = true,
        val woodlandShareOfFloodplain: Float = WOODLAND_SHARE_OF_FLOODPLAIN,
        val aridWoodlandShareOfFloodplain: Float = ARID_WOODLAND_SHARE_OF_FLOODPLAIN,
        val borealOpenGround: Boolean = false,
        val floodplainForestTropicalGate: Boolean = true,
        val reliefOf: ((cell: Int, reliefMetres: Float) -> Float)? = null,
        val droughtOf: ((cell: Int, drought: Float) -> Float)? = null,
        val corridorStrength: CorridorStrength = CorridorStrength.AREA,
        val corridorFloorCells: Float = NARROWEST_DRAWN_CORRIDOR_CELLS
    ) {
        companion object {
            /**
             * None of the scarp woodland, the woodland share of the floodplain, the open boreal
             * ground or the floodplain forest's own tropical gate: the surface as it was drawn
             * before them, to the bit (docs/DESIGN_LEDGER.md, LT1c).
             */
            val WITHOUT_SCARP_SHARE_OR_OPEN_BOREAL: Terms = Terms(
                woodlandPerReliefMetre = 0f, woodlandShareOfFloodplain = 1f, aridWoodlandShareOfFloodplain = 1f,
                borealOpenGround = false, floodplainForestTropicalGate = false
            )

            /**
             * The riparian law off: the humid share at both ends, the floodplain drawn as it was
             * before the law, to the bit (docs/DESIGN_LEDGER.md, LT1d).
             */
            val WITHOUT_RIPARIAN_LAW: Terms = Terms(aridWoodlandShareOfFloodplain = WOODLAND_SHARE_OF_FLOODPLAIN)
        }
    }

    /**
     * How [corridors] draws a corridor narrower than its floor, the corridor spread across the
     * floor's cells. Where the corridor is as wide as its floor or wider it is drawn by its own
     * overlap with each cell and all three are one.
     */
    internal enum class CorridorStrength {
        /**
         * The law's area: the floor's spread is a kernel of unit mass, so the cells a reach
         * crosses carry the corridor's width times the reach's length between them, on every
         * bearing the routing takes and every row ([reachLengthFactorsOf]). As drawn.
         */
        AREA,

        /**
         * The law's share of each channel cell spread over the floor, without the reach's length:
         * exact on a reach along a row or a column, short on a diagonal one, whose cross-flow
         * neighbors two of its channel cells share.
         */
        AREA_PER_CELL,

        /**
         * Fainter by the square root of the corridor's width over the floor's, the drawing as it
         * stood before the law's area, to the bit: the corridor then integrates to the geometric
         * mean of its width and the floor's (docs/DESIGN_LEDGER.md, LT1e-1).
         */
        SQUARE_ROOT
    }

    /** Each land cell's drought ([ClimateTint.droughtAt]) as [terms] draws it, 0 at sea. */
    private fun droughtOf(world: WorldMap, terms: Terms): FloatArray {
        val land = world.sea.isLand
        val hook = terms.droughtOf
        return FloatArray(land.size) { cell ->
            if (!land[cell]) 0f else {
                val drought = ClimateTint.droughtAt(world, cell)
                hook?.invoke(cell, drought) ?: drought
            }
        }
    }

    /** [of] with the terms [terms] names drawn, for the guards' counterfactuals and the owner's renders. */
    internal fun of(world: WorldMap, terms: Terms): SatelliteSurface {
        val seasonalCanopy = terms.seasonalCanopy
        val cellsAcross = world.width
        val cellsDown = world.height
        val cellCount = cellsAcross * cellsDown
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val altitudeMetres = altitudeMetresOf(world)
        val slopeDegrees = slopeDegrees(altitudeMetres, land, frame)

        val smallRelief = smallReliefInRegionalUnits(altitudeMetres, land, frame)
        val sediment = sedimentOf(world, altitudeMetres, frame)
        val traces = upwindTraces(world, smallRelief, sediment.shedMetres, frame)
        val looseMetres = FloatArray(cellCount) { cell ->
            if (land[cell]) sediment.keptMetres[cell] + traces.supplyMetres[cell] else 0f
        }

        // Where sand can lie, spread as the sediment is: a sand sea blankets the low swells and
        // valley sides of the ground beneath it, so it is the region's slope that sheds it and not
        // each valley wall's.
        val flatEnough = FloatField(cellsAcross, cellsDown)
        for (cell in 0 until cellCount) {
            if (!land[cell]) continue
            flatEnough.data[cell] =
                1f - smoothstep(FLAT_GROUND_DEGREES, SAND_SHEDDING_DEGREES, slopeDegrees[cell])
        }
        val flatness = GroundGaussian(frame, SAND_SEA_SPREAD_KM).landAverage(flatEnough, land)

        // How far the dry ground has weathered toward red, by the crust's age and softened by a
        // Gaussian so the hues fade over a few tens of kilometers rather than stopping at the line
        // where one belt's age meets the next. Two stages of one process: a middle-aged surface has
        // gone pinkish buff, and only the oldest has gone iron red. The age is a mixture, and the
        // Gaussian is linear, so the record's apparent age, its reworked share and that share's
        // moment are softened alike and the mixture they make stays one.
        val crustAge = world.plates.crustAgeMyr.copy()
        val reworkedShare = world.plates.reworkedShare.copy()
        val reworkedMoment = world.plates.reworkedMomentMyr.copy()
        val stainSoftening = GroundGaussian(frame, IRON_STAIN_SOFTENING_KM)
        stainSoftening.apply(crustAge)
        stainSoftening.apply(reworkedShare)
        stainSoftening.apply(reworkedMoment)

        val salt = FloatField(cellsAcross, cellsDown)
        for (cell in 0 until cellCount) if (world.rivers.lakes.isPlaya(cell)) salt.data[cell] = 1f
        GroundGaussian(frame, SALT_PAN_SOFTENING_KM).apply(salt)

        val drought = droughtOf(world, terms)
        val drainage = drainageOf(world, frame)
        val riparian = riverCorridors(world, altitudeMetres, frame, terms)
        val washes = wadiAndFanWashes(world, altitudeMetres, slopeDegrees, drainage.catchmentSquareKm, frame, terms)
        val lowland = lowlandOf(
            world, altitudeMetres, slopeDegrees, sediment.regionalAltitudeMetres, drainage, frame, drought,
            terms.woodlandShareOfFloodplain, terms.aridWoodlandShareOfFloodplain, terms
        )
        val drawnCover = scarpWoodlandCover(world, altitudeMetres, lowland, frame, terms)

        val streakScale = streakScaleOf(traces.streak, land, drought)

        val composition = IntArray(cellCount)
        val climate = IntArray(cellCount)
        val terrain = IntArray(cellCount)
        val lowlandWord = IntArray(cellCount)
        val canopyWord = IntArray(cellCount)
        val zone = IntArray(cellCount)
        val cover = FloatArray(cellCount)
        for (cell in 0 until cellCount) {
            if (!land[cell]) continue
            val age = crustAge.data[cell]
            val share = reworkedShare.data[cell]
            val moment = reworkedMoment.data[cell]
            val dry = drought[cell]
            val slope = slopeDegrees[cell]
            val altitude = altitudeMetres.data[cell]
            val warmestMonthC = world.climate.summerTemperature.data[cell]

            val flat = flatness[cell]
            val sand = dry * flat *
                smoothstep(SAND_SHEET_METRES, SAND_SEA_METRES, looseMetres[cell])

            // Red is the oldest sand's: an iron coat grows on grains a stable dune holds still
            // for long enough, while the reg and hamada between the ergs go dark with varnish.
            // Bare ground on the oldest crust takes a little of it, as Australia's gibber does.
            // Each part of the crust's record weathers by its own age, and the two are mixed by the
            // share reworked: a belt's stain fades in as its reworking fades out, never at a line.
            val oldest = CrustReworking.blend(share, moment, age) { smoothstep(OLDEST_UNREDDENED_CRUST_AGE_MYR, FULLY_REDDENED_CRUST_AGE_MYR, it) }
            val blushed = CrustReworking.blend(share, moment, age) { smoothstep(YOUNGEST_BLUSHED_CRUST_AGE_MYR, OLDEST_UNREDDENED_CRUST_AGE_MYR, it) }
            val red = dry * IRON_STAIN_MOST * oldest * (RED_OFF_THE_SAND + (1f - RED_OFF_THE_SAND) * sand)
            val blush = dry * BLUSH_MOST * blushed * (BLUSH_OFF_THE_SAND + (1f - BLUSH_OFF_THE_SAND) * sand)

            // Stone: the dark, varnished lag of ground that sheds its sand rather than holding it:
            // ground the erosion wore down more than its region, by as much as a sand sheet holds,
            // a high plateau, or rough ground short of a slope that is all rock.
            val plateau = smoothstep(PLATEAU_START_METRES, PLATEAU_FULL_METRES, altitude)
            val rough = smoothstep(ROUGH_GROUND_START_DEGREES, BARE_ROCK_SLOPE_START_DEGREES, slope)
            val deflated = smoothstep(0f, SAND_SHEET_METRES, sediment.shedMetres.data[cell])
            val stone = dry * (1f - sand) * max(max(plateau, rough), deflated) * STONE_MOST

            // Rock: slopes too steep to hold soil, the active belts' unweathered ranges, and the
            // alpine slopes above the tree line, where the cold leaves too short a season for
            // the cover to close over the scree.
            val steep = smoothstep(BARE_ROCK_SLOPE_START_DEGREES, BARE_ROCK_SLOPE_FULL_DEGREES, slope)
            // The active belt is the reworked part's: a young belt on old crust keeps its rock.
            val activeBelt = CrustReworking.blend(
                world.plates.reworkedShare.data[cell], world.plates.reworkedMomentMyr.data[cell], world.plates.crustAgeMyr.data[cell]
            ) { 1f - smoothstep(0f, ACTIVE_BELT_CRUST_AGE_MYR, it) } *
                smoothstep(ROCKY_BELT_START_METRES, ROCKY_BELT_FULL_METRES, altitude)
            // Above the tree line the cold, not the slope, keeps the cover open, so any ground too
            // steep to hold loose sediment shows its scree; a flat alpine plain is tundra.
            val alpine = (1f - smoothstep(CLOSED_ALPINE_COVER_C, TREE_LINE_WARMEST_C, warmestMonthC)) *
                smoothstep(SAND_SHEDDING_DEGREES, ROUGH_GROUND_START_DEGREES, slope)
            val drySlope = dry * smoothstep(ROUGH_GROUND_START_DEGREES, BARE_ROCK_SLOPE_FULL_DEGREES, slope)
            val rock = max(max(steep, activeBelt), max(alpine, drySlope))
            // How much of the living cover the rock breaks through: all of it above the tree line,
            // and on slopes past the steepest any soil holds.
            val exposure = max(alpine, steep * STEEP_ROCK_THROUGH_COVER)

            val streak = (traces.streak[cell] / streakScale).coerceIn(-1f, 1f)

            // Snow: the perennial snow above the snow line, where even the warmest month freezes,
            // and the seasonal snow and frost below it, of which a composite built from the
            // clearest days of the year keeps only part, so the alpine rock between the tree line
            // and the snow line shows.
            val frozen = frozenShareOfYear(warmestMonthC, world.climate.winterTemperature.data[cell])
            // The cover as drawn, the climate's with the scarp woodland moved onto the relief: what
            // the snow is masked by, the wet ground opens and the color closes over.
            val livingCover = drawnCover[cell]
            val perennial = 1f - smoothstep(SNOW_LINE_LOW_C, SNOW_LINE_HIGH_C, warmestMonthC)
            val snow = if (world.climate.biome[cell] == Biome.ICE_SHEET) {
                1f
            } else {
                max(perennial, frozen * frozen * SEASONAL_SNOW_SHOWN) * (1f - CANOPY_ABOVE_SNOW * livingCover)
            }

            composition[cell] = pack(red, rock, sand, salt.data[cell])
            climate[cell] = pack((streak + 1f) * HALF, riparian[cell], snow, dry)
            terrain[cell] = pack(stone, dry * washes[cell], blush, exposure)
            val openWet = wetShareOfOpenGround(
                livingCover, exposure, riparian[cell], lowland.wet[cell], lowland.mire[cell]
            )
            lowlandWord[cell] = pack(openWet, lowland.straw[cell], lowland.tundra[cell], lowland.mire[cell])
            // The semi-deciduous tone is the canopy's, so it is carried as the share of the cell the
            // canopy covers: the grass of a dry savanna under the same climate keeps its own tone.
            val seasonal = if (seasonalCanopy) {
                lowland.seasonalShareOfCanopy[cell] * closureOf(livingCover) * (1f - exposure)
            } else {
                0f
            }
            canopyWord[cell] = toByte(lowland.floodplain[cell]) or (toByte(seasonal) shl 8)
            val boreal = if (terms.borealOpenGround) lowland.borealOpenShare[cell] else 0f
            val tropical = if (terms.floodplainForestTropicalGate) lowland.tropical[cell] else 1f
            zone[cell] = zoneByte(tropical, boreal)
            cover[cell] = livingCover
        }
        return SatelliteSurface(
            composition, climate, terrain, cover, lowlandWord, canopyWord, zone,
            terms.woodlandShareOfFloodplain, terms.aridWoodlandShareOfFloodplain
        )
    }

    /**
     * The zone byte of a cell: [ZONE_ZERO_BYTE] where it is neither tropical nor open boreal
     * ground, the tropics' share above it and the open boreal ground's below. The two never meet,
     * the tropics starting at a coldest month of 16 C and the boreal share ending at -1 C, so one
     * byte carries both; where a counterfactual names both, the boreal share is kept.
     */
    private fun zoneByte(tropical: Float, boreal: Float): Int =
        if (boreal > 0f) {
            ZONE_ZERO_BYTE - (boreal.coerceIn(0f, 1f) * ZONE_STEPS).roundToInt()
        } else {
            ZONE_ZERO_BYTE + (tropical.coerceIn(0f, 1f) * ZONE_STEPS).roundToInt()
        }

    /**
     * The living cover each land cell is drawn with: the climate's, `ClimateTint.canopyAt`, with
     * the scarp woodland moved onto the relief, 0 at sea.
     *
     * Grass fires run over flat, continuous fuel and stop at breaks, escarpments and dissected
     * ground, so in the dry plains the trees stand on the ground above its region and the floors
     * and basins between are grass: Wells's (1970) scarp woodlands. At twenty kilometers this is
     * the plains' largest texture, and on Earth's natural Great Plains tree share rises
     * [WOODLAND_PER_RELIEF_METRE] for each meter of the ground above its regional mean. The relief
     * is the altitude's Gaussian average over land at [SCARP_RELIEF_FINEST_KM] less its average at
     * [SCARP_RELIEF_REGION_KM], in meters, a band-pass that matches the filter Earth's slope was
     * measured with (a cell of about 20 km less a 140 km box, whose own spread is 140 km over the
     * square root of twelve), clamped smoothly at [SCARP_RELIEF_MOST_METRES] by a hyperbolic
     * tangent, never a step.
     *
     * The term is laid only where the climate grows a grassland-woodland mosaic: a density band
     * ([SCARP_BAND_OPEN_START] to [SCARP_BAND_CLOSED_END], each edge a smoothstep), outside the
     * tropics and the tundra by the gates the mire and the tundra take, and on the dry side of
     * Koppen's aridity line ([aridityRatioOf], [ARID_RATIO] to [HUMID_RATIO]), which keeps it off
     * the taiga, whose cold steppes share its winters. Inside the band the term's own local mean is
     * taken off it, the band-weighted Gaussian average at [SCARP_RELIEF_REGION_KM] over the band's
     * own ([SCARP_BAND_FLOOR] at the least), so the cover moves within its region and the region's
     * cover stays the climate's; the term is that difference times the band, so it is zero
     * outside the band. Last, the cover may not pass [CLOSED_FOREST_COVER] by the term, nor a cover
     * already past it change, and it stays at or above zero.
     */
    private fun scarpWoodlandCover(
        world: WorldMap,
        altitudeMetres: FloatField,
        lowland: Lowland,
        frame: GroundFrame,
        terms: Terms
    ): FloatArray {
        val land = world.sea.isLand
        val cellCount = land.size
        val density = FloatArray(cellCount) { cell -> if (land[cell]) ClimateTint.canopyAt(world, cell) else 0f }
        val woodlandPerMetre = terms.woodlandPerReliefMetre
        if (woodlandPerMetre == 0f) return density

        val region = GroundGaussian(frame, SCARP_RELIEF_REGION_KM)
        val finest = GroundGaussian(frame, SCARP_RELIEF_FINEST_KM).landAverage(altitudeMetres, land)
        val regional = region.landAverage(altitudeMetres, land)
        val band = FloatField(world.width, world.height)
        val term = FloatField(world.width, world.height)
        for (cell in 0 until cellCount) {
            if (!land[cell]) continue
            val cover = density[cell]
            val inDensityBand = smoothstep(SCARP_BAND_OPEN_START, SCARP_BAND_OPEN_FULL, cover) *
                (1f - smoothstep(SCARP_BAND_CLOSED_START, SCARP_BAND_CLOSED_END, cover))
            val climateGate = if (terms.scarpClimateGates) {
                (1f - lowland.tropical[cell]) * (1f - lowland.tundra[cell]) *
                    (1f - smoothstep(ARID_RATIO, HUMID_RATIO, aridityRatioOf(world, cell)))
            } else {
                1f
            }
            val raw = finest[cell] - regional[cell]
            val reliefMetres = terms.reliefOf?.invoke(cell, raw) ?: raw
            val relief = SCARP_RELIEF_MOST_METRES * tanh(reliefMetres / SCARP_RELIEF_MOST_METRES)
            band.data[cell] = inDensityBand * climateGate
            term.data[cell] = woodlandPerMetre * relief
        }
        val rebalance = if (terms.rebalanceScarpWoodland) {
            val weighted = FloatField(world.width, world.height)
            for (cell in 0 until cellCount) weighted.data[cell] = term.data[cell] * band.data[cell]
            val weightedMean = region.landAverage(weighted, land)
            val bandMean = region.landAverage(band, land)
            FloatArray(cellCount) { cell -> weightedMean[cell] / max(bandMean[cell], SCARP_BAND_FLOOR) }
        } else {
            null
        }
        return FloatArray(cellCount) { cell ->
            if (!land[cell]) {
                0f
            } else {
                val moved = band.data[cell] * (term.data[cell] - (rebalance?.get(cell) ?: 0f))
                max(min(density[cell] + moved, max(density[cell], CLOSED_FOREST_COVER)), 0f)
            }
        }
    }

    /**
     * A cell's year of rain over Koppen's aridity line, as `ClimateStage` classifies by it: under 1
     * the climate is arid (Koppen's B, the desert and the steppe), over it humid; infinite where the
     * line is at or under zero, which no rain can fall short of.
     *
     * The line is the classifier's own, `ClimateStage.koppenAridityThresholdMm`: twenty millimeters
     * a degree of the annual mean, plus [KOPPEN_SUMMER_CONCENTRATED_MM] where the summer half
     * brings [KOPPEN_CONCENTRATION_RATIO] times the winter's and a real wet season, nothing where
     * the winter half does, and [KOPPEN_EVEN_MM] otherwise. Its figures are restated here because a
     * drawing does not change the generator, which keeps them private; `SatelliteStyleTest` holds
     * this copy to the classifier's verdicts cell by cell. The halves are read off the climate's
     * kept fields: their shares of the year from the calendar half-years
     * (`ClimateResult.julyHalfPrecipitation`, clamped where a half passes the reference, a cell
     * far from arid), the year from `precipitationMm`, and the summer half as the one whose month
     * is warmer. [evenMm] is the even year's term, a parameter only for the copy's control.
     */
    internal fun aridityRatioOf(world: WorldMap, cell: Int, evenMm: Float = KOPPEN_EVEN_MM): Float {
        val climate = world.climate
        val annualMm = climate.precipitationMm.data[cell]
        val julyHalf = climate.julyHalfPrecipitation.data[cell]
        val januaryHalf = climate.januaryHalfPrecipitation.data[cell]
        val halves = julyHalf + januaryHalf
        // The year is the mean of its two halves' rates, so the halves together are twice it.
        val julyHalfMm = if (halves > 0f) 2f * annualMm * julyHalf / halves else annualMm
        val januaryHalfMm = 2f * annualMm - julyHalfMm
        val julyIsSummer = climate.julyTemperature.data[cell] >= climate.januaryTemperature.data[cell]
        val summerMm = if (julyIsSummer) julyHalfMm else januaryHalfMm
        val winterMm = if (julyIsSummer) januaryHalfMm else julyHalfMm
        val thresholdMm = koppenAridityThresholdMm(climate.temperature.data[cell], summerMm, winterMm, evenMm)
        return if (thresholdMm <= 0f) Float.POSITIVE_INFINITY else annualMm / thresholdMm
    }

    /** Koppen's aridity line in millimeters, the classifier's ([aridityRatioOf]), with [evenMm] the even year's term. */
    private fun koppenAridityThresholdMm(annualMeanC: Float, summerMm: Float, winterMm: Float, evenMm: Float): Float {
        val summerShare = (summerMm + KOPPEN_SEASON_FLOOR_MM) / (winterMm + KOPPEN_SEASON_FLOOR_MM)
        val winterShare = (winterMm + KOPPEN_SEASON_FLOOR_MM) / (summerMm + KOPPEN_SEASON_FLOOR_MM)
        val concentration = when {
            summerShare >= KOPPEN_CONCENTRATION_RATIO && summerMm >= KOPPEN_CONCENTRATION_FLOOR_MM -> KOPPEN_SUMMER_CONCENTRATED_MM
            winterShare >= KOPPEN_CONCENTRATION_RATIO && winterMm >= KOPPEN_CONCENTRATION_FLOOR_MM -> 0f
            else -> evenMm
        }
        return KOPPEN_ARIDITY_PER_DEGREE_C * annualMeanC + concentration
    }

    /**
     * How much of a cell's open ground is wet, 0 to 1: of what [groundColor] leaves open, the mire
     * the wet ground opened in the canopy, all of it wet, and the wet ground's share, [wet], of the
     * ground that was open already. Worked out once here and packed, so the color reads a share of
     * the open ground and neither side divides.
     */
    private fun wetShareOfOpenGround(
        cover: Float,
        exposure: Float,
        riverbank: Float,
        wet: Float,
        mire: Float
    ): Float {
        val canopy = closureOf(cover) * (1f - exposure)
        val shownBefore = max(canopy, riverbank)
        val shown = max(canopy * (1f - mire), riverbank)
        val open = 1f - shown
        if (open <= 0f) return 0f
        return ((shownBefore - shown) + (1f - shownBefore) * wet) / open
    }

    /**
     * How much of a cell the cover shows over, from its living [cover]: the cover's own share
     * where it is grass and shrub, and more as trees take it over, until a closed forest's
     * ([CLOSED_FOREST_COVER]) reads as all canopy, because the ground between a forest's crowns
     * is its own understory and litter and reads with them. The trees' share is a smoothstep from
     * [OPEN_FOREST_COVER] to [CLOSED_FOREST_COVER], taken by multiplying rather than dividing, as
     * the shader takes it.
     */
    private fun closureOf(cover: Float): Float {
        val trees = ((cover - OPEN_FOREST_COVER) * TREES_PER_COVER).coerceIn(0f, 1f)
        val wooded = trees * trees * (SMOOTHSTEP_THREE - SMOOTHSTEP_TWO * trees)
        return min(cover * (1f + (CLOSURE_PER_COVER - 1f) * wooded), 1f)
    }

    /** The land's altitude above the shoreline in meters, per cell; 0 at sea. */
    private fun altitudeMetresOf(world: WorldMap): FloatField {
        val land = world.sea.isLand
        val relative = world.sea.relativeElevation.data
        val highestLandMetres = world.config.scale.highestLandMetres
        val altitudeMetres = FloatField(world.width, world.height)
        for (cell in land.indices) altitudeMetres.data[cell] = if (land[cell]) relative[cell] * highestLandMetres else 0f
        return altitudeMetres
    }

    /**
     * [lowlandOf] with its inputs worked out from [world], for a reader that asks for the shares
     * alone: the floodplain wooded on [woodlandShareOfFloodplain] where the year is humid and on
     * [aridWoodlandShareOfFloodplain] where it is arid, the drought as [terms] draws it.
     */
    internal fun lowlandOf(
        world: WorldMap,
        woodlandShareOfFloodplain: Float = WOODLAND_SHARE_OF_FLOODPLAIN,
        aridWoodlandShareOfFloodplain: Float = ARID_WOODLAND_SHARE_OF_FLOODPLAIN,
        terms: Terms = Terms()
    ): Lowland {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val altitudeMetres = altitudeMetresOf(world)
        val regional = GroundGaussian(frame, DRAINAGE_REGION_KM).landAverage(altitudeMetres, land)
        return lowlandOf(
            world, altitudeMetres, slopeDegrees(altitudeMetres, land, frame), regional, drainageOf(world, frame), frame,
            droughtOf(world, terms), woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain, terms
        )
    }

    /**
     * The riverbank's corridor share of each land cell as [terms] draws it, 0 to 1, before
     * [RIVERBANK_COVER] scales it and the byte rounds it: what the guards hold to the law
     * ([riverCorridors]).
     */
    internal fun riverbankOf(world: WorldMap, terms: Terms = Terms()): FloatArray {
        val frame = GroundFrame.of(world.config)
        return corridors(world, riverbankHalfWidthsKm(world), altitudeMetresOf(world), frame, null, terms)
    }

    /**
     * The wadi floors' corridor share of each land cell as [terms] draws it, 0 to 1, before
     * [WADI_WASH_MOST] scales it, the fans' wash is laid over it and the drought weighs it: what
     * the guards hold to the law ([wadiAndFanWashes]).
     */
    internal fun wadiOf(world: WorldMap, terms: Terms = Terms()): FloatArray {
        val frame = GroundFrame.of(world.config)
        val catchment = drainageOf(world, frame).catchmentSquareKm
        return corridors(world, wadiHalfWidthsKm(world, catchment), altitudeMetresOf(world), frame, null, terms)
    }

    /** [scarpWoodlandCover] with its inputs worked out from [world]: the living cover a surface drawn with [terms] carries. */
    internal fun drawnCoverOf(world: WorldMap, terms: Terms = Terms()): FloatArray {
        val frame = GroundFrame.of(world.config)
        val altitudeMetres = altitudeMetresOf(world)
        val lowland = lowlandOf(world, terms.woodlandShareOfFloodplain, terms.aridWoodlandShareOfFloodplain, terms)
        return scarpWoodlandCover(world, altitudeMetres, lowland, frame, terms)
    }

    /** The scarp woodland's relief in meters per land cell, before the law clamps it, 0 at sea ([scarpWoodlandCover]). */
    internal fun scarpReliefMetresOf(world: WorldMap): FloatArray {
        val frame = GroundFrame.of(world.config)
        val land = world.sea.isLand
        val altitudeMetres = altitudeMetresOf(world)
        val finest = GroundGaussian(frame, SCARP_RELIEF_FINEST_KM).landAverage(altitudeMetres, land)
        val regional = GroundGaussian(frame, SCARP_RELIEF_REGION_KM).landAverage(altitudeMetres, land)
        return FloatArray(land.size) { cell -> if (land[cell]) finest[cell] - regional[cell] else 0f }
    }

    /**
     * The color of a land cell's ground from its packed [composition], [climate], [terrain],
     * [lowland] and [canopy] and its living [cover], before the relief: the bare ground mixed from
     * its surfaces, the wind's streaks laid over the dry ground, the cover over that where the rock
     * does not break through it, the wet ground and the river woodland where the cover is open, and
     * the snow over everything.
     *
     * The cover shows as a closed canopy from [CLOSED_FOREST_COVER] up, less what the rock breaks
     * through and what saturated ground opens to mire. The bare ground is mixed in sRGB as it always
     * was, the tundra's ground with it, and the cover, the straw and the wet ground over it in
     * linear light, through [LINEAR_OF_BYTE] and back by
     * [SRGB_STEP_OF_LINEAR]'s table, so no power is taken on either side. Every step is a float
     * lerp or a table read in one fixed order and the channel is truncated once at the end, which
     * is what lets the shader's copy (`GpuRaster.satelliteGround`) agree to the bit. A share of zero
     * adds zero to a finite color, so a byte left at zero leaves every channel as the lerps before
     * it made it.
     *
     * [zone] is the zone byte ([ZONE_ZERO_BYTE] for neither): the tropics' share, which keeps the
     * floodplain forest to them, and the open boreal ground's, which turns the open cover's tone
     * from the grass's toward [BOREAL_OPEN_GROUND] before the canopy closes over it.
     * [woodlandShareOfFloodplain] and [aridWoodlandShareOfFloodplain] are the shares of a
     * floodplain the river's woodland covers where the year is humid and where it is arid
     * ([WOODLAND_SHARE_OF_FLOODPLAIN] and [ARID_WOODLAND_SHARE_OF_FLOODPLAIN] as drawn), handed to
     * the card as figures, not bytes; the drawn share runs between them by the drought byte.
     */
    fun groundColor(
        composition: Int,
        climate: Int,
        terrain: Int,
        cover: Float,
        lowland: Int,
        canopy: Int,
        zone: Int,
        woodlandShareOfFloodplain: Float,
        aridWoodlandShareOfFloodplain: Float
    ): Int {
        val shares = sharesOf(
            composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain
        )
        return argb(channel(16, shares), channel(8, shares), channel(0, shares))
    }

    /**
     * The shares [groundColor] mixes a cell's color by, from the same arguments, indexed by
     * [SHOWN], [RIVER_WOODLAND_SHARE] and the rest: what the guards read the law's contributions
     * from, before any channel is truncated.
     */
    private fun sharesOf(
        composition: Int,
        climate: Int,
        terrain: Int,
        cover: Float,
        lowland: Int,
        canopy: Int,
        zone: Int,
        woodlandShareOfFloodplain: Float,
        aridWoodlandShareOfFloodplain: Float
    ): FloatArray {
        val shares = FloatArray(SHARE_COUNT)
        shares[RED] = byteAt(composition, 0) * UNIT_PER_BYTE
        shares[ROCK_SHARE] = byteAt(composition, 1) * UNIT_PER_BYTE
        val sand = byteAt(composition, 2) * UNIT_PER_BYTE
        shares[SALT_SHARE] = byteAt(composition, 3) * UNIT_PER_BYTE
        val streak = (byteAt(climate, 0) - STREAK_ZERO_BYTE) * UNIT_PER_STREAK_BYTE
        val riverbank = byteAt(climate, 1) * UNIT_PER_BYTE
        shares[SNOW_SHARE] = byteAt(climate, 2) * UNIT_PER_BYTE
        val arid = byteAt(climate, 3) * UNIT_PER_BYTE
        shares[ARID] = arid
        shares[STONE] = byteAt(terrain, 0) * UNIT_PER_BYTE
        shares[WASH_SHARE] = byteAt(terrain, 1) * UNIT_PER_BYTE
        shares[BLUSH_SHARE] = byteAt(terrain, 2) * UNIT_PER_BYTE
        val exposure = byteAt(terrain, 3) * UNIT_PER_BYTE
        // A streak is sand drifted along the wind and the ground between laid bare, so it moves
        // how much of the ground is sand as well as how much light comes off it.
        shares[STREAKED_SAND] = (sand * (1f + SAND_STREAK * streak)).coerceIn(0f, 1f)
        shares[STREAK_LIGHT] = 1f + STREAK_CONTRAST * streak * arid
        // Saturated ground outside the tropics is open mire whatever the climate would grow on it.
        val closure = closureOf(cover)
        val mire = byteAt(lowland, 3) * UNIT_PER_BYTE
        val shown = max(closure * (1f - exposure) * (1f - mire), riverbank)
        shares[SHOWN] = shown
        // The arid soil's ochre is a shrubland's, its scattered plants in it; where nothing
        // grows at all the ground is the bare reg's paler gray-buff.
        shares[BARREN] = arid * (1f - cover)
        // The open share of the ground is what cures, what is tundra ground and what shows wet.
        val open = 1f - shown
        shares[TUNDRA_SHARE] = byteAt(lowland, 2) * UNIT_PER_BYTE
        shares[STRAW_SHARE] = byteAt(lowland, 1) * UNIT_PER_BYTE * open
        shares[WET_SHARE] = byteAt(lowland, 0) * UNIT_PER_BYTE
        // The floodplain is wooded in every climate, on its woodland share: its open ground is the
        // river's woodland there, the gallery along the channel, and the valley floor's open cover
        // beside it. The share rises with the drought, because where the river is the only water
        // the valley floor is vegetated far more than the upland about it. Under the cover it is the floodplain's own forest in the tropics alone, the
        // floodplain the mire leaves, by the tropics' share: outside them saturated ground is mire,
        // which the mire byte opens and the wet ground draws, and a dry country's floodplain is
        // neither.
        val zoneByte = zone and 0xFF
        val tropical = max(zoneByte - ZONE_ZERO_BYTE, 0) * UNIT_PER_ZONE_BYTE
        shares[BOREAL_OPEN_SHARE] = max(ZONE_ZERO_BYTE - zoneByte, 0) * UNIT_PER_ZONE_BYTE
        val floodplain = byteAt(canopy, 0) * UNIT_PER_BYTE
        shares[FLOODPLAIN_SHARE] = (floodplain - min(floodplain, mire)) * tropical
        val woodlandShare = woodlandShareOfFloodplain + (aridWoodlandShareOfFloodplain - woodlandShareOfFloodplain) * arid
        shares[RIVER_WOODLAND_SHARE] = floodplain * open * woodlandShare
        shares[SEASONAL_SHARE] = byteAt(canopy, 1) * UNIT_PER_BYTE
        return shares
    }

    /** [groundColor] for one cell of a [SatelliteSurface]. */
    fun groundColor(surface: SatelliteSurface, cell: Int): Int = groundColor(
        surface.composition[cell], surface.climate[cell], surface.terrain[cell], surface.cover[cell],
        surface.lowland[cell], surface.canopy[cell], surface.zone[cell],
        surface.woodlandShareOfFloodplain, surface.aridWoodlandShareOfFloodplain
    )

    /** [sharesOf] for one cell of a [SatelliteSurface]: the shares its color is mixed by. */
    internal fun sharesOf(surface: SatelliteSurface, cell: Int): FloatArray = sharesOf(
        surface.composition[cell], surface.climate[cell], surface.terrain[cell], surface.cover[cell],
        surface.lowland[cell], surface.canopy[cell], surface.zone[cell],
        surface.woodlandShareOfFloodplain, surface.aridWoodlandShareOfFloodplain
    )

    private const val RED = 0
    private const val ROCK_SHARE = 1
    private const val STREAKED_SAND = 2
    private const val SALT_SHARE = 3
    private const val STREAK_LIGHT = 4

    /** Where [sharesOf] keeps the share of the cell the living cover shows over. */
    internal const val SHOWN = 5
    private const val SNOW_SHARE = 6
    private const val ARID = 7
    private const val STONE = 8
    private const val WASH_SHARE = 9
    private const val BLUSH_SHARE = 10
    private const val BARREN = 11
    private const val TUNDRA_SHARE = 12
    private const val STRAW_SHARE = 13
    private const val WET_SHARE = 14
    private const val FLOODPLAIN_SHARE = 15
    /** Where [sharesOf] keeps the river woodland's share of the cell. */
    internal const val RIVER_WOODLAND_SHARE = 16
    private const val SEASONAL_SHARE = 17
    private const val BOREAL_OPEN_SHARE = 18
    private const val SHARE_COUNT = 19

    private fun channel(shift: Int, shares: FloatArray): Int {
        fun of(color: Int): Float = ((color shr shift) and 0xFF).toFloat()
        fun linearOf(color: Int): Float = LINEAR_OF_BYTE[(color shr shift) and 0xFF]
        var soil = of(HUMID_SOIL) + (of(ARID_SOIL) - of(HUMID_SOIL)) * shares[ARID]
        soil += (of(REG) - soil) * shares[BARREN]
        // Above the tree line the ground between the plants is moss, lichen and peat, not soil;
        // the rock, the sand and the salt lie over it as they lie over soil.
        soil += (of(TUNDRA_GROUND) - soil) * shares[TUNDRA_SHARE]
        // The varnished stone first, as the ground the sand lies on; then the sand, then its
        // weathering, pink before red so that an old erg is red and a middle-aged one pink; then
        // the pale washes the floods leave over all of it, the rock and the salt.
        var bare = soil + (of(HAMADA) - soil) * shares[STONE]
        bare += (of(SAND) - bare) * shares[STREAKED_SAND]
        bare += (of(BLUSH) - bare) * shares[BLUSH_SHARE]
        bare += (of(IRON_RED) - bare) * shares[RED]
        bare += (of(WASH) - bare) * shares[WASH_SHARE]
        bare += (of(ROCK) - bare) * shares[ROCK_SHARE]
        bare += (of(SALT) - bare) * shares[SALT_SHARE]
        bare *= shares[STREAK_LIGHT]
        // From here in linear light: the open ground is wet where the drainage makes it so and
        // wooded where a floodplain's groundwater roots trees, the cover's own tone goes from the
        // open to the closed by how much of the ground it covers, so trees thinned on a mire read
        // as the open cover; the open cover is the grass's, or the moss, shrub and open larch of
        // the boreal openings; it is the floodplain's forest along the rivers and the
        // semi-deciduous forest's at the rainforest's dry rim, and cures to straw where it is open;
        // and the cover and the open ground mix by area.
        var ground = linearOfSrgb(bare.coerceIn(0f, BYTE_TOP))
        ground += (linearOf(WET_GROUND) - ground) * shares[WET_SHARE]
        ground += (linearOf(RIVER_WOODLAND) - ground) * shares[RIVER_WOODLAND_SHARE]
        val shown = shares[SHOWN]
        val openCover = linearOf(GREEN_COVER) + (linearOf(BOREAL_OPEN_GROUND) - linearOf(GREEN_COVER)) * shares[BOREAL_OPEN_SHARE]
        var living = openCover + (linearOf(CLOSED_CANOPY) - openCover) * shown
        living += (linearOf(FLOODPLAIN_FOREST) - living) * shares[FLOODPLAIN_SHARE]
        living += (linearOf(SEASONAL_CANOPY) - living) * shares[SEASONAL_SHARE]
        living += (linearOf(STRAW) - living) * shares[STRAW_SHARE]
        ground += (living - ground) * shown
        var drawn = srgbOfLinear(ground)
        drawn += (of(SNOW) - drawn) * shares[SNOW_SHARE]
        return floor(drawn).toInt().coerceIn(0, 255)
    }

    /**
     * An sRGB channel between bytes, as linear light: the table's two nearest entries, lerped. The
     * table is the transfer function's at every byte, so at a whole byte this is exact and between
     * bytes it is the chord, which is within a part in a thousand of the curve.
     */
    private fun linearOfSrgb(srgb: Float): Float {
        val below = min(floor(srgb).toInt(), BYTE_TOP.toInt() - 1)
        val past = srgb - below
        return LINEAR_OF_BYTE[below] + (LINEAR_OF_BYTE[below + 1] - LINEAR_OF_BYTE[below]) * past
    }

    /**
     * Linear light back to an sRGB channel between bytes, the inverse of [linearOfSrgb]: the last
     * byte whose linear value is at or below it, found by halving, and the step past it by the
     * reciprocal [SRGB_STEP_OF_LINEAR] holds, so neither side divides.
     */
    private fun srgbOfLinear(linear: Float): Float {
        val clamped = linear.coerceIn(LINEAR_OF_BYTE[0], LINEAR_OF_BYTE[BYTE_TOP.toInt()])
        var low = 0
        var high = BYTE_TOP.toInt() - 1
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (LINEAR_OF_BYTE[middle] <= clamped) low = middle else high = middle - 1
        }
        return low.toFloat() + (clamped - LINEAR_OF_BYTE[low]) * SRGB_STEP_OF_LINEAR[low]
    }

    /** The top of a channel, 255, as a float. */
    private const val BYTE_TOP = 255f

    /**
     * Each sRGB byte's linear light, 0 to 1, by the sRGB transfer function (IEC 61966-2-1):
     * `c / 12.92` up to 0.04045 and `((c + 0.055) / 1.055)^2.4` above, `c` the byte over 255.
     */
    val LINEAR_OF_BYTE: FloatArray = FloatArray(256) { byte ->
        val unit = byte / 255.0
        (if (unit <= SRGB_LINEAR_KNEE) unit / SRGB_LINEAR_SLOPE else ((unit + SRGB_OFFSET) / (1.0 + SRGB_OFFSET)).pow(SRGB_GAMMA)).toFloat()
    }

    /** The reciprocal of each step of [LINEAR_OF_BYTE], from a byte to the next, in bytes per unit of light. */
    val SRGB_STEP_OF_LINEAR: FloatArray = FloatArray(255) { byte ->
        (1.0 / (LINEAR_OF_BYTE[byte + 1].toDouble() - LINEAR_OF_BYTE[byte].toDouble())).toFloat()
    }

    private const val SRGB_LINEAR_KNEE = 0.04045
    private const val SRGB_LINEAR_SLOPE = 12.92
    private const val SRGB_OFFSET = 0.055
    private const val SRGB_GAMMA = 2.4

    /**
     * The palette in the order the shader reads it from its color table: humid soil, arid soil,
     * iron red, sand, rock, salt, green cover, closed canopy, snow, hamada, blush, wash, reg,
     * straw, tundra ground, wet ground, floodplain forest, seasonal canopy, river woodland, open
     * boreal ground.
     */
    val PALETTE: IntArray
        get() = intArrayOf(
            HUMID_SOIL, ARID_SOIL, IRON_RED, SAND, ROCK, SALT, GREEN_COVER, CLOSED_CANOPY, SNOW,
            HAMADA, BLUSH, WASH, REG, STRAW, TUNDRA_GROUND, WET_GROUND, FLOODPLAIN_FOREST,
            SEASONAL_CANOPY, RIVER_WOODLAND, BOREAL_OPEN_GROUND
        )

    /**
     * What the shader's color table holds: [PALETTE], then [LINEAR_OF_BYTE] and
     * [SRGB_STEP_OF_LINEAR] as their floats' bits, so the card reads the same bits the processor
     * mixes with.
     */
    val COLOR_TABLE: IntArray
        get() = PALETTE + IntArray(LINEAR_OF_BYTE.size) { LINEAR_OF_BYTE[it].toRawBits() } +
            IntArray(SRGB_STEP_OF_LINEAR.size) { SRGB_STEP_OF_LINEAR[it].toRawBits() }

    /** Where [COLOR_TABLE]'s [LINEAR_OF_BYTE] starts, after the twenty colors of [PALETTE], and its [SRGB_STEP_OF_LINEAR]. */
    const val LINEAR_TABLE_SLOT: Int = 20
    const val STEP_TABLE_SLOT: Int = LINEAR_TABLE_SLOT + 256

    /*
     * The colors, from true-color satellite composites — NASA's Blue Marble and its Next
     * Generation monthly mosaics, where a region of the surface fills many pixels of one kind.
     * The bare ground's: the five that `MapStyle.NATURAL` sampled pixel box by pixel box off a Blue
     * Marble view of North America are reused at its measured values and say so; the others are
     * the composites' typical values for regions the North American view does not show, not a
     * fresh measurement. The living cover's, the straw's, the tundra's and the wet ground's are
     * measured: Blue Marble Next Generation's base mosaic for 2004, without its relief shading,
     * decoded to linear light and averaged by ground area over cells about 20 km across at named
     * sites, the month's snow left out (the endmembers of `lowland-texture/earth-endmembers.csv`
     * in this module's tests, which name each site, its months and its land cover).
     */

    /** Bare soil under a humid climate: the Great Basin umber Natural sampled, shaded to 0.8. */
    const val HUMID_SOIL: Int = 0xFF79653B.toInt()

    /** Bare soil under an arid one: the Chihuahua plateau ochre Natural sampled. */
    const val ARID_SOIL: Int = 0xFFAB8455.toInt()

    /**
     * Iron-oxide red: the red center of Australia and the iron-stained ergs of the central
     * Sahara, typical of the composites. Redder than the Colorado Plateau's #C08F61, which is a
     * sandstone country seen through sparse juniper.
     */
    const val IRON_RED: Int = 0xFFB8683C.toInt()

    /** Pale buff and cream: the sand seas of the Sahara and Arabia, typical of the composites. */
    const val SAND: Int = 0xFFDEC496.toInt()

    /** Dark brown-gray rock: the Tibesti, the Hoggar and bare high ranges, typical. */
    const val ROCK: Int = 0xFF5B5146.toInt()

    /** Salt crust: the Salar de Uyuni and the Chott el Djerid, near white and a little warm. */
    const val SALT: Int = 0xFFE6E2D8.toInt()

    /**
     * Herbaceous cover at full density in its growing season: the grass itself, since
     * [groundColor] lays the bare ground between the plants by the share the cover leaves open.
     * The mean in linear light of four grasslands where the Copernicus land cover is herbaceous on
     * nine tenths of each cell or more, with cropland and built-up land at most a twentieth, water
     * and wetland at most a twentieth and the slope at most a degree: the Flint Hills and Osage
     * tallgrass in May and June (#39461E), the Llanos of the Apure and Meta in their rains, June to
     * October (#373A19), the South Sudan plains, July to October (#3B441D), and the Bateke
     * plateau's grasslands, November to April (#2D3B15). Each reflects more green than red, as a
     * closed sward does and soil does not; the Nebraska Sand Hills (#5B5636) and the Serengeti in
     * its rains (#545230) reflect more red, their sand and soil showing between the grass, and are
     * left out for that. Luminance 0.045, Earth's olive. Unmasked pasture in the English Midlands,
     * the Humid Pampa and Canterbury reads within a sixth of it (1.11, 1.14 and 0.84 times).
     *
     * Above [GRASSLAND_READABILITY_FLOOR], so it is not lifted; the floor is the owner's rule of
     * readability, not Earth's figure.
     */
    const val GREEN_COVER: Int = 0xFF36401B.toInt()

    /**
     * The darkest a grassland may read on average, by the owner's rule of readability: #1E4012,
     * linear luminance 0.040. Realism governs the climate; the map must also stay recognizable to
     * its reader, so where Earth's grass sampled darker its luminance would be lifted to this in
     * linear light, its hue kept. Not Earth's figure: Earth's full grass is a little lighter.
     */
    const val GRASSLAND_READABILITY_FLOOR: Int = 0xFF1E4012.toInt()

    /**
     * A closed canopy, broadleaf or conifer: Earth's closed forest, the mean in linear light of six
     * forest endmembers, the central Amazon's terra firme and the central Congo basin over their
     * twelve months, northwestern Ontario's spruce and the West Siberian dark taiga in summer, and
     * the Ozark-Ouachita and southern Appalachian deciduous forests in leaf (#152409, #17230A,
     * #172309, #17230A, #1A2C0C and #1D2F0C), luminance 0.017. The six agree within a factor of 1.6
     * in luminance, and the tropical and boreal four within a few percent, so one shade stands for
     * all of them; a darker jungle than the temperate forest is docs/TODO.md's.
     */
    const val CLOSED_CANOPY: Int = 0xFF18270A.toInt()

    /** Snow: the Greenland interior Natural sampled, red lifted one to meet green. */
    const val SNOW: Int = 0xFFCECECA.toInt()

    /**
     * Hamada: the dark, varnished stone of the Saharan plateaus (the Tademait, the Tinrhert, the
     * Tassili's lower benches) and Arabia's Najd, typical of the composites. Set between [SAND]
     * and [ROCK] at about the geometric mean of their luminances, because MODIS's albedo over
     * these deserts sorts the same way: the brightest sand sheets reflect over twice what the
     * darkest soils and volcanic ground do (Tsvetsinskaya and others 2002, 2006), and the lag
     * gravels and varnished plateaus fall between.
     */
    const val HAMADA: Int = 0xFF937862.toInt()

    /**
     * Pinkish buff: sand and soil partly reddened, between the young pale cream and the old iron
     * red: the salmon tones of the Tenere and of Egypt's Western Desert, and the eastern Rub al
     * Khali, typical of the composites.
     */
    const val BLUSH: Int = 0xFFD6A888.toInt()

    /**
     * The pale wash of wadi floors and alluvial fans: silt, gravel and calcrete a flood laid down,
     * the threads through the Hoggar and the aprons round the Tibesti in the composites, a little
     * brighter and grayer than the sand.
     */
    const val WASH: Int = 0xFFE4D9C3.toInt()

    /**
     * Reg: the bare gravel and sand plain of a desert with nothing growing on it, the Tanezrouft
     * and the Libyan Desert's floor, light gray-buff in the composites, paler and grayer than the
     * Chihuahua's shrub-flecked ochre ([ARID_SOIL]).
     */
    const val REG: Int = 0xFFC8B491.toInt()

    /**
     * Cured and dormant grass, snow-free: the same four grasslands as [GREEN_COVER] out of their
     * growing seasons, the Flint Hills in March and November (#5D4930), the Llanos (#50472B) and
     * the South Sudan plains (#56462C) January to March, the Bateke plateau June to August
     * (#464325), and the Serengeti plains' dry season, July to October (#6E593B), under the same
     * land-cover mask; the mean in linear light, luminance 0.073. The dry tropical months carry
     * their burns, as a composite of them does.
     */
    const val STRAW: Int = 0xFF594B2F.toInt()

    /**
     * The floodplain itself along the rainforest's great rivers, the varzea and igapo forest with
     * the lakes and meadows among its trees, the tone a cell takes where the floodplain covers all of
     * it: the Amazon's main stem from 61 to 55 W and 3.5 to 1.5 S under the rainforest mask Earth's
     * texture was read with, on the 146 cells a tenth or more open water and wetland, over the
     * twelve months; luminance 0.026, half again the basin's forest (#19280B, 0.017). Those cells
     * are a fifth open water and a fifth wetland, so the tone carries the belt's water with it, and
     * an open-water share along the rivers must not add it a second time. The whole box, terra
     * firme between the belts included, reads #1F2B0C: the floodplain's tone diluted by the ground
     * the floodplain share already leaves out.
     */
    const val FLOODPLAIN_FOREST: Int = 0xFF273010.toInt()

    /**
     * The semi-deciduous forest at the rainforest's dry rim, where the drier half of the year brings
     * a fifth of its rain or less and the canopy thins and yellows in the dry months: the mean in
     * linear light of two rim forests where evergreen and deciduous closed broadleaf forest cover
     * nine tenths of each cell or more with cropland and built-up land at most a twentieth, the
     * Chiquitania (63 to 60 W, 18 to 15 S, #1E2D0E) and the Mato Grosso rim (58 to 52 W, 13 to
     * 10 S, #1A290C), over their twelve months; luminance 0.020, a sixth lighter than the Amazon's
     * forest, against an evergreen core under the same mask (70 to 62 W, 4 S to 1 N) of #162509.
     */
    const val SEASONAL_CANOPY: Int = 0xFF1D2B0D.toInt()

    /**
     * The gallery woodland a grassland river's floodplain carries on its shallow groundwater, where
     * the upland between the grasses is bare: broadleaf forest in leaf, the mean in linear light of
     * the Ozark-Ouachita and southern Appalachian deciduous forests in June to August (#1A2C0C and
     * #1D2F0C, the endmembers of `lowland-texture/earth-endmembers.csv`), luminance 0.022, darker
     * than [GREEN_COVER]. Too few cells of the Great Plains' own valley floors are woodland to
     * sample it there: gallery forests are 3 to 7 km of trees across the Platte's, the Arkansas's
     * and the Red's valleys, and the three cells of the plains' flat valley floors with trees on
     * half their ground or more read #5D5033; at a tenth of the cell or more the 32 such cells,
     * four tenths trees and nearly half grass, read #5E5334, luminance 0.088, lighter than the
     * sward at full density but darker than the plains' own grass about them (0.123). The tone is
     * the woodland's own, and the cell mixes it by the floodplain's share times
     * [WOODLAND_SHARE_OF_FLOODPLAIN], the share of a valley floor its trees cover.
     */
    const val RIVER_WOODLAND: Int = 0xFF1C2E0C.toInt()

    /**
     * How much of a floodplain the river's woodland covers where the year is not arid, and there,
     * outside the humid climates, how much of it is wet: 0.032, the humid end of the riparian law
     * ([ARID_WOODLAND_SHARE_OF_FLOODPLAIN]). The area-weighted tree share (Copernicus classes 111 to 126) of
     * every natural valley-floor cell of the Great Plains at 20 km, 1,392 cells from 110 to 95 W
     * and 30 to 50 N standing 15 m or more below their 60 km mean, under forest of a fifth or less
     * over 150 km and cropland of a sixth or less, with no selection on their trees; the cells off
     * the floors read 0.064, so at this scale the gallery forests (one to seven kilometers of trees
     * across the Platte, the Arkansas and the Red) are a thread on a valley floor of grass and
     * shrub, which holds no wetland a cell can show. A figure handed to the card, not a byte
     * (docs/DESIGN_LEDGER.md, LT1c).
     */
    const val WOODLAND_SHARE_OF_FLOODPLAIN: Float = 0.032f

    /**
     * How much of a floodplain the river's woodland covers, and how much of it is wet, where the
     * year is arid: 0.20, the arid end of the riparian law. A river is the only water in a desert,
     * so its valley floor carries a belt of reed, shrub and tree over the bare upland, while a
     * prairie's valley floor differs little from the grass about it; the drawn share runs from
     * [WOODLAND_SHARE_OF_FLOODPLAIN] to this by the drought (`ClimateTint.droughtAt`, De Martonne's
     * index from 20 to 10, attenuated from a mean annual 0 C to -10 C and zero only below it), a
     * line because nothing finer is measurable on these cells.
     *
     * Measured on Earth's natural arid river cells at 20 km (Copernicus LC100, cropland and
     * built-up land a sixth or less, so the irrigated oases fall out): the vegetated share of each
     * river cell over that of its own row's natural cells two to four out, as a belt in km, over
     * the floodplain the Nile's law gives the same river (12 km by the square root of its
     * discharge over 84 cubic km a year). Central Asia, April to October, holds 111 such cells
     * with an upland a fifth bare or more, the Sahel 19 to 57 by its ring:
     *
     * | Reach | cells | belt, km | discharge, km3/yr | law floodplain, km | share |
     * |---|---|---|---|---|---|
     * | Senegal middle valley, near / far ring | 13 / 21 | 0.56 / 0.87 | 22.6, Bakel 1903-1983 (715 m3/s) | 6.2 | 0.09 / 0.14 |
     * | Niger bend, near / far ring | 19 / 57 | 0.79 / 1.61 | 28.2, Niamey, GRDC 1234150, 1929-1991 (893 m3/s) | 7.0 | 0.11 / 0.23 |
     * | Syr Darya, Fergana exit to Kyzylorda | 55 | 1.22 | 37.2, the basin's natural mean (SIC ICWC) | 8.0 | 0.15 |
     * | Tarim, 40-42 N | 5 | 1.00 | 4.6, Alar 1957-2002 | 2.8 | 0.36 |
     * | Syr Darya, lower, to the Aral | 15 | 3.37 | 37.2 | 8.0 | 0.42 |
     * | lower Colorado, dammed and cleared (a floor) | 11 | 0.46 | 18.3, Lees Ferry natural flow 1896-1995 (USBR) | 5.6 | 0.08 |
     *
     * Weighted by cells over the natural reaches the share is 0.185 with the Sahel's near ring
     * and 0.213 with its far ring (60 to 120 km out), so 0.20; reach by reach it spans 0.09 to
     * 0.42. The belt is 0.8 to 1.7 km in both regions (one reach 3.4 km) and the cell reads within
     * a tenth of its upland's light; it shows no dependence on the river's size past the law's
     * own square root (by water share, 0.5 / 0.7 / 0.8 km in the Sahel and 1.4 / 0.9 / 0.6 km in
     * Central Asia). The two ends stand under different conventions, the humid one a whole valley
     * floor's tree share and this one a belt over the law's floodplain. A figure handed to the
     * card, not a byte; both sides read the one drought byte and run one lerp in one order with
     * `precise`, which is what lets them agree to the bit (docs/DESIGN_LEDGER.md, LT1d).
     */
    const val ARID_WOODLAND_SHARE_OF_FLOODPLAIN: Float = 0.20f

    /**
     * The boreal openings' own ground, moss, shrub and open larch in summer, which the open cover
     * of the boreal climates takes instead of the grass: the mean in linear light of the boreal
     * zone's open cells (all forest over 150 km a fifth or more, METHOD's boreal rule), where shrub,
     * moss and lichen and open forest cover half the cell or more and closed forest a tenth or less,
     * with water, cropland and built-up land a twentieth or less and the slope a degree at most:
     * West Siberia from June to August (#2A3416, nine cells) and the Canadian Shield from July to
     * September (#242711, 461 cells). Luminance 0.024, between the closed canopy's 0.017 and the
     * grass's 0.045. Purer cells are not boreal: the Shield's cells nine tenths moss lie on the
     * Barren Grounds, outside the zone, and none of West Siberia's is that open.
     */
    const val BOREAL_OPEN_GROUND: Int = 0xFF272E14.toInt()

    /**
     * The scarp woodland's slope: living cover gained per meter of ground above its region, 0.0007,
     * seven hundredths per 100 m. Measured on Earth's natural cells of the dry Great Plains (105 to
     * 98 W, 30 to 50 N; 1,890 cells at 20 km, cropland a sixth or less), tree share (Copernicus
     * 111 to 126) regressed on ETOPO's altitude through the same band-pass the world's relief is
     * read with ([scarpWoodlandCover]): +0.070 per 100 m, the relief's spread 57 m, R squared 0.04.
     * The same cells read +0.046 against the cell less its 7 by 7 box, the residual of the first
     * reading, whose spread is 76 m; the filter the world reads with is the one used.
     * See docs/DESIGN_LEDGER.md, LT1c.
     */
    const val WOODLAND_PER_RELIEF_METRE: Float = 0.0007f

    /**
     * Whether the seasonal canopy's tone ([SEASONAL_CANOPY]) is drawn: the owner's switch on the
     * one term that breaks the forest's single shade. Off, the canopy word's seasonal byte is zero
     * and the ground is the one-shade canopy to the bit.
     */
    const val SEASONAL_CANOPY_SHOWN: Boolean = true

    /**
     * Open tundra in summer: the mean in linear light of the Yamal-Gydan tundra and the Barren
     * Grounds of Kivalliq and Kitikmeot in July and August, moss, lichen, dwarf shrub and the
     * ponds among them.
     */
    const val TUNDRA_GROUND: Int = 0xFF3A361C.toInt()

    /**
     * Wet ground open to the sky: the mean in linear light of four vegetated wetlands, the
     * Vasyugan and Ob-Irtysh mires and the Hudson Bay Lowlands' bog and fen in summer, and the
     * Sudd and the Pantanal in their flood seasons. Lake Chad's reed swamps and the Inner Niger
     * Delta are left out: their cells are half open water or sand. Darker than open cover and a
     * little lighter than a closed forest, as a bog in a forest is.
     */
    const val WET_GROUND: Int = 0xFF282C12.toInt()

    /**
     * How far one full streak brightens or darkens the dry ground it lies on, as a share of the
     * light, at full drought.
     *
     * An appearance choice, and said to be one: no measurement found gives a streak's own
     * brightness against the ground beside it at the map's scale. It is bounded by one that does
     * exist: over the Sahara and Arabia the brightest sand sheets reflect a little over twice
     * what the darkest desert soils do in the visible (Tsvetsinskaya and others 2002, 2006), and
     * a streak alternates the two, so at full scale it should stay well inside a factor of two.
     * A quarter either way in light is a factor of 1.67 from the brightest streak to the darkest,
     * and the typical streak, at one standard deviation, moves the light by half that.
     */
    const val STREAK_CONTRAST: Float = 0.25f

    /**
     * How far one full streak moves the share of the ground that is sand: a half either way, so
     * a streak is drifted sand along its crest and the ground laid bare between, and its contrast
     * is the palette's own, sand against soil, stone or red. An appearance choice inside the
     * same bound as [STREAK_CONTRAST]: the colors it moves between are Earth's.
     */
    const val SAND_STREAK: Float = 0.5f

    /** The byte a streak of zero is packed as: the middle of a byte, so both signs fit. */
    const val STREAK_ZERO_BYTE: Int = 128

    /** One unit of a 0..1 share per byte step, multiplied rather than divided on both sides. */
    const val UNIT_PER_BYTE: Float = 1f / 255f

    /** One unit of a streak per byte step either side of [STREAK_ZERO_BYTE]. */
    const val UNIT_PER_STREAK_BYTE: Float = 1f / 127f

    /**
     * The crust ages over which dry ground weathers from pale cream through pinkish buff to iron
     * red, in millions of years.
     *
     * Desert sands redden with age: a dune field's young sand is yellow-cream, and it goes pink
     * and then red as an iron-oxide coat grows on the grains over a hundred thousand to a million
     * years of stability (Walker 1979; Gardner and Pye 1981, on the reddening of dune sands), and
     * only the shields carry red sand over whole regions. So the pink grows over the middle of
     * the history, from [YOUNGEST_BLUSHED_CRUST_AGE], and the red only past
     * [OLDEST_UNREDDENED_CRUST_AGE_MYR], full by [FULLY_REDDENED_CRUST_AGE_MYR]. See
     * docs/DESIGN_LEDGER.md, S1 Satellite look, round 2, for the share of dry land each reached.
     *
     * Set on the crust age of the epochs before the tectonic history, 0 to 1 over three epochs of
     * 300 Myr with 1 for a craton, and restated in millions of years at the same places: 0.3 is
     * 270, 0.75 is 675 and the craton's 1 is 900 and older (docs/DESIGN_LEDGER.md, TH1-1).
     */
    private const val YOUNGEST_BLUSHED_CRUST_AGE_MYR = 270f
    private const val OLDEST_UNREDDENED_CRUST_AGE_MYR = 675f
    private const val FULLY_REDDENED_CRUST_AGE_MYR = 900f

    /**
     * The share of the pink the ground between the sands takes: a third. The pink is the sand's
     * own weathering, so the reg and soils between keep most of their buff.
     */
    private const val BLUSH_OFF_THE_SAND = 0.33f

    /**
     * The snow line's span of warmest-month temperatures, in degrees Celsius: perennial snow
     * where even the warmest month stays below freezing, Koppen's ice-cap boundary at 0 C, blended
     * two degrees either side so the snow line is a gradient and not an edge.
     */
    private const val SNOW_LINE_LOW_C = -2f
    private const val SNOW_LINE_HIGH_C = 2f

    /**
     * How much of the seasonal snow and frost the drawing keeps below the snow line: a half. An
     * appearance choice: a true-color composite is built from the clearest days, which favors
     * the snow-free season, so seasonal snow shows only in part.
     */
    private const val SEASONAL_SNOW_SHOWN = 0.5f

    /**
     * The most of the pinkish buff the ground takes. Seven tenths: the pink stage is a tint on
     * the sand and soil, not a surface of its own.
     */
    internal const val BLUSH_MOST = 0.7f

    /**
     * The share of the red the bare ground between the sands takes on the oldest crust: a
     * quarter. A gravel plain's stones carry varnish more than an iron coat, so the Sahara's reg
     * and hamada read brown and gray beside its red ergs; Australia's gibber is the exception,
     * and a quarter lets it show without making red the shield's default.
     */
    private const val RED_OFF_THE_SAND = 0.25f

    /**
     * The altitudes over which dry ground becomes plateau, its sand blown off and its stones
     * varnished dark: the Saharan basins (the Tanezrouft, the chotts, the Libyan Desert's floor)
     * lie at 0 to 500 m and its stone plateaus (the Tademait at 500 to 800, the Tassili at 1,000
     * to 2,000, Arabia's Najd at 700 to 1,000) above.
     */
    private const val PLATEAU_START_METRES = 500f
    private const val PLATEAU_FULL_METRES = 1_500f

    /**
     * The slope at which dry ground stops being a plain and becomes stony hill country, in
     * degrees over [SLOPE_BASELINE_KM]: two degrees, past the upper slope of a pediment, whose
     * gravel plains fall less than a degree to the basins.
     */
    private const val ROUGH_GROUND_START_DEGREES = 2f

    /**
     * The most of the hamada's dark stone dry ground takes: seven tenths, so a plateau's own
     * relief and its sand patches still show through it.
     */
    private const val STONE_MOST = 0.7f

    /**
     * The tree line: the warmest month's 10 C, Koppen's boundary of the tundra climates and the
     * one `ClimateStage` classifies by.
     */
    private const val TREE_LINE_WARMEST_C = 10f

    /**
     * How far either side of the tree line the ground goes from tundra's to the soil's, in degrees
     * of the warmest month: two, as the snow line is blended, so the forest's edge is a gradient
     * across the forest-tundra rather than the classifier's line.
     */
    private const val TREE_LINE_BLEND_C = 2f

    /**
     * Where alpine cover gives out to scree and rock: the closed alpine grassland ends 600 to
     * 800 m above the tree line (Koerner 2003, Alpine Plant Life), which at the standard
     * atmosphere's 6.5 C a kilometer is 4 to 5 C cooler than the tree line's warmest month.
     */
    private const val CLOSED_ALPINE_COVER_C = TREE_LINE_WARMEST_C - 4.5f

    /**
     * How much of the living cover a slope too steep to hold soil breaks through below the tree
     * line: a half. An appearance choice: forest clings to steep slopes in a wet range, and over
     * a 12 km baseline the slope says where cliffs and scree are common, not where every
     * hillside is bare.
     */
    private const val STEEP_ROCK_THROUGH_COVER = 0.5f

    /**
     * Where bare rock begins and where it is all there is, as the slope over
     * [SLOPE_BASELINE_KM] of ground, in degrees.
     *
     * Over a baseline of about twelve kilometers the Great Plains slope well under a degree, worn
     * uplands like the Appalachians three to six, and the Alps and the Himalaya twelve to twenty;
     * soil holds on the first two and the last is mostly rock and scree in the composites.
     */
    private const val BARE_ROCK_SLOPE_START_DEGREES = 5f
    private const val BARE_ROCK_SLOPE_FULL_DEGREES = 16f

    /**
     * The ground length the slope is read over, in kilometers, so it is the same slope on every
     * grid and every row: the central difference spans this, rounded to whole cells and at least
     * one each way, and a longer span is carried back to this one ([slopeDegrees]).
     */
    private const val SLOPE_BASELINE_KM = 12.0

    /** The continents' Hurst exponent, which carries a slope between baselines ([slopeDegrees]). */
    private const val CONTINENTAL_HURST_EXPONENT = 0.66

    /**
     * The crust age under which ground is an active belt's, rough and unweathered, in millions of
     * years: 30, the first tenth of the 300 Myr epoch the older crust age counted in, restated
     * (docs/DESIGN_LEDGER.md, TH1-1).
     */
    private const val ACTIVE_BELT_CRUST_AGE_MYR = 30f

    /** The altitudes over which an active belt goes from soil to rock: its foothills to its range. */
    private const val ROCKY_BELT_START_METRES = 1_000f
    private const val ROCKY_BELT_FULL_METRES = 3_000f

    /**
     * The slopes over which loose sand stops lying: below the first a sand sea, above the second
     * the wind strips it. The great ergs fill basins and plains sloping a few tenths of a degree
     * over a baseline of kilometers; by a degree the ground is reg, hamada or upland.
     */
    private const val FLAT_GROUND_DEGREES = 0.3f
    private const val SAND_SHEDDING_DEGREES = 1f

    /**
     * How much loose sediment, in meters, begins a sand sheet and makes a sand sea: kept on the
     * cell or carried to it on the wind ([sedimentOf]).
     *
     * [sedimentOf] is a proxy rather than a thickness — a basin's depth below its region counts in
     * it — so the two ends are set against Earth's deserts rather than against an erg's depth:
     * sand covers about a fifth of the Sahara and a third of Arabia, the rest being reg, hamada
     * and rock. With these ends a sand sea (a weight over a half) covers about a third of the dry
     * land of seed 969495 at 1,024 rows, whose loose sediment runs 32 to 521 m between its first
     * and ninth deciles. See docs/DESIGN_LEDGER.md, S1 Satellite look.
     */
    private const val SAND_SHEET_METRES = 60f
    private const val SAND_SEA_METRES = 200f

    /**
     * How far the regional average reaches that tells a source of sediment from a sink, in
     * kilometers: the size of the basins and uplands that feed and hold a sand sea.
     */
    private const val SEDIMENT_REGION_KM = 150.0

    /**
     * The most of the iron red the sand takes on the oldest dry crust. Six tenths: the reddest
     * ergs (the Simpson, the Murzuq, Arabia's Ad Dahna) read orange-red in the composites, not the
     * full red of the oxide itself.
     */
    internal const val IRON_STAIN_MOST = 0.6f

    /** How far a craton's red fades out across its edge, in kilometers. */
    private const val IRON_STAIN_SOFTENING_KM = 30.0

    /**
     * How far upwind the wind's sand comes from, in kilometers: the e-folding length of the upwind
     * trace. The Saharan sand seas sit a few hundred kilometers downwind of the massifs and wadis
     * that feed them.
     */
    private const val SAND_SUPPLY_REACH_KM = 250.0

    /**
     * How long a wind streak runs, in kilometers: the e-folding length of the upwind average.
     * The linear dunes of the Namib and the Simpson and the wind streaks of the Sahara and the
     * Ordos run tens of kilometers to a few hundred; two hundred is long against the
     * spacing of the valleys the small relief is mostly made of, so the average draws streaks and
     * not the drainage.
     */
    private const val STREAK_LENGTH_KM = 200.0

    /**
     * How far the sediment a sink keeps is spread, in kilometers: a sand sea fills its basin
     * rather than tracing the valley floors of the ground beneath it.
     */
    private const val SAND_SEA_SPREAD_KM = 25.0

    /**
     * The spread of the relief a streak is drawn from, in kilometers: the terrain less its own
     * Gaussian average at this spread, which keeps the hills and hollows a few cells across and
     * drops the regional slope that would otherwise shade a whole basin one way.
     */
    private const val STREAK_SOURCE_SPREAD_KM = 40.0

    /**
     * The finest relief a streak is drawn from, in kilometers: the terrain is Gaussian-averaged at
     * this spread before the regional average is taken off it, so a streak is a few cells across.
     * A streak one cell wide can only run between cells as a staircase, and its grain measures as
     * the grid's bearings whatever bearing the wind gave it.
     */
    private const val STREAK_SOURCE_FINEST_KM = 12.0

    /**
     * The spread over which the small relief is measured against its own size, in kilometers, so
     * a streak on a plain is as plain to see as one among hills: the sand does not know how high
     * the hill upwind of it was, only that it was there.
     */
    private const val STREAK_SOURCE_REGION_KM = 150.0

    /** The quietest small relief that counts, in meters, so a dead-flat plain is not amplified. */
    private const val QUIETEST_RELIEF_METRES = 2f

    /** How many of the trace's e-folding lengths it walks before the rest weighs nothing. */
    private const val TRACE_LENGTHS = 3.0

    /**
     * A streak's full scale, in standard deviations of the streak field over the sand: the
     * strongest streaks are two standard deviations out and everything past them is clamped.
     */
    private const val STREAK_FULL_SCALE_SIGMAS = 2f

    /** How far a playa's crust is softened, in kilometers: about a cell on the application's grid. */
    private const val SALT_PAN_SOFTENING_KM = 4.0

    /**
     * The Nile's natural discharge below Aswan, about 84 cubic km a year, and the width of the
     * cultivated valley floor it waters between Aswan and Cairo, 10 to 15 km: the anchor of a
     * river's green corridor ([riverCorridors]) and of its floodplain ([lowlandOf]), the valley
     * floor being the plain the river floods.
     */
    private const val NILE_DISCHARGE_CUBIC_KM_PER_YEAR = 84.0
    private const val NILE_VALLEY_FLOOR_KM = 12.0

    /**
     * How far above its channel ground can stand and still be the valley floor a river waters or
     * a wadi floods, in meters: a floodplain stands meters above its river, and a cell's altitude
     * is its ground averaged over kilometers, so fifty lets a cell beside the channel count while
     * the valley's walls and the terraces above them do not.
     */
    private const val VALLEY_FLOOR_RISE_METRES = 50f

    /**
     * The narrowest a corridor's spread is drawn, in cells: two, a cell either side of its
     * channel, so a corridor narrower than a cell sits between cells the way the ground does
     * rather than in a row of single cells. The routing puts each channel at a cell's center and
     * the river runs somewhere in the cell; the floor spreads the corridor by that uncertainty and
     * keeps its area ([corridors]), so it is the grid's correction, not a widening. The census does
     * not show it: the floodplain drawn with the floor dropped reads clean on all six of the deep
     * tier's worlds, so the floor stands on this reason alone (docs/DESIGN_LEDGER.md, LT1e-1).
     */
    private const val NARROWEST_DRAWN_CORRIDOR_CELLS = 2f

    /**
     * The bearings of the routing's step [reachLengthFactorsOf] tells apart, as indices: along a
     * row, along a column, down a diagonal (a row south and a column east) and up one (a row north
     * and a column east); [REACH_COLUMN_STEPS] and [REACH_ROW_STEPS] are each one's step.
     */
    internal const val REACH_ALONG_A_ROW = 0
    internal const val REACH_ALONG_A_COLUMN = 1
    internal const val REACH_DOWN_A_DIAGONAL = 2
    internal const val REACH_UP_A_DIAGONAL = 3
    internal const val REACH_BEARINGS = 4
    private val REACH_COLUMN_STEPS = intArrayOf(1, 0, 1, 1)
    private val REACH_ROW_STEPS = intArrayOf(0, 1, 1, -1)

    /**
     * The widest a corridor is drawn either side of its channel, in kilometers: twice the Nile's
     * half, past which a river's green is its delta's or its basin's and the cover already says so.
     */
    private const val WIDEST_CORRIDOR_HALF_KM = 12f

    /**
     * The widest a floodplain is drawn either side of its channel, in kilometers: fifty, half the
     * hundred kilometers the central Amazon's floodplain, the varzea and its lakes, spans at its
     * widest (Junk 1997, The Central Amazon Floodplain). The Nile's law gives the Amazon's
     * discharge about that width.
     */
    private const val WIDEST_FLOODPLAIN_HALF_KM = 50f

    /**
     * A wadi floor's width at a reference catchment, the anchor its square-root widening is drawn
     * from: about a kilometer and a half at ten thousand square kilometers, the wide floors of the
     * Hoggar's and the Tibesti's main drainages. An appearance choice read off the composites,
     * not a measured law; the widening's exponent is the river's.
     */
    private const val WADI_REFERENCE_FLOOR_KM = 1.5
    private const val WADI_REFERENCE_CATCHMENT_SQUARE_KM = 10_000.0

    /** The smallest catchment that cuts a wadi floor wide enough to show, in square kilometers. */
    private const val WADI_SMALLEST_CATCHMENT_SQUARE_KM = 500f

    /** The most of the pale wash a full wadi floor takes, and a fan. */
    private const val WADI_WASH_MOST = 0.6f
    private const val FAN_WASH_MOST = 0.4f

    /**
     * How far an alluvial fan spreads from the uplands that feed it, in kilometers: the Gaussian
     * reach of the rough ground's share. The fans of the Tibesti, the Makran and Death Valley run
     * from a few kilometers to a few tens.
     */
    private const val FAN_REACH_KM = 10.0

    /** The share of rough ground nearby at which a fan is full. */
    private const val FAN_FULL_UPLAND_SHARE = 0.3f

    /** The cover a fully green river gives its banks: the irrigated Nile valley's, nearly closed. */
    private const val RIVERBANK_COVER = 0.8f

    /**
     * How much of the snow a closed canopy hides. Boreal forest in winter is dark in the
     * composites, the snow on the ground beneath and the crowns standing above it: about two
     * fifths of the white comes through a closed stand.
     */
    private const val CANOPY_ABOVE_SNOW = 0.6f

    /**
     * The gentlest slope the drainage proxy reads, in degrees over [SLOPE_BASELINE_KM]: a meter
     * over the baseline, the vertical step of a DEM kept to whole meters, below which a cell's
     * mean altitude says nothing about which way its water leaves. Without it a dead-flat cell
     * would divide by zero.
     */
    private val GENTLEST_DRAINAGE_SLOPE_TANGENT = 1.0 / (SLOPE_BASELINE_KM * 1_000.0)

    /**
     * The least runoff the drainage proxy counts, in millimeters a year, so a cell that drains
     * only dry ground reads the floor of the index rather than minus infinity: a millimeter,
     * below the hyper-arid floor of rainfall (`Runoff.FLOOR_MM`) and far below any wetland's.
     */
    private const val LEAST_COUNTED_RUNOFF_MM = 1.0

    /**
     * The drainage proxy's span of saturation, in the natural log of its specific discharge over
     * its slope (square meters a year): ground is dry below the first and wholly wet at the
     * second. In TOPMODEL's steady state ground saturates where the water its catchment sends
     * through each meter of contour, over its slope, exceeds what the soil can carry
     * (Beven and Kirkby 1979), so the threshold is the log of a transmissivity; at twenty
     * kilometers a cell's slope and catchment are not a hillslope's, so the span is calibrated
     * rather than taken from a soil, against Earth's dark share in the boreal and tundra
     * lowlands, where the wet ground shows (docs/DESIGN_LEDGER.md, LT1).
     */
    const val SATURATION_START_LOG = 14.5f
    const val SATURATION_FULL_LOG = 17.5f

    /**
     * How far the drainage proxy is spread on the ground before its level sets are drawn, as a
     * Gaussian's standard deviation in rows: one, so the kernel's width at half its height is over
     * two cells, the least that takes the routing's eight bearings out of the proxy's level sets
     * (the census's control on the unspread proxy, `SatelliteStyleTest`).
     */
    private const val DRAINAGE_SPREAD_ROWS = 1.5

    /** How far the drainage proxy reads a basin's depth below its region, in kilometers: the sediment's region. */
    private const val DRAINAGE_REGION_KM = SEDIMENT_REGION_KM

    /**
     * The drier half-year's share of the year's rain over which the open cover goes from cured
     * straw to green, as a composite averages its seasons: the calendar half-years
     * (`ClimateResult.julyHalfPrecipitation` and `januaryHalfPrecipitation`), a stated proxy
     * since no monthly climate is kept. The Sahel's drier half brings a few percent of its rain
     * and its savanna is straw in the dry-season composites; the Great Plains' a fifth to a
     * quarter; a rainforest's drier half about a third and more, where nothing cures. Straw is
     * full at a tenth and gone by [STRAWLESS_DRY_HALF_SHARE].
     */
    private const val FULL_STRAW_DRY_HALF_SHARE = 0.1f
    private const val STRAWLESS_DRY_HALF_SHARE = 0.35f

    /**
     * The drier half-year's share of the year's rain over which a tropical canopy goes from the
     * semi-deciduous forest of the rainforest's dry rim to the evergreen core: wholly
     * semi-deciduous at a fifth and below (the Chiquitania and the Mato Grosso rim, three to five
     * dry months), evergreen from two fifths, where no month is dry (the Rio Negro and the upper
     * Solimoes). On the same calendar half-years as the straw ([FULL_STRAW_DRY_HALF_SHARE]).
     */
    private const val SEMIDECIDUOUS_DRY_HALF_SHARE = 0.2f
    private const val EVERGREEN_DRY_HALF_SHARE = 0.4f

    /**
     * The living cover at which a cell is closed forest as the satellite composites' land cover
     * counts it: seven tenths, the Copernicus Global Land Service's closed forest, tree canopy over
     * 70 percent, the class the [CLOSED_CANOPY] endmembers were sampled from, gaps and all. The
     * vegetation density is that canopy's share of the ground (`VegetationDensity`'s ceilings are
     * the same classes' bands). The ground between a forest's crowns carries its own understory
     * and litter, which reads with the canopy, so a cover past this draws the endmember's tone
     * ([closureOf]).
     */
    const val CLOSED_FOREST_COVER: Float = 0.7f

    /** The canopy's share of a closed forest's tone per unit of cover, its reciprocal, so neither side divides. */
    const val CLOSURE_PER_COVER: Float = 1f / CLOSED_FOREST_COVER

    /**
     * The living cover at which trees begin to take it over: fifteen hundredths, where the same
     * land cover's open forest begins (tree canopy 15 to 70 percent; below it the cover is grass
     * and shrub, whose gaps are bare ground and do not read as cover).
     */
    const val OPEN_FOREST_COVER: Float = 0.15f

    /** The trees' share per unit of cover past [OPEN_FOREST_COVER], its span's reciprocal. */
    const val TREES_PER_COVER: Float = 1f / (CLOSED_FOREST_COVER - OPEN_FOREST_COVER)

    /**
     * The scarp woodland's relief, a band-pass of the altitude ([scarpWoodlandCover]): its finest
     * spread, 12 km, six tenths of a cell on the application's grid and so nearly the cell itself,
     * as Earth's 20 km cell was; and its region, 40 km, the spread of the 140 km box Earth's
     * regional mean was read over (140 over the square root of twelve), against which a 100 km
     * escarpment keeps 96 percent of its relief.
     */
    private const val SCARP_RELIEF_FINEST_KM = 12.0
    private const val SCARP_RELIEF_REGION_KM = 40.0

    /**
     * How far above or below its region the ground counts toward the scarp woodland, in meters:
     * 150, where Earth's relief bins run out (the ground 150 m and more above its region holds
     * tree share 0.19 against the floors' 0.04). Reached smoothly, by a hyperbolic tangent.
     */
    private const val SCARP_RELIEF_MOST_METRES = 150f

    /**
     * The living cover over which a climate grows the grassland-woodland mosaic the scarp woodland
     * is laid on: from a sparse steppe's 0.15 (the open forest's start, [OPEN_FOREST_COVER]),
     * full by 0.25, to a woodland's 0.55, gone by 0.65, short of the closed forest
     * [CLOSED_FOREST_COVER] counts. Each edge a smoothstep a tenth wide, so the term fades out and
     * the clamp at the closed forest never bites inside the band.
     */
    private const val SCARP_BAND_OPEN_START = 0.15f
    private const val SCARP_BAND_OPEN_FULL = 0.25f
    private const val SCARP_BAND_CLOSED_START = 0.55f
    private const val SCARP_BAND_CLOSED_END = 0.65f

    /** The least band weight a cell's region is averaged over, so the local mean is not a ratio of two near-zeros at the band's edge. */
    private const val SCARP_BAND_FLOOR = 0.05f

    /**
     * The year's rain over Koppen's aridity line ([aridityRatioOf]) across which the scarp woodland
     * gives way and the open boreal ground comes in: arid at 1, the classifier's own line, and
     * humid by half as much again, so the gate is a gradient across the steppe's wet edge rather
     * than the classifier's line.
     */
    private const val ARID_RATIO = 1.0f
    private const val HUMID_RATIO = 1.5f

    /**
     * Koppen's continental climates, the coldest month at or below -3 C, the classifier's taiga,
     * blended [TREE_LINE_BLEND_C] either side: where the open boreal ground is drawn, with the
     * tundra's share and the arid side of [ARID_RATIO] taken out.
     */
    private const val TAIGA_COLDEST_C = -3f

    /**
     * The zone byte's zero ([SatelliteSurface.zone]): the middle of a byte, so the tropics' share
     * fits above it and the open boreal ground's below, [ZONE_STEPS] steps each way.
     */
    const val ZONE_ZERO_BYTE: Int = 128
    private const val ZONE_STEPS = 127f

    /** One unit of either share per step of the zone byte from [ZONE_ZERO_BYTE], multiplied rather than divided on both sides. */
    const val UNIT_PER_ZONE_BYTE: Float = 1f / 127f

    /**
     * Koppen's aridity line as `ClimateStage` draws it ([aridityRatioOf]), restated: twenty
     * millimeters a degree of the annual mean; a summer-concentrated year adds 32 mm and an even
     * one 16, a fifth of Koppen's 280 and 140 (the classifier's own reason, its ledger row A4);
     * concentrated means one half bringing 7/3 the other's, a 70/30 split, and at least 500 mm;
     * each half's rain counted with 5 mm added, so two nearly rainless halves are not a season.
     */
    private const val KOPPEN_ARIDITY_PER_DEGREE_C = 20f
    private const val KOPPEN_SUMMER_CONCENTRATED_MM = 32f
    const val KOPPEN_EVEN_MM: Float = 16f
    private const val KOPPEN_CONCENTRATION_RATIO = 7f / 3f
    private const val KOPPEN_CONCENTRATION_FLOOR_MM = 500f
    private const val KOPPEN_SEASON_FLOOR_MM = 5f

    private const val SMOOTHSTEP_THREE = 3f
    private const val SMOOTHSTEP_TWO = 2f

    /**
     * Koppen's tropical climates, the coldest month at or above 18 C, blended [TREE_LINE_BLEND_C]
     * either side: there saturated ground carries swamp forest under a closed canopy, the Congo's
     * Cuvette Centrale and the Amazon's flooded forests; outside them it is mire, bog and fen, open
     * or sparsely treed, as the West Siberian and Hudson Bay lowlands are, because waterlogged peat
     * roots no closed forest.
     */
    private const val TROPICAL_COLDEST_C = 18f

    /**
     * The months over which a dry season cures the grass: a drier half-year colder than the first
     * cures nothing, its cover dormant under the cold rather than cured (the dormant months are
     * [strawShareOfSnowFreeYear]'s other term) and its snowy months out of the composites; one
     * warmer than the second cures it fully. Five degrees is the conventional base of the thermal
     * growing season; ten is the tree line's month, past which the season is a growing one
     * everywhere.
     */
    private const val GROWTH_START_C = 5f
    private const val GROWTH_FULL_C = TREE_LINE_WARMEST_C

    /**
     * The depth of soil that carries water above frozen ground or bedrock, in meters, for the
     * drainage proxy's transmissivity, which is in proportion to it: under continuous permafrost
     * only the active layer thaws, a few tens of centimeters to about a meter (Brown and others
     * 1997, as `VegetationDensity` cites), against a soil profile of a meter or two elsewhere; so
     * frozen ground saturates on a fraction of the drainage, which is why the tundra's lowlands are
     * ponds and wet sedge on a desert's rainfall.
     */
    private const val ACTIVE_LAYER_METRES = 0.5
    private const val SOIL_PROFILE_METRES = 2.0

    private const val HALF = 0.5f
    private const val SQUARE_METRES_PER_SQUARE_KM = 1e6
    private const val CUBIC_METRES_PER_CUBIC_KM = 1e9
    private const val MILLIMETRES_PER_METRE = 1_000.0
    private const val METRES_PER_KM = 1_000.0
    private const val DEGREES_PER_RADIAN = 180.0 / PI

    /**
     * The share of the year a cell spends below freezing, 0 to 1, from its warmest and coldest
     * months: the year taken as a sinusoid between the two, and the share of it under 0 C.
     */
    fun frozenShareOfYear(warmestMonthC: Float, coldestMonthC: Float): Float {
        if (warmestMonthC <= 0f) return 1f
        if (coldestMonthC >= 0f) return 0f
        val meanC = (warmestMonthC + coldestMonthC) / 2f
        val swingC = (warmestMonthC - coldestMonthC) / 2f
        // The year as mean - swing * cos(phase), the phase running a half-turn from the coldest
        // month to the warmest: it stays below freezing until cos(phase) falls to mean / swing.
        return (acos((meanC / swingC).toDouble().coerceIn(-1.0, 1.0)) / PI).toFloat()
    }

    /**
     * The slope of the land in degrees as a baseline of [SLOPE_BASELINE_KM] would read it on the
     * ground; 0 at sea.
     *
     * The central difference spans whole cells, at least one each way: down a column the row's
     * height, along a row that row's own east-west step ([GroundFrame.eastWestStepKm]), so a slope
     * near a pole is not read over a span the equator's width long. A span longer than the
     * baseline reads a gentler slope, because relief grows more slowly than the length it is
     * measured over: Earth's continents are self-affine over these scales with a Hurst exponent of
     * about two thirds (Gagnon, Lovejoy and Schertzer 2006, 0.66 for the continents), so relief
     * over a length L grows as L to that power and the mean slope as L to its excess over one.
     * Each component is carried back from its own span to the baseline's by that law, so every
     * threshold in degrees here means on every grid and every row what it means on Earth over
     * twelve kilometers.
     */
    internal fun slopeDegrees(altitudeMetres: FloatField, land: BooleanArray, frame: GroundFrame): FloatArray {
        val reachRows = (SLOPE_BASELINE_KM / 2.0 / frame.cellHeightKm).roundToInt().coerceAtLeast(1)
        val downKm = 2.0 * reachRows * frame.cellHeightKm
        val southToBaseline = (downKm / SLOPE_BASELINE_KM).pow(1.0 - CONTINENTAL_HURST_EXPONENT)
        val cellsAcross = altitudeMetres.width
        val slope = FloatArray(land.size)
        parallelChunks(0, frame.cellsDown) { startRow, endRow ->
            for (row in startRow until endRow) {
                val stepKm = frame.eastWestStepKm[row]
                val reachColumns = (SLOPE_BASELINE_KM / 2.0 / stepKm).roundToInt()
                    .coerceIn(1, frame.halfTurnColumns)
                val acrossKm = 2.0 * reachColumns * stepKm
                val eastToBaseline = (acrossKm / SLOPE_BASELINE_KM).pow(1.0 - CONTINENTAL_HURST_EXPONENT)
                for (column in 0 until cellsAcross) {
                    val cell = row * cellsAcross + column
                    if (!land[cell]) continue
                    val eastward = (altitudeMetres.sample(column + reachColumns, row) -
                        altitudeMetres.sample(column - reachColumns, row)) / (acrossKm * METRES_PER_KM) * eastToBaseline
                    val southward = (altitudeMetres.sample(column, row + reachRows) -
                        altitudeMetres.sample(column, row - reachRows)) / (downKm * METRES_PER_KM) * southToBaseline
                    slope[cell] = (atan(sqrt(eastward * eastward + southward * southward)) * DEGREES_PER_RADIAN).toFloat()
                }
            }
        }
        return slope
    }

    /**
     * The land's small relief — its altitude less a Gaussian average of it — over the size small
     * relief has in its own region, so the streaks a plain draws read as plainly as a hill
     * country's. 0 at sea.
     */
    internal fun smallReliefInRegionalUnits(altitudeMetres: FloatField, land: BooleanArray, frame: GroundFrame): FloatField {
        val average = altitudeMetres.copy()
        GroundGaussian(frame, STREAK_SOURCE_SPREAD_KM).apply(average)
        val finest = altitudeMetres.copy()
        GroundGaussian(frame, STREAK_SOURCE_FINEST_KM).apply(finest)
        val small = FloatField(altitudeMetres.width, altitudeMetres.height)
        val power = FloatField(altitudeMetres.width, altitudeMetres.height)
        for (cell in land.indices) {
            if (!land[cell]) continue
            val residual = finest.data[cell] - average.data[cell]
            small.data[cell] = residual
            power.data[cell] = residual * residual
        }
        GroundGaussian(frame, STREAK_SOURCE_REGION_KM).apply(power)
        for (cell in land.indices) {
            if (!land[cell]) continue
            val regional = max(sqrt(power.data[cell]), QUIETEST_RELIEF_METRES)
            small.data[cell] = small.data[cell] / regional
        }
        return small
    }

    /**
     * What the erosion stage's work says about loose sediment, per land cell, in meters: what an
     * eroding upland sheds ([shedMetres]) and what a sink keeps ([keptMetres]); and the land's
     * altitude averaged over its region ([regionalAltitudeMetres]), which tells a basin.
     */
    internal class Sediment(val shedMetres: FloatField, val keptMetres: FloatArray, val regionalAltitudeMetres: FloatArray)

    /**
     * The erosion's sources and sinks, from how far it lowered each cell against its region.
     *
     * The stage lowers nearly every cell of a world by a hundred to three hundred meters (the
     * probes at 1,024 rows put the dry land's deciles at 135 to 325 m), so the raw difference
     * between the plate stage's height and the erosion stage's says how old the ground is more
     * than where its sediment went. Against the Gaussian average of the lowering over
     * [SEDIMENT_REGION_KM] it says the second: a cell lowered more than its region has shed
     * material, one lowered less has kept it. A cell standing below its region's average ground is
     * a basin and keeps sediment too, by as much as it stands below it.
     */
    internal fun sedimentOf(world: WorldMap, altitudeMetres: FloatField, frame: GroundFrame): Sediment {
        val config = world.config
        val land = world.sea.isLand
        val cellsAcross = world.width
        val cellsDown = world.height
        val region = GroundGaussian(frame, SEDIMENT_REGION_KM)
        val reliefSpanMetres = config.scale.reliefSpanMetres
        val beforeErosion = world.plates.height.data
        val afterErosion = world.erosion.height.data

        val lowered = FloatField(cellsAcross, cellsDown)
        for (cell in land.indices) {
            if (land[cell]) lowered.data[cell] = (beforeErosion[cell] - afterErosion[cell]) * reliefSpanMetres
        }
        val regionalLowering = region.landAverage(lowered, land)
        val regionalAltitude = region.landAverage(altitudeMetres, land)

        val shed = FloatField(cellsAcross, cellsDown)
        val keptField = FloatField(cellsAcross, cellsDown)
        val kept = keptField.data
        for (cell in land.indices) {
            if (!land[cell]) continue
            val againstRegion = lowered.data[cell] - regionalLowering[cell]
            if (againstRegion > 0f) shed.data[cell] = againstRegion
            kept[cell] = max(0f, -againstRegion) + max(0f, regionalAltitude[cell] - altitudeMetres.data[cell])
        }
        val spreadKept = GroundGaussian(frame, SAND_SEA_SPREAD_KM).landAverage(keptField, land)
        for (cell in land.indices) if (!land[cell]) spreadKept[cell] = 0f
        return Sediment(shed, spreadKept, regionalAltitude)
    }

    /**
     * The green a river lays along its valley, per land cell, 0 to [RIVERBANK_COVER]: a corridor
     * whose width follows the river's discharge, kept to the ground that stands no higher than the
     * valley floor beside it.
     *
     * The width is the downstream hydraulic geometry's: a channel's width grows as the square root
     * of its discharge (Leopold and Maddock 1953), and the valley floor it waters is taken to grow
     * with it, anchored on the Nile below Aswan, whose cultivated plain is 10 to 15 km wide for a
     * natural discharge of about 84 cubic km a year. A corridor narrower than a cell covers its
     * area's share of the cells it crosses ([corridors]), so a small river's green thins and fades
     * rather than being drawn a cell wide.
     *
     * The discharge is the river stage's own, `RiverResult.flowAccumulation`, millimeters summed
     * over cells, turned into cubic kilometers on the equator's cell: the stage keeps no areas, so
     * a polar river's corridor is drawn a little wider than its water makes it (docs/TODO.md).
     */
    internal fun riverCorridors(world: WorldMap, altitudeMetres: FloatField, frame: GroundFrame, terms: Terms): FloatArray {
        val share = corridors(world, riverbankHalfWidthsKm(world), altitudeMetres, frame, null, terms)
        for (cell in share.indices) share[cell] *= RIVERBANK_COVER
        return share
    }

    /** Each land cell's riverbank corridor half-width by the Nile's law, in kilometers, 0 where it drains nothing ([riverCorridors]). */
    private fun riverbankHalfWidthsKm(world: WorldMap): FloatArray {
        val config = world.config
        val land = world.sea.isLand
        val cellAreaSquareMetres = config.cellWidthKm * config.cellHeightKm * SQUARE_METRES_PER_SQUARE_KM
        val halfWidthKm = FloatArray(land.size)
        for (cell in land.indices) {
            if (!land[cell]) continue
            val dischargeCubicKmPerYear = world.rivers.flowAccumulation.data[cell] /
                MILLIMETRES_PER_METRE * cellAreaSquareMetres / CUBIC_METRES_PER_CUBIC_KM
            if (dischargeCubicKmPerYear <= 0.0) continue
            halfWidthKm[cell] = (HALF * NILE_VALLEY_FLOOR_KM *
                sqrt(dischargeCubicKmPerYear / NILE_DISCHARGE_CUBIC_KM_PER_YEAR)).toFloat()
                .coerceAtMost(WIDEST_CORRIDOR_HALF_KM)
        }
        return halfWidthKm
    }

    /**
     * The pale washes of dry country, per land cell, 0 to 1, before the drought weighs them: the
     * floors of the wadis, whose floods leave silt and gravel paler than the ground they cross,
     * and the alluvial fans spread at the foot of the uplands that shed them.
     *
     * A wadi's floor widens with its catchment as a river's valley does with its discharge,
     * because a dry country's floods grow with the ground that drains to them rather than with a
     * runoff it barely has. A fan is ground gentler than a hill country's within a few kilometers
     * of rough or rocky ground.
     */
    internal fun wadiAndFanWashes(
        world: WorldMap,
        altitudeMetres: FloatField,
        slopeDegrees: FloatArray,
        catchmentSquareKm: FloatArray,
        frame: GroundFrame,
        terms: Terms
    ): FloatArray {
        val land = world.sea.isLand
        val wadis = corridors(world, wadiHalfWidthsKm(world, catchmentSquareKm), altitudeMetres, frame, null, terms)

        val uplands = FloatField(world.width, world.height)
        for (cell in land.indices) {
            if (land[cell]) {
                uplands.data[cell] =
                    smoothstep(ROUGH_GROUND_START_DEGREES, BARE_ROCK_SLOPE_START_DEGREES, slopeDegrees[cell])
            }
        }
        val nearUplands = uplands.copy()
        GroundGaussian(frame, FAN_REACH_KM).apply(nearUplands)
        return FloatArray(land.size) { cell ->
            if (!land[cell]) {
                0f
            } else {
                val fan = smoothstep(0f, FAN_FULL_UPLAND_SHARE, nearUplands.data[cell]) *
                    (1f - uplands.data[cell]) * FAN_WASH_MOST
                max(wadis[cell] * WADI_WASH_MOST, fan)
            }
        }
    }

    /** Each land cell's wadi floor half-width by its catchment, in kilometers, 0 under [WADI_SMALLEST_CATCHMENT_SQUARE_KM] ([wadiAndFanWashes]). */
    private fun wadiHalfWidthsKm(world: WorldMap, catchmentSquareKm: FloatArray): FloatArray {
        val land = world.sea.isLand
        val halfWidthKm = FloatArray(land.size)
        for (cell in land.indices) {
            if (!land[cell] || catchmentSquareKm[cell] < WADI_SMALLEST_CATCHMENT_SQUARE_KM) continue
            halfWidthKm[cell] = (HALF * WADI_REFERENCE_FLOOR_KM *
                sqrt(catchmentSquareKm[cell] / WADI_REFERENCE_CATCHMENT_SQUARE_KM)).toFloat()
                .coerceAtMost(WIDEST_CORRIDOR_HALF_KM)
        }
        return halfWidthKm
    }

    /**
     * What each land cell drains, its own ground included, on the ground: [catchmentSquareKm], the
     * area, and [dischargeCubicKmPerYear], the runoff that area sends through the cell
     * (`Runoff.annualRunoffMm` over each cell's own ground). 0 at sea.
     */
    internal class Drainage(val catchmentSquareKm: FloatArray, val dischargeCubicKmPerYear: FloatArray)

    /**
     * The drainage tree `RiverResult.flowTarget` walks, accumulated in topological order: a cell
     * flows on once everything above it has reached it, so its sums are complete before they are
     * added downstream. Each cell's ground is its row's east-west step by a row's height, so a
     * polar catchment is the ground it covers and not the equator's cells.
     */
    internal fun drainageOf(world: WorldMap, frame: GroundFrame): Drainage {
        val land = world.sea.isLand
        val target = world.rivers.flowTarget
        val cellsAcross = world.width
        val waiting = IntArray(land.size)
        for (cell in land.indices) {
            val next = target[cell]
            if (land[cell] && next >= 0 && land[next]) waiting[next]++
        }
        val area = FloatArray(land.size)
        val discharge = DoubleArray(land.size)
        for (cell in land.indices) {
            if (!land[cell]) continue
            val groundSquareKm = frame.eastWestStepKm[cell / cellsAcross] * frame.cellHeightKm
            area[cell] = groundSquareKm.toFloat()
            discharge[cell] = Runoff.annualRunoffMm(world.climate, cell).toDouble() / MILLIMETRES_PER_METRE *
                groundSquareKm * SQUARE_METRES_PER_SQUARE_KM / CUBIC_METRES_PER_CUBIC_KM
        }
        val ready = IntArray(land.size)
        var readyCount = 0
        for (cell in land.indices) if (land[cell] && waiting[cell] == 0) ready[readyCount++] = cell
        var taken = 0
        while (taken < readyCount) {
            val cell = ready[taken++]
            val next = target[cell]
            if (next < 0 || !land[next]) continue
            area[next] += area[cell]
            discharge[next] += discharge[cell]
            waiting[next]--
            if (waiting[next] == 0) ready[readyCount++] = next
        }
        return Drainage(area, FloatArray(land.size) { discharge[it].toFloat() })
    }

    /** The lowlands' shares a land cell carries, each 0 to 1, 0 at sea ([lowlandOf]). */
    internal class Lowland(
        val wet: FloatArray,
        /** The drainage's own wet share, before the floodplains are laid over it: [wet] is the larger of it and the floodplain's. */
        val saturation: FloatArray,
        val straw: FloatArray,
        val tundra: FloatArray,
        /** The share of the ground that is open mire instead of the canopy the climate would grow. */
        val mire: FloatArray,
        val drainageIndex: FloatArray,
        /** The share of the cell the rivers' floodplains cover, in every climate. */
        val floodplain: FloatArray,
        /** The channels' own wetness before it is laid across their valley floors: the census's control on [floodplain]. */
        val channelWetness: FloatArray,
        /** How much of a tropical canopy is semi-deciduous, by the dry season's length; 0 outside the tropics. */
        val seasonalShareOfCanopy: FloatArray,
        /** The tropics' share, the blend of Koppen's coldest month of 18 C that the mire and the floodplain forest take. */
        val tropical: FloatArray,
        /** How much of the open cover is the boreal openings' ground: the taiga's winters, below the tree line's tundra, on the humid side of the aridity line. */
        val borealOpenShare: FloatArray
    )

    /**
     * The lowlands' shares, per land cell: how wet the ground is by its drainage, how long a dry
     * season the open cover cures in, and how far above the tree line the ground lies.
     *
     * **Wet** is a calibrated drainage proxy, not a prediction of saturated ground: at twenty
     * kilometers a cell knows neither its water table nor whether a bog has raised itself above
     * it. It is TOPMODEL's index (Beven and Kirkby 1979), `ln(a / tan beta)`, with `a` the runoff
     * the cell's catchment sends through each meter of its contour, the upstream sum of
     * `Runoff.annualRunoffMm` over each cell's ground ([drainageOf]) over the cell's width across
     * the flow, and `beta` its slope ([slopeDegrees]) floored at [GENTLEST_DRAINAGE_SLOPE_TANGENT].
     * The width is the width of a disc of the cell's own ground, the same whichever of the
     * routing's bearings the water left by, so no bearing of the grid makes ground wetter
     * (conventions rule 13). A flat cell standing below its region's ground ([DRAINAGE_REGION_KM])
     * is deepened by its depth there, in valley-floor rises, since no height above the drainage is
     * kept: a basin floor is where the region's groundwater comes up. The index is spread on the
     * ground ([DRAINAGE_SPREAD_ROWS]) and read on [SATURATION_START_LOG] to [SATURATION_FULL_LOG],
     * where the climate is humid: under an arid one (`ClimateTint.droughtAt`) evaporation holds the
     * water table down between floods, and only the floodplains are wet.
     * The floodplains along the rivers are the channels' own wetness laid across their valley
     * floors, as wide as the Nile's law makes them for their discharge and up to
     * [WIDEST_FLOODPLAIN_HALF_KM], on the ground no higher than [VALLEY_FLOOR_RISE_METRES] above
     * the channel, as [corridors] keeps them, at the strength and on the floor [terms] names.
     *
     * Frozen ground saturates sooner: its index gains the log of [SOIL_PROFILE_METRES] over
     * [ACTIVE_LAYER_METRES], blended on the mean annual temperature across the permafrost zones.
     * **Mire** is the wet share outside the tropics ([TROPICAL_COLDEST_C]), where saturated ground
     * opens the canopy.
     *
     * **Straw** is the share of the snow-free year the open cover is not green
     * ([strawShareOfSnowFreeYear]): the dormant months, and the growing months the dry season cures,
     * by the drier half-year's share of the year's rain, [FULL_STRAW_DRY_HALF_SHARE] to
     * [STRAWLESS_DRY_HALF_SHARE], where that half is warm enough to grow in ([GROWTH_START_C]); and
     * **tundra** the warmest month below the tree line's 10 C, blended [TREE_LINE_BLEND_C] either
     * side. Both edges follow the latitude for a real reason,
     * and [groundColor] lays both, and the wet, on the open share of the ground alone.
     *
     * **Floodplain** is the floodplains' share in every climate, which [groundColor] draws as river
     * woodland on the open ground and floodplain forest under the cover. **Seasonal** is how much of
     * a tropical canopy is semi-deciduous, by the drier half-year's share,
     * [SEMIDECIDUOUS_DRY_HALF_SHARE] to [EVERGREEN_DRY_HALF_SHARE], gated by the same tropical blend
     * as the mire, so it is zero wherever the coldest month is under 16 C.
     *
     * Outside the humid climates the floodplain is wet only on its woodland share: a dry
     * country's valley floor is grass and shrub on ground the evaporation keeps dry between
     * floods, with the gallery woodland along the channel, so its floodplain is wet by
     * `share + (1 - share) * humid` of its share, all of it where the climate is humid. The share
     * is the one [groundColor] draws the woodland by, [woodlandShareOfFloodplain] where the year is
     * humid and [aridWoodlandShareOfFloodplain] where it is arid, a line in the [drought] between
     * them, because the woodland and the wet ground of an arid river's belt are one excess of
     * vegetation over the upland seen twice. **Open boreal** is the share of the open cover that is the boreal
     * openings' ground: the taiga's winters ([TAIGA_COLDEST_C]), less the tundra's share, on the
     * humid side of the aridity line ([ARID_RATIO] to [HUMID_RATIO]), which the cold steppes, with
     * the same winters, are not.
     */
    internal fun lowlandOf(
        world: WorldMap,
        altitudeMetres: FloatField,
        slopeDegrees: FloatArray,
        regionalAltitudeMetres: FloatArray,
        drainage: Drainage,
        frame: GroundFrame,
        drought: FloatArray,
        woodlandShareOfFloodplain: Float,
        aridWoodlandShareOfFloodplain: Float,
        terms: Terms
    ): Lowland {
        val land = world.sea.isLand
        val cellsAcross = world.width
        val index = FloatField(world.width, world.height)
        for (cell in land.indices) {
            if (!land[cell]) continue
            val groundSquareKm = frame.eastWestStepKm[cell / cellsAcross] * frame.cellHeightKm
            val widthMetres = 2.0 * sqrt(groundSquareKm / PI) * METRES_PER_KM
            val leastCubicMetres = LEAST_COUNTED_RUNOFF_MM / MILLIMETRES_PER_METRE * groundSquareKm * SQUARE_METRES_PER_SQUARE_KM
            val drainedCubicMetres = max(drainage.dischargeCubicKmPerYear[cell] * CUBIC_METRES_PER_CUBIC_KM, leastCubicMetres)
            val specificSquareMetres = drainedCubicMetres / widthMetres
            val tangent = max(tan(slopeDegrees[cell] / DEGREES_PER_RADIAN), GENTLEST_DRAINAGE_SLOPE_TANGENT)
            val flat = 1f - smoothstep(FLAT_GROUND_DEGREES, SAND_SHEDDING_DEGREES, slopeDegrees[cell])
            val depthMetres = max(0f, regionalAltitudeMetres[cell] - altitudeMetres.data[cell])
            val frozen = 1f - smoothstep(
                VegetationDensity.CONTINUOUS_PERMAFROST_C, VegetationDensity.DISCONTINUOUS_PERMAFROST_C,
                world.climate.temperature.data[cell]
            )
            index.data[cell] = (ln(specificSquareMetres / tangent) +
                flat * ln(1.0 + depthMetres / VALLEY_FLOOR_RISE_METRES) +
                frozen * ln(SOIL_PROFILE_METRES / ACTIVE_LAYER_METRES)).toFloat()
        }
        val spread = GroundGaussian(frame, DRAINAGE_SPREAD_ROWS * frame.cellHeightKm).landAverage(index, land)

        // The channels' own wetness, unspread, laid across their valley floors.
        val floodplainHalfKm = FloatArray(land.size)
        val channelWetness = FloatArray(land.size)
        for (cell in land.indices) {
            if (!land[cell]) continue
            channelWetness[cell] = smoothstep(SATURATION_START_LOG, SATURATION_FULL_LOG, index.data[cell])
            val discharge = drainage.dischargeCubicKmPerYear[cell].toDouble()
            if (discharge <= 0.0 || channelWetness[cell] <= 0f) continue
            floodplainHalfKm[cell] = (HALF * NILE_VALLEY_FLOOR_KM * sqrt(discharge / NILE_DISCHARGE_CUBIC_KM_PER_YEAR)).toFloat()
                .coerceAtMost(WIDEST_FLOODPLAIN_HALF_KM)
        }
        val floodplain = corridors(world, floodplainHalfKm, altitudeMetres, frame, channelWetness, terms)

        val wet = FloatArray(land.size)
        val saturation = FloatArray(land.size)
        val straw = FloatArray(land.size)
        val tundra = FloatArray(land.size)
        val mire = FloatArray(land.size)
        val seasonal = FloatArray(land.size)
        val tropicalShare = FloatArray(land.size)
        val borealOpen = FloatArray(land.size)
        val climate = world.climate
        for (cell in land.indices) {
            if (!land[cell]) continue
            // Where the year is arid the evaporation holds the water table below the ground between
            // floods, so only the rivers' floodplains, fed from wetter country upstream, are wet, and
            // of a dry country's floodplain only the woodland's share by the channel.
            val dryness = drought[cell]
            val humid = 1f - dryness
            val share = woodlandShareOfFloodplain + (aridWoodlandShareOfFloodplain - woodlandShareOfFloodplain) * dryness
            val floodplainWet = floodplain[cell] * (share + (1f - share) * humid)
            saturation[cell] = smoothstep(SATURATION_START_LOG, SATURATION_FULL_LOG, spread[cell]) * humid
            wet[cell] = max(saturation[cell], floodplainWet)
            val julyHalf = climate.julyHalfPrecipitation.data[cell]
            val januaryHalf = climate.januaryHalfPrecipitation.data[cell]
            val year = julyHalf + januaryHalf
            val dryHalfShare = if (year > 0f) min(julyHalf, januaryHalf) / year else 0f
            val dryHalfC = if (julyHalf <= januaryHalf) climate.julyTemperature.data[cell] else climate.januaryTemperature.data[cell]
            val curing = (1f - smoothstep(FULL_STRAW_DRY_HALF_SHARE, STRAWLESS_DRY_HALF_SHARE, dryHalfShare)) *
                smoothstep(GROWTH_START_C, GROWTH_FULL_C, dryHalfC)
            straw[cell] = strawShareOfSnowFreeYear(
                climate.summerTemperature.data[cell], climate.winterTemperature.data[cell], curing
            )
            val tropical = smoothstep(
                TROPICAL_COLDEST_C - TREE_LINE_BLEND_C, TROPICAL_COLDEST_C + TREE_LINE_BLEND_C,
                climate.winterTemperature.data[cell]
            )
            mire[cell] = wet[cell] * (1f - tropical)
            seasonal[cell] = (1f - smoothstep(SEMIDECIDUOUS_DRY_HALF_SHARE, EVERGREEN_DRY_HALF_SHARE, dryHalfShare)) * tropical
            tundra[cell] = 1f - smoothstep(
                TREE_LINE_WARMEST_C - TREE_LINE_BLEND_C, TREE_LINE_WARMEST_C + TREE_LINE_BLEND_C,
                climate.summerTemperature.data[cell]
            )
            tropicalShare[cell] = tropical
            val taigaWinter = 1f - smoothstep(
                TAIGA_COLDEST_C - TREE_LINE_BLEND_C, TAIGA_COLDEST_C + TREE_LINE_BLEND_C,
                climate.winterTemperature.data[cell]
            )
            borealOpen[cell] = taigaWinter * (1f - tundra[cell]) * smoothstep(ARID_RATIO, HUMID_RATIO, aridityRatioOf(world, cell))
        }
        return Lowland(wet, saturation, straw, tundra, mire, index.data, floodplain, channelWetness, seasonal, tropicalShare, borealOpen)
    }

    /**
     * The share of a snow-free year's composite in which the open cover is not green, 0 to 1: the
     * months the grass is dormant, below [GROWTH_START_C] but above freezing, and of the growing
     * months the share the dry season cures ([curing]), over the months free of snow.
     *
     * The year is the sinusoid between the warmest and the coldest month that [frozenShareOfYear]
     * takes, the pair the snow is read from, so the frozen share is the same one the snow's share
     * is drawn from; the dormant share is the same sinusoid's share under [GROWTH_START_C] less its
     * share under 0 C. A composite keeps the snow-free months, so the sum is divided by the share
     * of the year they are: `(dormant + (1 - dormant - frozen) * curing) / (1 - frozen)`, and 0
     * where the whole year is frozen.
     */
    internal fun strawShareOfSnowFreeYear(warmestMonthC: Float, coldestMonthC: Float, curing: Float): Float {
        val frozen = frozenShareOfYear(warmestMonthC, coldestMonthC)
        if (frozen >= 1f) return 0f
        val dormant = frozenShareOfYear(warmestMonthC - GROWTH_START_C, coldestMonthC - GROWTH_START_C) - frozen
        return ((dormant + (1f - dormant - frozen) * curing) / (1f - frozen)).coerceIn(0f, 1f)
    }

    /**
     * The share of each land cell a set of channel corridors covers, 0 to 1: a corridor
     * [halfWidthKm] either side of each channel cell (0 where there is none), across the ground
     * no more than [VALLEY_FLOOR_RISE_METRES] above that channel, each channel as strong as
     * [channelStrength] says (1 everywhere when it is null), drawn as [terms] says
     * ([Terms.corridorStrength] and [Terms.corridorFloorCells]).
     *
     * The share is the corridor's overlap with the cell along the great circle between their
     * centers, so one three cells wide covers its neighbors too and fades at its edges by how far
     * into them it reaches; where two corridors reach a cell it takes the larger. A cell's own size
     * is its ground's, its row's east-west step by a row's height, so a corridor near a pole covers
     * as much ground as one at the equator.
     *
     * A corridor narrower than its floor ([NARROWEST_DRAWN_CORRIDOR_CELLS]) is drawn across the
     * floor at the strength that keeps its area: its width over the floor's, times its reach's
     * length factor ([reachLengthFactorsOf]), so the cells a reach crosses carry the corridor's
     * width times the reach's length and the floor spreads the corridor without widening it. On a
     * straight reach at the equator the floor's spread is the triangle (1, 1/2, 1/2) across the
     * channel cell and its two neighbors, the expectation of a cell's overlap with a corridor whose
     * place in its channel cell is unknown: the routing puts every channel at a cell's center and
     * the river runs somewhere in the cell.
     *
     * The strength stops at a whole cell, and a corridor as wide as its floor is drawn by its own
     * overlap as it always was, so near the floor a reach whose factor is over 1 draws less than the
     * law: at a half-width of 0.9 of a cell 0.85 of it on the equator's diagonals (0.92 along a row
     * and 0.97 on a diagonal at 60 degrees), and at a whole cell, where the overlap alone draws it,
     * 0.77 on the equator's diagonals, 0.83 along a row and 0.88 on a diagonal at 60. Only rivers
     * past about 500 cubic km a year on the application's grid are that wide. Carrying the excess to
     * the neighbors would widen the overlap of every corridor past its floor, the drawing kept to the
     * bit there, so it is left and stated (docs/TODO.md, LT1e-1).
     */
    private fun corridors(
        world: WorldMap,
        halfWidthKm: FloatArray,
        altitudeMetres: FloatField,
        frame: GroundFrame,
        channelStrength: FloatArray?,
        terms: Terms
    ): FloatArray = corridorsOn(
        world.sea.isLand, world.rivers.flowTarget, halfWidthKm, altitudeMetres, frame, channelStrength,
        terms.corridorStrength, terms.corridorFloorCells
    )

    /**
     * [corridors] on the cells [land] marks, each channel draining to its [flowTarget] (an index,
     * or -1 where its water leaves the grid), with the floor [floorCells] cells wide and the
     * strength [strengthLaw] draws: for the world's own fields, and for the guards' straight reaches
     * on a grid of their own.
     */
    internal fun corridorsOn(
        land: BooleanArray,
        flowTarget: IntArray,
        halfWidthKm: FloatArray,
        altitudeMetres: FloatField,
        frame: GroundFrame,
        channelStrength: FloatArray?,
        strengthLaw: CorridorStrength,
        floorCells: Float
    ): FloatArray {
        val cellsAcross = frame.cellsAcross
        val cellsDown = frame.cellsDown
        val cellKmOfRow = cellKmOfRow(frame)
        var widest = 0f
        for (cell in halfWidthKm.indices) widest = max(widest, halfWidthKm[cell])
        widest = max(widest, cellKmOfRow.max() * floorCells * HALF)
        val largestCellKm = cellKmOfRow.max()
        val reachRows = ceil((widest + largestCellKm) / frame.cellHeightKm).toInt()
        val reachColumnsOfRow = IntArray(cellsDown) { row ->
            ceil((widest + largestCellKm) / frame.eastWestStepKm[row]).toInt().coerceAtMost(frame.halfTurnColumns)
        }
        val reachFactor = if (strengthLaw == CorridorStrength.AREA) {
            reachLengthFactorOfChannels(flowTarget, halfWidthKm, frame, floorCells)
        } else {
            null
        }
        val share = FloatArray(land.size)
        val widestReachColumns = reachColumnsOfRow.max()
        parallelChunks(0, cellsDown) { startRow, endRow ->
            // A row's distances to every channel in reach, by the rows between and the columns
            // apart: the same for every cell of the row, so the arc is taken once per row.
            val distanceKm = Array(2 * reachRows + 1) { FloatArray(widestReachColumns + 1) }
            for (row in startRow until endRow) {
                for (rowOffset in -reachRows..reachRows) {
                    val channelRow = row + rowOffset
                    if (channelRow < 0 || channelRow >= cellsDown) continue
                    val distances = distanceKm[rowOffset + reachRows]
                    for (columns in 0..reachColumnsOfRow[channelRow]) {
                        distances[columns] = frame.arcKm(frame.haversineBetween(0, row, columns, channelRow)).toFloat()
                    }
                }
                val cellKm = cellKmOfRow[row]
                val narrowestHalfKm = cellKm * floorCells * HALF
                for (column in 0 until cellsAcross) {
                    val cell = row * cellsAcross + column
                    if (!land[cell]) continue
                    val altitude = altitudeMetres.data[cell]
                    var best = 0f
                    for (rowOffset in -reachRows..reachRows) {
                        val channelRow = row + rowOffset
                        if (channelRow < 0 || channelRow >= cellsDown) continue
                        val distances = distanceKm[rowOffset + reachRows]
                        val reachColumns = reachColumnsOfRow[channelRow]
                        for (columnOffset in -reachColumns..reachColumns) {
                            var channelColumn = (column + columnOffset) % cellsAcross
                            if (channelColumn < 0) channelColumn += cellsAcross
                            val channel = channelRow * cellsAcross + channelColumn
                            val physicalHalf = halfWidthKm[channel]
                            if (physicalHalf <= 0f) continue
                            val half = max(physicalHalf, narrowestHalfKm)
                            val drawnShare = when (strengthLaw) {
                                CorridorStrength.AREA ->
                                    if (physicalHalf >= half) 1f else min(physicalHalf / half * reachFactor!![channel], 1f)
                                CorridorStrength.AREA_PER_CELL -> physicalHalf / half
                                CorridorStrength.SQUARE_ROOT -> sqrt(physicalHalf / half)
                            }
                            val strength = drawnShare * (channelStrength?.get(channel) ?: 1f)
                            if (strength <= best) continue
                            val distance = distances[if (columnOffset < 0) -columnOffset else columnOffset]
                            val overlapKm = min(distance + cellKm * HALF, half) - max(distance - cellKm * HALF, -half)
                            if (overlapKm <= 0f) continue
                            val rise = altitude - altitudeMetres.data[channel]
                            val onTheFloor = 1f - smoothstep(0f, VALLEY_FLOOR_RISE_METRES, rise)
                            best = max(best, (overlapKm / cellKm).coerceAtMost(1f) * strength * onTheFloor)
                        }
                    }
                    share[cell] = best
                }
            }
        }
        return share
    }

    /** A cell's size for the corridors, in kilometers, per row: the side of a square of its ground, its row's east-west step by a row's height. */
    private fun cellKmOfRow(frame: GroundFrame): FloatArray =
        FloatArray(frame.cellsDown) { row -> sqrt(frame.eastWestStepKm[row] * frame.cellHeightKm).toFloat() }

    /**
     * The routing's step from a channel to its [receiver] as one of the bearings
     * [reachLengthFactorsOf] measures: [REACH_ALONG_A_ROW], [REACH_ALONG_A_COLUMN],
     * [REACH_DOWN_A_DIAGONAL] (a row south and a column east, or a row north and a column west) or
     * [REACH_UP_A_DIAGONAL]; -1 where the channel drains to no neighbor, its water leaving the
     * grid or leaving a lake by a far outlet. A step across a pole, from the first or last row to the
     * same row half a turn round ([GroundFrame.northOf]), is a step along the meridian, a column's.
     */
    internal fun reachBearingOf(channel: Int, receiver: Int, frame: GroundFrame): Int {
        if (receiver < 0) return -1
        val cellsAcross = frame.cellsAcross
        val rowStep = receiver / cellsAcross - channel / cellsAcross
        var columnStep = receiver % cellsAcross - channel % cellsAcross
        if (columnStep > frame.halfTurnColumns) columnStep -= cellsAcross
        if (columnStep < -frame.halfTurnColumns) columnStep += cellsAcross
        val row = channel / cellsAcross
        val acrossAPole = rowStep == 0 && (columnStep == frame.halfTurnColumns || columnStep == -frame.halfTurnColumns) &&
            (row == 0 || row == frame.cellsDown - 1)
        return when {
            acrossAPole -> REACH_ALONG_A_COLUMN
            rowStep < -1 || rowStep > 1 || columnStep < -1 || columnStep > 1 || (rowStep == 0 && columnStep == 0) -> -1
            rowStep == 0 -> REACH_ALONG_A_ROW
            columnStep == 0 -> REACH_ALONG_A_COLUMN
            rowStep == columnStep -> REACH_DOWN_A_DIAGONAL
            else -> REACH_UP_A_DIAGONAL
        }
    }

    /**
     * Each channel's reach length factor ([reachLengthFactorsOf]) for the step to its receiver
     * along [flowTarget]; 1 where there is no channel, or no step to a neighbor ([reachBearingOf]).
     */
    internal fun reachLengthFactorOfChannels(
        flowTarget: IntArray,
        halfWidthKm: FloatArray,
        frame: GroundFrame,
        floorCells: Float
    ): FloatArray {
        val factors = reachLengthFactorsOf(frame, floorCells)
        return FloatArray(halfWidthKm.size) { channel ->
            if (halfWidthKm[channel] <= 0f) {
                1f
            } else {
                val bearing = reachBearingOf(channel, flowTarget[channel], frame)
                if (bearing < 0) 1f else factors[(channel / frame.cellsAcross) * REACH_BEARINGS + bearing]
            }
        }
    }

    /**
     * How much stronger a corridor narrower than its floor is drawn, per row and per bearing of
     * the routing's step, so that the cells a straight reach crosses carry its width times its
     * length: twice the step's ground length over the area the floor's overlap lays per step,
     * `2 L / sum(min(overlap / cellKm, 1) x ground / half)` over the cells of one step of the
     * reach, each cell taking the largest overlap of any channel along it, as [corridors] takes it.
     * Indexed `row x REACH_BEARINGS + bearing` ([reachBearingOf]).
     *
     * The floor's spread is not the same on every bearing: on a reach along a row or a column each
     * cross-flow neighbor is one channel cell's nearest, while on a diagonal two channel cells share
     * each of them and the larger of two overlaps is less than their sum, so without this a diagonal
     * reach draws 0.77 of its area at the equator. Along a row or a column the factor is 1 at the
     * equator and departs from it toward the poles, where a row's east-west step falls under a
     * cell's size; it is reckoned on each row's own cells, so it holds on every row and every grid.
     * 1 everywhere when [floorCells] is zero, the floor that never binds.
     */
    internal fun reachLengthFactorsOf(frame: GroundFrame, floorCells: Float): FloatArray {
        val cellsDown = frame.cellsDown
        val factors = FloatArray(cellsDown * REACH_BEARINGS) { 1f }
        if (floorCells <= 0f) return factors
        val cellKmOfRow = cellKmOfRow(frame)
        // How far a floor's overlap reaches from its channel on a row, in kilometers: the floor's
        // half and half the cell's own size.
        fun reachKmOfRow(row: Int): Double = cellKmOfRow[row] * (floorCells + 1f) * HALF.toDouble()
        val reachRows = ceil(cellKmOfRow.max() * (floorCells + 1f) * HALF / frame.cellHeightKm).toInt() + 1
        for (row in 0 until cellsDown) {
            // The most columns a floor reaches across on any row near this one, so no cell a
            // channel's floor overlaps is left out.
            var reachColumns = 1
            for (near in max(0, row - reachRows)..min(cellsDown - 1, row + reachRows)) {
                reachColumns = max(reachColumns, ceil(reachKmOfRow(near) / frame.eastWestStepKm[near]).toInt() + 1)
            }
            reachColumns = min(reachColumns, frame.halfTurnColumns)
            for (bearing in 0 until REACH_BEARINGS) {
                val columnStep = REACH_COLUMN_STEPS[bearing]
                val rowStep = REACH_ROW_STEPS[bearing]
                // The reach runs on over a pole as the routing's steps do ([GroundFrame.cellAt]), so
                // on the polar rows, where the kernel reads whole rows, its channels across the pole
                // are counted as the kernel counts them.
                fun channelAt(step: Int): Int = frame.cellAt(0, row, step * columnStep, step * rowStep)
                val next = channelAt(1)
                val stepKm = frame.arcKm(frame.haversineBetween(0, row, frame.columnOf(next), frame.rowOf(next)))
                // The channels k steps along the reach from this row's, and the cells of one step:
                // a column across the rows for a reach along a row, and this row's cells for every
                // other, since each of their steps moves the reach a row.
                val channelSteps = if (rowStep == 0) reachColumns else reachRows
                // A row's cells counted once each, however far the reach runs round it.
                val acrossTheRow = min(reachColumns + reachRows, frame.halfTurnColumns)
                val cellsOfAStep = if (rowStep == 0) {
                    (max(0, row - reachRows)..min(cellsDown - 1, row + reachRows)).map { 0 to it }
                } else {
                    (-acrossTheRow..acrossTheRow).filter { it > -frame.halfTurnColumns }.map { it to row }
                }
                var areaPerStep = 0.0
                for ((column, cellRow) in cellsOfAStep) {
                    val cellKm = cellKmOfRow[cellRow].toDouble()
                    val half = cellKm * floorCells * HALF
                    var largest = 0.0
                    for (step in -channelSteps..channelSteps) {
                        val channel = channelAt(step)
                        if (channel < 0) continue
                        val distance = frame.arcKm(frame.haversineBetween(column, cellRow, frame.columnOf(channel), frame.rowOf(channel)))
                        val overlapKm = min(distance + cellKm * HALF, half) - max(distance - cellKm * HALF, -half)
                        if (overlapKm > 0.0) largest = max(largest, min(overlapKm / cellKm, 1.0))
                    }
                    areaPerStep += largest * frame.eastWestStepKm[cellRow] * frame.cellHeightKm / half
                }
                if (areaPerStep > 0.0) factors[row * REACH_BEARINGS + bearing] = (2.0 * stepKm / areaPerStep).toFloat()
            }
        }
        return factors
    }

    /** The two upwind averages, per cell: the streaks and the sand the wind brings. */
    internal class Traces(val streak: FloatArray, val supplyMetres: FloatArray)

    /**
     * Walks upwind from every land cell along the prevailing wind, a row's height of ground at a
     * time, and averages two fields along the way with an exponential weight: the small relief
     * over [STREAK_LENGTH_KM], which is the streak, and what the uplands shed ([sedimentOf]) over
     * [SAND_SUPPLY_REACH_KM], which is the sand the wind delivers. A walk stops at the sea, which
     * brings no sand and has no relief to streak.
     *
     * The wind is `ClimateResult.windEastwardMps` and `windSouthwardMps`, the annual surface wind
     * on the ground before the moisture march clamped its slant. It is read between cells
     * bilinearly as every field here is, and each step goes its length along it on the ground and
     * is carried back into cells by the cells' own lengths there, a column's being its row's
     * east-west step, so the walk follows the wind's bearing on the ground and turns where it
     * turns. The march's clamped `windMeridional` would hold a quarter of the dry land at one row
     * a column, which is the grid's diagonal, and lay every streak there along it.
     */
    internal fun upwindTraces(
        world: WorldMap,
        smallRelief: FloatField,
        shedMetres: FloatField,
        frame: GroundFrame
    ): Traces {
        val cellsAcross = world.width
        val cellsDown = world.height
        val land = world.sea.isLand
        val cellCount = cellsAcross * cellsDown
        val streak = FloatArray(cellCount)
        val supply = FloatArray(cellCount)
        val stepKm = frame.cellHeightKm
        val streakSteps = (TRACE_LENGTHS * STREAK_LENGTH_KM / stepKm).toInt().coerceAtLeast(1)
        val supplySteps = (TRACE_LENGTHS * SAND_SUPPLY_REACH_KM / stepKm).toInt().coerceAtLeast(1)
        val steps = max(streakSteps, supplySteps)
        val streakDecay = exp(-stepKm / STREAK_LENGTH_KM).toFloat()
        val supplyDecay = exp(-stepKm / SAND_SUPPLY_REACH_KM).toFloat()
        val eastwardMps = world.climate.windEastwardMps
        val southwardMps = world.climate.windSouthwardMps

        parallelChunks(0, cellCount) { from, to ->
            for (cell in from until to) {
                if (!land[cell]) continue
                var x = (cell % cellsAcross).toDouble()
                var y = (cell / cellsAcross).toDouble()
                var streakSum = 0f
                var streakWeights = 0f
                var supplySum = 0f
                var supplyWeights = 0f
                var streakWeight = 1f
                var supplyWeight = 1f
                for (step in 0..steps) {
                    val here = nearestCell(x, y, cellsAcross, cellsDown)
                    if (!land[here]) break
                    if (step <= streakSteps) {
                        streakSum += streakWeight * bilinear(smallRelief, x, y)
                        streakWeights += streakWeight
                        streakWeight *= streakDecay
                    }
                    supplySum += supplyWeight * bilinear(shedMetres, x, y)
                    supplyWeights += supplyWeight
                    supplyWeight *= supplyDecay
                    // A step along the wind on the ground, then back into cells: one column is
                    // the row's east-west step there, one row a row's height south.
                    val east = bilinear(eastwardMps, x, y).toDouble()
                    val south = bilinear(southwardMps, x, y).toDouble()
                    val speed = sqrt(east * east + south * south)
                    if (speed <= 0.0) break
                    val columnKm = frame.cellWidthKm * GroundFrame.cosLatitudeAtRowPosition(y + HALF, cellsDown)
                    x -= east / speed * stepKm / columnKm
                    y -= south / speed * stepKm / frame.cellHeightKm
                    if (y < 0.0 || y > cellsDown - 1.0) break
                }
                streak[cell] = if (streakWeights > 0f) streakSum / streakWeights else 0f
                supply[cell] = if (supplyWeights > 0f) supplySum / supplyWeights else 0f
            }
        }
        return Traces(streak, supply)
    }

    /**
     * The streak field's spread over the dry ground, weighted by its drought, times
     * [STREAK_FULL_SCALE_SIGMAS]: the value a full streak is packed at. One per world, so the
     * strongest streaks are the strongest this world's wind draws.
     */
    private fun streakScaleOf(streak: FloatArray, land: BooleanArray, drought: FloatArray): Float {
        var sumOfSquares = 0.0
        var weights = 0.0
        for (cell in streak.indices) {
            if (!land[cell] || drought[cell] <= 0f) continue
            sumOfSquares += drought[cell].toDouble() * streak[cell] * streak[cell]
            weights += drought[cell]
        }
        if (weights <= 0.0) return 1f
        return max(sqrt(sumOfSquares / weights).toFloat() * STREAK_FULL_SCALE_SIGMAS, 1e-6f)
    }

    private fun nearestCell(x: Double, y: Double, cellsAcross: Int, cellsDown: Int): Int {
        var column = floor(x + HALF).toInt() % cellsAcross
        if (column < 0) column += cellsAcross
        val row = floor(y + HALF).toInt().coerceIn(0, cellsDown - 1)
        return row * cellsAcross + column
    }

    /** [field] between cell centers, wrapping east-west and clamped at the poles. */
    private fun bilinear(field: FloatField, x: Double, y: Double): Float {
        val left = floor(x).toInt()
        val top = floor(y).toInt()
        val across = (x - left).toFloat()
        val down = (y - top).toFloat()
        val topRow = field.sample(left, top) + (field.sample(left + 1, top) - field.sample(left, top)) * across
        val bottomRow = field.sample(left, top + 1) +
            (field.sample(left + 1, top + 1) - field.sample(left, top + 1)) * across
        return topRow + (bottomRow - topRow) * down
    }

    private fun pack(first: Float, second: Float, third: Float, fourth: Float): Int =
        toByte(first) or (toByte(second) shl 8) or (toByte(third) shl 16) or (toByte(fourth) shl 24)

    private fun toByte(share: Float): Int = (share.coerceIn(0f, 1f) * 255f).roundToInt()

    private fun byteAt(packed: Int, index: Int): Int = (packed ushr (index * 8)) and 0xFF

    private fun smoothstep(edge0: Float, edge1: Float, value: Float): Float =
        Engraving.smoothstep(edge0, edge1, value)

    private fun argb(red: Int, green: Int, blue: Int): Int =
        (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
}

/**
 * The satellite ground of every cell, packed as [SatelliteGround.of] makes it.
 *
 * [composition] holds four bytes a cell, low first: iron red, rock, sand and salt, each a share of
 * the bare ground. [climate] holds the streak (128 is none), the riverbank green, the snow and the
 * drought. [terrain] holds the hamada's stone, the pale wash of wadis and fans, the pinkish buff of
 * partly reddened ground, and how far the rock breaks through the living cover. [lowland] holds
 * four, the share of the open ground that is wet by its drainage, the straw of a long dry season, the tundra above the tree
 * line and the open mire the wet ground makes of a canopy outside the tropics. [canopy] holds two,
 * low first: the floodplains' share of the cell, and the share the seasonal canopy covers; its top
 * two bytes are zero, so the card can carry it beside the lowland word's top byte in one exact
 * float. [zone] holds one byte, 0 to 255: [SatelliteGround.ZONE_ZERO_BYTE] where a cell is neither
 * tropical nor open boreal ground, the tropics' share above it and the open boreal ground's below;
 * the card carries it in the slot the biome takes on every other style, which the Satellite style,
 * drawing no engraving, never reads as a biome. [cover] is the living cover as drawn, 0 to 1, the
 * scarp woodland moved onto the relief. All seven are row-major, a cell each.
 * [woodlandShareOfFloodplain] and [aridWoodlandShareOfFloodplain] are the shares of a floodplain
 * the river's woodland covers where the year is humid and where it is arid, the figures the surface
 * was made with ([SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN] and
 * [SatelliteGround.ARID_WOODLAND_SHARE_OF_FLOODPLAIN] as drawn).
 */
class SatelliteSurface internal constructor(
    val composition: IntArray,
    val climate: IntArray,
    val terrain: IntArray,
    val cover: FloatArray,
    val lowland: IntArray,
    val canopy: IntArray,
    val zone: IntArray,
    val woodlandShareOfFloodplain: Float,
    val aridWoodlandShareOfFloodplain: Float
) {
    /** The same surface with [climate] in place of its own, for a reading that changes one byte of it. */
    internal fun withClimate(climate: IntArray): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain)

    /** The same surface with [lowland] in place of its own: the counterfactual without the lowlands' shares. */
    internal fun withLowland(lowland: IntArray): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain)

    /** The same surface with [canopy] in place of its own: the counterfactual without the floodplains or the seasonal canopy. */
    internal fun withCanopy(canopy: IntArray): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain)

    /** The same surface with [cover] in place of its own, its bytes kept: a counterfactual of the living cover alone. */
    internal fun withCover(cover: FloatArray): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain)

    /** The same surface drawing its woodland by [humid] and [arid] in place of its own shares, its bytes kept: the law's color alone. */
    internal fun withWoodlandShares(humid: Float, arid: Float): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, humid, arid)

    /** The same surface with [zone] in place of its own: the counterfactual without the open boreal ground or the tropics' gate. */
    internal fun withZone(zone: IntArray): SatelliteSurface =
        SatelliteSurface(composition, climate, terrain, cover, lowland, canopy, zone, woodlandShareOfFloodplain, aridWoodlandShareOfFloodplain)
}
