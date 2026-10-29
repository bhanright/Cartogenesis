package com.cartogenesis.desktop

import com.cartogenesis.worldgen.math.GroundFrame
import com.cartogenesis.worldgen.math.JumpFloodDistance
import com.cartogenesis.worldgen.pipeline.DistanceAccelerator
import com.cartogenesis.worldgen.pipeline.IceSheet
import org.lwjgl.opengl.GL43C

/**
 * The jump flood on the ground on the graphics card: [JumpFloodDistance.run] with a [GroundFrame],
 * one dispatch per pass, the passes back to back with nothing read back between them.
 *
 * Each pass reads every cell's winner from one buffer and writes it to the other, so a pass is one
 * dispatch and the next sees all of it after a barrier; the two swap after each. The frame's
 * tables (each row's latitude cosine and `sin^2` of half each row and column gap) go up once, in
 * one read-only storage buffer rather than a uniform block: a uniform block is promised only
 * 16 KB, and the tables of a 2,048-row grid are 24 KB. The schedule is the processor's own
 * ([JumpFloodDistance.passSchedule]), the step past a pole lands half a turn round as the frame's
 * does, and a tie goes to the lower cell index as on the processor.
 *
 * The card compares haversines in float where the processor compares them in double, so two
 * candidates within a float's rounding of each other may be picked the other way; the winners come
 * back and the processor turns them into kilometers ([JumpFloodDistance.fromNearestSources]), so
 * the gap is only ever between two candidates the card could not tell apart. `GpuDistanceTest`
 * holds it to [com.cartogenesis.worldgen.pipeline.DistanceParity].
 *
 * The ice's weighted flood is the same kernel with the surface as the key: each margin's datum
 * plus its body's Vialov profile over the arc, read off the shape table `GpuIceSheet` reads, in
 * the same operations as [IceSheet.profileMetres].
 */
class GpuDistance private constructor(override val name: String) : DistanceAccelerator {

    /** What probing this machine found: an accelerator, or the reason there is not one. */
    class Result(val accelerator: GpuDistance?, val unavailableBecause: String?)

    /** The compiled pass, or zero if it never compiled. Written once, on the probe. */
    private var passProgram = 0

    override suspend fun nearestSources(frame: GroundFrame, isSource: BooleanArray): IntArray? =
        flood(frame, isSource, weighted = null)

    override suspend fun lowestSurfaceSources(
        frame: GroundFrame,
        isSource: BooleanArray,
        datumMetres: FloatArray,
        domeMetres: FloatArray,
        divideKm: FloatArray,
        cellSpanKm: Float
    ): IntArray? {
        val cellCount = frame.cellCount
        if (datumMetres.size != cellCount || domeMetres.size != cellCount || divideKm.size != cellCount) return null
        // One buffer for the three, interleaved: the pass already holds five bindings and a compute
        // shader is promised eight.
        val margins = FloatArray(3 * cellCount)
        for (cell in 0 until cellCount) {
            margins[3 * cell] = datumMetres[cell]
            margins[3 * cell + 1] = domeMetres[cell]
            margins[3 * cell + 2] = divideKm[cell]
        }
        return flood(frame, isSource, Weighting(margins, cellSpanKm))
    }

    /** The weighted flood's inputs: each cell's datum, dome and divide, three to a cell, and the profile's span. */
    private class Weighting(val margins: FloatArray, val cellSpanKm: Float)

