package com.cartogenesis.worldgen.pipeline

import com.cartogenesis.worldgen.model.WorldGenConfig

/**
 * The arms of a lake with no outlet that are too narrow to be drawn as water, and the way a river
 * runs down one to the lake.
 *
 * A lake one cell wide is the river that fills it and is drawn as the river
 * ([LakeResult.openWater]). Where the lake overflows, the routing runs on through such a reach and
 * the course with it. A lake that keeps its water has no routing inside it: every wet cell holds
 * what reaches it (`LakeWaterBalance.routeIntoWater`), which is right for the water and leaves a
 * course that enters by an arm with nowhere to go, stopped at the arm's far end with the lake in
 * sight. So the tracer carries it on down the arm, the shortest way on the ground to the lake's open
 * water, as [SeaChannels] carries one down a drowned valley to the sea.
 *
 * It is the drawing's rule alone. The routing keeps its sinks, and the lakes, the realms and the
 * stored discharge read those.
 */
object LakeArms {

    /** Every cell of a lake with no outlet that is too narrow to be drawn as water; row-major. */
    fun of(lakes: LakeResult): BooleanArray = BooleanArray(lakes.lakeId.size) { cell ->
        lakes.isLake(cell) && !lakes.isOpenWater(cell) && lakes.lakes[lakes.lakeId[cell]].endorheic
    }

    /**
     * For every cell of [arms], the neighbor a river runs on to and how far it still has to go to its
     * own lake's open water; -1, and infinitely far, on every other cell and in a lake that has no
     * open water at all, where a course ends at the first water it meets.
     */
    fun lakewardSteps(config: WorldGenConfig, lakes: LakeResult, arms: BooleanArray): SeaChannels.SeawardRoutes {
        fun sameLake(from: Int, to: Int) = lakes.lakeId[from] == lakes.lakeId[to]
        return SeaChannels.stepsToOpenWater(
            config, arms,
            opensOnto = { from, to -> lakes.isOpenWater(to) && sameLake(from, to) },
            runsInto = ::sameLake
        )
    }

    /**
     * [discharge] with what reaches each cell of [arms] carried on down it by [routes], onto the open
     * water it ends at: what a course down an arm is drawn as wide as. In [discharge]'s own units; the
     * array given is not changed.
     */
    fun dischargeCarriedOn(arms: BooleanArray, routes: SeaChannels.SeawardRoutes, discharge: FloatArray): FloatArray =
        discharge.copyOf().also { SeaChannels.carryDown(it, arms, routes, ontoOpenWater = true) }
}
