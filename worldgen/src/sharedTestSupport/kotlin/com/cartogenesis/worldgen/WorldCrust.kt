package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.CrustReading
import com.cartogenesis.worldgen.pipeline.PlateResult
import com.cartogenesis.worldgen.pipeline.PlateStage

/**
 * The crust under a generated world, for the guards that measure it: its continental share, the
 * sea floor's age, the crust's thickness, what last deformed it and when it was stretched.
 *
 * A world does not carry these (see [CrustReading]), so a guard reads them again from the world's
 * settings through [PlateStage.crustUnder], which holds the reading to the plate result it is asked
 * about and costs the history's run, about five seconds whatever the grid. The last few readings
 * are kept by their settings, because a guard's cases walk the same standard worlds one after
 * another; a kept reading was held to the plate result it was first asked about.
 */
object WorldCrust {

    /** The crust under [world]. */
    fun under(world: WorldMap): CrustReading = under(world.config, world.plates)

    /** The crust under the world of [config] whose plate stage gave [plates]. */
    @Synchronized
    fun under(config: WorldGenConfig, plates: PlateResult): CrustReading {
        kept.remove(config)?.let { reading ->
            kept[config] = reading
            return reading
        }
        val reading = PlateStage.crustUnder(config, plates)
        kept[config] = reading
        var bytes = kept.values.sumOf { bytesOf(it) }
        val oldestFirst = kept.keys.iterator()
        while (bytes > KEPT_BYTES && oldestFirst.hasNext()) {
            val oldest = oldestFirst.next()
            bytes -= bytesOf(kept.getValue(oldest))
            oldestFirst.remove()
        }
        return reading
    }

    private fun bytesOf(reading: CrustReading): Long = reading.continentalShare.size.toLong() * BYTES_A_CELL

    /** Readings by settings, least recently asked for first. */
    private val kept = LinkedHashMap<WorldGenConfig, CrustReading>()

    /** Four floats and an int for each cell of a reading. */
    private const val BYTES_A_CELL = 20

    /**
     * How much the kept readings may hold between them: the four standard worlds at 512 rows, 10.5 MB
     * each, with room for two more. A reading larger than this, 2,048 rows' or more, is not kept.
     */
    private const val KEPT_BYTES = 64L shl 20
}
