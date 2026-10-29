package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CapGatherInputs
import com.cartogenesis.worldgen.pipeline.FlexureAssemblyInputs
import com.cartogenesis.worldgen.pipeline.IsostasyAccelerator
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.minutes

/**
 * The plate's per-cell passes leave the processor only when the reader has turned graphics
 * acceleration on.
 *
 * Every host hands the engine its plate device whatever the setting says, as it hands the others,
 * so the switch has to be read where the device would be called: by the erosion's rounds, whose
 * flexure answers what the rivers move, and by the glaciation, whose flexure answers the ice. A card
 * rounds in single precision, so a bend assembled on one while the switch is off is a different
 * world from the same seed on a machine without one. The device here counts its calls and answers
 * the assembly with no bend at all, so both halves are visible: whether it was asked, and whether
 * its answer reached the world.
 */
class IsostasyAcceleratorSwitchTest {

    @Test
    fun `the plate is bent on the device only when acceleration is on`() = runTest(timeout = WORLDS_TIMEOUT) {
        val device = CountingPlateDevice()
        val onTheProcessor = WorldGenerationEngine.generate(config, isostasyAccelerator = device)
        assertEquals(0, device.gathers + device.assemblies, "the processor's world asked the plate device ${device.gathers + device.assemblies} time(s)")

        val onTheDevice = WorldGenerationEngine.generate(acceleratedConfig, isostasyAccelerator = device)
        assertTrue(device.gathers >= 1 && device.assemblies >= 1, "with acceleration on the plate device was never asked")
        assertEquals(device.gathers, device.assemblies, "the device gathered the caps ${device.gathers} times but assembled ${device.assemblies}")
        // The device's flat answer reached the ground: the erosion's rounds and the ice's load were
        // bent by nothing, so the world is not the processor's.
        assertTrue(
            !onTheDevice.erosion.height.data.contentEquals(onTheProcessor.erosion.height.data),
            "the device's bend never reached the eroded ground"
        )
    }

    /**
     * Rule 12's half of the switch: the setting lives in the erosion section, which the engine
     * reuses on, so turning it off must bend the plate on the processor again rather than hand back
     * ground the device bent.
     */
    @Test
    fun `turning acceleration off bends the plate on the processor again`() = runTest(timeout = WORLDS_TIMEOUT) {
        val device = CountingPlateDevice()
        val onTheProcessor = WorldGenerationEngine.generate(config, isostasyAccelerator = device)
        val turnedOn = WorldGenerationEngine.generate(acceleratedConfig, previous = onTheProcessor, isostasyAccelerator = device)
        assertTrue(device.assemblies >= 1, "turning acceleration on reused the processor's ground instead of asking the device")
        val asked = device.assemblies
        val turnedOff = WorldGenerationEngine.generate(config, previous = turnedOn, isostasyAccelerator = device)
        assertEquals(asked, device.assemblies, "turning acceleration off still asked the device")
        assertContentEquals(
            onTheProcessor.erosion.height.data, turnedOff.erosion.height.data,
            "turning acceleration off kept the device's ground instead of the processor's"
        )
    }

    /** A device that counts its calls, gathers nothing onto the caps, and assembles no bend. */
    private class CountingPlateDevice : IsostasyAccelerator {
        override val name = "counting test device"
        var gathers = 0
        var assemblies = 0

        override suspend fun gatherCaps(inputs: CapGatherInputs): FloatArray {
            gathers++
            return FloatArray(2 * inputs.capSide * inputs.capSide)
        }

        override suspend fun assemble(inputs: FlexureAssemblyInputs): FloatArray {
            assemblies++
            return FloatArray(inputs.cellsAcross * inputs.cellsDown)
        }
    }

    private companion object {
        /** The ice switch's seed and grid: seed 7 grows a sheet at 128 rows, and its rounds erode. */
        val config = WorldGenConfig.forRows(7L, 128)
        val acceleratedConfig = config.copy(erosion = config.erosion.copy(acceleration = Acceleration.GPU))

        /** Three worlds of 128 rows, as `IceAcceleratorSwitchTest`'s. */
        val WORLDS_TIMEOUT = 10.minutes
    }
}
