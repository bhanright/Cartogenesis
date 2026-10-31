package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.Contours
import com.cartogenesis.cartography.geometry.GridFrame
import com.cartogenesis.cartography.geometry.Layer
import com.cartogenesis.worldgen.model.WorldMap

/**
 * The satellite surface's color layers the census reads, shared by the per-merge census
 * (`SatelliteStyleTest`, 512 rows) and the deep tier's (`LowlandTextureTest`, 1,024 rows).
 */
internal object SatelliteLayers {

    /**
     * The scarp woodland's color layers' levels: its change in light as a share of the light
     * without it, traced either way at a twentieth and a tenth of the light.
     */
    val SCARP_COLOR_LEVELS = floatArrayOf(-0.1f, -0.05f, 0.05f, 0.1f)

    /**
     * Each land cell's light on [surface] over its light on the same world drawn with [without],
     * less one, signed or as its size; 0 at sea. The surface drawn without is made from the world
     * again, so every byte the term reaches (the snow's mask, the wet ground's share of the open
     * ground) is worked out without it.
     */
    fun colorChange(world: WorldMap, surface: SatelliteSurface, without: SatelliteGround.Terms, signed: Boolean): FloatArray {
        val land = world.sea.isLand
        val bare = SatelliteGround.of(world, without)
        return FloatArray(land.size) {
            if (!land[it]) 0f else {
                val with = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(surface, it))
                val withoutIt = LowlandTexture.luminanceOfColor(SatelliteGround.groundColor(bare, it))
                val ratio = with / withoutIt.coerceAtLeast(1e-6) - 1.0
                (if (signed) ratio else kotlin.math.abs(ratio)).toFloat()
            }
        }
    }

    /** The scarp woodland's color layers: [surface]'s light against the same world's without the term ([colorChange]), at each of [SCARP_COLOR_LEVELS]. */
    fun scarpColorLayers(world: WorldMap, surface: SatelliteSurface, name: String): List<Layer> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        val change = colorChange(world, surface, SatelliteGround.Terms(woodlandPerReliefMetre = 0f), signed = true)
        return SCARP_COLOR_LEVELS.map { level ->
            Layer("$name at %+.2f".format(level), Contours.ofField(change, level, frame, land), smoothField = true)
        }
    }

    /** The riparian law's unsigned color layer's level: a tenth of the light, the census's color layers' step. */
    const val RIPARIAN_COLOR_CHANGE = 0.1f

    /**
     * The riparian law's color layers: [surface]'s light against the same world's drawn [without]
     * the law ([colorChange]), its size at [RIPARIAN_COLOR_CHANGE] and its sign at each of
     * [SCARP_COLOR_LEVELS].
     */
    fun riparianLawLayers(
        world: WorldMap,
        surface: SatelliteSurface,
        name: String,
        without: SatelliteGround.Terms = SatelliteGround.Terms.WITHOUT_RIPARIAN_LAW
    ): List<Layer> {
        val frame = GridFrame.of(world.config)
        val land = world.sea.isLand
        val size = colorChange(world, surface, without, signed = false)
        val signed = colorChange(world, surface, without, signed = true)
        return listOf(Layer("$name at %.2f".format(RIPARIAN_COLOR_CHANGE), Contours.ofField(size, RIPARIAN_COLOR_CHANGE, frame, land), smoothField = true)) +
            SCARP_COLOR_LEVELS.map { level ->
                Layer("$name at %+.2f".format(level), Contours.ofField(signed, level, frame, land), smoothField = true)
            }
    }

    /**
     * The riparian law's census control: its color layers ([riparianLawLayers]) with every land
     * cell's drought replaced by a field stepped from 0 to 1 in bands of rows [pitchCells] apart,
     * on both sides of the difference, so the soil, the barren ground and the streaks the drought
     * also moves cancel and only the law's own term carries the steps; the corridors drawn at
     * [corridorStrength] on both sides.
     */
    fun riparianLawOnASteppedDrought(
        world: WorldMap,
        pitchCells: Double,
        name: String,
        corridorStrength: SatelliteGround.CorridorStrength = SatelliteGround.CorridorStrength.AREA
    ): List<Layer> {
        val across = world.width
        val stepped = { cell: Int, _: Float -> if (kotlin.math.sin(2.0 * Math.PI * (cell / across) / pitchCells) >= 0.0) 1f else 0f }
        val surface = SatelliteGround.of(world, SatelliteGround.Terms(droughtOf = stepped, corridorStrength = corridorStrength))
        val without = SatelliteGround.Terms(
            aridWoodlandShareOfFloodplain = SatelliteGround.WOODLAND_SHARE_OF_FLOODPLAIN, droughtOf = stepped,
            corridorStrength = corridorStrength
        )
        return riparianLawLayers(world, surface, name, without)
    }

    /**
     * The scarp woodland's census control: the same law with its relief stepped by [stepMetres]
     * either way in bands of rows [pitchCells] apart, a row-aligned edge laid into the term.
     */
    fun steppedRelief(world: WorldMap, stepMetres: Float, pitchCells: Double): SatelliteSurface {
        val across = world.width
        return SatelliteGround.of(world, SatelliteGround.Terms(reliefOf = { cell, reliefMetres ->
            val band = kotlin.math.sin(2.0 * Math.PI * (cell / across) / pitchCells)
            reliefMetres + if (band >= 0.0) stepMetres else -stepMetres
        }))
    }
}