    private fun flood(frame: GroundFrame, isSource: BooleanArray, weighted: Weighting?): IntArray? {
        val cellsAcross = frame.cellsAcross
        val cellsDown = frame.cellsDown
        val cellCount = frame.cellCount
        if (isSource.size != cellCount) return null
        val nearest = IntArray(cellCount) { if (isSource[it]) it else -1 }
        if (nearest.none { it >= 0 }) return nearest
        val tables = FloatArray(2 * cellsDown + frame.halfTurnColumns + 1)
        for (row in 0 until cellsDown) {
            tables[row] = frame.cosLatitude[row].toFloat()
            tables[cellsDown + row] = frame.sinSquaredHalfRowGap[row].toFloat()
        }
        for (gap in 0..frame.halfTurnColumns) tables[2 * cellsDown + gap] = frame.sinSquaredHalfColumnGap[gap].toFloat()
        val schedule = JumpFloodDistance.passSchedule(cellsAcross, cellsDown, weighted = weighted != null)

        return GlContext.run("Jump flood on the ground") {
            if (passProgram == 0) return@run null
            val buffers = IntArray(BUFFER_COUNT)
            GL43C.glGenBuffers(buffers)
            try {
                upload(buffers[FIRST_WINNERS], nearest)
                upload(buffers[SECOND_WINNERS], IntArray(cellCount))
                upload(buffers[TABLES_BUFFER], tables)
                upload(buffers[MARGINS_BUFFER], weighted?.margins ?: FloatArray(1))
                upload(buffers[SHAPE_BUFFER], if (weighted != null) IceSheet.VIALOV_SHAPE else FloatArray(1))
                GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, TABLES_BINDING, buffers[TABLES_BUFFER])
                GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, MARGINS_BINDING, buffers[MARGINS_BUFFER])
                GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, SHAPE_BINDING, buffers[SHAPE_BUFFER])
                if (GL43C.glGetError() != GL43C.GL_NO_ERROR) return@run null

