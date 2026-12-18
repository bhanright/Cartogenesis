package com.cartogenesis.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.cartogenesis.cartography.NationOverride
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.WorldOverrides
import com.cartogenesis.cartography.resolve
import com.cartogenesis.ui.AtlasPane
import com.cartogenesis.ui.CartogenesisTheme
import com.cartogenesis.ui.ThemeChoice
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.pipeline.Biome
import com.cartogenesis.worldgen.pipeline.Nation
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
 *
 * The last case is about the list beside the page, and is here because the same hand-made realms
 * serve it: the chosen realm's row, read off the pixels.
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
    private fun DesktopComposeUiTest.showTheAtlas(realms: Realms, chrome: ThemeChoice = ThemeChoice.LIGHT) {
        setContent {
            CartogenesisTheme(dark = false, choice = chrome) {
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

    /**
     * The chosen realm's row is a block of the chip's stain, and its second line is read on that
     * stain: measured off the drawn pixels, in a chrome whose stain is dark and whose muted ink is
     * dark too. Allied's olive drab under its faded navy was 1.21:1.
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the chosen realm's second line is legible on its own row`() {
        val realms = Realms()
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            showTheAtlas(realms, chrome = ThemeChoice.ALLIED)
            val line = onNodeWithText("Kingdom · 48k", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val pixels = onRoot().captureToImage().toPixelMap()
            var lightest = 0.0
            var darkest = 1.0
            for (y in line.top.toInt() until line.bottom.toInt()) {
                for (x in line.left.toInt() until line.right.toInt()) {
                    val luminance = relativeLuminance(pixels[x, y])
                    if (luminance > lightest) lightest = luminance
                    if (luminance < darkest) darkest = luminance
                }
            }
            val ratio = (lightest + 0.05) / (darkest + 0.05)
            println("REALM the chosen row's second line reads ${(ratio * 100).toInt() / 100.0}:1 in Allied")
            assertTrue(ratio >= LEGIBLE, "the chosen realm's second line is $ratio:1 on its row, short of $LEGIBLE:1")
        }
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 900

        /** WCAG AA for body text, the bar `ChromeContrastTest` holds the schemes to. */
        const val LEGIBLE = 4.5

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

/** sRGB relative luminance, WCAG 2.1's definition. */
private fun relativeLuminance(colour: Color): Double {
    fun channel(value: Float): Double {
        val v = value.toDouble()
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(colour.red) + 0.7152 * channel(colour.green) + 0.0722 * channel(colour.blue)
}
