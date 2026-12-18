package com.cartogenesis.desktop

import com.cartogenesis.worldgen.pipeline.ThermalLimits
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.lwjgl.opengl.GL43C

/**
 * The erosion on the card declines a batch the card reports an error in, so the processor sweeps
 * it, rather than handing back whatever its buffers hold as eroded terrain: a failed allocation
 * writes nothing, and the readback of nothing is a grid of zeros.
 *
 * The error is one left pending on the shared context before the batch, the one fault a test can
 * raise on demand; `glGetError` reads it as it reads a failed allocation's. A grid of a few cells,
 * so this costs a compile and two dispatches and runs on every merge, where `GpuErosionTest`'s
 * worlds do not.
 */
class GpuErosionDeclineTest {

    private companion object {
        /** The made-up grid's side, in cells: one work group's. */
        const val SIDE = 16

        /** The ramp's rise a cell, past every limit below so the sweep has material to move. */
        const val RISE_PER_CELL = 0.01f

        /** The steepest drop a cell may hold along a row or a column; a diagonal's is longer. */
        const val LIMIT = 0.002f

        /** A batch's share of the excess moved a sweep, as the stage hands in. */
        const val RATE = 0.5f

        /** A target `glBindBuffer` does not know, which raises `GL_INVALID_ENUM`. */
        const val NOT_A_BUFFER_TARGET = 0x1234
    }

    @Test
    fun `a batch with an error on the card is declined, and the next one runs`() {
        val found = GpuErosion.createOrNull()
        val gpu = found.accelerator ?: skipWithoutDevice(found.unavailableBecause)
        val heights = FloatArray(SIDE * SIDE) { cell -> (cell % SIDE + cell / SIDE) * RISE_PER_CELL }
        val limits = ThermalLimits(LIMIT, LIMIT, LIMIT * sqrt(2f))
        try {
            GlContext.run("Leaving an error on the context") {
                GL43C.glBindBuffer(NOT_A_BUFFER_TARGET, 0)
            }
            assertNull(
                runBlocking { gpu.erode(SIDE, SIDE, heights, limits, passes = 1, rate = RATE) },
                "a batch with an error on the card came back as a finished sweep"
            )
            assertNotNull(
                runBlocking { gpu.erode(SIDE, SIDE, heights, limits, passes = 1, rate = RATE) },
                "the batch after the error had been read was declined too"
            )
        } finally {
            GlContext.run("Clearing the context's errors") {
                while (GL43C.glGetError() != GL43C.GL_NO_ERROR) Unit
            }
        }
    }
}
