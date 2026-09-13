package com.cartogenesis.cartography

/**
 * How big the drawn cloud masses are on a sheet [width] cells across, and how far their shadows
 * fall.
 *
 * Every length here is a piece of *country* rather than a mark of the pen, so all of them scale
 * with the grid: a cloud is a thing a hundred kilometres across whatever resolution the map is
 * drawn at, unlike a hachure, which is a stroke and belongs to the sheet (see [EngravingPlan],
 * whose marks are held at a fixed number of pixels for the opposite reason).
 *
 * Built once on the processor and carried to the graphics card in the [RasterRecipe], so neither
 * path can derive a different lattice from the same width and draw a different sky.
 */
class CloudPlan(width: Int, worldWidthKm: Double) {

    /**
     * The spacing of the coarsest octave of the noise, in cells, rounded down to a power of two.
     *
     * A world is [worldWidthKm] across (`NationsConfig.worldWidthKm`, 12,000 km by default), so a
     * cell on a [width]-cell sheet is that over [width] kilometres — 5.9 km at 2048. Cloud fields
     * are organised at the mesoscale: Orlanski (*A rational subdivision of scales for atmospheric
     * processes*, Bull. Amer. Meteor. Soc. 56, 1975) puts meso-beta at 20 to 200 km, which is the
     * size of a cumulus cluster or a band of stratocumulus, and 200 km is the top of it.
     * [COARSEST_CLUSTER_KM] is that figure; this is what it comes to in cells — 32 at 2048, and the
     * same 200 km at every other resolution.
     *
     * A power of two so that a pixel's position within the lattice is an exact binary fraction on
     * both paths — a division that rounded differently on a graphics card would put the two skies a
     * hair apart everywhere rather than nowhere.
     */
    val latticeCells: Int = powerOfTwoAtMost(
        (width * COARSEST_CLUSTER_KM / worldWidthKm).toInt()
    )

    /**
     * How many lattice columns go round the world, so the noise closes on itself at the seam.
     *
     * A map of a whole world is a cylinder, and a cloud field that did not wrap would put a visible
     * join down the left edge of every export.
     *
     * Exact only where [latticeCells] divides [width], which every size this generator produces
     * satisfies — both are powers of two. On a width that did not, the seam would carry a lattice
     * square of its own rather than closing, which `CloudDrawingTest` would see at once.
     */
    val latticeColumns: Int = (width / latticeCells).coerceAtLeast(1)

    /**
     * How far a cloud's shadow is displaced from the cloud, in cells, down-sun.
     *
     * A cartographic exaggeration and openly one, in the same spirit as [RiverPen]'s width: the
     * honest figure is invisible. A cumulus base stands about 1.5 km up and a sun 40 degrees above
     * the horizon throws its shadow about 1.8 km from the cloud, which on a sheet where one cell is
     * six kilometres is less than a third of a cell. Drawn at a fraction of the cloud's own lattice
     * instead, so the shadow reads as a rim along one side of every mass at every resolution.
     */
    val shadowOffsetCells: Int = (latticeCells / SHADOW_LATTICE_FRACTION).coerceAtLeast(1)

    private fun powerOfTwoAtMost(cells: Int): Int {
        var size = SMALLEST_LATTICE_CELLS
        while (size * 2 <= cells) size *= 2
        return size
    }

    companion object {
        /** See [latticeCells]: the top of Orlanski's meso-beta band, in kilometres. */
        const val COARSEST_CLUSTER_KM: Double = 200.0

        /**
         * The smallest the coarsest lattice may be, in cells.
         *
         * Below four the three octaves have nothing left to divide — the finest would be a single
         * cell, which is a dither and not a cloud — so a very small sheet draws coarser clouds than
         * the kilometres would ask for rather than a noise field.
         */
        const val SMALLEST_LATTICE_CELLS: Int = 4

        /** [shadowOffsetCells] is the lattice over this. An eighth: a rim, not a second cloud. */
        const val SHADOW_LATTICE_FRACTION: Int = 8
    }
}

/**
 * The cloud masses themselves: where the sky drawn over a map is covered, and how hard.
 *
 * The field the climate stage computes (`CloudCover`) is a *fraction* — how much of the sky over a
 * cell is cloudy — and a fraction painted straight onto the map would be a wash, a pale veil over
 * everything with the ITCZ a little paler than the subtropics. Earth does not look like that from
 * above, because cloud is not spread evenly over the fraction it covers: it is in masses with clear
 * air between them, and a sky that is three-quarters covered is three-quarters of the *area* under
 * cloud, not all of the area under three-quarters of a cloud.
 *
 * So the drawing thresholds the fraction against a noise field:
 *
 * ```
 * thickness = (cloudFraction - noise) / THICKNESS_SPAN, clamped to 0..1
 * ```
 *
 * The noise is a value noise on a lattice at the size of a real cloud cluster ([CloudPlan]), three
 * octaves of it so the masses have edges at more than one scale. Where the noise is above the
 * fraction the sky is clear; where it is below, the amount by which it is below is how *thick* the
 * cloud is there, and the wash is laid on in proportion. That second half is the part the first
 * attempt at this got wrong. A hard threshold draws a cloud field as a slab with holes punched in
 * it — rendered at 2048 over 718106's equatorial sea, whose cover is 0.72, the grey became the
 * background and the eye read the *gaps* as the objects, which is the exact inverse of a
 * photograph. A cloud is thin at its edge and dense at its core, its opacity is its optical depth,
 * and [THICKNESS_SPAN] is how far past the threshold a mass has to be before it is solid.
 *
 * The shadow is the same thickness sampled up-sun, so the mass throws it down-sun onto the ground:
 * the relief's light comes from the north-west (`ReliefShading.LAMP_EAST` and `LAMP_SOUTH` are both
 * negative), so the shadow falls to the south-east and shows as a dark rim on that side of every
 * mass. It is the one thing that makes a translucent white patch read as something floating above
 * the map rather than something painted on it.
 *
 * The reference implementation, as [Engraving] is: every line here has a copy in the compute shader
 * (`GpuRaster.SOURCE`) written against it, and the two are one drawing in two languages.
 */
