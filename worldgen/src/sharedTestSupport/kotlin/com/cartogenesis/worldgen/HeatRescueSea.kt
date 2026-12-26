package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.SeaLevelResult

/**
 * A sea whose heat the ocean's cycle cannot solve, for the guards of the solve that rescues it
 * (`OceanStage.circulateUnder`).
 *
 * The southern eight rows of the 64-row world the link guard made (`WorldLinkWorldTest`: seed
 * 718106 under its changed settings, at ten plates), drawn in [SOUTHERN_ROWS], with every row north
 * of them sea and the floor and the land flat. That world's ocean failed by name before the rescue
 * (`OceanSolveFailure`, its heat's relative residual 981 against the tolerance's 0.001). The cut
 * was made by trial: the floor flattened, the northern three quarters made sea, then rows 48 to 55
 * as well, and each still failed the cycle; rows 60 to 63 alone, the polar row alone, or the
 * world's settings at Earth's tilt, the cycle solves. The settings kept are the climate's two the
 * ocean reads among the link guard's changed ones, the tilt and the rain shadow.
 */
object HeatRescueSea {

    /** Map rows 56 to 63 of the 128-column world, `#` land and `.` sea, the last row the pole's. */
    val SOUTHERN_ROWS = listOf(
        "############################.############################################..###############.....................................#",
        "############################...##########################.....########################.......................................###",
        "########################################################..#.....##################..........................................####",
        "#######################################################...#......########.#................................................#####",
        "######################################################..###.....#####.................................................##########",
        "#####################################################....####.########..####........................................############",
        "############################################################.#...###############...................................#############",
        "################################################################################################################################"
    )

    const val ROWS = 64

    /** The link guard's world's settings that the ocean reads: its tilt and its rain shadow. */
    fun config(): WorldGenConfig {
        val base = WorldGenConfig.forRows(718106L, ROWS)
        return base.copy(climate = base.climate.copy(seasonalTiltDegrees = 21.5f, rainShadowScale = 3.3f))
    }

    /** The drawn sea: land a tenth above the shoreline, the floor three tenths below it. */
    fun sea(config: WorldGenConfig = config()): SeaLevelResult {
        val across = config.width
        val firstDrawn = config.height - SOUTHERN_ROWS.size
        val isLand = BooleanArray(across * config.height) { cell ->
            val row = cell / across
            row >= firstDrawn && SOUTHERN_ROWS[row - firstDrawn][cell % across] == '#'
        }
        val elevation = FloatField(across, config.height, FloatArray(isLand.size) { if (isLand[it]) LAND_ELEVATION else FLOOR_ELEVATION })
        return SeaLevelResult(0f, isLand, elevation, isLand.count { it })
    }

    private const val LAND_ELEVATION = 0.1f
    private const val FLOOR_ELEVATION = -0.3f
}
