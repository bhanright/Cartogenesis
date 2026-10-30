package com.cartogenesis.cartography.geometry

import kotlin.math.abs
import kotlin.math.floor

/**
 * A hairpin: two straight runs of a line meeting where the line doubles back, the far end of the
 * shorter arm lying within the simplifier's tolerance of the longer arm on the ground. It is a
 * slot, an inlet or a spit narrower than [StraightRuns.toleranceKm], which Douglas-Peucker at the
 * ground's tolerance can only draw as one run out and one back, whatever the walls do inside the
 * tolerance; so the crease the two runs make says nothing about whether the walls were drawn by the
 * grid. Near a pole such slots are common and can be natural, since a column there is a few
 * kilometers of ground and every trough running toward the pole runs down the columns.
 *
 * The crease reading is therefore not used, and the slot is read on the sheet instead ([Hairpins]):
 * [gridLengthKm] is how long a stretch of it the sheet shows to be the grid's. It is judged at the
 * crease bar, as the arm of a hairpin turning half a turn ([isTheGrids]), so the natural controls
 * that set the crease bar set this one too. [strength] is the crease the two runs make, kept for
 * the natural controls' crease tail, which reads every junction as it always has.
 */
internal class Hairpin(
    /** Where the line turns, in map kilometers. */
    val atKm: Pair<Double, Double>,
    val turnDegrees: Double,
    /** The crease its two runs make ([ComponentShapes.creaseStrength]). */
    val strength: Double,
    /** How far the slot runs from the turn with both walls within the tolerance of each other, on the ground. */
    val slotLengthKm: Double,
    /** The longest stretch of its walls the sheet shows to be the grid's, on the ground, in kilometers. */
    val gridLengthKm: Double,
    /** What showed it: a wall along a grid line, or a width held in cells. */
    val gridReason: String
) {
    /** Whether the slot reaches the crease bar at all, as a hairpin of arms its own length. */
    fun reaches(creaseBar: Double, toleranceKm: Double): Boolean =
        ComponentShapes.creaseStrength(slotLengthKm, HALF_TURN_DEGREES, toleranceKm) > creaseBar

    /** Whether the stretch of it that is the grid's would by itself make a hairpin past [creaseBar]. */
    fun isTheGrids(creaseBar: Double, toleranceKm: Double): Boolean =
        ComponentShapes.creaseStrength(gridLengthKm, HALF_TURN_DEGREES, toleranceKm) > creaseBar

    companion object {
        /** A hairpin doubles back: half a turn, the sharpest the crease reading knows. */
        const val HALF_TURN_DEGREES = 180.0
    }
}

/**
 * Finding hairpins and reading them on the sheet ([Hairpin]).
 *
 * The slot is followed from the turn along both walls for as long as they stay within the
 * simplifier's tolerance of each other, which is the stretch of line the simplifier cannot resolve,
 * and is then read two ways, each the grid's own geometry. A wall lying along one row, one column or
 * one diagonal of cells is the lattice reader's stretch ([LatticeRuns], every bearing it reads,
 * the diagonals among them). And a slot whose width in cells holds on every row while the ground
 * would have changed it is a width counted in cells: a column's ground is `cos(latitude)` of the
 * equator's, so a slot of one ground width running toward a pole widens in columns as the columns
 * narrow, and a natural one varies besides. That second reading is what tells a stamped trench
 * stepped a column every few rows from a natural trough when bearing cannot, since near a pole both
 * run down the columns. It reads widths across the columns only. A trough running east and west is
 * as many rows wide on the ground at every latitude, since a row's height does not change, so there
 * the walls' stretches are the only reading the sheet offers; off the globe, on the controls'
 * planes, the same holds of every slot.
 */
internal object Hairpins {

    /**
     * How far apart two walls' widths may lie and still be one width, in cells: each wall's place
     * across the slot is known to [LatticeRuns.BAND_CELLS], a quarter of a cell, so twice that.
     */
    const val HELD_WIDTH_BAND_CELLS = 2.0 * LatticeRuns.BAND_CELLS

    /**
     * By how many cells the ground would have had to move a held width before holding it is the
     * grid's: two. A mask holds `floor(w)` or `ceil(w)` cells of a band `w` cells wide, so a width
     * the ground moves by under two cells can still come out the same count at both ends by its
     * rounding; past two cells the counts differ wherever the band lies.
     */
    const val MOVED_WIDTH_CELLS = 2.0

    /**
     * Whether [first] and then [second], two runs of one line meeting at [first]'s end, make a
     * hairpin: the shorter arm's far end within [toleranceKm] of the longer arm, both read on the
     * ground from the junction.
     */
    fun isHairpin(first: Run, second: Run, toleranceKm: Double): Boolean {
        val backX = -first.groundDxKm
        val backY = -(first.toYKm - first.fromYKm)
        val onX = second.groundDxKm
        val onY = second.toYKm - second.fromYKm
        val firstShorter = first.lengthKm <= second.lengthKm
        val (shortX, shortY) = if (firstShorter) backX to backY else onX to onY
        val (longX, longY) = if (firstShorter) onX to onY else backX to backY
        return StraightRuns.distanceToSegmentKm(shortX, shortY, 0.0, 0.0, longX, longY) <= toleranceKm
    }