internal object CloudMasses {

    /**
     * How far past the threshold a mass has to stand before it is drawn at full opacity, in
     * fractions of cloud cover.
     *
     * Three sevenths, which is close to three standard deviations of the noise this thresholds —
     * measured, the three octaves come out close to normal about a half with a spread of 0.15 — so
     * a mass is thin over most of its area and solid only where the noise is deepest. That is what
     * a cloud field is: the eighth used here first put the whole of a 0.72 sky at full opacity and
     * drew the ocean as a grey slab with holes in it.
     *
     * The figure is a drawing decision and is stated as one. What fixes it to this rather than to
     * anything else is the render: `CloudGalleryTest` writes 718106 at 2048 with the weather on, and
     * at an eighth the sea was gone.
     */
    const val THICKNESS_SPAN: Float = 3f / 7f

    /**
     * How far a cloud's shadow darkens the ground under it, at full cover and full style strength.
     *
     * Faint on purpose, and measured against the two darkenings already on the page: the relief's
     * own swing reaches 0.55 below neutral (`ReliefShading.DARKEST` is 0.45) and [ClimateTint]'s
     * canopy takes 0.12. A cloud shadow at 0.15 sits between them — plainly a shadow, and short of
     * deep enough to be mistaken for a hillside, which is the mistake that would cost the map its
     * relief.
     */
    const val SHADOW_DEPTH: Float = 0.15f

    /**
     * How many octaves of noise break the masses up.
     *
     * Three. One is a field of round blobs on a visible lattice; two gives them ragged edges; three
     * gives the edges their own ragged edges, which is where a cloud field stops looking generated.
     * A fourth would be at the size of a cell or two and would read as grain on the paper.
     */
    const val OCTAVES: Int = 3

    /** The sum of the octave amplitudes 1, 1/2, 1/4, which the noise is divided by to reach 0..1. */
    const val AMPLITUDE_TOTAL: Float = 1.75f

    /**
     * Keeps each octave's lattice from hashing to the same values as the one above it.
     *
     * Added to the lattice row, and larger than any sheet has rows, so two octaves cannot collide
     * by asking the same question of the same lattice square.
     */
    const val OCTAVE_SEED: Int = 1_000_003

    /**
     * How thick the cloud over this pixel is, 0 clear sky to 1 solid, given the cloud fraction over
     * the cell.
     *
     * [fraction] is read by the caller rather than here, because the CPU walks a field and the
     * shader reads a buffer and neither should have to know how the other addresses it.
     */
    fun thickness(x: Int, y: Int, fraction: Float, plan: CloudPlan): Float {
        val broken = noise(x, y, plan)
        return ((fraction - broken) / THICKNESS_SPAN).coerceIn(0f, 1f)
    }

    /**
     * Three octaves of value noise, on 0..1, wrapping round the cylinder.
     *
     * Value noise rather than gradient noise: it is a hash and two Hermite eases, all of it in
     * arithmetic a graphics card performs identically (see [Engraving.hashBits]), where a gradient
     * noise would need a dot product per corner and would put the two paths a last bit apart on
     * every pixel rather than on none.
     */
    fun noise(x: Int, y: Int, plan: CloudPlan): Float {
        var pitch = plan.latticeCells
        var columns = plan.latticeColumns
        var amplitude = 1f
        var sum = 0f
        for (octave in 0 until OCTAVES) {
            sum += amplitude * octaveAt(x, y, pitch, columns, octave)
            amplitude *= 0.5f
            if (pitch > 1) {
                pitch /= 2
                columns *= 2
            }
        }
        return sum / AMPLITUDE_TOTAL
    }

    /**
     * One octave: the four corners of the lattice square this pixel is in, eased and interpolated.
     *
     * [x] and [y] are never negative, so the truncation below is a floor, which is what lets both
     * paths write `int(...)` and mean the same thing.
     */
    private fun octaveAt(x: Int, y: Int, pitch: Int, columns: Int, octave: Int): Float {
        val alongX = x.toFloat() / pitch
        val alongY = y.toFloat() / pitch
        val column = alongX.toInt()
        val row = alongY.toInt()
        val acrossX = Engraving.smoothstep(0f, 1f, alongX - column)
        val acrossY = Engraving.smoothstep(0f, 1f, alongY - row)
        val topLeft = corner(column, row, columns, octave)
        val topRight = corner(column + 1, row, columns, octave)
        val bottomLeft = corner(column, row + 1, columns, octave)
        val bottomRight = corner(column + 1, row + 1, columns, octave)
        val top = topLeft + (topRight - topLeft) * acrossX
        val bottom = bottomLeft + (bottomRight - bottomLeft) * acrossX
        return top + (bottom - top) * acrossY
    }

    /** One lattice corner's value, 0..1, with the column wrapped round the world. */
    private fun corner(column: Int, row: Int, columns: Int, octave: Int): Float {
        var wrapped = column % columns
        if (wrapped < 0) wrapped += columns
        return Engraving.unitFrom(
            Engraving.hashBits(wrapped, row + octave * OCTAVE_SEED), CORNER_SHIFT
        )
    }

    /** Which twelve bits of the hash a lattice corner takes. The same bits the engraving's seeds do. */
    private const val CORNER_SHIFT: Int = 8
}
