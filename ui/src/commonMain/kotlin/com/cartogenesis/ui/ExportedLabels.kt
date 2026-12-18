package com.cartogenesis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.cartogenesis.worldgen.model.MapLabel

/**
 * Whether a picture export draws the labels the reader has placed on the map.
 *
 * On unless the reader turns it off, so that an export is the map the pane shows; off for a reader
 * who wants the bare sheet to letter in another program. It is a choice about the picture and
 * nothing else: a data export's sidecar lists the labels either way, because there they are the
 * world's annotations and cover nothing.
 *
 * One choice for the run of the program, and so an object, not state the interface's root holds and
 * hands down: it belongs to no world and no document. The application starts it from the settings
 * file's `exportLabels` and writes each change of the switch back there, so it starts where the
 * reader left it.
 */
object ExportedLabels {

    /** True while a picture export draws the labels. Snapshot state, so the switch follows it. */
    var drawn: Boolean by mutableStateOf(true)

    /** The labels a picture export is handed: [placed], or none of them while the switch is off. */
    fun forPicture(placed: List<MapLabel>): List<MapLabel> = if (drawn) placed else emptyList()
}

/** What the switch is called, on the row and to a screen reader. */
private const val EXPORTED_LABELS_SWITCH = "Labels on pictures"

/**
 * The switch for [ExportedLabels], a row of the export's choices: the words on the left and the
 * switch on the right, as the panel's other switches are laid out. [onChange] keeps the new position
 * for the next launch.
 */
@Composable
internal fun ExportedLabelsSwitch(onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(EXPORTED_LABELS_SWITCH, style = MaterialTheme.typography.titleSmall)
        Switch(
            checked = ExportedLabels.drawn,
            onCheckedChange = {
                ExportedLabels.drawn = it
                onChange(it)
            },
            modifier = Modifier.semantics { contentDescription = EXPORTED_LABELS_SWITCH }
        )
    }
}
