package com.cartogenesis.worldgen.model

import kotlinx.serialization.Serializable

import com.cartogenesis.worldgen.pipeline.ClimateResult
import com.cartogenesis.worldgen.pipeline.CultureResult
import com.cartogenesis.worldgen.pipeline.ErosionResult
import com.cartogenesis.worldgen.pipeline.LandmarkResult
import com.cartogenesis.worldgen.pipeline.NationResult
import com.cartogenesis.worldgen.pipeline.OceanResult
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.RiverResult
import com.cartogenesis.worldgen.pipeline.SeaLevelResult
import com.cartogenesis.worldgen.pipeline.TerrainResult

@Serializable
enum class LabelKind { REGION, SETTLEMENT, MOUNTAIN, WATER, POINT_OF_INTEREST }

@Serializable
data class MapLabel(
    val id: Long,
    val text: String,
    /** Normalized 0..1 map coordinates, so labels survive a change of resolution. */
    val x: Float,
    val y: Float,
    val kind: LabelKind = LabelKind.POINT_OF_INTEREST
)

/**
 * Everything a renderer or exporter needs to draw a finished world: one result per stage, in the
 * order the pipeline produces them, plus the settings they were produced from.
 *
 * Implements [PartialWorld] — every stage non-null here, by construction — which is what lets a
 * live, fully-generated world be handed straight back to
 * [com.cartogenesis.worldgen.WorldGenerationEngine.generate] as `previous` with no conversion: a
 * `WorldMap` already *is* the complete case of a partial one.
 */
data class WorldMap(
    override val config: WorldGenConfig,
    override val terrain: TerrainResult,
    override val plates: PlateResult,
    override val erosion: ErosionResult,
    override val sea: SeaLevelResult,
    override val ocean: OceanResult,
    override val climate: ClimateResult,
    override val rivers: RiverResult,
    override val nations: NationResult,
    override val cultures: CultureResult,
    override val landmarks: LandmarkResult,
    override val labels: List<MapLabel> = emptyList()
) : PartialWorld {
    /** Cells across and down. Every per-cell array in here is this size, row-major. */
    val width: Int get() = config.width
    val height: Int get() = config.height

    /** Height with tectonics applied and erosion done, 0..1, before the shoreline was chosen. */
    val elevation: FloatField get() = erosion.height

    /** Elevation relative to the shoreline: positive on land, negative at sea. */
    val relativeElevation: FloatField get() = sea.relativeElevation

    /**
     * How much living cover the ground carries, 0 on bare rock or ice to 1 under a closed forest,
     * one entry per cell, row-major, and 0 at sea.
     *
     * Beside [relativeElevation] rather than reached through the climate stage because this is a
     * property of the surface that stages outside the climate are meant to read. One does today —
     * the map's canopy darkening — and the two that the field was built for do not yet: erosion
     * should scale its erodibility by roughly `1 - 0.5 * density`, since a vegetated slope resists
     * about twice as well as a bare one (Istanbulluoglu and Bras 2005). That is S3's and H3's, it
     * needs the provisional climate march S3 is chartered to add, and TODO.md carries the entry.
     */
    val vegetationDensity: FloatField get() = climate.vegetationDensity

    fun isLand(x: Int, y: Int): Boolean = sea.isLand[y * width + x]

    /**
     * Land as a share of the planet's surface, water included — not as a share of anything else:
     * by area on the sphere, each cell weighing the cosine of its row's latitude, as the ocean's
     * share is reckoned ([com.cartogenesis.worldgen.pipeline.SeaLevelStage.oceanShareOfSurface]).
     */
    fun landFraction(): Float {
        var land = 0.0
        var all = 0.0
        for (row in 0 until height) {
            val weight = kotlin.math.cos(kotlin.math.PI / 2 - (row + 0.5) / height * kotlin.math.PI)
            var landInRow = 0
            for (column in 0 until width) if (sea.isLand[row * width + column]) landInRow++
            land += weight * landInRow
            all += weight * width
        }
        return (land / all).toFloat()
    }
}
