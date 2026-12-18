package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.WorldScale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * A scale bar: a round distance and how long it is drawn.
 *
 * [kilometres] is what the bar measures on the ground, [lengthPixels] how long it runs on the
 * drawing, and [label] what is written at its far end — `500 km`, or metres where the reader has
 * zoomed in past a kilometre to the bar.
 */
class ScaleBar(
    val kilometres: Double,
    val lengthPixels: Float,
    val label: String
)

/**
 * A scale bar placed on the sheet, at the left end of the bar in sheet pixels. It is drawn
 * east-west, along a row; on the true-shape sheet a pixel covers the same ground either way, so
 * the same bar laid along a meridian would read true as well.
 *
 * [label] is what is written over it: the bar's distance and where on the sheet that distance is
 * true ([MapScale.printedBarLabel]), set [figureHeightPixels] tall.
 */
class PlacedScaleBar(
    val bar: ScaleBar,
    val x: Float,
    val y: Float,
    val figureHeightPixels: Float,
    val label: String
)

/**
 * How far a distance on the map is on the ground, and how to say so.
 *
 * Everything here comes off one number the world already carries — [WorldScale.worldWidthKm],
 * twelve thousand kilometres east to west and half that from pole to pole, which is what turns a
 * count of cells into a length and is where the realm areas and the heightmap sidecar's cell size
 * come from too. Nothing is measured twice: [SheetGeometry] turns the grid's cell sizes into the
 * sheet's one scale, and this puts it on the paper.
 *
 * The sheet is drawn at the world's true shape, so a pixel covers the same ground east-west as
 * north-south and the sheet has one scale rather than two: a bar reads true laid along a row or a
 * column, and the cartouche quotes one figure. The projection is still equirectangular, so
 * east-west distances shrink by the cosine of the latitude as they go poleward; that is the
 * projection's own distortion and not something a scale bar can fix, which is why the bar and the
 * cartouche both say *at the equator* and neither pretends otherwise. A projection that could say
 * more is a later chunk's work; see REALISM_AUDIT.md, P1.
 */
object MapScale {

    /**
     * How much of the frame a scale bar is allowed to take.
     *
     * A bar is conventionally about a quarter of the map's width: long enough to be laid against a
     * distance on the sheet and read off it, short enough not to be taken for part of the picture.
     * Robinson and others' *Elements of Cartography* puts it at a quarter to a third; Brewer's
     * *Designing Better Maps* sets the ceiling at about a third. A quarter is the low end of both,
     * and the low end is right here because the bar is drawn *on* the map rather than in a margin
     * of its own.
     */
    const val SHARE_OF_FRAME: Float = 0.25f

    /**
     * How wide a pixel is taken to be when a representative fraction is quoted, in millimetres.
     *
     * A representative fraction is a ratio between two *lengths*, so quoting one for a picture that
     * has no physical size means choosing one. The CSS reference pixel — ninety-six to the inch —
     * is the convention every browser and every desktop toolkit already assumes, so it is the
     * honest choice here and the fraction is quoted with it stated.
     */
    private const val MILLIMETRES_PER_PIXEL: Double = 25.4 / 96.0

    private const val MILLIMETRES_PER_KILOMETRE: Double = 1_000_000.0

    /**
     * Ground kilometres one drawn pixel covers, east-west and north-south alike, on [geometry]'s
     * sheet shown at [pixelsPerSheetPixel] of the reader's pixels to one of the sheet's.
     */
    fun kilometresPerPixel(geometry: SheetGeometry, pixelsPerSheetPixel: Float): Double =
        geometry.kilometresPerPixel / pixelsPerSheetPixel

    /**
     * The longest round distance that fits [SHARE_OF_FRAME] of a frame [frameWidthPixels] wide.
     *
     * Round means the 1-2-5 series — 1, 2, 5, 10, 20, 50 and so on — which is the series every
     * scale bar and every axis tick uses, because those are the numbers a reader can halve and
     * quarter by eye against the bar.
     */
    fun longestBarThatFits(kilometresPerPixel: Double, frameWidthPixels: Float): ScaleBar {
        val longest = frameWidthPixels * SHARE_OF_FRAME * kilometresPerPixel
        val kilometres = roundedDownTo125(longest)
        return ScaleBar(
            kilometres = kilometres,
            lengthPixels = (kilometres / kilometresPerPixel).toFloat(),
            label = distanceLabel(kilometres)
        )
    }

