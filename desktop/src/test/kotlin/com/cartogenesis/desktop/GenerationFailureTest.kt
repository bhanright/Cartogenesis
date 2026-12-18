package com.cartogenesis.desktop

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.cartogenesis.ui.AppSettings
import com.cartogenesis.ui.CartogenesisApp
import com.cartogenesis.ui.CartogenesisTheme
import com.cartogenesis.ui.Platform
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.ErosionAccelerator
import com.cartogenesis.worldgen.pipeline.IceSheetAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.OceanAccelerator
import com.cartogenesis.worldgen.pipeline.ThermalLimits
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * That a generation which fails partway says where and why, and leaves the window and the world on
 * screen as they were.
 *
 * The generation ran in an effect with no catch, and on the desktop an exception out of an effect
 * goes to the window's handler, which shows an error dialog and closes the window: the world on
 * screen, and any edit to it not yet saved, went with it. The failure is made here the way a real
 * one most likely comes, from a graphics device that stops answering partway through the erosion.
 *
 * Shown failing first with the generation's effect as it was: the device's exception came out of
 * the composition and ended the test.
 */
class GenerationFailureTest {

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a stage that fails says so, and the last world stays on screen`() {
        val lost = AtomicBoolean(false)
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CartogenesisTheme(dark = false) {
                    CartogenesisApp(FailingDevicePlatform(lost), settings = AppSettings(graphicsAccelerationAtLaunch = true))
                }
            }
            onNode(button("Generate")).performClick()
            waitUntil(timeoutMillis = WAIT_MS) { seedOnTheMap() != null && onAllNodes(button("Generate")).fetchSemanticsNodes().isNotEmpty() }
            val first = assertNotNull(seedOnTheMap())

            lost.set(true)
            onNode(button("Random world")).performClick()
            waitUntil(timeoutMillis = WAIT_MS) {
                onAllNodesWithText(FAILED_AT_EROSION, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            assertTrue(
                onAllNodesWithText("$FAILED_AT_EROSION $LOST.").fetchSemanticsNodes().isNotEmpty(),
                "the status line did not say the device's own reason"
            )
            assertEquals(first, seedOnTheMap(), "the failed generation took the world on screen with it")
            val generate = onNode(button("Generate")).fetchSemanticsNode()
            assertTrue(SemanticsProperties.Disabled !in generate.config, "the controls stayed held after the failure")
        }
    }

    private fun button(words: String) = hasText(words) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    /** The seed on the cartouche, as `SeedFieldTest` reads it: the one record of the world on screen. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.seedOnTheMap(): Long? {
        var found: Long? = null
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.forEach { text ->
                CARTOUCHE_FACTS.find(text.text)?.let { found = it.groupValues[1].toLong() }
            }
            node.children.forEach(::walk)
        }
        walk(onRoot().fetchSemanticsNode())
        return found
    }

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900
        val CARTOUCHE_FACTS = Regex("""seed (-?\d+) · \d+ × \d+""")

        const val FAILED_AT_EROSION = "Generation failed at erosion:"
        const val LOST = DEVICE_LOST

        /** Two 128 worlds, on whatever machine is running the tests. */
        const val WAIT_MS = 180_000L
    }
}

/** What the failing device says when it fails. */
private const val DEVICE_LOST = "the device stopped answering"

/**
 * The desktop at 128 with an erosion device that takes the work until [lost] is set and then
 * throws, as a device that stops answering does; every other device is absent, so nothing here
 * reaches a real one.
 */
private class FailingDevicePlatform(private val lost: AtomicBoolean, private val desktop: Platform = DesktopPlatform()) :
    Platform by desktop {
    override val defaultResolution: Int = 128
    override val accelerator: ErosionAccelerator = object : ErosionAccelerator {
        override val name: String = "a device the test controls"

        override suspend fun erode(
            width: Int,
            height: Int,
            heights: FloatArray,
            limits: ThermalLimits,
            passes: Int,
            rate: Float
        ): FloatArray? = if (lost.get()) throw IllegalStateException(DEVICE_LOST) else null
    }
    override val accelerationUnavailableBecause: String? = null
    override val oceanAccelerator: OceanAccelerator? = null
    override val iceAccelerator: IceSheetAccelerator? = null
    override val moistureAccelerator: MoistureAccelerator? = null
    override val crustAccelerator: CrustMapAccelerator? = null
}
