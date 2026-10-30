package com.cartogenesis.desktop

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.pipeline.DistanceAccelerator
import com.cartogenesis.worldgen.pipeline.IceSheet
import com.cartogenesis.worldgen.pipeline.IceSheetAccelerator
import org.lwjgl.opengl.GL43C

/**
 * Draws the ice sheet's profile and the flow down its surface on the graphics card.
 *
 * Rule 8's seam for `IceSheet`, and the simplest of the three this program has: one dispatch that
 * writes the thickness from each body's Vialov profile, a barrier, and a second that reads the surface
 * those thicknesses make and picks each cell's steepest descent; and, called later, once the stage
 * has cut the bed, a third that fills what the cuts took with ice. There is no iteration and no
 * convergence to lose, so unlike `GpuOcean` there is nothing here a driver could compound an error
 * through — the only difference between this and the CPU is how the two round a table read, a square root
 * and a division, which is what `GpuIceSheetTest` measures, on the fixture `IceSheetParity` builds.
 *
 * The two halves have to be separate dispatches rather than one. The flow at a cell reads its
 * neighbours' thicknesses, and a neighbour may be in another work group, so the whole grid's
 * thickness has to be written and made visible before any of it is read back.
 */
class GpuIceSheet private constructor(override val name: String) : IceSheetAccelerator {

    /** What probing this machine found: an accelerator, or the reason there is not one. */
    class Result(val accelerator: GpuIceSheet?, val unavailableBecause: String?)

    /** The compiled passes, or zero if they never compiled. Written once, on the probe. */
    private var profileProgram = 0
    private var flowProgram = 0
    private var refillProgram = 0

    /** The margin's two distances' flood on the same card, or null if its pass would not compile. */
    private var distanceDevice: GpuDistance? = null

    override val distances: DistanceAccelerator? get() = distanceDevice