    /** The largest `1`, `2` or `5` times a power of ten that is no bigger than [longest]. */
    internal fun roundedDownTo125(longest: Double): Double {
        if (longest <= 0.0 || !longest.isFinite()) return 0.0
        val decade = 10.0.pow(floor(log10(longest)))
        return when {
            longest >= 5.0 * decade -> 5.0 * decade
            longest >= 2.0 * decade -> 2.0 * decade
            else -> decade
        }
    }

    /**
     * Where a scale read off the sheet holds. The projection is equirectangular, so a distance
     * east-west covers less ground the further it lies from the equator; the cartouche's line and
     * the printed sheet's bar both end with this, in the interface's one language.
     */
    const val AT_THE_EQUATOR: String = "at the equator"

    /**
     * What a printed sheet writes over [bar]: `500 km at the equator`. A sheet leaves the
     * application without the cartouche that says so beside it, so the bar says it itself.
     */
    fun printedBarLabel(bar: ScaleBar): String = "${bar.label} $AT_THE_EQUATOR"

    /** `500 km` above a kilometre, `500 m` below it: a bar never reads `0.5 km`. */
    internal fun distanceLabel(kilometres: Double): String =
        if (kilometres >= 1.0) "${kilometres.roundToLong()} km"
        else "${(kilometres * 1_000.0).roundToLong()} m"

    /**
     * The denominator of this sheet's representative fraction: the `11 000 000` of `1:11 000 000`.
     *
     * One ground length over one drawn length, both in the same unit. The drawn length needs a
     * physical size for a picture that has none, so it is [MILLIMETRES_PER_PIXEL] — the CSS
     * reference pixel, ninety-six to the inch — and the fraction is only ever quoted with that
     * stated. [pixelsPerSheetPixel] is the reader's, so an export of a 2048 world, whose sheet is
     * 4096 pixels across, is about 1:11 000 000 and the same sheet fitted into a 900-pixel pane is
     * about 1:50 000 000; the generation resolution on its own fixes neither, because it says
     * nothing about how big the drawing is.
     *
     * Returned as a `Double` and not rounded: [cartoucheLine] is what rounds it for a reader, and
     * [RiverSelection] wants the whole figure to derive a density from.
     */
    fun representativeFractionDenominator(
        geometry: SheetGeometry,
        pixelsPerSheetPixel: Float
    ): Double =
        kilometresPerPixel(geometry, pixelsPerSheetPixel) *
            MILLIMETRES_PER_KILOMETRE / MILLIMETRES_PER_PIXEL

    /**
     * The line the cartouche carries: how far a pixel of the whole sheet reaches, and the fraction.
     *
     * `2.9 km per pixel · about 1:11 000 000 at the equator`. One figure, because the sheet is drawn
     * at the world's true shape and a pixel covers the same ground east-west and north-south. It is
     * quoted to two significant figures and no more, because it rests on [MILLIMETRES_PER_PIXEL] —
     * an assumption about the reader's screen — and a fraction written to seven digits would claim
     * a precision that assumption does not have. "About" is there for the same reason.
     */
    fun cartoucheLine(geometry: SheetGeometry): String {
        val perPixel = kilometresPerPixel(geometry, 1f)
        val denominator = representativeFractionDenominator(geometry, 1f)
        return "${oneDecimal(perPixel)} km per pixel · " +
            "about 1:${grouped(twoFigures(denominator))} $AT_THE_EQUATOR"
    }

    /** `5.9`. Kotlin's common runtime has no format string, and this is the only place one is due. */
    internal fun oneDecimal(value: Double): String {
        val tenths = (value * 10.0).roundToLong()
        return "${tenths / 10}.${tenths % 10}"
    }

    /** [value] with everything below its second significant digit set to zero. */
    internal fun twoFigures(value: Double): Long {
        // Below ten there is no third digit to round away, and the decade below would round to
        // zero and take the whole number with it.
        if (value < 10.0 || !value.isFinite()) return value.roundToLong()
        val decade = 10.0.pow(floor(log10(value)) - 1.0)
        return (value / decade).roundToLong() * decade.roundToLong()
    }

    /** `22 000 000`: thin groups of three, which is how a fraction that large is printed. */
    internal fun grouped(value: Long): String {
        val digits = value.toString()
        val out = StringBuilder()
        digits.forEachIndexed { index, digit ->
            if (index > 0 && (digits.length - index) % 3 == 0) out.append(' ')
            out.append(digit)
        }
        return out.toString()
    }
}
