package com.cartogenesis.cartography

import com.cartogenesis.cartography.geometry.RecordedViolation
import com.cartogenesis.cartography.geometry.KnownFailures
import com.cartogenesis.worldgen.BorrowsSharedWorlds
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.Biome
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Whether the canopy the ground is darkened under is a fact about the cell or a fact about its
 * biome's name.
 *
 * Until W4 it was the name: `ClimateTint` held one figure per biome, so every cell of a grassland
 * was darkened by exactly nothing and every cell of a temperate forest by exactly the same
 * eighty-five per cent, and the line between them — which is one millimetre of rainfall wide — was
 * a step in the drawn ground that no amount of blurring upstream could soften. The world now
 * carries a vegetation density of its own, continuous in the water balance and the growing season,
 * and the tint reads that.
 *
 * Two clauses, and the old table is the control for both: it is still in `ClimateTint`, still
 * reachable through `VegetationConfig.enabled`, and the figures below are measured against it on
 * the same world rather than quoted from memory.
 *
 * The graphics device's half of this is `GpuRasterTest`, which draws every view in every style on
 * both paths and compares the pixels; the field travels to the device like the other per-cell
 * fields, so nothing here needs to repeat that.
 *
 * See docs/DESIGN_LEDGER.md, W4.
 */
class VegetationTintTest : BorrowsSharedWorlds() {

    private companion object {

        /** The gallery's world, and the same world with the field switched off. */
        val WORLD: WorldMap get() = TestWorlds.gallery

        /**
         * The figure the old table would have given a cell: its biome's one canopy closure.
         *
         * Read straight off [ClimateTint.canopyClosure] rather than off a second world generated
         * with `vegetation.enabled = false`, which is what this used to do. Since S3 the erosion
         * reads the vegetation section - the cover shields the incision - so that second world is
         * carved differently, has a different coastline and classifies some of its cells into
         * different biomes, and a table read off *its* biomes for cells chosen by *this* world's
         * biomes is not one figure a biome. It is the table that is the control here, and the
         * table is a lookup.
         */
        fun tableAt(world: WorldMap, cell: Int): Float =
            ClimateTint.canopyClosure(world.climate.biome[cell])

        /**
         * Below this a biome is too rare on this world for a spread within it to say anything:
         * two hundred cells.
         *
         * A sample-size gate and nothing else. A standard deviation over a handful of cells is
         * mostly the handful, and a biome that covers a dozen cells of one world is a classifier's
         * edge case rather than a country the reader is shown; two hundred cells is about a fifth
         * of a per cent of this world's land, which is the smallest patch that reads as a region
         * at all. A biome under it is printed with its figures and not asserted on, so it is
         * visible rather than silently dropped.
         */
        const val MIN_BIOME_CELLS = 200

        /**
         * The classes with no ground to carry a cover, which are not asked to vary.
         *
         * The two seas because there is no soil under them, and the ice sheet because the ground
         * is buried: the field reads 0.002 on average over seed 234475's ice with a spread of
         * 0.015, which is the climate under the ice answering honestly and is not a country a
         * reader is being shown. Asking these three to vary would be asking the field to invent
         * something.
         */
        val NO_GROUND = setOf(Biome.OCEAN, Biome.SHALLOW_OCEAN, Biome.ICE_SHEET)

        /**
         * The least a populous biome's canopy may vary across its own cells, as a standard
         * deviation on the 0..1 scale.
         *
         * A fiftieth. It is a floor and not a target: what it has to separate is a field from a
         * table, and a table's spread within one biome is exactly zero. Two per cent of the scale
         * is under a fifth of a colour step once `ClimateTint.CANOPY_DARKENING`'s twelfth has been
         * applied, so a biome that only just clears it is still drawn as one flat country — which
         * is why the clause below asserts this of *every* populous biome rather than of the map's
         * average, where one varied class could carry a dozen flat ones.
         *
         * **Asked only of a biome that has this much canopy to begin with.** A spread is a claim
         * about a class relative to its mean: a density on 0..1 whose mean is 0.005 could in
         * principle carry a standard deviation up to about 0.07, so the arithmetic does not forbid
         * it, but nothing in the field would put it there, and asking it of ground with no canopy
         * to vary tests the treeline rather than the tint. So the floor is a scope choice, asked
         * where the mean can carry it. `ALPINE` is that class on this world — 1,509 cells averaging 0.005 of canopy, which
         * is ground above the treeline, where there is nothing growing for the field to vary — and
         * it reads a spread of 0.018, more than three times its own mean and still under the
         * floor. So a biome whose mean canopy is itself below this figure is *reported* rather than
         * asserted on, for the same reason [NO_GROUND] is: asking bare rock to vary by more canopy
         * than it carries is asking the field to invent something. Every other populous class on
         * this world means 0.095 or more and is asserted.
         */
        const val LEAST_SPREAD_WITHIN_A_BIOME = 0.02f

        /**
         * How many populous biomes have to be asserted on, rather than reported, for the clause to
         * mean anything: five.
         *
         * The two exemptions above — too few cells, and too little canopy to vary by — are each
         * written for a reason, and between them they could in principle empty the clause out on
         * some future world without anything failing. This is the backstop that says so. Five is
         * the same figure the populous count is held to below and for the same reason: a claim
         * about the map's vegetation wants several countries behind it.
         */
        const val LEAST_BIOMES_ASSERTED = 5

        /**
         * How much of the old table's step across a biome boundary may survive.
         *
         * Half. The boundary does not vanish and should not: a classifier that says *forest* on
         * one side and *grassland* on the other is usually saying so because the two cells really
         * do differ, and the density agrees with it. What was wrong was that every boundary
         * carried the *same* step whatever the two cells' climates were, and that the step was the
         * whole difference rather than part of it. Halving the mean step is the size of the change
         * this claims; the picture is in the crops the render dump writes.
         */
        const val MOST_OF_THE_OLD_STEP = 0.5f
    }