    /**
     * The hairpin that [first] and [second] make on [outline], its slot followed from the turn and
     * read on the sheet: [Hairpin.gridLengthKm] is the longer of its walls' longest stretch along a
     * grid line and its longest stretch of one width in cells that the ground would have moved by
     * [MOVED_WIDTH_CELLS] or more.
     */
    fun read(
        outline: Outline,
        frame: GridFrame,
        first: Run,
        second: Run,
        turnDegrees: Double,
        strength: Double,
        toleranceKm: Double
    ): Hairpin {
        val (toward, away, slotKm) = slotWalls(outline, frame, first.toVertex, toleranceKm)
        var gridKm = 0.0
        var reason = "nothing on the lattice"
        for (side in listOf(toward, away)) {
            if (side.size < 2) continue
            val line = Outline(DoubleArray(side.size) { outline.xKm[side[it]] }, DoubleArray(side.size) { outline.yKm[side[it]] }, closed = false, belt = false)
            val longest = LatticeRuns.of(line, frame, 0.0).maxByOrNull { it.lengthKm } ?: continue
            if (longest.lengthKm > gridKm) {
                gridKm = longest.lengthKm
                reason = "a wall along the %s for %.0f km".format(BEARING_NAMES[longest.bearingIndex], longest.lengthKm)
            }
        }
        val held = heldWidth(outline, frame, toward, away)
        if (held != null && held.first > gridKm) {
            gridKm = held.first
            reason = held.second
        }
        return Hairpin(first.toXKm to first.toYKm, turnDegrees, strength, slotKm, gridKm, reason)
    }

    /**
     * Both walls of the slot that turns at [turn], as vertex indices from the turn outward, and how
     * far it runs on the ground: each wall is walked a vertex at a time, the one behind the other
     * first, for as long as its newest vertex lies within [toleranceKm] of the other wall where the
     * other wall has got to, its segments within the tolerance behind it and ahead. Where the
     * walls part, or meet again round a ring, the slot ends.
     */
    private fun slotWalls(outline: Outline, frame: GridFrame, turn: Int, toleranceKm: Double): Triple<IntArray, IntArray, Double> {
        val count = outline.vertexCount
        val ring = outline.isRing
        val toward = arrayListOf(turn)
        val away = arrayListOf(turn)
        // How far along each wall each of its vertices lies from the turn, on the ground.
        val towardAlong = arrayListOf(0.0)
        val awayAlong = arrayListOf(0.0)
        fun previous(vertex: Int): Int = if (vertex > 0) vertex - 1 else if (ring) count - 1 else -1
        fun next(vertex: Int): Int = if (vertex < count - 1) vertex + 1 else if (ring) 0 else -1
        while (toward.size + away.size < count + 1) {
            val towardNext = previous(toward.last())
            val awayNext = next(away.last())
            val advanceToward = when {
                towardNext < 0 && awayNext < 0 -> break
                towardNext < 0 -> false
                awayNext < 0 -> true
                else -> towardAlong.last() <= awayAlong.last()
            }
            val side = if (advanceToward) toward else away
            val sideAlong = if (advanceToward) towardAlong else awayAlong
            val other = if (advanceToward) away else toward
            val otherAlong = if (advanceToward) awayAlong else towardAlong
            val vertex = if (advanceToward) towardNext else awayNext
            if (vertex == other.last()) break
            val alongKm = sideAlong.last() + stepKm(outline, frame, side.last(), vertex)
            // The other wall's next vertex too, since a step down one wall may land past where the
            // other has got to: a row is as tall as the equator's cell, nearly the whole tolerance.
            val otherNext = if (advanceToward) next(away.last()) else previous(toward.last())
            val ahead = if (otherNext >= 0 && otherNext != vertex) otherNext else -1
            if (offsetKm(outline, frame, vertex, alongKm, other, otherAlong, ahead, toleranceKm) > toleranceKm) break
            side.add(vertex)
            sideAlong.add(alongKm)
        }
        return Triple(toward.toIntArray(), away.toIntArray(), minOf(towardAlong.last(), awayAlong.last()))
    }