                GL43C.glUseProgram(passProgram)
                GL43C.glUniform1i(uniform("uWidth"), cellsAcross)
                GL43C.glUniform1i(uniform("uHeight"), cellsDown)
                GL43C.glUniform1i(uniform("uWeighted"), if (weighted != null) 1 else 0)
                GL43C.glUniform1f(uniform("uRadiusKm"), frame.radiusKm.toFloat())
                GL43C.glUniform1f(uniform("uCellSpanKm"), weighted?.cellSpanKm ?: 0f)
                val groupsAcross = (cellsAcross + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE
                val groupsDown = (cellsDown + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE
                var reading = buffers[FIRST_WINNERS]
                var writing = buffers[SECOND_WINNERS]
                for (step in schedule) {
                    GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, READ_BINDING, reading)
                    GL43C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, WRITE_BINDING, writing)
                    GL43C.glUniform1i(uniform("uStep"), step)
                    GL43C.glDispatchCompute(groupsAcross, groupsDown, 1)
                    // The next pass reads every winner this one wrote, across work groups.
                    GL43C.glMemoryBarrier(GL43C.GL_SHADER_STORAGE_BARRIER_BIT)
                    val previous = reading
                    reading = writing
                    writing = previous
                }
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)
                val winners = IntArray(cellCount)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, reading)
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, winners)
                if (GL43C.glGetError() == GL43C.GL_NO_ERROR) winners else null
            } finally {
                // However the run ended, the buffers go back: the context outlives every flood.
                GL43C.glDeleteBuffers(buffers)
            }
        }
    }

    private fun upload(buffer: Int, data: FloatArray) {
        GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffer)
        GL43C.glBufferData(GL43C.GL_SHADER_STORAGE_BUFFER, data, GL43C.GL_DYNAMIC_COPY)
    }

    private fun upload(buffer: Int, data: IntArray) {
        GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffer)
        GL43C.glBufferData(GL43C.GL_SHADER_STORAGE_BUFFER, data, GL43C.GL_DYNAMIC_COPY)
    }

    private fun uniform(name: String) = GL43C.glGetUniformLocation(passProgram, name)

    companion object {
        /** Where each buffer sits among the five. */
        private const val FIRST_WINNERS = 0
        private const val SECOND_WINNERS = 1
        private const val TABLES_BUFFER = 2
        private const val MARGINS_BUFFER = 3
        private const val SHAPE_BUFFER = 4
        private const val BUFFER_COUNT = 5

        /** Storage binding points, matching the `layout(binding = ...)` lines in [PASS_SOURCE]. */
        private const val READ_BINDING = 0
        private const val WRITE_BINDING = 1
        private const val TABLES_BINDING = 2
        private const val MARGINS_BINDING = 3
        private const val SHAPE_BINDING = 4

        /** The side of a work group, in invocations; the same figure is in the `local_size`. */
        private const val WORK_GROUP_SIDE = 16

        /** How long a driver may take over one small compute shader before it is given up on. */
        private const val COMPILE_TIMEOUT_SECONDS = 30L

        /** Takes the shared offscreen context and compiles the pass, or says why it cannot. */
        fun createOrNull(): Result {
            val context = GlContext.ensure()
            val device = context.device
                ?: return Result(null, context.unavailableBecause ?: "unknown failure")
            val distance = GpuDistance(device)
            val compiled = GlContext.run("Compiling the jump flood on the ground", timeoutSeconds = COMPILE_TIMEOUT_SECONDS) {
                distance.passProgram = GlContext.compileCompute(PASS_SOURCE)
                distance.passProgram != 0
            }
            if (compiled != true) return Result(null, "the jump flood shader would not compile")
            return Result(distance, null)
        }

        /**
         * One pass: every cell keeps the best of its own winner and those of the eight cells
         * `uStep` away on the sphere, the columns wrapping and a step past a pole landing half a
         * turn round on the reflected row, as `JumpFloodDistance`'s ground pass does. The key is the
         * haversine from the tables, or for the weighted flood the margin's surface: its datum plus
         * its body's Vialov profile averaged over the cell's span, `IceSheet.profileMetres` in the
         * same operations, every value `precise` so a driver free to fuse a multiply and an add does
         * not walk away from the reference. GLSL's `%` is undefined on a negative operand, so a
         * column, never more than a step and half a turn out of range, is lifted by two turns first.
         */
        private val PASS_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16) in;

            layout(std430, binding = 0) readonly buffer Winners { int winners[]; };
            layout(std430, binding = 1) writeonly buffer Next { int next[]; };
            layout(std430, binding = 2) readonly buffer Tables { float tables[]; };
            layout(std430, binding = 3) readonly buffer Margins { float margins[]; };
            layout(std430, binding = 4) readonly buffer Shape { float shape[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform int uStep;
            uniform int uWeighted;
            uniform float uRadiusKm;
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

            float profileMetres(float km, float dome, float divide) {
                if (km <= 0.0 || dome <= 0.0 || divide <= 0.0) return 0.0;
                precise float near = max(km - uCellSpanKm, 0.0);
                precise float span = km - near;
                precise float sum = 0.0;
                for (int point = 0; point < SPAN_SAMPLES; ++point) {
                    precise float distance = near + span * ((float(point) + 0.5) / float(SPAN_SAMPLES));
                    sum += shapeAt(distance / divide);
                }
                precise float profile = dome * (sum / float(SPAN_SAMPLES));
                return profile;
            }

            float keyOf(int column, int row, int source) {
                int sourceRow = source / uWidth;
                int sourceColumn = source - sourceRow * uWidth;
                int rowGap = abs(row - sourceRow);
                int columnGap = abs(column - sourceColumn);
                if (columnGap > uWidth - columnGap) columnGap = uWidth - columnGap;
                precise float haversine = tables[uHeight + rowGap] +
                    tables[row] * tables[sourceRow] * tables[2 * uHeight + columnGap];
                if (uWeighted == 0) return haversine;
                precise float km = 2.0 * asin(sqrt(clamp(haversine, 0.0, 1.0))) * uRadiusKm;
                precise float surface = margins[3 * source] + profileMetres(km, margins[3 * source + 1], margins[3 * source + 2]);
                return surface;
            }

            void main() {
                int x = int(gl_GlobalInvocationID.x);
                int y = int(gl_GlobalInvocationID.y);
                if (x >= uWidth || y >= uHeight) return;
                int cell = y * uWidth + x;
                int best = winners[cell];
                float bestKey = best < 0 ? 3.0e38 : keyOf(x, y, best);
                for (int rowStep = -1; rowStep <= 1; ++rowStep) {
                    int ny = y + rowStep * uStep;
                    int turn = 0;
                    if (ny < 0) { ny = -ny - 1; turn = uWidth / 2; }
                    else if (ny >= uHeight) { ny = 2 * uHeight - ny - 1; turn = uWidth / 2; }
                    if (ny < 0 || ny >= uHeight) continue;
                    for (int columnStep = -1; columnStep <= 1; ++columnStep) {
                        if (columnStep == 0 && rowStep == 0) continue;
                        int nx = x + columnStep * uStep + turn;
                        nx = (nx + 2 * uWidth) % uWidth;
                        int candidate = winners[ny * uWidth + nx];
                        if (candidate < 0 || candidate == best) continue;
                        float key = keyOf(x, y, candidate);
                        if (key < bestKey || (key == bestKey && candidate < best)) {
                            bestKey = key;
                            best = candidate;
                        }
                    }
                }
                next[cell] = best;
            }
        """.trimIndent()
    }
}
