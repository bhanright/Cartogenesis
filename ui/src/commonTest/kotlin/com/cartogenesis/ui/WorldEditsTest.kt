package com.cartogenesis.ui

import androidx.compose.ui.geometry.Offset
import com.cartogenesis.cartography.NationOverride
import com.cartogenesis.cartography.WorldOverrides
import com.cartogenesis.worldgen.model.LabelKind
import com.cartogenesis.worldgen.model.MapLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The reader's own words on a world: which world they stay with, and how a label removed comes
 * back. See [WorldEdits] and [LabelTaps].
 *
 * Shown failing first on the application's own behavior: a generation at another seed kept the
 * last world's labels and realm names; a tap beside a label outside label mode removed it; and
 * nothing could put a removed label back.
 */
class WorldEditsTest {

    @Test
    fun `a world at another seed starts with no edits, and the same world keeps its own`() {
        val edits = WorldEdits()
        edits.opened(listOf(HARBOR), WorldOverrides().withNation(1, NationOverride(name = "Avel")))
        val document = OpenDocument(DocumentIdentity("doc", "doc.cgw", seed = 7L))

        // A settings change at the same seed is the same world, labels and all.
        document.afterGenerating(7L, { "next" }, edits)
        assertEquals(listOf(HARBOR), edits.labels)

        document.afterGenerating(8L, { "next" }, edits)
        assertEquals(emptyList(), edits.labels, "the last world's labels were carried onto another seed")
        assertEquals(WorldOverrides(), edits.overrides, "the last world's realm names were carried onto another seed")
    }

    @Test
    fun `a label removed comes back where it was`() {
        val edits = WorldEdits()
        edits.place("Harbor", 0.1f, 0.1f, LabelKind.SETTLEMENT)
        edits.place("Sound", 0.2f, 0.2f, LabelKind.WATER)
        edits.place("Spine", 0.3f, 0.3f, LabelKind.MOUNTAIN)
        val placed = edits.labels

        edits.remove(placed[1])
        edits.remove(placed[0])
        assertEquals(listOf(placed[2]), edits.labels)
        assertEquals(placed[0], edits.lastRemoved)

        edits.undoRemoval()
        edits.undoRemoval()
        assertEquals(placed, edits.labels, "Undo did not put the labels back as they were")
        assertNull(edits.lastRemoved)

        // Another document's labels are not this one's to put back.
        edits.remove(placed[2])
        edits.opened(emptyList(), WorldOverrides())
        assertNull(edits.lastRemoved)
    }

    @Test
    fun `a tap on a label removes it only in label mode`() {
        val pin = Offset(100f, 100f)
        val beside = Offset(100f + LABEL_HIT_RADIUS_PIXELS / 2, 100f)
        val clear = Offset(100f + LABEL_HIT_RADIUS_PIXELS * 2, 100f)

        assertEquals(LabelTap.Ignored, LabelTaps.of(false, listOf(HARBOR), beside) { pin }, "a tap while looking removed a label")
        assertEquals(LabelTap.Remove(HARBOR), LabelTaps.of(true, listOf(HARBOR), beside) { pin })
        assertEquals(LabelTap.Place, LabelTaps.of(true, listOf(HARBOR), clear) { pin })
    }

    private companion object {
        val HARBOR = MapLabel(3L, "Harbor", 0.5f, 0.5f, LabelKind.SETTLEMENT)
    }
}
