package com.cartogenesis.desktop

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.cartogenesis.cartography.WorldDocument
import com.cartogenesis.cartography.WorldLibrary
import com.cartogenesis.ui.CartogenesisApp
import com.cartogenesis.ui.CartogenesisTheme
import com.cartogenesis.ui.Platform
import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.model.WorldGenConfig
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * That Delete in the library asks first, by the world's name, and says what it did by that name.
 *
 * A row's Delete removed the file at the first press, beside the row that opens the world, and the
 * status line named the file rather than the world. Shown failing first with the row's Delete wired
 * straight to the library as it was: the file was gone before anything was asked.
 */
class LibraryDeleteTest {

    private val root: File = Files.createTempDirectory("cartogenesis-delete").toFile()
    private val folder = File(root, "Maps")
    private val store = DesktopWorldStore(folder, GzipCompressor, "a test")
    private val world = WorldGenerationEngine.generateBlocking(WorldGenConfig(seed = 4243L, width = 32, height = 32))

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `Delete asks by the world's name, Keep keeps it, and Delete in the question deletes it`() {
        val key = runBlocking { store.save(WorldDocument(id = "w1", title = "Kept", config = world.config, savedAt = 1L), world) }
        val file = File(folder, key)
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent { CartogenesisTheme(dark = false) { CartogenesisApp(LibraryPlatform(store)) } }
            onNode(button("Library")).performClick()
            waitUntil(timeoutMillis = WAIT_MS) { onAllNodesWithText("Kept").fetchSemanticsNodes().isNotEmpty() }

            onNode(button("Delete")).performClick()
            waitUntil(timeoutMillis = WAIT_MS) { asked() || !file.exists() }
            assertTrue(file.exists(), "one press of Delete removed the world without asking")
            assertTrue(asked(), "Delete asked nothing")

            onNode(button("Keep")).performClick()
            waitForIdle()
            assertFalse(asked(), "Keep left the question up")
            assertTrue(file.exists(), "Keep deleted the world")

            onNode(button("Delete")).performClick()
            waitUntil(timeoutMillis = WAIT_MS) { asked() }
            onNode(button("Delete") and hasAnyAncestor(isDialog())).performClick()
            waitUntil(timeoutMillis = WAIT_MS) { onAllNodesWithText("Deleted \"Kept\"").fetchSemanticsNodes().isNotEmpty() }
            assertFalse(file.exists(), "the library said the world was deleted and its file is still there")
        }
    }

    /** Whether the question is up, naming the world by its title. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.asked(): Boolean =
        onAllNodes(hasText("Delete \"Kept\"?") and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()

    private fun button(words: String) = hasText(words) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900

        /** Nothing here generates; this is room for a loaded machine to list and delete one file. */
        const val WAIT_MS = 60_000L
    }
}

/** The desktop with [library] in place of the reader's. Nothing here generates, so nothing reaches a device. */
private class LibraryPlatform(override val library: WorldLibrary, private val desktop: Platform = DesktopPlatform()) :
    Platform by desktop {
    override val defaultResolution: Int = 512
    override val libraryLocation: String = "a folder the test made."
}
