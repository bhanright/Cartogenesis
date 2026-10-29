package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.CapGatherInputs
import com.cartogenesis.worldgen.pipeline.FlexureAssemblyInputs
import com.cartogenesis.worldgen.pipeline.IsostasyAccelerator
import org.lwjgl.opengl.GL43C

/**
 * The plate's per-cell work on the sphere on the graphics card: the load gathered onto the two
 * polar caps' grids, and the pieces' bends assembled onto the map.
 *
 * Rule 8's seam for `Isostasy.Flexure`'s pieces (`PlateOnTheSphere`). Two programs, each one
 * dispatch with no iteration: the gather, one invocation per cap node, both caps in one dispatch,
 * each node the ground-weighted tent mean of the map's cells round it, `PlateOnTheSphere.gatherCap`
 * line for line; and the assembly, one invocation per map cell, the row's bands by their weights and
 * the cap's cubic read by its weight, `PlateOnTheSphere.assemble` line for line. The transforms
 * between the two stay on the processor, as they always have.
 *
 * The processor holds doubles where these hold floats, so the two differ by a float's rounding of a
 * weight and of a sum over a node's cells, and by where a column at a tent's very edge is counted,
 * at a weight of nothing. `GpuIsostasyTest` measures it on `IsostasyParity`'s fixture.
 */
class GpuIsostasy private constructor(override val name: String) : IsostasyAccelerator {

    /** What probing this machine found: an accelerator, or the reason there is not one. */
    class Result(val accelerator: GpuIsostasy?, val unavailableBecause: String?)

    /** The compiled passes, or zero if they never compiled. Written once, on the probe. */
    private var gatherProgram = 0
    private var assembleProgram = 0

