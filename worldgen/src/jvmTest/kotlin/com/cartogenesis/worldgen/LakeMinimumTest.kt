package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.RiverStage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The lake minimum area rounds to the nearest whole cell rather than truncating down.
 *
 * On the default Earth-sized planet, `LakesConfig.minLakeAreaKm2` (3,295.8984375 km2) is 2.15
 * cells at 512 rows, 8.61 at 1,024, 34.43 at 2,048 and 137.72 at 4,096. Truncating with `.toInt()`
 * kept 8-cell lakes (3,063 km2) at 1,024 rows and 137-cell lakes at 4,096 rows instead of rounding
 * to 9 and 138, while rounding up with `ceil` would lift the 512-row floor to 3 cells (4,595 km2).
 */
class LakeMinimumTest {

    @Test
    fun `default grids round the minimum lake area to the nearest whole cell`() {
        val expectedByRows = listOf(
            128 to 1,
            256 to 1,
            512 to 2,
            1024 to 9,
            2048 to 34,
            4096 to 138
        )
        for ((rows, expected) in expectedByRows) {
            val config = WorldGenConfig.forRows(42L, rows)
            assertEquals(
                expected,
                RiverStage.minLakeCells(config),
                "at $rows rows (cell area ${config.squareKilometresPerCell} km2)"
            )
        }
    }

    @Test
    fun `minimum cell count rounds half up and keeps a floor of one cell`() {
        val base = WorldGenConfig.forRows(42L, 512)
        val cellKm2 = base.squareKilometresPerCell
        val cases = listOf(
            0.0 to 1,
            0.25 to 1,
            2.49 to 2,
            2.50 to 3
        )
        for ((ratio, expected) in cases) {
            val config = base.copy(lakes = base.lakes.copy(minLakeAreaKm2 = ratio * cellKm2))
            assertEquals(
                expected,
                RiverStage.minLakeCells(config),
                "ratio $ratio should round to $expected cell(s)"
            )
        }
    }

    @Test
    fun `river stage drops an 8-cell hollow and keeps a 9-cell hollow when the minimum is 8_6 cells`() {
        val base = HandMadeWorlds.config(side = 32)
        val config = base.copy(
            lakes = base.lakes.copy(
                minLakeAreaKm2 = 8.6 * base.squareKilometresPerCell,
                waterBalance = false
            )
        )
        val climate = HandMadeWorlds.climate(
            config,
            rainMm = { _, _ -> 1_000f },
            potentialMm = { _, _ -> 0f },
            openWaterMm = { _, _ -> 0f }
        )

        fun runHollow(width: Int, height: Int) = RiverStage.generate(
            config,
            HandMadeWorlds.sea(
                config,
                isLand = { x, _ -> x != 0 },
                ground = { x, y ->
                    when {
                        x == 0 -> -0.1f
                        x in 10 until (10 + width) && y in 10 until (10 + height) -> 0.2f
                        else -> 0.5f
                    }
                }
            ),
            climate
        )

        val eightCells = runHollow(width = 4, height = 2)
        assertEquals(0, eightCells.lakes.lakes.size, "8-cell hollow should be rejected when minimum rounds to 9")

        val nineCells = runHollow(width = 3, height = 3)
        assertEquals(1, nineCells.lakes.lakes.size, "9-cell hollow should become a lake when minimum rounds to 9")
        assertEquals(9, nineCells.lakes.lakes.single().cellCount)
    }
}