    /**
     * How far, on the ground, [vertex], [alongKm] along its own wall, lies from the wall [other]:
     * the nearest of the other wall's segments that reach within [toleranceKm] of the same distance
     * along, its newest segment where none does, and the segment on to [ahead], the other wall's next
     * vertex, where there is one (-1 where there is not).
     */
    private fun offsetKm(
        outline: Outline,
        frame: GridFrame,
        vertex: Int,
        alongKm: Double,
        other: List<Int>,
        otherAlong: List<Double>,
        ahead: Int,
        toleranceKm: Double
    ): Double {
        val x = outline.xKm[vertex]
        val y = outline.yKm[vertex]
        fun east(of: Int): Double = frame.groundEastKm(outline.xKm[of] - x, y, outline.yKm[of])
        fun toSegment(from: Int, to: Int): Double =
            StraightRuns.distanceToSegmentKm(0.0, 0.0, east(from), outline.yKm[from] - y, east(to), outline.yKm[to] - y)
        var nearest = if (ahead >= 0) toSegment(other.last(), ahead) else toSegment(other.last(), other.last())
        var segment = other.size - 1
        while (segment >= 1) {
            if (otherAlong[segment] < alongKm - toleranceKm && segment < other.size - 1) break
            nearest = minOf(nearest, toSegment(other[segment - 1], other[segment]))
            segment--
        }
        return nearest
    }

    private fun stepKm(outline: Outline, frame: GridFrame, from: Int, to: Int): Double =
        frame.groundLengthKm(outline.xKm[to] - outline.xKm[from], outline.yKm[to] - outline.yKm[from], outline.yKm[from])

    /**
     * The longest stretch, on the ground in kilometers, over which the slot between [toward] and
     * [away] (vertex indices from the turn outward) holds one width across the columns that the
     * ground would have moved, and a line saying so; null where the slot runs nearer east and west
     * than north and south on the sheet, or holds no such width.
     *
     * Read on each row's center line between the turn and the end of the shorter wall, where both
     * walls cross it: the width is how far apart, in columns, the two crossings are.
     */
    private fun heldWidth(outline: Outline, frame: GridFrame, toward: IntArray, away: IntArray): Pair<Double, String>? {
        if (!frame.onTheGlobe || toward.size < 2 || away.size < 2) return null
        val (columns, rows) = outline.inCells(frame)
        val turn = toward[0]
        val towardRows = abs(rows[toward.last()] - rows[turn])
        val awayRows = abs(rows[away.last()] - rows[turn])
        val end = if (towardRows <= awayRows) toward.last() else away.last()
        if (abs(rows[end] - rows[turn]) < abs(columns[end] - columns[turn])) return null
        val step = if (rows[end] > rows[turn]) 1.0 else -1.0
        val lines = ArrayList<Double>()
        var line = floor(rows[turn]) + 0.5
        while ((line - rows[end]) * step <= 0.0) {
            if ((line - rows[turn]) * step > 0.0) lines.add(line)
            line += step
        }
        val towardAt = DoubleArray(lines.size) { crossing(columns, rows, toward, lines[it]) }
        val awayAt = DoubleArray(lines.size) { crossing(columns, rows, away, lines[it]) }
        val widths = DoubleArray(lines.size) { abs(towardAt[it] - awayAt[it]) }
        var best: Pair<Double, String>? = null
        var start = 0
        while (start < lines.size) {
            if (widths[start].isNaN()) { start++; continue }
            var low = widths[start]
            var high = widths[start]
            var last = start
            while (last + 1 < lines.size && !widths[last + 1].isNaN() &&
                maxOf(high, widths[last + 1]) - minOf(low, widths[last + 1]) <= HELD_WIDTH_BAND_CELLS) {
                last++
                low = minOf(low, widths[last])
                high = maxOf(high, widths[last])
            }
            if (last > start) {
                // What the ground would have made of the same width, in columns, at the other end.
                val width = 0.5 * (low + high)
                val nearScale = frame.eastScaleAt(lines[start] * frame.cellHeightKm)
                val farScale = frame.eastScaleAt(lines[last] * frame.cellHeightKm)
                val moved = width * abs(maxOf(nearScale, farScale) / minOf(nearScale, farScale) - 1.0)
                if (moved >= MOVED_WIDTH_CELLS) {
                    val middleStart = 0.5 * (towardAt[start] + awayAt[start])
                    val middleLast = 0.5 * (towardAt[last] + awayAt[last])
                    val lengthKm = frame.groundLengthKm(
                        (middleLast - middleStart) * frame.cellWidthKm,
                        (lines[last] - lines[start]) * frame.cellHeightKm,
                        lines[start] * frame.cellHeightKm
                    )
                    if (best == null || lengthKm > best.first) {
                        best = lengthKm to "a width of %.1f columns held for %.0f km, where the ground's would have moved %.1f".format(width, lengthKm, moved)
                    }
                }
            }
            start = last + 1
        }
        return best
    }

    /** Where the wall [vertices] first crosses the row line [rowLine], in columns, from its start; NaN if it never does. */
    private fun crossing(columns: DoubleArray, rows: DoubleArray, vertices: IntArray, rowLine: Double): Double {
        for (at in 0 until vertices.size - 1) {
            val y0 = rows[vertices[at]]
            val y1 = rows[vertices[at + 1]]
            if ((y0 - rowLine) * (y1 - rowLine) > 0.0) continue
            if (y0 == y1) return columns[vertices[at]]
            val share = (rowLine - y0) / (y1 - y0)
            return columns[vertices[at]] + share * (columns[vertices[at + 1]] - columns[vertices[at]])
        }
        return Double.NaN
    }
}
