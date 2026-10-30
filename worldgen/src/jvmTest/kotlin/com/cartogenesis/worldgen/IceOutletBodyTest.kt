package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * An outlet glacier drains a share of its own body of ice, not of all the world's
 * (docs/DESIGN_LEDGER.md, TH1-3e4; `GlaciationConfig.outletCatchment`).
 *
 * Jakobshavn drains 6.5% of Greenland, and what that says is a share of Greenland, not of
 * Greenland and Antarctica together. Until TH1-3e4 the bar was the share of every sheet on the
 * world summed, so a polar body's exits had to drain a share of all its world's ice to cut a
 * trough, and on seed 42 at 1,024 rows none did.
 *
 * Read off the glaciation stage as the engine runs it, on the census's four worlds at 1,024 rows:
 * each body is a connected piece of frozen ground, joined across the poles and the east-west wrap
 * as the ground is, labeled here and not by the stage, and its ground is that of its sheet cells.
 * Every exit ([com.cartogenesis.worldgen.pipeline.SheetExits]) of a body large enough to be a sheet
 * ([IceSheet.SMALLEST_SHEET_SQUARE_KM] of frozen ground; a smaller cap has no profile and no flow)
 * that drains more than the share of its own body's ground must be an outlet.
 */
class IceOutletBodyTest {

    @Test
    fun `every exit draining the outlet share of its own body is an outlet`() {
        val complaints = ArrayList<String>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val config = WorldGenConfig.forRows(seed, ROWS)
            val mass = IceBodies.glacialMass(config) ?: continue
            val bodies = IceBodies.of(config, mass)
            val share = config.glaciation.outletCatchment
            val exits = mass.sheetExits
            val largestShareOfBody = HashMap<Int, Double>()
            for (index in exits.cells.indices) {
                val body = bodies.bodyOf[exits.cells[index]]
                if (body < 0 || bodies.sheetKm2[body] <= 0.0 || bodies.frozenKm2[body] < IceSheet.SMALLEST_SHEET_SQUARE_KM) continue
                val ofBody = exits.dischargeKm2[index] / bodies.sheetKm2[body]
                largestShareOfBody[body] = maxOf(largestShareOfBody[body] ?: 0.0, ofBody)
                if (ofBody > share && !exits.isOutlet[index]) {
                    complaints.add(
                        "seed %d: the exit at (%d, %d) drains %.2f%% of its body's %.0f km2 and cuts no outlet".format(
                            Locale.ROOT, seed, exits.cells[index] % config.width, exits.cells[index] / config.width,
                            100 * ofBody, bodies.sheetKm2[body]
                        )
                    )
                }
            }
            for (body in bodies.sheetKm2.indices.sortedByDescending { bodies.sheetKm2[it] }) {
                if (bodies.sheetKm2[body] <= 0.0 || bodies.frozenKm2[body] < IceSheet.SMALLEST_SHEET_SQUARE_KM) continue
                val ofBody = (exits.cells.indices).filter { bodies.bodyOf[exits.cells[it]] == body }
                println(
                    "OUTLET BODY seed %d at %d rows: body of %.0f km2 of sheet (%d frozen cells): %d exits, the largest draining %.2f%% of it; %d outlets cutting %d cells"
                        .format(Locale.ROOT, seed, ROWS, bodies.sheetKm2[body], bodies.frozenCells[body], ofBody.size,
                            100 * (largestShareOfBody[body] ?: 0.0), ofBody.count { exits.isOutlet[it] }, ofBody.sumOf { exits.troughCells[it] })
                )
            }
        }
        assertTrue("exits drain the outlet share of their own bodies and cut nothing: " + complaints.joinToString("; "), complaints.isEmpty())
    }

    private companion object {
        /** The grid seed 42's exits were measured on, where the flow on the ground took its outlets. */
        const val ROWS = 1_024
    }
}

/** The ice's bodies on a world, labeled on the ground: see [IceOutletBodyTest]. */
internal class IceBodies(
    /** Each cell's body, -1 off the frozen ground. */
    val bodyOf: IntArray,
    /** Each body's sheet cells' ground, km². */
    val sheetKm2: DoubleArray,
    /** Each body's frozen cells, and their ground, km². */
    val frozenCells: IntArray,
    val frozenKm2: DoubleArray
) {
    companion object {
        /** The glaciation stage on [config]'s world as the engine runs it, its mass; null where no ice is drawn. */
        fun glacialMass(config: WorldGenConfig): GlacialMass? {
            val world = SharedWorlds.world(config)
            val cut = SeaLevelStage.apply(world.erosion, world.plates, config)
            val balance = if (config.glaciation.enabled && config.climate.snowBalance && cut.landCellCount > 0) {
                ClimateStage.provisionalSnowBalance(config, cut, OceanStage.withoutCurrents(config, cut))
            } else null
            var mass: GlacialMass? = null
            runBlocking { GlaciationStage.apply(config, cut, balance, null) { mass = it } }
            return mass
        }

        /** [mass]'s frozen ground in connected bodies, eight neighbors on the sphere, across the poles. */
        fun of(config: WorldGenConfig, mass: GlacialMass): IceBodies {
            val frame = GroundFrame.of(config)
            val frozen = mass.frozen
            val bodyOf = IntArray(frame.cellCount) { -1 }
            val sheet = ArrayList<Double>()
            val counts = ArrayList<Int>()
            val frozenGround = ArrayList<Double>()
            val queue = IntArray(frame.cellCount)
            for (start in 0 until frame.cellCount) {
                if (!frozen[start] || bodyOf[start] >= 0) continue
                val body = sheet.size
                var head = 0
                var tail = 0
                queue[tail++] = start
                bodyOf[start] = body
                var km2 = 0.0
                var frozenKm2 = 0.0
                while (head < tail) {
                    val cell = queue[head++]
                    val cellKm2 = frame.eastWestStepKm[frame.rowOf(cell)] * frame.cellHeightKm
                    frozenKm2 += cellKm2
                    if (mass.onTheSheet[cell]) km2 += cellKm2
                    val column = frame.columnOf(cell)
                    val row = frame.rowOf(cell)
                    for (rowStep in -1..1) for (columnStep in -1..1) {
                        if (rowStep == 0 && columnStep == 0) continue
                        val next = frame.cellAt(column, row, columnStep, rowStep)
                        if (next >= 0 && frozen[next] && bodyOf[next] < 0) {
                            bodyOf[next] = body
                            queue[tail++] = next
                        }
                    }
                }
                sheet.add(km2)
                counts.add(tail)
                frozenGround.add(frozenKm2)
            }
            return IceBodies(bodyOf, sheet.toDoubleArray(), counts.toIntArray(), frozenGround.toDoubleArray())
        }
    }
}