    override suspend fun sheet(
        cellsAcross: Int,
        cellsDown: Int,
        marginDistanceKm: FloatArray,
        nearestMarginCell: IntArray,
        bedRelative: FloatArray,
        onTheSheet: BooleanArray,
        domeMetresOfMargin: FloatArray,
        divideKmOfMargin: FloatArray,
        metresPerFieldUnit: Float,
        frame: GroundFrame,
        cellSpanKm: Float
    ): IceSheetAccelerator.Sheet? {
        if (cellsAcross <= 0 || cellsDown <= 0) return null
        if (frame.cellsAcross != cellsAcross || frame.cellsDown != cellsDown) return null
        val cellCount = cellsAcross.toLong() * cellsDown
        if (cellCount != marginDistanceKm.size.toLong() ||
            cellCount != nearestMarginCell.size.toLong() ||
            cellCount != bedRelative.size.toLong() ||
            cellCount != onTheSheet.size.toLong() ||
            cellCount != domeMetresOfMargin.size.toLong() ||
            cellCount != divideKmOfMargin.size.toLong()
        ) return null

        return GlContext.run("Ice sheet profile") {
            if (profileProgram == 0 || flowProgram == 0) return@run null

            val buffers = IntArray(10)
            GL43C.glGenBuffers(buffers)
            try {
                // A boolean has no storage width the card agrees on, so the mask crosses as words.
                val sheetWords = IntArray(onTheSheet.size) { if (onTheSheet[it]) 1 else 0 }
                upload(buffers[MARGIN_BINDING], MARGIN_BINDING, marginDistanceKm)
                upload(buffers[NEAREST_BINDING], NEAREST_BINDING, nearestMarginCell)
                upload(buffers[BED_BINDING], BED_BINDING, bedRelative)
                upload(buffers[SHEET_BINDING], SHEET_BINDING, sheetWords)
                upload(buffers[OUT_BINDING], OUT_BINDING, FloatArray(marginDistanceKm.size))
                // The receivers first: their binding is the dome's until the profile is done.
                upload(buffers[FLOW_BUFFER], FLOW_BINDING, IntArray(marginDistanceKm.size))
                upload(buffers[DOME_BINDING], DOME_BINDING, domeMetresOfMargin)
                upload(buffers[DIVIDE_BINDING], DIVIDE_BINDING, divideKmOfMargin)
                upload(buffers[SHAPE_BINDING], SHAPE_BINDING, IceSheet.VIALOV_SHAPE)
                // The frame's tables, the floats the processor's reference reads, for the flow pass;
                // bound to the divide's point once the profile is done with it, below.
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[TABLES_BUFFER])
                GL43C.glBufferData(GL43C.GL_SHADER_STORAGE_BUFFER, frame.floatTables, GL43C.GL_STATIC_DRAW)
                if (GL43C.glGetError() != GL43C.GL_NO_ERROR) return@run null

                val groupsAcross = (cellsAcross + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE
                val groupsDown = (cellsDown + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE

                GL43C.glUseProgram(profileProgram)
                GL43C.glUniform1i(uniform(profileProgram, "uWidth"), cellsAcross)
                GL43C.glUniform1i(uniform(profileProgram, "uHeight"), cellsDown)
                GL43C.glUniform1f(
                    uniform(profileProgram, "uMetresPerFieldUnit"), metresPerFieldUnit
                )
                GL43C.glUniform1f(uniform(profileProgram, "uCellSpanKm"), cellSpanKm)
                GL43C.glDispatchCompute(groupsAcross, groupsDown, 1)
                // The flow pass reads thicknesses other work groups have just written.
                GL43C.glMemoryBarrier(GL43C.GL_SHADER_STORAGE_BARRIER_BIT)

                val thickness = FloatArray(marginDistanceKm.size)
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[OUT_BINDING])
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, thickness)

                // The flow's receivers take the binding the dome had, and the frame's tables the
                // divide's, both of which the profile is done with.
                GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, FLOW_BINDING, buffers[FLOW_BUFFER])
                GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, TABLES_BINDING, buffers[TABLES_BUFFER])
                GL43C.glUseProgram(flowProgram)
                GL43C.glUniform1i(uniform(flowProgram, "uWidth"), cellsAcross)
                GL43C.glUniform1i(uniform(flowProgram, "uHeight"), cellsDown)
                GL43C.glUniform1f(
                    uniform(flowProgram, "uMetresPerFieldUnit"), metresPerFieldUnit
                )
                GL43C.glUniform1f(uniform(flowProgram, "uDiameterKm"), frame.floatDiameterKm)
                GL43C.glDispatchCompute(groupsAcross, groupsDown, 1)
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)

                val receiver = IntArray(marginDistanceKm.size)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[FLOW_BUFFER])
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, receiver)
                if (GL43C.glGetError() == GL43C.GL_NO_ERROR) {
                    IceSheetAccelerator.Sheet(thickness, receiver)
                } else null
            } finally {
                // However the run ended, the buffers go back: the context outlives every
                // generation that uses it.
                GL43C.glDeleteBuffers(buffers)
            }
        }
    }

    override suspend fun thicknessOverCutBed(
        cellsAcross: Int,
        cellsDown: Int,
        firstThicknessMetres: FloatArray,
        bedBeforeCutsRelative: FloatArray,
        bedAfterCutsRelative: FloatArray,
        metresPerFieldUnit: Float
    ): FloatArray? {
        if (cellsAcross <= 0 || cellsDown <= 0) return null
        val cellCount = cellsAcross.toLong() * cellsDown
        if (cellCount != firstThicknessMetres.size.toLong() ||
            cellCount != bedBeforeCutsRelative.size.toLong() ||
            cellCount != bedAfterCutsRelative.size.toLong()
        ) return null

        return GlContext.run("Ice sheet refill") {
            if (refillProgram == 0) return@run null
            val buffers = IntArray(4)
            GL43C.glGenBuffers(buffers)
            try {
                upload(buffers[REFILL_FIRST_BINDING], REFILL_FIRST_BINDING, firstThicknessMetres)
                upload(buffers[REFILL_BEFORE_BINDING], REFILL_BEFORE_BINDING, bedBeforeCutsRelative)
                upload(buffers[REFILL_AFTER_BINDING], REFILL_AFTER_BINDING, bedAfterCutsRelative)
                upload(buffers[REFILL_OUT_BINDING], REFILL_OUT_BINDING, FloatArray(firstThicknessMetres.size))
                if (GL43C.glGetError() != GL43C.GL_NO_ERROR) return@run null

                GL43C.glUseProgram(refillProgram)
                GL43C.glUniform1i(uniform(refillProgram, "uWidth"), cellsAcross)
                GL43C.glUniform1i(uniform(refillProgram, "uHeight"), cellsDown)
                GL43C.glUniform1f(uniform(refillProgram, "uMetresPerFieldUnit"), metresPerFieldUnit)
                GL43C.glDispatchCompute(
                    (cellsAcross + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE,
                    (cellsDown + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE, 1
                )
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)

                val thickness = FloatArray(firstThicknessMetres.size)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[REFILL_OUT_BINDING])
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, thickness)
                if (GL43C.glGetError() == GL43C.GL_NO_ERROR) thickness else null
            } finally {
                GL43C.glDeleteBuffers(buffers)
            }
        }
    }

    private fun upload(buffer: Int, binding: Int, data: FloatArray) {
        GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffer)
        GL43C.glBufferData(GL43C.GL_SHADER_STORAGE_BUFFER, data, GL43C.GL_DYNAMIC_COPY)
        GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, binding, buffer)
    }

    private fun upload(buffer: Int, binding: Int, data: IntArray) {
        GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffer)
        GL43C.glBufferData(GL43C.GL_SHADER_STORAGE_BUFFER, data, GL43C.GL_DYNAMIC_COPY)
        GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, binding, buffer)
    }

    private fun uniform(program: Int, name: String) = GL43C.glGetUniformLocation(program, name)

    companion object {
        /** Storage binding points, matching the `layout(binding = ...)` lines in the sources. */
        private const val MARGIN_BINDING = 0
        private const val NEAREST_BINDING = 1
        private const val BED_BINDING = 2
        private const val SHEET_BINDING = 3
        private const val OUT_BINDING = 4

        /**
         * The profile's per-margin dome and divide distance, and the Vialov shape table both
         * devices read. Eight bindings in all, the most a compute shader is promised.
         */
        private const val DOME_BINDING = 5
        private const val DIVIDE_BINDING = 6
        private const val SHAPE_BINDING = 7

        /** Where the receivers' buffer sits among the ten; bound at [FLOW_BINDING] for the flow pass. */
        private const val FLOW_BUFFER = 8

        /** Where the frame's tables sit among the ten; bound at [TABLES_BINDING] for the flow pass. */
        private const val TABLES_BUFFER = 9

        /**
         * The flow pass reads the frame's tables at the divide's binding point, which only the
         * profile reads: [GroundFrame.floatTables] as one array, a row's latitude cosine, then the
         * haversine's row term by gap, then its column term by gap.
         */
        private const val TABLES_BINDING = 6

        /**
         * The receivers get a buffer of their own rather than being written back over the bed.
         *
         * They cannot share one: a cell's flow reads its eight neighbours' surfaces, and a
         * neighbour is usually in another work group, so writing an answer over an input a
         * neighbour has not finished reading is a race whose result depends on the scheduler.
         */
        private const val FLOW_BINDING = 5

        /** The side of a work group, in invocations; the same figure is in both `local_size`s. */
        private const val WORK_GROUP_SIDE = 16

        /** The refill's storage binding points, matching `REFILL_SOURCE`'s `layout(binding = ...)` lines. */
        private const val REFILL_FIRST_BINDING = 0
        private const val REFILL_BEFORE_BINDING = 1
        private const val REFILL_AFTER_BINDING = 2
        private const val REFILL_OUT_BINDING = 3

        /** How long a driver may take over one small compute shader before it is given up on. */
        private const val COMPILE_TIMEOUT_SECONDS = 30L

        /** Takes the shared offscreen context and compiles both passes, or says why it cannot. */
        fun createOrNull(): Result {
            val context = GlContext.ensure()
            val device = context.device
                ?: return Result(null, context.unavailableBecause ?: "unknown failure")

            val sheet = GpuIceSheet(device)
            val compiled = GlContext.run(
                "Compiling the ice sheet profile",
                timeoutSeconds = COMPILE_TIMEOUT_SECONDS
            ) {
                sheet.profileProgram = GlContext.compileCompute(PROFILE_SOURCE)
                sheet.flowProgram = GlContext.compileCompute(FLOW_SOURCE)
                sheet.refillProgram = GlContext.compileCompute(REFILL_SOURCE)
                sheet.profileProgram != 0 && sheet.flowProgram != 0 && sheet.refillProgram != 0
            }
            if (compiled != true) return Result(null, "the ice sheet shaders would not compile")
            sheet.distanceDevice = GpuDistance.createOrNull().accelerator
            return Result(sheet, null)
        }

        /**
         * The thickness: the dome's surface over this cell, less the bed, and never less than
         * nothing.
         *
         * `IceSheet.profile` in the same operations in the same order: the margin's body's Vialov
         * profile, read off the shared shape table and averaged over the cell's span at eight
         * midpoints, on the margin's own ground floored at the waterline. Every value the output is
         * made from is `precise`, so a driver free to fuse a multiply and an add does not walk away
         * from the reference.
         */
        private val PROFILE_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16) in;

            layout(std430, binding = 0) readonly buffer Margin { float marginKm[]; };
            layout(std430, binding = 1) readonly buffer Nearest { int nearest[]; };
            layout(std430, binding = 2) readonly buffer Bed { float bed[]; };
            layout(std430, binding = 3) readonly buffer Sheet { uint onTheSheet[]; };
            layout(std430, binding = 4) writeonly buffer Out { float thickness[]; };
            layout(std430, binding = 5) readonly buffer Dome { float domeMetres[]; };
            layout(std430, binding = 6) readonly buffer Divide { float divideKm[]; };
            layout(std430, binding = 7) readonly buffer Shape { float shape[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform float uMetresPerFieldUnit;
            uniform float uCellSpanKm;

            const int SHAPE_STEPS = ${IceSheet.SHAPE_STEPS};
            const int SPAN_SAMPLES = ${IceSheet.SPAN_SAMPLES};

            float shapeAt(float fromMargin) {
                if (fromMargin <= 0.0) return 0.0;
                if (fromMargin >= 1.0) return sqrt(fromMargin);
                precise float position = fromMargin * float(SHAPE_STEPS);
                int below = min(int(position), SHAPE_STEPS - 1);
                precise float share = position - float(below);
                precise float value = shape[below] + (shape[below + 1] - shape[below]) * share;
                return value;
            }

            void main() {
                int x = int(gl_GlobalInvocationID.x);
                int y = int(gl_GlobalInvocationID.y);
                if (x >= uWidth || y >= uHeight) return;
                int cell = y * uWidth + x;
                if (onTheSheet[cell] == 0u) { thickness[cell] = 0.0; return; }
                int from = nearest[cell];
                if (from < 0) { thickness[cell] = 0.0; return; }

                float far = marginKm[cell];
                float dome = domeMetres[from];
                float divide = divideKm[from];
                precise float profile = 0.0;
                if (far > 0.0 && dome > 0.0 && divide > 0.0) {
                    precise float near = max(far - uCellSpanKm, 0.0);
                    precise float span = far - near;
                    precise float sum = 0.0;
                    for (int point = 0; point < SPAN_SAMPLES; ++point) {
                        precise float distance = near + span * ((float(point) + 0.5) / float(SPAN_SAMPLES));
                        sum += shapeAt(distance / divide);
                    }
                    profile = dome * (sum / float(SPAN_SAMPLES));
                }
                precise float marginBed = max(bed[from] * uMetresPerFieldUnit, 0.0);
                precise float surface = marginBed + profile;
                precise float thicknessHere = max(surface - bed[cell] * uMetresPerFieldUnit, 0.0);
                thickness[cell] = thicknessHere;
            }
        """.trimIndent()

        /**
         * The flow: the neighbor of the eight that the ice *surface* falls to fastest per unit of
         * ground walked, and -1 where none of them is lower.
         *
         * `IceSheet.steepestDescent`, including its tie-break to the lower cell index, which is
         * not a detail: a tie here decides a bearing, and a bearing decides where a trough goes. Its
         * neighbors are the sphere's, a step past a pole landing on the same row half a turn round
         * as `GroundFrame.cellAt` lands it, and a step's length is the chord `GroundFrame.floatChordKm`
         * reads, from the same uploaded floats and summed in the same order. `precise` on every value
         * the choice is made from, the surface included: the qualifier reaches back only within one
         * function, so `surfaceAt` and `chordKm` hold their own. Its square root is the driver's,
         * which the specification allows a few units in the last place, so the two devices may break
         * a tie that close differently, which `GpuIceSheetTest` reads cell by cell.
         */
        private val FLOW_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16) in;

            layout(std430, binding = 2) readonly buffer Bed { float bed[]; };
            layout(std430, binding = 3) readonly buffer Sheet { uint onTheSheet[]; };
            layout(std430, binding = 4) readonly buffer Out { float thickness[]; };
            layout(std430, binding = 5) writeonly buffer Flow { int receiver[]; };
            layout(std430, binding = 6) readonly buffer Tables { float tables[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform float uMetresPerFieldUnit;
            uniform float uDiameterKm;

            float surfaceAt(int cell) {
                precise float surface = bed[cell] + thickness[cell] / uMetresPerFieldUnit;
                return surface;
            }

            float chordKm(int x, int y, int nx, int ny) {
                int rowGap = abs(y - ny);
                int columnGap = abs(x - nx) % uWidth;
                if (columnGap > uWidth - columnGap) columnGap = uWidth - columnGap;
                precise float haversine = tables[uHeight + rowGap] +
                    tables[y] * tables[ny] * tables[2 * uHeight + columnGap];
                precise float chord = uDiameterKm * sqrt(haversine);
                return chord;
            }

            void main() {
                int x = int(gl_GlobalInvocationID.x);
                int y = int(gl_GlobalInvocationID.y);
                if (x >= uWidth || y >= uHeight) return;
                int cell = y * uWidth + x;
                if (onTheSheet[cell] == 0u) { receiver[cell] = -1; return; }

                float here = surfaceAt(cell);
                int best = -1;
                float bestGradient = 0.0;
                for (int rowStep = -1; rowStep <= 1; ++rowStep) {
                    for (int columnStep = -1; columnStep <= 1; ++columnStep) {
                        if (rowStep == 0 && columnStep == 0) continue;
                        int ny = y + rowStep;
                        // A whole turn added first: GLSL leaves the remainder of a negative undefined.
                        int nx = x + columnStep + uWidth;
                        // Past a pole, down the meridian half a turn round.
                        if (ny < 0) { ny = -ny - 1; nx += uWidth / 2; }
                        else if (ny >= uHeight) { ny = 2 * uHeight - ny - 1; nx += uWidth / 2; }
                        if (ny < 0 || ny >= uHeight) continue;
                        nx = nx % uWidth;
                        int neighbour = ny * uWidth + nx;
                        precise float fall = here - surfaceAt(neighbour);
                        if (fall <= 0.0) continue;
                        precise float walked = chordKm(x, y, nx, ny);
                        precise float gradient = fall / walked;
                        if (gradient > bestGradient ||
                            (gradient == bestGradient && neighbour < best)) {
                            bestGradient = gradient;
                            best = neighbour;
                        }
                    }
                }
                receiver[cell] = best;
            }
        """.trimIndent()

        /**
         * The refill: the first thickness plus what the cuts took out of the bed under it, and
         * never less than nothing; zero where the first thickness was zero.
         *
         * `IceSheet.thicknessOverCutBed` in the same operations in the same order, every one
         * `precise`, so a driver free to fuse the multiply and the add does not walk away from it.
         */
        private val REFILL_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16) in;

            layout(std430, binding = 0) readonly buffer First { float first[]; };
            layout(std430, binding = 1) readonly buffer Before { float before[]; };
            layout(std430, binding = 2) readonly buffer After { float after[]; };
            layout(std430, binding = 3) writeonly buffer Out { float thickness[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform float uMetresPerFieldUnit;

            void main() {
                int x = int(gl_GlobalInvocationID.x);
                int y = int(gl_GlobalInvocationID.y);
                if (x >= uWidth || y >= uHeight) return;
                int cell = y * uWidth + x;
                float firstHere = first[cell];
                if (firstHere <= 0.0) { thickness[cell] = 0.0; return; }
                precise float taken = before[cell] - after[cell];
                precise float takenMetres = taken * uMetresPerFieldUnit;
                precise float refilled = max(firstHere + takenMetres, 0.0);
                thickness[cell] = refilled;
            }
        """.trimIndent()
    }
}
