package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.ClimateStage
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.CrustMapInputs
import com.cartogenesis.worldgen.pipeline.CrustMapOutputs
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureDevice
import com.cartogenesis.worldgen.pipeline.MoistureDeviceRun
import com.cartogenesis.worldgen.pipeline.RiverStage
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/**
 * That a Stop pressed while the tectonic history, the climate's moisture march or the rivers run is
 * heard inside them.
 *
 * Those three are blocking arithmetic with no suspension point, so a generation stopped while one of
 * them ran went on to the end of it: the next stage boundary was the first place that asked. A
 * climate run at 1,024 rows is a whole march, and the run a settings change cancelled computed it
 * beside the run that replaced it, both working sets held at once. Each case stops a generation at
 * a point inside one of them, where only the stage's own check can hear it, and reads off something
 * the stage does only if it carries on:
 *
 *  - the history: the crust is read onto the map after the history's last step, so the case hands
 *    the engine a device for that reading which records being asked;
 *  - the march, in each of the three places a generation runs it: every climate run that finishes
 *    reports to [ClimateStage.runListener], and the case stops the generation from inside the
 *    march, as it offers its device the run, before the first lap;
 *  - the rivers, whose passes have nothing outside to record: the stage itself, handed a check that
 *    is already stopped.
 *
 * At 64 rows: what is asked is whether the check is there, not how fast it answers, and a small
 * world keeps the class to seconds.
 */
class StopWithinStagesTest {

    private val base = WorldGenConfig.forRows(SEED, ROWS)

    /** Asking for the card is what makes the engine offer the crust and the march to this class's devices. */
    private val onTheCard = base.copy(erosion = base.erosion.copy(acceleration = Acceleration.GPU))

    @Test
    fun `a stop during the tectonic history ends it before the crust is read`() {
        val asked = AtomicBoolean(false)
        val crust = object : CrustMapAccelerator {
            override val name = "a device that records being asked"
            override suspend fun read(inputs: CrustMapInputs): CrustMapOutputs? {
                asked.set(true)
                return null
            }
        }
        val ended = generate(onTheCard, crust = crust) { stage, generation ->
            if (stage == GenerationStage.TECTONICS) generation.cancel()
        }
        assertTrue(ended is CancellationException, "the stopped generation ended with $ended rather than stopping")
        assertFalse(
            asked.get(),
            "the tectonic history ran to its last step after the generation was stopped: the crust was read onto the map"
        )
    }

    @Test
    fun `a stop during the erosion's own climate ends its march`() =
        assertNoClimateRunFinishesAfterAStopIn(GenerationStage.EROSION)

    @Test
    fun `a stop during the ice's provisional climate ends its march`() =
        assertNoClimateRunFinishesAfterAStopIn(GenerationStage.SEA_LEVEL)

    @Test
    fun `a stop during the climate ends its march`() =
        assertNoClimateRunFinishesAfterAStopIn(GenerationStage.CLIMATE)

    @Test
    fun `the river passes ask between them`() {
        val world = WorldGenerationEngine.generateBlocking(base)
        assertFailsWith<CancellationException>("the river stage ran its passes through a stopped generation") {
            RiverStage.generate(base, world.sea, world.climate) { throw CancellationException("stopped") }
        }
    }

    /**
     * Stops a generation from inside the first climate march run while [stage] is the stage under
     * way, and asserts that no climate run finished after that.
     */
    private fun assertNoClimateRunFinishesAfterAStopIn(stage: GenerationStage) {
        val device = StopsAsTheMarchOpens(stage)
        val finishedAfterTheStop = AtomicInteger()
        ClimateStage.runListener = { if (device.stopped) finishedAfterTheStop.incrementAndGet() }
        val ended = try {
            generate(onTheCard, moisture = device) { reported, generation ->
                device.generation = generation
                device.stage = reported
            }
        } finally {
            ClimateStage.runListener = null
        }
        assertTrue(device.stopped, "no climate march was offered its device while ${stage.shortLabel} ran, so nothing was stopped")
        assertTrue(ended is CancellationException, "the stopped generation ended with $ended rather than stopping")
        assertEquals(
            0,
            finishedAfterTheStop.get(),
            "a climate run in ${stage.shortLabel} marched to its end after the generation was stopped"
        )
    }

    /**
     * Generates [config] on the processor's default pool, telling [onStage] each stage as it is
     * reported together with the generation's own job, and returns how it ended: the world, or what
     * it threw.
     */
    private fun generate(
        config: WorldGenConfig,
        crust: CrustMapAccelerator? = null,
        moisture: MoistureAccelerator? = null,
        onStage: (GenerationStage, Job) -> Unit
    ): Any? = runBlocking {
        val generation = async(Dispatchers.Default) {
            WorldGenerationEngine.generate(config, crustAccelerator = crust, moistureAccelerator = moisture) { stage, _, _ ->
                onStage(stage, currentCoroutineContext().job)
            }
        }
        runCatching { generation.await() }.fold(onSuccess = { it }, onFailure = { it })
    }

    /**
     * A device that takes no run: offered the first while [stopIn] is under way, it stops the
     * generation, so the march goes on on the processor with nothing but its own check to hear it.
     */
    private class StopsAsTheMarchOpens(private val stopIn: GenerationStage) : MoistureAccelerator {
        override val name = "a device that stops the generation"

        @Volatile var stage: GenerationStage? = null
        @Volatile var generation: Job? = null
        @Volatile var stopped = false

        override fun open(run: MoistureDeviceRun): MoistureDevice? {
            if (!stopped && stage == stopIn) {
                stopped = true
                generation?.cancel()
            }
            return null
        }
    }

    private companion object {
        const val SEED = 7L
        const val ROWS = 64
    }
}
