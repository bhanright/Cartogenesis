package com.cartogenesis.cartography

/**
 * Earth's lowland texture, as `lowland-texture/earth-texture.csv` holds it: per class, the spread
 * across windows of each statistic [LowlandTexture] reads, pooled over the regions of that class.
 *
 * The file's header names its sources: NASA's Blue Marble Next Generation base mosaic, the
 * Copernicus Global Land Service's land cover and NOAA's ETOPO 2022, read on the worlds' own grid
 * at 1,024 rows. Savanna is the Sahel's alone, and tundra and steppe have no window of 64 samples,
 * their belts being too narrow to fill one; the small windows are the ones every class has.
 */
internal object EarthLowlandTexture {

    /** One statistic's spread across Earth's windows: the 16th percentile, the median and the 84th. */
    class Band(val low: Double, val median: Double, val high: Double, val windows: Int) {
        operator fun contains(value: Double): Boolean = value in low..high
        override fun toString(): String = "%.4f (%.4f-%.4f, %d windows)".format(median, low, high, windows)
    }

    private class Row(val region: String, val lowlandClass: String, val statistic: String, val band: String, val window: String, val windows: String, val median: String, val low: String, val high: String)

    private val rows: List<Row> by lazy {
        val text = requireNotNull(EarthLowlandTexture::class.java.getResource("/lowland-texture/earth-texture.csv")) {
            "the Earth reference is missing from the test resources"
        }.readText()
        text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.drop(1).map { line ->
            val fields = line.split(",")
            Row(fields[0], fields[1], fields[2], fields[3], fields[4], fields[5], fields[6], fields[7], fields[8])
        }
    }

    /** Earth's pooled root-mean-square contrast in [bandLabel] (as `62.5-125 km`) over windows [window] ("W32", "W64"), or null. */
    fun contrast(lowlandClass: LowlandTexture.LowlandClass, bandLabel: String, window: String): Band? =
        pooled(lowlandClass, "rms_contrast", bandLabel, window)

    /** Earth's pooled dark share at a step of a tenth, across its small windows. */
    fun darkShare(lowlandClass: LowlandTexture.LowlandClass): Band? =
        pooled(lowlandClass, "dark_share_windows", "step 0.10", "W32")

    /** Earth's pooled dark share of all its class cells at [step] ("step 0.10"): a single figure. */
    fun darkShareOfCells(lowlandClass: LowlandTexture.LowlandClass, step: String): Double? =
        rows.firstOrNull {
            it.region == "pooled" && it.lowlandClass == lowlandClass.label && it.statistic == "dark_share_all_cells" && it.band == step
        }?.median?.toDouble()

    /** Each region's mean color of the class, as sRGB hex, keyed by region. */
    fun meanColors(lowlandClass: LowlandTexture.LowlandClass): Map<String, String> =
        rows.filter { it.lowlandClass == lowlandClass.label && it.statistic == "mean_color_srgb" }.associate { it.region to it.median }

    /** Earth's mean linear luminance of the class, its regions' figures averaged; null when none is held. */
    fun meanLuminance(lowlandClass: LowlandTexture.LowlandClass): Double? =
        rows.filter { it.lowlandClass == lowlandClass.label && it.statistic == "mean_luminance" }
            .map { it.median.toDouble() }.takeIf { it.isNotEmpty() }?.average()

    private fun pooled(lowlandClass: LowlandTexture.LowlandClass, statistic: String, band: String, window: String): Band? =
        rows.firstOrNull {
            it.region == "pooled" && it.lowlandClass == lowlandClass.label && it.statistic == statistic &&
                it.band == band && it.window == window
        }?.let { Band(it.low.toDouble(), it.median.toDouble(), it.high.toDouble(), it.windows.toInt()) }
}
