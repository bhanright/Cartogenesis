package com.cartogenesis.desktop

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.cartogenesis.cartography.LoadOutcome
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.WorldLibrary
import com.cartogenesis.ui.CartogenesisApp
import com.cartogenesis.ui.CartogenesisTheme
import com.cartogenesis.ui.Platform
import com.cartogenesis.ui.WorldLinks
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.ErosionAccelerator
import com.cartogenesis.worldgen.pipeline.IceSheetAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.OceanAccelerator
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * That a world whose loop stopped unsettled says so in the window that made it, and says it again
 * when its save is opened in another.
 *
 * The generator reported such a loop to the process's output and nothing else, so a reader of the
 * application was never told, and a save forgot it. The world here is one a reader can ask for,
 * and the loop is the generator's own: nothing is stood in for but the devices, which are absent.
 *
 * Shown failing first with the interface as it was, which has no such button, and then with the save
 * leaving its notices out, where the first window passes and the second does not.
 */
class AccuracyNotesTest {

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a loop that stopped unsettled is said on the map, and again when the save is opened`() {
        val folder = Files.createTempDirectory("cartogenesis-notes").toFile()
        try {
            val store = DesktopWorldStore(folder, GzipCompressor, "a test")

            inAWindow(NotesPlatform(store, WorldLinks.linkTo(WorldLinks.PUBLIC_APP_ADDRESS, UNSETTLED, RenderOptions()))) {
                waitUntil(timeoutMillis = WAIT_MS) { worldIsUp() }
                waitForIdle()
                assertNotesAreShown("the window that made the world")

                onNodeWithText("File").performClick()
                waitForIdle()
                onNodeWithText("Save").performClick()
                waitUntil(timeoutMillis = WAIT_MS) { folder.list().orEmpty().any { it.endsWith(".cgw") } }
                waitForIdle()
            }

            val key = runBlocking { store.list() }.single().key
            val saved = assertIs<LoadOutcome.Loaded>(runBlocking { store.load(key) }).save.document
            println("ACCURACY NOTES kept in the save: ${saved.notices}")

            // A window of its own, which knows of the world only what the file says.
            inAWindow(NotesPlatform(store, openedAt = null)) {
                onNodeWithText("Library").performClick()
                waitUntil(timeoutMillis = WAIT_MS) { onAllNodesWithText(saved.title).fetchSemanticsNodes().isNotEmpty() }
                onNodeWithText(saved.title).performClick()
                waitUntil(timeoutMillis = WAIT_MS) { worldIsUp() }
                waitForIdle()
                assertNotesAreShown("the window that opened the save")
            }
            assertTrue(saved.notices.isNotEmpty(), "the save kept no notice")
        } finally {
            folder.deleteRecursively()
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a world whose loops settled has no such button`() {
        inAWindow(NotesPlatform(EmptyWorldLibrary, WorldLinks.linkTo(WorldLinks.PUBLIC_APP_ADDRESS, SETTLED, RenderOptions()))) {
            waitUntil(timeoutMillis = WAIT_MS) { worldIsUp() }
            waitForIdle()
            assertEquals(0, onAllNodesWithText("accuracy note", substring = true).fetchSemanticsNodes().size)
        }
    }

    /** The button is on the screen, and what it opens has the generator's own line in it. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.assertNotesAreShown(where: String) {
        val buttons = onAllNodes(hasText("accuracy note", substring = true) and isAButton)
        assertEquals(1, buttons.fetchSemanticsNodes().size, "$where does not say that a loop stopped unsettled")
        assertTrue(buttons[0].isDisplayed(), "$where has the button off the screen")
        buttons[0].performClick()
        waitForIdle()
        assertTrue(
            onAllNodesWithText("unsettled", substring = true).fetchSemanticsNodes().isNotEmpty(),
            "$where opens its notes without the generator's line"
        )
        onNodeWithText("Close").performClick()
        waitForIdle()
    }

    /** The world is on the map and nothing is being made: the cartouche names it and there is no Stop. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.worldIsUp(): Boolean =
        onAllNodesWithText("seed ", substring = true).fetchSemanticsNodes()
            .any { node -> node.config[SemanticsProperties.Text].any { CARTOUCHE_FACTS.containsMatchIn(it.text) } } &&
            onAllNodesWithText("Stop").fetchSemanticsNodes().isEmpty()

    @OptIn(ExperimentalTestApi::class)
    private fun inAWindow(platform: Platform, asserts: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { CartogenesisTheme(dark = false) { CartogenesisApp(platform) } }
            asserts()
        }

    private companion object {
        val isAButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        val CARTOUCHE_FACTS = Regex("""seed (-?\d+) · \d+ × \d+""")

        /** The default world of seed 42 at 64 rows, every loop of which settles. */
        val SETTLED = WorldGenConfig.forRows(seed = 42L, rows = 64)

        /**
         * The same with the ocean at the panel's least, a twentieth of the world: on that much land the
         * last pass still moves an ice dome's height by 11%, where under 2% is settled.
         */
        val UNSETTLED = SETTLED.copy(seaLevel = 0.05f)

        /** A small world, made and opened again, on a loaded machine. */
        const val WAIT_MS = 180_000L
    }
}

/** The desktop with [library] as its library, opened at [openedAt], and no graphics device. */
private class NotesPlatform(
    override val library: WorldLibrary,
    override val openedAt: String?,
    private val desktop: Platform = DesktopPlatform()
) : Platform by desktop {
    override val defaultResolution: Int = 64
    override val libraryLocation: String = "a test's folder"
    override val accelerator: ErosionAccelerator? = null
    override val oceanAccelerator: OceanAccelerator? = null
    override val iceAccelerator: IceSheetAccelerator? = null
    override val moistureAccelerator: MoistureAccelerator? = null
    override val crustAccelerator: CrustMapAccelerator? = null
}
