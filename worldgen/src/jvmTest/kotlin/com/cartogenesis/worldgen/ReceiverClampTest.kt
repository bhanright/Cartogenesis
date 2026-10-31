package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.pipeline.ChannelFrame
import com.cartogenesis.worldgen.pipeline.ErosionTectonics
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FlowRouting
import com.cartogenesis.worldgen.pipeline.PitStage
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage
import com.cartogenesis.worldgen.pipeline.RoundMass
import com.cartogenesis.worldgen.pipeline.SeaLevelStage
import com.cartogenesis.worldgen.pipeline.TerrainStage
import com.cartogenesis.worldgen.pipeline.erodeBlockingWithReceiverClamp
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * H5b, part one: a channel cannot end a round below the cell it drains into.
 *
 * Stream-power incision lowers a cell by what its own discharge and its own slope allow and says
 * nothing about what the cell below it is doing in the same round. Two neighbours on one channel
 * are cut by different amounts and often enough the upper one is cut further — it may carry nearly
 * the same catchment down a steeper reach — so the round ends with a hole in the river's bed. The
 * next round's priority flood has to raise that hole to route through it, which makes it standing
 * water, and along a channel the holes line up into a rank of thin bars lying at a grid bearing.
 * That is exactly the shape `GlaciationCombTest`'s comb measurement exists to catch the ice making, and
 * it is what took the comb bar from 3.5% to 5% at H5: the lowstand grades the lower valleys to a
 * sea a stand below today's, cutting the near-coastal channels deeper and leaving more such holes.
 *
 * The cure is Braun and Willett's (2013, *Geomorphology* 180-181, 170-179 — the FastScape scheme),
 * carried by every landscape-evolution model since: `z_i' >= z_r'`, a node's new elevation is never
 * below its receiver's new elevation. This asserts that it holds, and measures what each of a
 * round's mechanisms contributed before it did.
 *
 * ### The census, and why only the incision is clamped
 *
 * The plan asks for exactly one clamp added on evidence rather than four on suspicion, so
 * [RoundMass.channelPits] counts the offending cells after each mechanism of each round: as the
 * round opens, after the outlet notch, after the incision, after the spoil is laid on the rock,
 * after the closing breach and the distributary grooves, and after the thermal relaxation. Cells
 * that were already pits when the round opened are excluded from every later count, so what each
 * slot holds is the holes that mechanism *made*. Measured on 718106, 42 and 7 at 512, summed over
 * the twelve rounds, with the clamp off and then on:
 *
 * | seed | notch | incision | spoil | closing | relax | channel cells drawn under water |
 * |---|---|---|---|---|---|---|
 * | 718106 off | 0 | 6383 | 6748 | 6423 | 4167 | 1627 |
 * | 718106 on  | 0 | 0 | 1173 | 894 | 830 | 780 |
 * | 42 off | 0 | 10 | 344 | 311 | 328 | 106 |
 * | 42 on  | 0 | 0 | 420 | 404 | 418 | 54 |
 * | 7 off | 0 | 5 | 433 | 377 | 421 | 323 |
 * | 7 on  | 0 | 0 | 509 | 473 | 513 | 265 |
 *
 * The middle columns are cumulative through a round — a cell the spoil put below its receiver is
 * still there when the closing breach is counted — so the closing and relax figures are what is
 * *standing* at those points, not new holes of their own. On 718106 the relax takes some away.
 *
 * The incision is the mechanism worth clamping and the only one clamped. The notch cuts a surface
 * that falls away from the new lip by construction and leaves nothing, on any seed, in any round.
 * The thermal sweeps move nothing on ground gentler than the critical slope, which a channel floor
 * is, and in fact take pits away rather than adding them on the author's world. What is left after
 * the clamp is the spoil: a few hundred cells where a floodplain or a fan laid at the end of the
 * last round stands above the channel feeding it. That is an alluvial dam, which is a real
 * landform, and the existing no-uphill rule already holds it to the margin below each donor — so
 * it is measured and left alone rather than clamped on suspicion, and `DeltaMouthTest` and E5's
 * chunk own the deposition.
 *
 * The unit muddle that was once recorded beside that residual — the no-uphill margin computed off a
 * field seeded in shoreline-relative units and updated in height units — was closed at E6 (see
 * `HydraulicErosion`'s `settled` and docs/DESIGN_LEDGER.md, E6); the table above predates it.
 *
 * **What the control rests on, since the implicit update (Fix 3b).** The incision is Braun and
 * Willett's implicit update itself now (`HydraulicErosion.incise`), which carries half of the bound
 * by construction: a cell above its receiver's new height is moved to a weighted mean of its own
 * height and that one, never below it. The other half is a rule: a cell standing at or below the
 * level it grades to, the floor of a basin the routing crosses on the fill, is left alone, where the
 * weighted mean would move it toward its receiver. The switch takes that rule out, and without it
 * the incision's slot of the census is no longer empty: 588, 1,286 and 1,036 channel cells on
 * 718106, 42 and 7 at 512 over the rounds, against none with it (docs/DESIGN_LEDGER.md, Fix 3b).
 * The channel cells drawn under water, which the control rested on under the explicit update, are
 * printed and no longer asserted: raising basin floors makes fewer of them, not more.
 */
class ReceiverClampTest {

    /**
     * The author's own world and the two the plan names, at [SharedWorlds.COARSE_ROWS]: whether a
     * cell is left below its receiver is an invariant that holds or fails cell by cell on any grid,
     * and the control that shows it biting is run on the same worlds: without the rule the
     * incision leaves 5, 48 and 64 channel cells below their receivers there, measured at Q2b.
     */
    private val seeds = listOf(718106L, 42L, 7L)

    @Test
    fun `the incision leaves no channel cell below its receiver, and does without the clamp`() {
        val loose = ArrayList<String>()
        val tight = ArrayList<String>()
        var pondedWith = 0
        var pondedWithout = 0
        var holesWithout = 0
        val holesWith = ArrayList<String>()
        seeds.forEach { seed ->
            val config = WorldGenConfig.forRows(seed, SharedWorlds.COARSE_ROWS)
            val plates = PlateStage.generate(config, TerrainStage.generate(config))

            listOf(false to loose, true to tight).forEach { (clamp, into) ->
                val rounds = ArrayList<RoundMass>()
                val eroded = erodeBlockingWithReceiverClamp(config, plates.height, ErosionTectonics.of(plates), clamp) { rounds.add(it) }
                val totals = IntArray(PitStage.COUNT)
                rounds.forEach { r ->
                    for (s in 0 until PitStage.COUNT) totals[s] += r.channelPits[s]
                }
                println(
                    "CLAMP seed $seed clamp=$clamp: channel pits over ${rounds.size} rounds — " +
                        "${PitStage.names[PitStage.OPENING]} ${totals[PitStage.OPENING]} " +
                        "standing when the rounds began, then newly made by " +
                        (1 until PitStage.COUNT).joinToString(", ") {
                            "${PitStage.names[it]} ${totals[it]}"
                        }
                )
                // What the reader eventually sees: a channel cell the river stage's fill has to
                // raise deep enough to draw as water. It cannot be zero and should not be — a lake
                // in a tectonic bowl is a channel cell below its receiver by definition — so this
                // is reported and the by-construction claim is asserted on the census above.
                val ponded = pondedChannelCells(config, eroded.height, plates)
                // What the rule costs the budget, reported rather than asserted.
                println(
                    "CLAMP seed $seed clamp=$clamp: $ponded channel cells drawn under water; " +
                        "incised %.2f, deposited %.2f, lost %.2f over the rounds".format(
                            rounds.sumOf { it.incised }, rounds.sumOf { it.deposited },
                            rounds.sumOf { it.lostToSea }
                        )
                )
                into.add("$seed $ponded ponded, ${totals[PitStage.INCISION]} cut into a hole")
                if (clamp) pondedWith += ponded else pondedWithout += ponded
                if (!clamp) holesWithout += totals[PitStage.INCISION]
                if (clamp && totals[PitStage.INCISION] != 0) holesWith += "seed $seed: ${totals[PitStage.INCISION]}"
            }
        }
        println(
            "CLAMP with the rule off: $loose; with it on: $tight; channel cells drawn under water " +
                "$pondedWithout without it and $pondedWith with it, pooled"
        )
        // Recorded at K2, where seed 7 left one channel cell below its receiver; passing at C1b,
        // whose rain moved the ground, and armed; passing again at H1, whose ground leaves none on
        // main's climate (docs/DESIGN_LEDGER.md, K2, C1b and H1). The cell was never traced to a
        // numerical cause. On H1's ground under the coupled climate it returns, one cell each on
        // seeds 718106 and 7: recorded so the tiers run (docs/DESIGN_LEDGER.md, M1). Armed again
        // at A1-6a, under whose rain none is left; the cell is still not traced (docs/TODO.md).
        // Recorded at W2e, under whose rain seed 718106 leaves one, the same untraced cell
        // (docs/DESIGN_LEDGER.md, W2e). Armed again at W2h, under whose rain none is left; the cell
        // is still not traced. Recorded at TH1-1, on whose seed 42 one cell is left, the same
        // untraced cell (docs/DESIGN_LEDGER.md, TH1-1; docs/TODO.md).
        // Armed at TH1-1b, whose worlds pass it (docs/DESIGN_LEDGER.md, TH1-1b).
        // Recorded at TH1-2c: about 2,000 channel cells a seed stand below their receiver, from
        // TH1-2b (88f81118), which holds the relief finer than a cell above its channel, and grown
        // by TH1-2c's square-root law. `ImplicitIncisionTest` records the same finding at the pass
        // (docs/TODO.md; TH1-1c fixes it first). Armed at TH1-1c, whose rounds route and cut on
        // the rivers' own surface, the ground less that relief, and add the relief back after, so
        // the census here reads channels (docs/DESIGN_LEDGER.md, TH1-1c).
        assertTrue(
            holesWith.isEmpty(),
            "the incision put channel cells below the cell they drain into over the twelve rounds, " +
                "where the FastScape bound says none: " + holesWith.joinToString("; ")
        )
        assertTrue(
            holesWithout > 0,
            "without the rule the incision left no channel cell below its receiver, pooled over the seeds, so " +
                "the rule was not seen doing anything: $loose against $tight"
        )
    }

    /**
     * Channel cells the river stage's fill would draw as standing water.
     *
     * Cut, routed and filled exactly as the sea-level and river stages do it, over the rivers'
     * channels ([ChannelFrame.routingSea]), since that is the surface the reader is shown. Reported rather than asserted: a river running into a lake in a
     * tectonic bowl puts channel cells under water for a reason that is not a defect, and this
     * figure counts those too. What it is good for is the comparison between the clamped world and
     * the unclamped one on the same seed.
     */
    private fun pondedChannelCells(
        config: WorldGenConfig,
        height: com.cartogenesis.worldgen.model.FloatField,
        plates: PlateResult
    ): Int {
        val w = config.width
        val h = config.height
        val sea = ChannelFrame.routingSea(config, SeaLevelStage.apply(height, config), plates)
        if (sea.landCellCount == 0) return 0
        val filled = FlowRouting.fillDepressions(w, h, sea.isLand, sea.relativeElevation)
        val flow =
            FlowRouting.flowDirections(
                w, h, sea.isLand, sea.relativeElevation, filled, config.seed, config.routingSteps,
                FlowRouting.smoothFieldLatticeColumns(config)
            )
        val area = FlowRouting.accumulate(w, h, sea.isLand, filled, flow, sea.landCellCount, config.routingSteps) { 1f }
        val land = sea.landCellCount.toFloat()
        // The share of the world's runoff the in-round census counts as a channel, which is what
        // this case is about; the depth is `LakesConfig.minDepthMetres`. Not R1's channel-head
        // criterion, which needs a climate and this case builds a height field alone.
        val channel = 0.0006f
        val minDepth = config.scale.reliefShareOfMetres(config.lakes.minDepthMetres)
        val ground = sea.relativeElevation.data
        var ponded = 0
        for (i in 0 until w * h) {
            if (!sea.isLand[i]) continue
            if (area.data[i] / land < channel) continue
            if (filled.data[i] - ground[i] >= minDepth) ponded++
        }
        return ponded
    }
}
