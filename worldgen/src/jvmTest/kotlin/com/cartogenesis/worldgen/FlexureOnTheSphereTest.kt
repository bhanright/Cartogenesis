package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.math.Fft2D
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.FLEXURE_METRIC_ERROR_BOUND
import com.cartogenesis.worldgen.pipeline.Isostasy
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.test.Test
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue

/**
 * The plate bends on the sphere, not on the map's sheet (docs/DESIGN_LEDGER.md, TH1-3e2).
 *
 * Every clause lays its load round on the ground (`GroundLoads`) and reads the bend on the ground,
 * at the application's grid, 1,024 rows, where one cell is about a third of the 67 km flexural
 * parameter. Each is run twice: on [Isostasy.Flexure], where it must hold, and on
 * [FlatSheetFlexure], the solver as it stood before TH1-3e, one transform over the map's sheet with
 * every row's cells as wide as the equator's and the load mirrored past each pole on its own
 * meridian, where it must fail. That second half is each guard shown failing on the code it exists to
 * catch, kept so it cannot quietly stop biting.
 */
class FlexureOnTheSphereTest {

    /**
     * A disc of load one flexural parameter in radius, translated through every latitude, sinks as the
     * same disc does at the equator: its center by as much and its moat out as far along each of the
     * four bearings, within [DISC_TOLERANCE]. Every five degrees from the equator to 85, the middle of
     * every hand-over between pieces, a disc straddling each pole (its moat walked across it), and the
     * southern pieces too, since a southern band rides as its northern twin's other half. A check at 80
     * degrees alone could pass while the bands between stay wrong.
     *
     * On the sheet the disc at 60 degrees sinks 1.45 times the equator's and its moat reaches 0.63 as far
     * east as it should, since the solver takes a row's cells for the equator's: a load there carries
     * twice its force and bends a plate twice as stiff east to west.
     */
    @Test
    fun `a disc of load sinks alike at every latitude`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val flexure = Isostasy.Flexure(config)
        val handOvers = flexure.sphere.bands.drop(1).map { (it.riseFromLatitude + it.riseToLatitude) / 2 } +
            (flexure.sphere.capBlendFromLatitude + flexure.sphere.capBlendToLatitude) / 2
        val latitudes = ((0..85 step 5).map { it * PI / 180 } + handOvers + handOvers.map { -it } +
            listOf(POLE_STRADDLING, -POLE_STRADDLING, -85 * PI / 180, -60 * PI / 180)).distinct()

