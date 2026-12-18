package com.cartogenesis.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.cartogenesis.cartography.WorldOverrides
import com.cartogenesis.worldgen.model.LabelKind
import com.cartogenesis.worldgen.model.MapLabel

/**
 * What the reader has written on the world on screen: the labels placed on its map, and the realms
 * and landmarks renamed or recolored in its atlas.
 *
 * They belong to one document ([OpenDocument]). A save opened brings its own, and a generation that
 * makes another document drops them ([OpenDocument.afterGenerating]): they were carried onto the
 * next seed's world, and the next Save filed one world's names on another.
 *
 * A label removed can be put back, the last removed first, for as long as the document is the same
 * one: removing a label is one click on the map, and the reader's own words should not be one stray
 * click from gone.
 */
internal class WorldEdits {

    var labels: List<MapLabel> by mutableStateOf(emptyList())
        private set

    var overrides: WorldOverrides by mutableStateOf(WorldOverrides())

    /** The next label's id: one past the largest the document holds, so no two labels share one. */
    private var nextLabelId = 1L

    /** The labels removed, the last at the end, each with the place it had in [labels]. */
    private var removed: List<Removal> by mutableStateOf(emptyList())

    /** The label Undo would put back, or null when there is none. */
    val lastRemoved: MapLabel? get() = removed.lastOrNull()?.label

    /** The edits a document opened with, and nothing to put back. */
    fun opened(labels: List<MapLabel>, overrides: WorldOverrides) {
        this.labels = labels
        this.overrides = overrides
        nextLabelId = (labels.maxOfOrNull { it.id } ?: 0L) + 1
        removed = emptyList()
    }

    /** No edits at all: the state of a world nobody has written on. */
    fun clear() = opened(emptyList(), WorldOverrides())

    fun place(text: String, x: Float, y: Float, kind: LabelKind) {
        labels = labels + MapLabel(nextLabelId, text, x, y, kind)
        nextLabelId += 1
    }

    fun remove(label: MapLabel) {
        val index = labels.indexOfFirst { it.id == label.id }
        if (index < 0) return
        removed = removed + Removal(index, labels[index])
        labels = labels.filterIndexed { at, _ -> at != index }
    }

    /**
     * Puts the last label removed back where it was in the list, which is the order the map draws
     * labels in and the save keeps them in.
     */
    fun undoRemoval() {
        val last = removed.lastOrNull() ?: return
        removed = removed.dropLast(1)
        labels = labels.toMutableList().apply { add(last.index.coerceAtMost(size), last.label) }
    }

    private class Removal(val index: Int, val label: MapLabel)
}

/** What a tap on the map does to its labels. See [LabelTaps]. */
internal sealed interface LabelTap {
    /** Takes [label] off the map. */
    data class Remove(val label: MapLabel) : LabelTap

    /** Asks for a name, and puts a label where the tap landed. */
    data object Place : LabelTap

    /** Nothing: the map is being looked at, not written on. */
    data object Ignored : LabelTap
}

internal object LabelTaps {

    /**
     * What a tap at [tap], in the pane's pixels, does to [labels], whose pins [pinOf] places in the
     * same pixels.
     *
     * Only in label mode, the one mode that says on the map that a click there writes on it. A
     * click within [LABEL_HIT_RADIUS_PIXELS] of a pin removed its label in every mode, and with no
     * notice up a reader panning or looking had no way to know a label had been there.
     */
    fun of(labelMode: Boolean, labels: List<MapLabel>, tap: Offset, pinOf: (MapLabel) -> Offset): LabelTap {
        if (!labelMode) return LabelTap.Ignored
        val struck = labels.firstOrNull { (pinOf(it) - tap).getDistance() < LABEL_HIT_RADIUS_PIXELS }
        return if (struck != null) LabelTap.Remove(struck) else LabelTap.Place
    }
}

/**
 * How near a tap has to land, in screen pixels, to count as a tap on a label.
 *
 * The pin itself is a few pixels across, which nobody can hit; this is roughly a fingertip, and it
 * is in screen pixels rather than map pixels so that removing a label is no harder when the map is
 * zoomed out.
 */
internal const val LABEL_HIT_RADIUS_PIXELS = 24f