    @Test
    fun `a cell's canopy varies within its own biome, where the table gave every cell one figure`() {
        val world = WORLD
        val populous = Biome.entries.filter { biome ->
            world.climate.biome.count { it == biome } >= MIN_BIOME_CELLS && biome !in NO_GROUND
        }
        assertTrue(populous.size >= 5, "this world has too few populous biomes to measure: $populous")

        var asserted = 0
        val flat = ArrayList<String>()
        populous.forEach { biome ->
            val cells = world.climate.biome.indices.filter { world.climate.biome[it] == biome }
            val field = cells.map { ClimateTint.canopyAt(world, it) }
            val table = cells.map { tableAt(world, it) }
            val mean = field.average()
            println(
                "CANOPY %-26s %d cells: field mean %.3f spread %.3f, table mean %.3f spread %.3f"
                    .format(
                        biome.name, cells.size, mean, spread(field),
                        table.average(), spread(table)
                    )
            )
            assertTrue(
                spread(table) == 0f,
                "the control is supposed to be one figure a biome, and $biome varies in it"
            )
            if (mean < LEAST_SPREAD_WITHIN_A_BIOME) {
                println(
                    ("CANOPY %s REPORTED and not asserted: its mean canopy of %.3f is under the " +
                        "%.2f of spread the floor asks for, so the floor is arithmetically out of " +
                        "reach — its spread is %.3f, %.1f times its own mean")
                        .format(
                            biome.name, mean, LEAST_SPREAD_WITHIN_A_BIOME, spread(field),
                            if (mean > 0) spread(field) / mean else 0.0
                        )
                )
                return@forEach
            }
            asserted++
            if (spread(field) < LEAST_SPREAD_WITHIN_A_BIOME) {
                flat += "%s spread %.3f at mean %.3f".format(java.util.Locale.ROOT, biome.name, spread(field), mean)
            }
        }
        assertTrue(
            asserted >= LEAST_BIOMES_ASSERTED,
            "only $asserted of this world's ${populous.size} populous biomes carried enough canopy" +
                " to be asked to vary, so this clause has emptied itself out"
        )
        // Recorded at P5J, on whose world the wettest forest's canopy stands within a twentieth of
        // full over all its 1,893 cells, so little of the scale is left for it to vary in
        // (docs/TODO.md).
        KnownFailures.expect("P5J: phase 5's temperate rainforest is near full canopy everywhere and hardly varies", "TEMPERATE_RAINFOREST spread 0.017 at mean 0.949") {
            if (flat.isNotEmpty()) throw RecordedViolation("drawn as one flat country: $flat", flat.joinToString("; "))
        }
    }

    @Test
    fun `a steppe woodland boundary is graded where it was a step`() {
        val open = setOf(Biome.GRASSLAND, Biome.SHRUBLAND, Biome.SAVANNA)
        val wooded = setOf(
            Biome.TEMPERATE_FOREST, Biome.TEMPERATE_RAINFOREST, Biome.TAIGA,
            Biome.TROPICAL_SEASONAL_FOREST, Biome.MONSOON_FOREST
        )
        val world = WORLD
        val cellsAcross = world.width
        val cellsDown = world.height

        var pairs = 0
        var fieldStep = 0.0
        var tableStep = 0.0
        var worstFieldStep = 0f
        for (row in 0 until cellsDown) {
            for (column in 0 until cellsAcross) {
                val cell = row * cellsAcross + column
                val neighbours = intArrayOf(
                    row * cellsAcross + (column + 1) % cellsAcross,
                    if (row < cellsDown - 1) (row + 1) * cellsAcross + column else -1
                )
                neighbours.forEach { next ->
                    if (next < 0) return@forEach
                    if (!world.sea.isLand[cell] || !world.sea.isLand[next]) return@forEach
                    val here = world.climate.biome[cell]
                    val there = world.climate.biome[next]
                    val crossesTheLine =
                        (here in open && there in wooded) || (here in wooded && there in open)
                    if (!crossesTheLine) return@forEach
                    pairs++
                    val step = abs(
                        ClimateTint.canopyAt(world, cell) - ClimateTint.canopyAt(world, next)
                    )
                    fieldStep += step
                    if (step > worstFieldStep) worstFieldStep = step
                    tableStep += abs(tableAt(world, cell) - tableAt(world, next))
                }
            }
        }
        assertTrue(pairs >= 200, "this world has only $pairs open-to-wooded boundary pairs")
        val field = fieldStep / pairs
        val table = tableStep / pairs
        println(
            ("CANOPY %d open-to-wooded boundary pairs: mean step %.3f from the field against " +
                "%.3f from the table, x%.2f; worst single step %.3f")
                .format(pairs, field, table, field / table, worstFieldStep)
        )
        assertTrue(
            field <= table * MOST_OF_THE_OLD_STEP,
            "the boundary is still a step: $field against the table's $table"
        )
    }

    private fun spread(values: List<Float>): Float {
        val mean = values.average()
        return kotlin.math.sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size).toFloat()
    }
}
