package com.cartogenesis.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.cartogenesis.cartography.NationOverride
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.WorldOverrides
import com.cartogenesis.cartography.resolve
import com.cartogenesis.ui.AtlasPane
import com.cartogenesis.ui.CartogenesisTheme
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.Nation
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * That a realm's page can be typed into: a list takes a comma as it is typed, a field can be
 * emptied to type something else, and what was typed reaches the realm.
 *
 * The page printed every field from the realm on each keystroke. A list was parsed into its items
 * and printed back from them, so the comma that ends one item was gone before the next could be
 * typed; and an emptied population is no figure of the reader's, which the realm answers with the
 * generated one, so the field refilled itself the moment its last digit went. Both are about what a
 * field shows while it is being typed in and not about what it writes, so they are asked of a real
 * composition: the atlas pane itself, over two realms made by hand, with the edits kept and applied
 * the way the application keeps and applies them. No world is generated.
 */
class RealmEditorTest {

    /** The edits, held the way the application holds them, and the pane drawn over them. */
    private class Realms {
        var overrides by mutableStateOf(WorldOverrides())
        var chosen by mutableStateOf<Int?>(INLAND.id)

        fun exportsOf(realm: Nation): List<String> = realm.resolve(overrides.forNation(realm.id)).exports
        fun populationOf(realm: Nation): Long = realm.resolve(overrides.forNation(realm.id)).population
    }

    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.showTheAtlas(realms: Realms) {
        setContent {
            CartogenesisTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    AtlasPane(
                        nations = listOf(INLAND, COASTAL).map { it.resolve(realms.overrides.forNation(it.id)) },
                        landmarks = emptyList(),
                        selected = realms.chosen,
                        onSelect = { realms.chosen = it },
                        onEditNation = { id, edit ->
                            realms.overrides = realms.overrides.withNation(id, edit(realms.overrides.forNation(id)))
                        },
                        onResetNation = { id ->
                            realms.overrides = realms.overrides.withNation(id, NationOverride())
                        },
                        onEditLandmark = { _, _ -> },
                        config = WorldGenConfig(),
                        onConfig = {},
                        options = RenderOptions(),
                        onOptions = {},
                        busy = false,
                        labelMode = false,
                        onToggleLabels = {}
                    )
                }
            }
        }
        waitForIdle()
    }

    /** What the field labeled [label] holds, as the reader sees it. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.shownIn(label: String): String =
        onNodeWithText(label).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text
            ?: error("\"$label\" is not a field")

    /** Puts the cursor in the field labeled [label] and replaces what is in it, as a reader does. */
    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.type(label: String, text: String) {
        onNodeWithText(label).performClick()
        onNodeWithText(label).performTextReplacement(text)
        waitForIdle()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a list keeps the comma being typed, and the realm has the items at every keystroke`() {
        val realms = Realms()
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            showTheAtlas(realms)
            assertEquals("grain, wool", shownIn("Exports"))

            // The comma that ends an item, before the next item exists.
            type("Exports", "iron,")
            assertEquals("iron,", shownIn("Exports"), "the comma was taken away as it was typed")
            assertEquals(listOf("iron"), realms.exportsOf(INLAND))

            type("Exports", "iron, salt, ")
            assertEquals("iron, salt, ", shownIn("Exports"))
            assertEquals(
                listOf("iron", "salt"),
                realms.exportsOf(INLAND),
                "the realm does not hold what is in the field while the cursor is still there"
            )

            // The cursor goes elsewhere, and the field shows the list as the realm read it.
            onNodeWithText("Imports").performClick()
            waitForIdle()
            assertEquals("iron, salt", shownIn("Exports"))
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the population can be emptied and typed again, and empty is the generated figure`() {
        val realms = Realms()
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            showTheAtlas(realms)
            assertEquals(INLAND.population.toString(), shownIn("Population"))

            type("Population", "")
            assertEquals("", shownIn("Population"), "the emptied field filled itself in again")

            type("Population", "12 thousand")
            assertEquals("12", shownIn("Population"), "the field holds something other than digits")
            assertEquals(12L, realms.populationOf(INLAND))

            // Left empty, the realm has no figure of the reader's and shows its own.
            type("Population", "")
            onNodeWithText("Capital").performClick()
            waitForIdle()
            assertEquals(INLAND.population, realms.populationOf(INLAND))
            assertEquals(INLAND.population.toString(), shownIn("Population"))
        }
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 900

        val INLAND = realm(id = 1, name = "Ostmark", exports = listOf("grain", "wool"), population = 48_000L)
        val COASTAL = realm(id = 2, name = "Harrowmere", exports = listOf("fish", "salt"), population = 2_300_000L)

        fun realm(id: Int, name: String, exports: List<String>, population: Long) = Nation(
            id = id,
            name = name,
            capitalName = "$name Hold",
            originCell = id,
            capitalCell = id,
            cultureSeed = id.toLong(),
            cellCount = 100,
            population = population,
            biomeShare = listOf(Biome.GRASSLAND to 0.6f, Biome.TEMPERATE_FOREST to 0.4f),
            coastalCells = id - 1,
            riverCells = 3,
            neighbours = setOf(3 - id),
            heartlandBiome = Biome.GRASSLAND,
            government = "Kingdom",
            exports = exports,
            imports = listOf("iron"),
            lore = "A realm made by hand for a test."
        )
    }
}