        val onTheSphere = discsAt(config, latitudes) { load, out -> flexure.deflectionMetres(load, out) }
        val worst = worstAgainstTheEquator("sphere", onTheSphere)
        val onTheSheet = discsAt(config, latitudes) { load, out -> FlatSheetFlexure(config).deflectionMetres(load, out) }
        val sheetWorst = worstAgainstTheEquator("sheet", onTheSheet)
        assertTrue(
            "the disc at ${degrees(worst.second)} sinks %.3f off the equator's, outside the %.2f a plate on the sphere keeps".format(Locale.ROOT, worst.first, DISC_TOLERANCE),
            worst.first <= DISC_TOLERANCE
        )
        assertTrue(
            "the sheet's solver keeps every disc within %.2f of the equator's (worst %.3f), so this clause no longer reads the metric".format(Locale.ROOT, DISC_TOLERANCE, sheetWorst.first),
            sheetWorst.first > DISC_TOLERANCE
        )
    }

    /**
     * The bend's volume is the load's, read on the ground: within [VOLUME_REACH] of each disc the
     * area-weighted sinking over the area-weighted load, Airy's `1 / (dRho g)` of it, is one within
     * [VOLUME_TOLERANCE]. A transform keeps its own grid's volume at zero frequency, but resampling onto
     * a cap and blending by row keep nothing by themselves, and a bias that went with latitude would
     * pass an equal-cell sum or the card's parity alike.
     */
    @Test
    fun `the bend's volume is the load's, on the ground`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val flexure = Isostasy.Flexure(config)
        val latitudes = ((0..85 step 5).map { it * PI / 180 } + POLE_STRADDLING + flexure.sphere.bands.drop(1).map { it.riseFromLatitude }).distinct()
        val readings = discsAt(config, latitudes) { load, out -> flexure.deflectionMetres(load, out) }
        val worst = readings.maxBy { abs(it.value.volumeShare - 1) }
        readings.toSortedMap().forEach { (latitude, reading) ->
            println("FLEXURE volume at %s: %.4f of Airy's on the load".format(Locale.ROOT, degrees(latitude), reading.volumeShare))
        }
        assertTrue(
            "the bend under the disc at ${degrees(worst.key)} holds %.4f of the load's Airy volume, off by more than %.3f".format(Locale.ROOT, worst.value.volumeShare, VOLUME_TOLERANCE),
            abs(worst.value.volumeShare - 1) <= VOLUME_TOLERANCE
        )
    }

    /**
     * The bend crosses a pole as the ground does. A disc beside the north pole bends the ground on
     * both sides of it, and row 0 at a column and row 0 half a turn round are one row apart: the step
     * across the pole may be no steeper than [POLE_STEP_RATIO] times the steepest one-row step down any
     * meridian from row 0. On the sheet the load was continued past the pole on its own meridian, so
     * the ground beside a disc a few degrees from the pole was bent twice by it and the ground half a
     * turn round not at all.
     */
    @Test
    fun `the bend crosses the pole without a step`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val flexure = Isostasy.Flexure(config)
        val sphere = POLE_DISCS.map { stepAcrossThePole(config, it) { load, out -> flexure.deflectionMetres(load, out) } }
        val sheet = POLE_DISCS.map { stepAcrossThePole(config, it) { load, out -> FlatSheetFlexure(config).deflectionMetres(load, out) } }
        POLE_DISCS.indices.forEach {
            println("FLEXURE pole disc at %s: the step across the pole %.2f of the steepest down a meridian (the sheet %.2f)".format(Locale.ROOT, degrees(POLE_DISCS[it]), sphere[it], sheet[it]))
        }
        assertTrue("the bend steps across the pole: ${sphere.joinToString { "%.2f".format(Locale.ROOT, it) }}", sphere.all { it <= POLE_STEP_RATIO })
        assertTrue("the sheet's solver crosses the pole without a step, so this clause no longer reads it", sheet.any { it > POLE_STEP_RATIO })
    }

    /**
     * No seam where one piece hands over to the next. A belt of load, a ridge [BELT_HALF_WIDTH_ALPHAS]
     * flexural parameters in spread along a great circle reaching 70 degrees, crosses every hand-over
     * obliquely; across each, the bend's slope on the ground is set against that of a reference solved
     * on one flat grid tangent to the sphere where the belt crosses it, which has no seam and whose
     * own stretch there is a few parts in a thousand. What is held is the largest jump in the
     * difference between the two from one row to the next down a meridian, as a share of the
     * reference's steepest slope ([seamTolerance]): a piece's own metric error is smooth over a
     * flexural parameter and a seam is not.
     *
     * Shown failing twice: on the sheet, whose metric is off by `1 / cos` at every hand-over, and on
     * the sphere's own pieces handed over in a single row rather than across three flexural
     * parameters, which is a seam. It also found the cap's grid read back bilinearly: the slope
     * jumped by 0.056 of the steepest just inside the cap, where the cap alone is read, against the
     * 0.010 the cubic read leaves, since a bilinear read's slope steps at the grid's node lines (see
     * [PlateOnTheSphere.sampleCap]).
     */
    @Test
    fun `no seam where the pieces hand over`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val flexure = Isostasy.Flexure(config)
        val handOvers = flexure.sphere.bands.drop(1).map { it.riseFromLatitude to it.riseToLatitude } +
            (flexure.sphere.capBlendFromLatitude to flexure.sphere.capBlendToLatitude)
        val sphere = seamReadings(config, handOvers) { load, out -> flexure.deflectionMetres(load, out) }
        val sheet = seamReadings(config, handOvers) { load, out -> FlatSheetFlexure(config).deflectionMetres(load, out) }
        val hardSwitch = Isostasy.Flexure(config, HARD_SWITCH_FLEXURAL_PARAMETERS)
        val switched = seamReadings(config, handOvers) { load, out -> hardSwitch.deflectionMetres(load, out) }
        handOvers.indices.forEach {
            println(
                ("FLEXURE seam %s to %s: the slope off the tangent plane's by %.3f of its steepest, its largest jump from one row" +
                    " to the next %.4f (the sheet %.3f and %.4f, a one-row switch %.3f and %.4f)").format(
                    Locale.ROOT, degrees(handOvers[it].first), degrees(handOvers[it].second), sphere[it].slopeGap, sphere[it].jump,
                    sheet[it].slopeGap, sheet[it].jump, switched[it].slopeGap, switched[it].jump
                )
            )
        }
        val worst = sphere.indices.maxBy { sphere[it].jump }
        val tolerance = seamTolerance(config)
        assertTrue(
            "the bend's slope jumps by %.4f of the seamless reference's steepest from one row to the next across the hand-over at %s, over %.4f".format(
                Locale.ROOT, sphere[worst].jump, degrees(handOvers[worst].first), tolerance
            ),
            sphere[worst].jump <= tolerance
        )
        assertTrue("the sheet's solver passes the seam clause, so it no longer reads the metric", sheet.any { it.jump > tolerance })
        assertTrue("a one-row switch between pieces passes the seam clause, so it cannot see a seam", switched.any { it.jump > tolerance })
    }

    /**
     * The same load bends the same way every time: twice on one solver, once on a fresh one, and with
     * the load and the bend in one array as every caller passes them, bit for bit. Nothing in the
     * solver may depend on how its work is split across cores; its one sum, the load's mean, runs in
     * order. The sheet's solver is deterministic too, so this clause has no failing half there; it
     * pins the reductions the pieces added.
     */
    @Test
    fun `the bend is the same every time`() {
        val config = WorldGenConfig.forRows(SEED, ROWS)
        val load = FloatArray(config.width * config.height)
        val alpha = Isostasy.Flexure(config).flexuralParameterMetres / config.scale.radiusMeters
        listOf(0.0, 31.0, 57.0, 88.5).forEachIndexed { index, latitude ->
            GroundLoads.addDisc(load, config.width, config.height, latitude * PI / 180, (40.0 + 90 * index) * PI / 180, 2 * alpha, PASCALS)
        }
        val flexure = Isostasy.Flexure(config)
        val first = FloatArray(load.size).also { flexure.deflectionMetres(load, it) }
        val second = FloatArray(load.size).also { flexure.deflectionMetres(load, it) }
        val fresh = FloatArray(load.size).also { Isostasy.Flexure(config).deflectionMetres(load, it) }
        val inPlace = load.copyOf().also { flexure.deflectionMetres(it, it) }
        assertArrayEquals("the same solver bent the same load two ways", first, second, 0f)
        assertArrayEquals("a fresh solver bent the same load another way", first, fresh, 0f)
        assertArrayEquals("the bend written over its own load is not the bend written beside it", first, inPlace, 0f)
    }

    // ------------------------------------------------------------------ the readings

    /** Lays discs at [latitudes], each into the first field where it stands far from the rest, and reads each. */
    private fun discsAt(config: WorldGenConfig, latitudes: List<Double>, bend: (FloatArray, FloatArray) -> Unit): Map<Double, GroundLoads.DiscReading> {
        val alpha = Isostasy.Flexure(config).flexuralParameterMetres / config.scale.radiusMeters
        val fields = ArrayList<MutableList<DoubleArray>>()
        for (latitude in latitudes) {
            val field = fields.firstOrNull { field -> placeIn(field, latitude, alpha) } ?: mutableListOf<DoubleArray>().also { fields += it; placeIn(it, latitude, alpha) }
            check(field.any { it[0] == latitude })
        }
        val readings = HashMap<Double, GroundLoads.DiscReading>()
        for (field in fields) {
            val load = FloatArray(config.width * config.height)
            for (disc in field) GroundLoads.addDisc(load, config.width, config.height, disc[0], disc[1], alpha, PASCALS)
            val deflection = FloatArray(load.size)
            bend(load, deflection)
            val far = GroundLoads.farField(deflection, config.width, config.height, field, FAR_FIELD_ALPHAS * alpha)
            for (disc in field) {
                val own = FloatArray(load.size)
                GroundLoads.addDisc(own, config.width, config.height, disc[0], disc[1], alpha, PASCALS)
                readings[disc[0]] = GroundLoads.readDisc(deflection, own, config.width, config.height, disc[0], disc[1], far, alpha, restoringPerMetre(config))
            }
        }
        return readings
    }

    /** Puts a disc at [latitude] into [field] at the first of twelve longitudes [DISC_SPACING_ALPHAS] from the rest, if one is. */
    private fun placeIn(field: MutableList<DoubleArray>, latitude: Double, alpha: Double): Boolean {
        for (slot in 0 until LONGITUDE_SLOTS) {
            val longitude = (slot * 2 * PI / LONGITUDE_SLOTS) + FIRST_LONGITUDE
            if (field.all { GroundLoads.angleBetween(it[0], it[1], latitude, longitude) > DISC_SPACING_ALPHAS * alpha }) {
                field += doubleArrayOf(latitude, longitude)
                return true
            }
        }
        return false
    }

    /** The worst share by which any disc's center or moat strays from the equator's, and where. */
    private fun worstAgainstTheEquator(label: String, readings: Map<Double, GroundLoads.DiscReading>): Pair<Double, Double> {
        val equator = readings.getValue(0.0)
        var worst = 0.0
        var worstAt = 0.0
        readings.toSortedMap().forEach { (latitude, reading) ->
            val center = reading.centerMeters / equator.centerMeters
            val moats = DoubleArray(BEARINGS) { reading.moatAngles[it] / equator.moatAngles[it] }
            val off = maxOf(abs(center - 1), moats.maxOf { abs(it - 1) })
            if (off > worst || off.isNaN()) { worst = if (off.isNaN()) Double.POSITIVE_INFINITY else off; worstAt = latitude }
            println(
                "FLEXURE %s disc at %s: center %.3f of the equator's, moat north %.3f east %.3f south %.3f west %.3f".format(
                    Locale.ROOT, label, degrees(latitude), center, moats[0], moats[1], moats[2], moats[3]
                )
            )
        }
        println("FLEXURE %s worst %.3f off the equator's disc, at %s".format(Locale.ROOT, label, worst, degrees(worstAt)))
        return worst to worstAt
    }

    /** The step across the north pole under a disc at [latitude], over the steepest step down a meridian from row 0. */
    private fun stepAcrossThePole(config: WorldGenConfig, latitude: Double, bend: (FloatArray, FloatArray) -> Unit): Double {
        val alpha = Isostasy.Flexure(config).flexuralParameterMetres / config.scale.radiusMeters
        val width = config.width
        val load = FloatArray(width * config.height)
        GroundLoads.addDisc(load, width, config.height, latitude, FIRST_LONGITUDE, alpha, PASCALS)
        val deflection = FloatArray(load.size)
        bend(load, deflection)
        var across = 0.0
        var down = 0.0
        for (column in 0 until width) {
            across = maxOf(across, abs(deflection[column] - deflection[(column + width / 2) % width]).toDouble())
            down = maxOf(down, abs(deflection[column] - deflection[width + column]).toDouble())
        }
        return across / down
    }

    /**
     * For each hand-over, the largest difference between the bend's slope under the belt and the
     * tangent plane's, as a share of the plane's steepest, over the cells within [SEAM_WINDOW_ALPHAS]
     * flexural parameters of where the belt crosses the hand-over's middle and inside the hand-over or
     * two flexural parameters either side of it.
     */
    private fun seamReadings(config: WorldGenConfig, handOvers: List<Pair<Double, Double>>, bend: (FloatArray, FloatArray) -> Unit): List<SeamReading> {
        val width = config.width
        val rows = config.height
        val radius = config.scale.radiusMeters
        val alpha = Isostasy.Flexure(config).flexuralParameterMetres / radius
        val load = beltLoad(config, alpha)
        val deflection = FloatArray(load.size)
        bend(load.copyOf(), deflection)
        return handOvers.map { (from, to) ->
            val middle = (from + to) / 2
            val crossing = beltCrossing(middle)
            val reference = TangentPlane(config, crossing[0], crossing[1], load)
            var worstGap = 0.0
            var worstJump = 0.0
            var steepest = 0.0
            for (column in 0 until width) {
                val longitude = GroundLoads.longitudeOfColumn(column, width)
                var previousGap: DoubleArray? = null
                for (row in 1 until rows - 1) {
                    val latitude = GroundLoads.latitudeOfRow(row, rows)
                    val inside = latitude >= from - SEAM_MARGIN_ALPHAS * alpha && latitude <= to + SEAM_MARGIN_ALPHAS * alpha &&
                        GroundLoads.angleBetween(crossing[0], crossing[1], latitude, longitude) <= SEAM_WINDOW_ALPHAS * alpha
                    if (!inside) {
                        previousGap = null
                        continue
                    }
                    val plane = reference.slopeAt(row, column)
                    val pieces = slopeOf(deflection, config, row, column)
                    steepest = maxOf(steepest, sqrt(plane[0] * plane[0] + plane[1] * plane[1]))
                    val gap = doubleArrayOf(pieces[0] - plane[0], pieces[1] - plane[1])
                    worstGap = maxOf(worstGap, sqrt(gap[0] * gap[0] + gap[1] * gap[1]))
                    previousGap?.let { before ->
                        val north = gap[0] - before[0]
                        val east = gap[1] - before[1]
                        val jumpHere = sqrt(north * north + east * east)
                        if (jumpHere > worstJump) worstJump = jumpHere
                    }
                    previousGap = gap
                }
            }
            SeamReading(worstGap / steepest, worstJump / steepest)
        }
    }

    /**
     * What the seam clause reads across one hand-over, each as a share of the tangent plane's
     * steepest slope there: the largest difference between the bend's slope and the plane's, and the
     * largest jump in that difference from one row to the next down a meridian, which is where a
     * seam shows and a piece's smooth metric error does not.
     */
    private class SeamReading(val slopeGap: Double, val jump: Double)

    /** The bend's slope at a cell on the ground, north and east, meters per meter, by central differences. */
    private fun slopeOf(field: FloatArray, config: WorldGenConfig, row: Int, column: Int): DoubleArray {
        val width = config.width
        val northMeters = config.cellHeightKm * 1_000.0
        val eastMeters = config.cellWidthKm * 1_000.0 * cos(GroundLoads.latitudeOfRow(row, config.height))
        val north = (field[(row - 1) * width + column] - field[(row + 1) * width + column]) / (2 * northMeters)
        val east = (field[row * width + (column + 1) % width] - field[row * width + (column + width - 1) % width]) / (2 * eastMeters)
        return doubleArrayOf(north, east)
    }

    /** A ridge of load along the great circle whose pole stands at [BELT_POLE_LATITUDE], Gaussian across it. */
    private fun beltLoad(config: WorldGenConfig, alpha: Double): FloatArray {
        val width = config.width
        val rows = config.height
        val load = FloatArray(width * rows)
        val spread = BELT_HALF_WIDTH_ALPHAS * alpha
        for (row in 0 until rows) {
            val latitude = GroundLoads.latitudeOfRow(row, rows)
            for (column in 0 until width) {
                val off = PI / 2 - GroundLoads.angleBetween(BELT_POLE_LATITUDE, BELT_POLE_LONGITUDE, latitude, GroundLoads.longitudeOfColumn(column, width))
                if (abs(off) > BELT_REACH_SPREADS * spread) continue
                load[row * width + column] = (PASCALS * kotlin.math.exp(-(off / spread) * (off / spread) / 2)).toFloat()
            }
        }
        return load
    }

    /** Where the belt crosses [latitude] in the north on its eastern limb: its latitude and longitude. */
    private fun beltCrossing(latitude: Double): DoubleArray {
        val turn = acos((-tan(BELT_POLE_LATITUDE) * tan(latitude)).coerceIn(-1.0, 1.0))
        return doubleArrayOf(latitude, BELT_POLE_LONGITUDE + turn)
    }

    /**
     * The plate's bend under [load] on one flat grid tangent to the sphere at ([latitude],
     * [longitude]): an azimuthal equidistant grid at the map's row height, [TANGENT_SIDE] nodes a
     * side, handed the load out to [TANGENT_REACH] of its side from the center and nothing beyond, its
     * response kept at zero frequency. Its stretch is `c / sin c` at `c` from the center, a few parts in
     * a thousand within the seam clause's window. Written apart from the solver, from the plate's
     * equation alone, so that the two do not share a mistake.
     */
    private class TangentPlane(val config: WorldGenConfig, val latitude: Double, val longitude: Double, load: FloatArray) {
        private val radius = config.scale.radiusMeters
        private val spacing = config.cellHeightKm * 1_000.0
        private val bend: DoubleArray

        init {
            val side = TANGENT_SIDE
            val real = DoubleArray(side * side)
            val imaginary = DoubleArray(side * side)
            val reach = TANGENT_REACH * side / 2
            for (down in 0 until side) for (across in 0 until side) {
                val x = (across - side / 2).toDouble()
                val y = (down - side / 2).toDouble()
                if (sqrt(x * x + y * y) > reach) continue
                val angle = sqrt(x * x + y * y) * spacing / radius
                val point = GroundLoads.destination(latitude, longitude, atan2(x, y), angle)
                real[down * side + across] = GroundLoads.sample(load, config.width, config.height, point[0], point[1])
            }
            val transform = Fft2D(side, side)
            transform.forward(real, imaginary)
            val restoring = restoringPerMetre(config)
            val rigidity = Isostasy.Flexure(config).rigidity
            val perCycle = 2 * PI / (side * spacing)
            for (down in 0 until side) for (across in 0 until side) {
                val ky = (if (down <= side / 2) down else down - side) * perCycle
                val kx = (if (across <= side / 2) across else across - side) * perCycle
                val squared = kx * kx + ky * ky
                val response = 1.0 / (restoring + rigidity * squared * squared)
                real[down * side + across] *= response
                imaginary[down * side + across] *= response
            }
            transform.inverse(real, imaginary)
            bend = real
        }

        /** The bend at a point, bilinear on the plane. */
        fun at(pointLatitude: Double, pointLongitude: Double): Double {
            val angle = GroundLoads.angleBetween(latitude, longitude, pointLatitude, pointLongitude)
            val dLongitude = pointLongitude - longitude
            val bearing = atan2(sin(dLongitude) * cos(pointLatitude), cos(latitude) * sin(pointLatitude) - sin(latitude) * cos(pointLatitude) * cos(dLongitude))
            val distance = angle * radius / spacing
            val x = distance * sin(bearing) + TANGENT_SIDE / 2
            val y = distance * cos(bearing) + TANGENT_SIDE / 2
            val firstX = floor(x).toInt()
            val firstY = floor(y).toInt()
            val alongX = x - firstX
            val alongY = y - firstY
            fun node(across: Int, down: Int) = bend[down * TANGENT_SIDE + across]
            return (1 - alongY) * ((1 - alongX) * node(firstX, firstY) + alongX * node(firstX + 1, firstY)) +
                alongY * ((1 - alongX) * node(firstX, firstY + 1) + alongX * node(firstX + 1, firstY + 1))
        }

        /** The plane's bend read at a map cell's neighbors, as the map's slope is: north and east, meters per meter. */
        fun slopeAt(row: Int, column: Int): DoubleArray {
            val rows = config.height
            val width = config.width
            fun cell(r: Int, c: Int) = at(GroundLoads.latitudeOfRow(r, rows), GroundLoads.longitudeOfColumn(c, width))
            val northMeters = config.cellHeightKm * 1_000.0
            val eastMeters = config.cellWidthKm * 1_000.0 * cos(GroundLoads.latitudeOfRow(row, rows))
            return doubleArrayOf(
                (cell(row - 1, column) - cell(row + 1, column)) / (2 * northMeters),
                (cell(row, column + 1) - cell(row, column - 1)) / (2 * eastMeters)
            )
        }
    }

    /**
     * The flexure as it stood before TH1-3e (9745016a), kept to show the guards bite: one transform
     * over the map's sheet padded to twice its height, every row's cells as wide as the equator's, the
     * load continued past each pole on its own meridian, the cells' mean taken out and the zero
     * frequency dropped.
     */
    private class FlatSheetFlexure(config: WorldGenConfig) {
        private val columns = config.width
        private val rows = config.height
        private val padded = rows * 2
        private val restoring = restoringPerMetre(config)
        private val rigidity = Isostasy.Flexure(config).rigidity
        private val perCycleAcross = 2 * PI / (columns * config.cellWidthKm * 1_000.0)
        private val perCycleDown = 2 * PI / (padded * config.cellHeightKm * 1_000.0)

        fun deflectionMetres(load: FloatArray, deflection: FloatArray) {
            val real = DoubleArray(columns * padded)
            val imaginary = DoubleArray(columns * padded)
            val mean = load.sumOf { it.toDouble() } / load.size
            for (row in 0 until rows) for (column in 0 until columns) {
                val centered = load[row * columns + column] - mean
                real[row * columns + column] = centered
                real[(padded - 1 - row) * columns + column] = centered
            }
            val transform = Fft2D(columns, padded)
            transform.forward(real, imaginary)
            for (row in 0 until padded) for (column in 0 until columns) {
                val ky = (if (row <= padded / 2) row else row - padded) * perCycleDown
                val kx = (if (column <= columns / 2) column else column - columns) * perCycleAcross
                val squared = kx * kx + ky * ky
                val response = if (squared == 0.0) 0.0 else 1.0 / (restoring + rigidity * squared * squared)
                real[row * columns + column] *= response
                imaginary[row * columns + column] *= response
            }
            transform.inverse(real, imaginary)
            for (cell in 0 until columns * rows) deflection[cell] = real[cell].toFloat()
        }
    }

    internal companion object {
        /** The application's grid. */
        const val ROWS = 1024
        const val SEED = 42L

        /** A kilometer of continental rock, the load every clause lays. */
        val PASCALS = Isostasy.loadPascals(1_000f, WorldGenConfig().isostasy.continentalCrustDensity, WorldGenConfig().isostasy.gravity)

        fun restoringPerMetre(config: WorldGenConfig): Double =
            (config.isostasy.mantleDensity - config.isostasy.deflectionFillDensity).toDouble() * config.isostasy.gravity

        fun degrees(radians: Double): String = "%.2f deg".format(Locale.ROOT, radians * 180 / PI)

        /**
         * How far a disc's center and moat may stray from the equator's: a tenth, the design's bar,
         * room for the pieces' six percent ([FLEXURE_METRIC_ERROR_BOUND]) and for the disc's stamp on a
         * grid whose cells are a third of its radius.
         */
        const val DISC_TOLERANCE = 0.10

        /**
         * How far a disc's volume of bend may stray from its load's Airy volume: a hundredth. The
         * transform keeps each piece's volume exactly; what is left is the cap's tent mean against the
         * map's cells and a blend of two pieces whose shapes differ by the bound, a part of a percent.
         */
        const val VOLUME_TOLERANCE = 0.01

        /** How many flexural parameters round a disc its volume is summed over. */
        val VOLUME_REACH = GroundLoads.VOLUME_REACH

        /**
         * How much steeper the step across the pole may be than the steepest step down a meridian
         * from row 0: half again. Both are one row of ground on the same smooth field, so they
         * differ by how fast its slope turns over one row, a third of a flexural parameter here.
         */
        const val POLE_STEP_RATIO = 1.5

        /** The discs the pole is crossed under: one straddling it, and one whose moat just reaches it. */
        val POLE_DISCS = listOf(88.5 * PI / 180, 87.0 * PI / 180)
        val POLE_STRADDLING = 88.5 * PI / 180

        /**
         * The seam clause's bar on the jump, as a share of the tangent plane's steepest slope:
         * ten thirds of the metric bound times a row's height over the flexural parameter, 0.058 at
         * 1,024 rows. The slope's difference from the plane changes from one row to the next for two
         * reasons and no others. The pieces' own stretch, at most `2E` of the steepest slope (a
         * narrow load's slope goes as the square of it), varies over a flexural parameter, so by
         * `2E` a row's height over it. And the hand-over, whose two pieces differ by `2E` of the
         * bend `w`, tilts it by `2E w t'` for the smoothstep `t` across three flexural parameters,
         * whose second derivative is at most `6 / (3 alpha)^2`: a change of `2E w (2/3) / alpha^2`
         * a row's height, two thirds of `2E` a row over a flexural parameter of the steepest
         * slope `w / alpha`. A seam is the whole difference in one row.
         */
        fun seamTolerance(config: WorldGenConfig): Double =
            SEAM_JUMP_BOUNDS * FLEXURE_METRIC_ERROR_BOUND * config.cellHeightKm * 1_000.0 /
                Isostasy.Flexure(config).flexuralParameterMetres

        const val SEAM_JUMP_BOUNDS = 10.0 / 3.0

        /** The seam's control: a hand-over a hundredth of a flexural parameter wide, a single row. */
        const val HARD_SWITCH_FLEXURAL_PARAMETERS = 0.01

        /** The belt: a Gaussian ridge this many flexural parameters in spread, cut at three spreads, round a great circle whose pole stands at 20 degrees. */
        const val BELT_HALF_WIDTH_ALPHAS = 1.0
        const val BELT_REACH_SPREADS = 3.0
        val BELT_POLE_LATITUDE = 20.0 * PI / 180
        val BELT_POLE_LONGITUDE = 15.0 * PI / 180

        /** The seam clause's window round the belt's crossing, and past the hand-over's edges, in flexural parameters. */
        const val SEAM_WINDOW_ALPHAS = 4.0
        const val SEAM_MARGIN_ALPHAS = 2.0

        /** The tangent plane: nodes a side, and how far of its half-side it is handed load. */
        const val TANGENT_SIDE = 512
        const val TANGENT_REACH = 0.8

        /** How far apart discs sharing a field stand, and how far off every load the far field is read, in flexural parameters. */
        const val DISC_SPACING_ALPHAS = 20.0
        const val FAR_FIELD_ALPHAS = 10.0

        const val LONGITUDE_SLOTS = 12
        val FIRST_LONGITUDE = 7.0 * PI / 180
        const val BEARINGS = 4
    }
}
