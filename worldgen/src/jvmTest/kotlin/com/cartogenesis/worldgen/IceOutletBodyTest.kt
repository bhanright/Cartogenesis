package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.GlacialMass
import com.cartogenesis.worldgen.pipeline.GlaciationStage
import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.OceanStage
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.SheetExits
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * An outlet glacier drains a share of its own body of ice, not of all the world's, and only a sheet
 * has outlets (docs/DESIGN_LEDGER.md, TH1-3e4 and TH1-3e4b; `GlaciationConfig.outletCatchment`).
 *
 * Jakobshavn drains 6.5% of Greenland, and what that says is a share of Greenland, not of
 * Greenland and Antarctica together. Until TH1-3e4 the bar was the share of every sheet on the
 * world summed, so a polar body's exits had to drain a share of all its world's ice to cut a
 * trough, and on seed 42 at 1,024 rows none did. Then a body was a sheet by its whole frozen ground
 * and its bar a share of its sheet regime's ground alone, so a valley-ice field holding one
 * unchannelled patch was a sheet whose bar was a fraction of a cell, and those patches cut most of
 * the 447 outlets of six worlds: a swarm of troughs where Earth's icefields cut none.
 *
 * Read off the glaciation stage as the engine runs it, on the census's four worlds at 1,024 rows:
 * each body is a connected piece of frozen ground, joined across the poles and the east-west wrap
 * as the ground is, labeled here and not by the stage, and its sheet ground is that of its sheet
 * cells. A body is a sheet where that ground reaches [IceSheet.SMALLEST_SHEET_SQUARE_KM]; an
 * outlet's bar is the share of it, and never less than
 * [GlaciationStage.SMALLEST_OUTLET_CATCHMENT_SQUARE_KM]. Every exit of a sheet ([SheetExits]) that
 * drains its bar is an outlet, and every outlet is an exit of a sheet that drains its bar.
 */
class IceOutletBodyTest {

    @Test
    fun `an outlet drains its share of its own sheet and Earth's least, and only a sheet has outlets`() {
        val missed = ArrayList<String>()
        val unearned = ArrayList<String>()
        for (seed in SharedWorlds.STANDARD_SEEDS) {
            val config = WorldGenConfig.forRows(seed, ROWS)
            val mass = IceBodies.glacialMass(config) ?: continue
            val bodies = IceBodies.of(config, mass)
            val share = config.glaciation.outletCatchment
            val exits = mass.sheetExits
            fun place(index: Int) = "(%d, %d)".format(Locale.ROOT, exits.cells[index] % config.width, exits.cells[index] / config.width)
            var outletsOffSheets = 0
            for (index in exits.cells.indices) {
                val body = bodies.bodyOf[exits.cells[index]]
                val sheetKm2 = if (body >= 0) bodies.sheetKm2[body] else 0.0
                val isSheet = sheetKm2 >= IceSheet.SMALLEST_SHEET_SQUARE_KM
                val barKm2 = maxOf(share * sheetKm2, GlaciationStage.SMALLEST_OUTLET_CATCHMENT_SQUARE_KM)
                val dischargeKm2 = exits.dischargeKm2[index].toDouble()
                if (exits.isOutlet[index] && (!isSheet || dischargeKm2 < barKm2)) {
                    if (!isSheet) outletsOffSheets++
                    unearned.add(
                        "seed %d: the outlet at %s drains %.0f km2 of a body with %.0f km2 of sheet, where a sheet needs %.0f and its bar is %.0f".format(
                            Locale.ROOT, seed, place(index), dischargeKm2, sheetKm2, IceSheet.SMALLEST_SHEET_SQUARE_KM, barKm2
                        )
                    )
                }
                if (isSheet && dischargeKm2 >= barKm2 && !exits.isOutlet[index]) {
                    missed.add(
                        "seed %d: the exit at %s drains %.0f km2 of its sheet's %.0f, past its bar of %.0f, and cuts no outlet".format(
                            Locale.ROOT, seed, place(index), dischargeKm2, sheetKm2, barKm2
                        )
                    )
                }
            }
            println("OUTLET BODIES seed %d at %d rows: %d outlets over %d trough cells, %d of them on bodies under a sheet's ground".format(
                Locale.ROOT, seed, ROWS, exits.isOutlet.count { it }, exits.troughCells.sum(), outletsOffSheets))
            for (body in bodies.sheetKm2.indices.sortedByDescending { bodies.sheetKm2[it] }) {
                val mine = exits.cells.indices.filter { bodies.bodyOf[exits.cells[it]] == body }
                val outlets = mine.filter { exits.isOutlet[it] }
                if (outlets.isEmpty() && bodies.sheetKm2[body] < IceSheet.SMALLEST_SHEET_SQUARE_KM) continue
                println(
                    "OUTLET BODY seed %d at %d rows: %.0f km2 of sheet in %.0f km2 frozen (%d cells): %d exits, the largest draining %.0f km2; %d outlets cutting %d cells"
                        .format(Locale.ROOT, seed, ROWS, bodies.sheetKm2[body], bodies.frozenKm2[body], bodies.frozenCells[body], mine.size,
                            mine.maxOfOrNull { exits.dischargeKm2[it].toDouble() } ?: 0.0, outlets.size, outlets.sumOf { exits.troughCells[it] })
                )
            }
        }
        val complaints = unearned.take(REPORTED_PLACES) + missed.take(REPORTED_PLACES)
        assertTrue(
            "%d outlets that do not drain their bar or lie off a sheet, %d exits that do and cut nothing: %s".format(
                Locale.ROOT, unearned.size, missed.size, complaints.joinToString("; ")
            ),
            unearned.isEmpty() && missed.isEmpty()
        )
    }

    private companion object {
        /** The grid seed 42's exits were measured on, where the flow on the ground took its outlets. */
        const val ROWS = 1_024

        const val REPORTED_PLACES = 12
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