    override suspend fun gatherCaps(inputs: CapGatherInputs): FloatArray? {
        val columns = inputs.cellsAcross
        val rows = inputs.cellsDown
        val side = inputs.capSide
        if (columns <= 0 || rows <= 0 || side <= 0) return null
        if (inputs.load.size != columns * rows || inputs.areaWeightOfRow.size != rows ||
            inputs.longitudeOfColumn.size != 2 * columns
        ) return null

        return GlContext.run("Plate caps' load") {
            if (gatherProgram == 0) return@run null
            val buffers = IntArray(GATHER_BUFFERS)
            GL43C.glGenBuffers(buffers)
            try {
                upload(buffers[GATHER_LOAD_BINDING], GATHER_LOAD_BINDING, inputs.load)
                upload(buffers[GATHER_AREA_BINDING], GATHER_AREA_BINDING, inputs.areaWeightOfRow)
                upload(buffers[GATHER_LONGITUDE_BINDING], GATHER_LONGITUDE_BINDING, inputs.longitudeOfColumn)
                upload(buffers[GATHER_OUT_BINDING], GATHER_OUT_BINDING, FloatArray(2 * side * side))
                if (GL43C.glGetError() != GL43C.GL_NO_ERROR) return@run null

                GL43C.glUseProgram(gatherProgram)
                GL43C.glUniform1i(uniform(gatherProgram, "uWidth"), columns)
                GL43C.glUniform1i(uniform(gatherProgram, "uHeight"), rows)
                GL43C.glUniform1i(uniform(gatherProgram, "uSide"), side)
                GL43C.glUniform1f(uniform(gatherProgram, "uInput"), inputs.capInputSpacings)
                val groups = (side + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE
                GL43C.glDispatchCompute(groups, groups, HEMISPHERES)
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)

                val caps = FloatArray(2 * side * side)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[GATHER_OUT_BINDING])
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, caps)
                if (GL43C.glGetError() == GL43C.GL_NO_ERROR) caps else null
            } finally {
                // However the run ended, the buffers go back: the context outlives every
                // generation that uses it.
                GL43C.glDeleteBuffers(buffers)
            }
        }
    }

    override suspend fun assemble(inputs: FlexureAssemblyInputs): FloatArray? {
        val columns = inputs.cellsAcross
        val rows = inputs.cellsDown
        val side = inputs.capSide
        val slots = inputs.slotsPerRow
        if (columns <= 0 || rows <= 0 || side <= 0 || slots <= 0 || inputs.bandValues.isEmpty()) return null
        if (inputs.slotOffsets.size != rows * slots || inputs.slotWeights.size != rows * slots ||
            inputs.caps.size != 2 * side * side || inputs.rowTables.size != 2 * rows ||
            inputs.longitudeOfColumn.size != 2 * columns
        ) return null

        return GlContext.run("Plate's bend assembled") {
            if (assembleProgram == 0) return@run null
            val buffers = IntArray(ASSEMBLE_BUFFERS)
            GL43C.glGenBuffers(buffers)
            try {
                upload(buffers[BANDS_BINDING], BANDS_BINDING, inputs.bandValues)
                upload(buffers[SLOT_OFFSETS_BINDING], SLOT_OFFSETS_BINDING, inputs.slotOffsets)
                upload(buffers[SLOT_WEIGHTS_BINDING], SLOT_WEIGHTS_BINDING, inputs.slotWeights)
                upload(buffers[CAPS_BINDING], CAPS_BINDING, inputs.caps)
                upload(buffers[ROWS_BINDING], ROWS_BINDING, inputs.rowTables)
                upload(buffers[ASSEMBLE_LONGITUDE_BINDING], ASSEMBLE_LONGITUDE_BINDING, inputs.longitudeOfColumn)
                upload(buffers[ASSEMBLE_OUT_BINDING], ASSEMBLE_OUT_BINDING, FloatArray(columns * rows))
                if (GL43C.glGetError() != GL43C.GL_NO_ERROR) return@run null

                GL43C.glUseProgram(assembleProgram)
                GL43C.glUniform1i(uniform(assembleProgram, "uWidth"), columns)
                GL43C.glUniform1i(uniform(assembleProgram, "uHeight"), rows)
                GL43C.glUniform1i(uniform(assembleProgram, "uSide"), side)
                GL43C.glUniform1i(uniform(assembleProgram, "uSlots"), slots)
                GL43C.glDispatchCompute(
                    (columns + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE,
                    (rows + WORK_GROUP_SIDE - 1) / WORK_GROUP_SIDE, 1
                )
                GL43C.glMemoryBarrier(GL43C.GL_BUFFER_UPDATE_BARRIER_BIT)

                val bend = FloatArray(columns * rows)
                GL43C.glBindBuffer(GL43C.GL_SHADER_STORAGE_BUFFER, buffers[ASSEMBLE_OUT_BINDING])
                GL43C.glGetBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, bend)
                if (GL43C.glGetError() == GL43C.GL_NO_ERROR) bend else null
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
        /** The gather's storage binding points, matching `GATHER_SOURCE`'s `layout(binding = ...)` lines. */
        private const val GATHER_LOAD_BINDING = 0
        private const val GATHER_AREA_BINDING = 1
        private const val GATHER_LONGITUDE_BINDING = 2
        private const val GATHER_OUT_BINDING = 3
        private const val GATHER_BUFFERS = 4

        /** The assembly's, matching `ASSEMBLE_SOURCE`'s: seven of the eight a compute shader is promised. */
        private const val BANDS_BINDING = 0
        private const val SLOT_OFFSETS_BINDING = 1
        private const val SLOT_WEIGHTS_BINDING = 2
        private const val CAPS_BINDING = 3
        private const val ROWS_BINDING = 4
        private const val ASSEMBLE_LONGITUDE_BINDING = 5
        private const val ASSEMBLE_OUT_BINDING = 6
        private const val ASSEMBLE_BUFFERS = 7

        /** The side of a work group, in invocations; the same figure is in both `local_size`s. */
        private const val WORK_GROUP_SIDE = 16

        /** The gather's third dispatch axis: the north's cap and the south's. */
        private const val HEMISPHERES = 2

        /** How long a driver may take over one small compute shader before it is given up on. */
        private const val COMPILE_TIMEOUT_SECONDS = 30L

        /** Takes the shared offscreen context and compiles both passes, or says why it cannot. */
        fun createOrNull(): Result {
            val context = GlContext.ensure()
            val device = context.device
                ?: return Result(null, context.unavailableBecause ?: "unknown failure")

            val plate = GpuIsostasy(device)
            val compiled = GlContext.run(
                "Compiling the plate's passes",
                timeoutSeconds = COMPILE_TIMEOUT_SECONDS
            ) {
                plate.gatherProgram = GlContext.compileCompute(GATHER_SOURCE)
                plate.assembleProgram = GlContext.compileCompute(ASSEMBLE_SOURCE)
                plate.gatherProgram != 0 && plate.assembleProgram != 0
            }
            if (compiled != true) return Result(null, "the plate's shaders would not compile")
            return Result(plate, null)
        }

        /**
         * The gather: each cap node the mean of the map's load over the cells round it, weighed by
         * each cell's ground and by a tent one spacing wide either way.
         *
         * `PlateOnTheSphere.gatherCap` in the same operations in the same order, the rings and the
         * columns it walks widened by one either way so a rounding cannot drop a contributing cell.
         * GLSL's `%` is undefined on a negative operand, so a column is brought into range by four
         * turns first, and a first column is never less than one turn and two below zero.
         */
        private val GATHER_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16, local_size_z = 1) in;

            layout(std430, binding = 0) readonly buffer Load { float load[]; };
            layout(std430, binding = 1) readonly buffer Area { float area[]; };
            layout(std430, binding = 2) readonly buffer Longitude { float longitude[]; };
            layout(std430, binding = 3) writeonly buffer Caps { float caps[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform int uSide;
            uniform float uInput;

            const float PI = 3.14159265358979;

            void main() {
                int across = int(gl_GlobalInvocationID.x);
                int down = int(gl_GlobalInvocationID.y);
                int southern = int(gl_GlobalInvocationID.z);
                if (across >= uSide || down >= uSide) return;
                int center = uSide / 2;
                float nodeX = float(across - center);
                float nodeY = float(down - center);
                int at = southern * uSide * uSide + down * uSide + across;
                if (nodeX * nodeX + nodeY * nodeY > uInput * uInput) { caps[at] = 0.0; return; }

                float nearX = max(abs(nodeX) - 1.0, 0.0);
                float nearY = max(abs(nodeY) - 1.0, 0.0);
                float nearest = sqrt(nearX * nearX + nearY * nearY);
                float farX = abs(nodeX) + 1.0;
                float farY = abs(nodeY) + 1.0;
                float farthest = sqrt(farX * farX + farY * farY);
                int firstRing = max(int(ceil(nearest - 0.5)) - 1, 0);
                int lastRing = min(int(floor(farthest - 0.5)) + 1, uHeight / 2 - 1);

                int firstColumn = 0;
                int columnCount = uWidth;
                if (nearest > 0.0) {
                    float bearing = atan(nodeY, nodeX);
                    float least = 0.0;
                    float most = 0.0;
                    for (int corner = 0; corner < 4; ++corner) {
                        float cornerX = nodeX + ((corner & 1) == 0 ? -1.0 : 1.0);
                        float cornerY = nodeY + ((corner & 2) == 0 ? -1.0 : 1.0);
                        float turn = atan(cornerY, cornerX) - bearing;
                        if (turn > PI) turn -= 2.0 * PI;
                        if (turn < -PI) turn += 2.0 * PI;
                        least = min(least, turn);
                        most = max(most, turn);
                    }
                    float columnsPerRadian = float(uWidth) / (2.0 * PI);
                    firstColumn = int(floor((bearing + least) * columnsPerRadian - 0.5)) - 1;
                    int lastColumn = int(ceil((bearing + most) * columnsPerRadian - 0.5)) + 1;
                    columnCount = min(lastColumn - firstColumn + 1, uWidth);
                }

                float weighed = 0.0;
                float weights = 0.0;
                for (int ring = firstRing; ring <= lastRing; ++ring) {
                    int row = southern == 0 ? ring : uHeight - 1 - ring;
                    float radius = float(ring) + 0.5;
                    float ground = area[row];
                    int rowStart = row * uWidth;
                    for (int step = 0; step < columnCount; ++step) {
                        int column = (firstColumn + step + 4 * uWidth) % uWidth;
                        float apartX = abs(radius * longitude[2 * column] - nodeX);
                        if (apartX >= 1.0) continue;
                        float apartY = abs(radius * longitude[2 * column + 1] - nodeY);
                        if (apartY >= 1.0) continue;
                        float weight = ground * (1.0 - apartX) * (1.0 - apartY);
                        weighed += weight * load[rowStart + column];
                        weights += weight;
                    }
                }
                caps[at] = weights > 0.0 ? weighed / weights : 0.0;
            }
        """.trimIndent()

        /**
         * The assembly: each cell its row's bands by their weights, and the cap's bend read by a
         * Catmull-Rom cubic at the cell's place on the cap's grid, by the cap's weight.
         *
         * `PlateOnTheSphere.assemble` in the same operations in the same order.
         */
        private val ASSEMBLE_SOURCE = """
            #version 430
            layout(local_size_x = 16, local_size_y = 16) in;

            layout(std430, binding = 0) readonly buffer Bands { float bandValues[]; };
            layout(std430, binding = 1) readonly buffer SlotOffsets { int slotOffsets[]; };
            layout(std430, binding = 2) readonly buffer SlotWeights { float slotWeights[]; };
            layout(std430, binding = 3) readonly buffer Caps { float caps[]; };
            layout(std430, binding = 4) readonly buffer Rows { float rowTables[]; };
            layout(std430, binding = 5) readonly buffer Longitude { float longitude[]; };
            layout(std430, binding = 6) writeonly buffer Out { float bend[]; };

            uniform int uWidth;
            uniform int uHeight;
            uniform int uSide;
            uniform int uSlots;

            float catmullRom(float along, int step) {
                float squared = along * along;
                float cubed = squared * along;
                if (step == -1) return (-along + 2.0 * squared - cubed) / 2.0;
                if (step == 0) return (2.0 - 5.0 * squared + 3.0 * cubed) / 2.0;
                if (step == 1) return (along + 4.0 * squared - 3.0 * cubed) / 2.0;
                return (-squared + cubed) / 2.0;
            }

            void main() {
                int x = int(gl_GlobalInvocationID.x);
                int y = int(gl_GlobalInvocationID.y);
                if (x >= uWidth || y >= uHeight) return;
                float here = 0.0;
                for (int slot = y * uSlots; slot < (y + 1) * uSlots; ++slot) {
                    int offset = slotOffsets[slot];
                    if (offset < 0) break;
                    here += slotWeights[slot] * bandValues[offset + x];
                }
                float capWeight = rowTables[2 * y];
                if (capWeight > 0.0) {
                    int offset = y < uHeight / 2 ? 0 : uSide * uSide;
                    float radius = rowTables[2 * y + 1];
                    float positionX = radius * longitude[2 * x] + float(uSide / 2);
                    float positionY = radius * longitude[2 * x + 1] + float(uSide / 2);
                    int firstX = int(floor(positionX));
                    int firstY = int(floor(positionY));
                    float alongX = positionX - float(firstX);
                    float alongY = positionY - float(firstY);
                    float cap = 0.0;
                    for (int down = -1; down <= 2; ++down) {
                        int rowStart = offset + (firstY + down) * uSide + firstX;
                        float across = 0.0;
                        for (int step = -1; step <= 2; ++step) across += catmullRom(alongX, step) * caps[rowStart + step];
                        cap += catmullRom(alongY, down) * across;
                    }
                    here += capWeight * cap;
                }
                bend[y * uWidth + x] = here;
            }
        """.trimIndent()
    }
}
