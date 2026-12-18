package com.cartogenesis.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cartogenesis.cartography.LibraryEntry
import com.cartogenesis.cartography.WorldLibrary

/**
 * Saving and reopening worlds.
 *
 * A save carries the world itself, not just the seed and settings it took to generate one, and
 * the format is shared between every front end - so a file written on one opens on the other.
 * [supportsFileTransfer] is what makes that literal rather than theoretical: where it is true,
 * this offers a download of the current world and an upload of one, which is the way a save
 * crosses between a browser tab whose library is in the browser's own storage (invisible outside
 * the page) and the desktop (library as ordinary files, which a user can already move by hand and
 * so does not need the button).
 *
 * [place] is where the library is when the host lets the reader choose — a folder on the disk, in
 * Chrome and Edge — and null where it does not, which leaves the pane exactly as it was. See
 * [LibraryPlaces] for what each place means.
 */
@Composable
fun LibraryPane(
    title: String,
    worlds: List<LibraryEntry>,
    location: String,
    supportsFileTransfer: Boolean,
    /** Whether there is a world on screen to save or download. */
    hasWorld: Boolean,
    onTitleChange: (String) -> Unit,
    onSave: () -> Unit,
    onDownload: () -> Unit,
    onUpload: () -> Unit,
    /** Opens the entry with this key. See [LibraryEntry.key]. */
    onOpen: (String) -> Unit,
    /**
     * The entry's Delete was pressed. Nothing is deleted on the press: the caller asks first, and
     * holds the question with the library that listed the entry. See [DeleteQuestion].
     */
    onDelete: (LibraryEntry) -> Unit,
    modifier: Modifier = Modifier,
    /** Where the library is, where the host offers a choice of folder; null where it offers none. */
    place: LibraryPlace? = null,
    /** False while a folder waits to be reconnected: nothing can be listed, saved or deleted. */
    libraryInUse: Boolean = true,
    /** How many worlds the browser's own storage holds, offered for copying while a folder is in use. */
    hostWorldCount: Int = 0,
    onChooseFolder: () -> Unit = {},
    onReconnect: () -> Unit = {},
    onUseHostStorage: () -> Unit = {},
    onCopyIntoFolder: () -> Unit = {},
    /** What the library is doing and last did, drawn first of all. See [LibraryActivity]. */
    activity: LibraryActivity? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // First, above the place and the buttons, so it is on screen however narrow the window
        // and wherever the list was scrolled to when Save was pressed.
        if (activity != null && (activity.underWay.isNotEmpty() || activity.last != null)) {
            item(key = ACTIVITY_ITEM) { WhatTheLibraryIsDoing(activity) }
        }

        if (place != null) {
            item {
                WhereTheWorldsAre(place, hostWorldCount, onChooseFolder, onReconnect, onUseHostStorage, onCopyIntoFolder)
            }
        }

        item {
            Text("This world", style = MaterialTheme.typography.titleMedium)

            // A 420 dp field and three buttons need something over 700 dp of row, and a Row that
            // is handed less does not wrap — it draws its children past the edge of the window and
            // they are simply gone. On a phone that took Save, Download and Upload off the screen
            // with no sign they were ever there. So the field takes the width it is given up to the
            // 420 dp it wanted, and where that leaves no room for the buttons they go underneath.
            val stacked = LocalWindowShape.current == WindowShape.COMPACT
            val name: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = fieldModifier
                )
            }
            val actions: @Composable () -> Unit = {
                Button(onClick = onSave, enabled = hasWorld && libraryInUse) { Text("Save") }
                if (supportsFileTransfer) {
                    TextButton(onClick = onDownload, enabled = hasWorld) { Text("Download") }
                    TextButton(onClick = onUpload) { Text("Upload a file") }
                }
            }

            if (stacked) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    name(Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    name(Modifier.width(420.dp))
                    actions()
                }
            }
            Text(
                "Saving under the same name updates it in place. Files live in $location",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
            )
            if (supportsFileTransfer) {
                Text(
                    "Download saves the current world as a .cgw file you can move to the desktop " +
                        "build, or keep as a backup outside this browser. Upload opens one back up.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        }

        item {
            Text(
                when {
                    !libraryInUse -> "Reconnect to the folder to see its worlds"
                    worlds.isEmpty() -> "Nothing saved yet"
                    else -> "Saved worlds"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Keyed by the file, not by the world's id: two copies of one world — the pair a sync
        // client leaves when two machines edit it — are two entries, and a list keyed by id would
        // have been handed the same key twice.
        items(worlds, key = { it.key }) { entry ->
            val world = entry.document
            Card(Modifier.fillMaxWidth().clickable { onOpen(entry.key) }) {
                Row(
                    Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        if (world == null) {
                            // A file that will not open is listed, with the reason, rather than left
                            // out: the reader can see it is there, and delete it.
                            Text(entry.key, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Will not open: ${entry.refusal?.message.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            return@Column
                        }
                        Text(world.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "seed ${world.config.seed} · ${Knobs.sizeOf(world.config)} rows · " +
                                "${formatTimestamp(world.savedAt)} · ${entry.key}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val edits = buildList {
                            if (world.overrides.nations.isNotEmpty()) {
                                add("${world.overrides.nations.size} realms edited")
                            }
                            if (world.overrides.landmarks.isNotEmpty()) {
                                add("${world.overrides.landmarks.size} landmarks edited")
                            }
                            if (world.labels.isNotEmpty()) add("${world.labels.size} labels")
                        }
                        if (edits.isNotEmpty()) {
                            Text(
                                edits.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    TextButton(onClick = { onDelete(entry) }) { Text("Delete") }
                }
            }
        }
    }
}

/**
 * What a library entry is called where the reader sees it: its world's title, or the file's name
 * for a file whose header could not be read, which is how its row names it too.
 */
internal fun LibraryEntry.shownName(): String = document?.title ?: key

/**
 * A row's Delete, waiting for its answer: the [entry] asked about and the [library] that listed it.
 *
 * A delete is permanent and nothing in the library can bring a world back, so the row's Delete asks
 * first, naming the world; it used to delete at once, one click beside the row that opens. The
 * library is held with the entry because a key names a file in one library and nothing in any
 * other: the yes goes to the library the row was listed from, whichever is in use by then.
 */
internal class DeleteQuestion(val entry: LibraryEntry, val library: WorldLibrary)

/**
 * The question a row's Delete asks: whether to delete this world, by its name, for good.
 *
 * The file's name is given beside the title, because two rows can carry the same title (a sync
 * client's conflict copy keeps its world's), and the file is the one thing that tells them apart.
 */
@Composable
internal fun ConfirmDeleteDialog(entry: LibraryEntry, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val name = entry.shownName()
    val file = if (entry.document == null) "" else " (${entry.key})"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"$name\"?") },
        text = { Text("\"$name\"$file is removed from the library for good. This cannot be undone.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep") } }
    )
}

/**
 * Every operation under way, each with a spinner and, for a save, the bytes written so far; then
 * how the last one ended, in the scheme's error colour when it failed, with its reason whole.
 */
@Composable
private fun WhatTheLibraryIsDoing(activity: LibraryActivity) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (work in activity.underWay) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                val count = work.bytesWritten?.let { ", ${LibraryActivity.megabytes(it)} written" }.orEmpty()
                Text("${work.doing}…$count", style = MaterialTheme.typography.bodyMedium)
            }
        }
        activity.last?.let { outcome ->
            Text(
                outcome.line,
                style = MaterialTheme.typography.bodyMedium,
                color = if (outcome.failed) MaterialTheme.colorScheme.error else LocalContentColor.current
            )
        }
    }
}

/** The list key of the activity lines, which no row can take: a row's key is a file name, and has no slash. */
private const val ACTIVITY_ITEM = "/activity"

/**
 * Which library is in use and how to change it: by the folder's name, or as this browser's storage.
 *
 * Every place names itself and offers its way out. A folder waiting to be reconnected offers the
 * reconnection first, since nothing else in the pane works until then; a folder that cannot be
 * used says why, and that this browser's storage is standing in, so no world is saved in one place
 * while the reader believes it went to the other.
 */
@Composable
private fun WhereTheWorldsAre(
    place: LibraryPlace,
    hostWorldCount: Int,
    onChooseFolder: () -> Unit,
    onReconnect: () -> Unit,
    onUseHostStorage: () -> Unit,
    onCopyIntoFolder: () -> Unit
) {
    Text("Where the worlds are", style = MaterialTheme.typography.titleMedium)
    val (sentence, detail) = when (place) {
        is LibraryPlace.HostStorage ->
            "Worlds are kept in this browser's storage." to
                "In Chrome and Edge the library can live in a folder on this device instead, " +
                "including one OneDrive, Dropbox or Google Drive keeps in step, and the desktop " +
                "application opens the same files. Nothing is uploaded anywhere."
        is LibraryPlace.InFolder ->
            "Worlds are kept in the folder \"${place.folder.name}\" on this device." to
                "Each world is a .cgw file named for it, the same files the desktop application " +
                "keeps, so a folder a sync client keeps in step serves both."
        is LibraryPlace.ReconnectNeeded ->
            "The library is the folder \"${place.folder.name}\"." to
                "This browser asks again on each visit before a page may use a folder. Reconnect " +
                "to see and save the worlds in it; nothing is saved anywhere until then."
        is LibraryPlace.FolderUnavailable ->
            "The folder \"${place.folder.name}\" cannot be used: ${place.reason}." to
                "Worlds are being kept in this browser's storage until it can. Try the folder " +
                "again, or choose another."
    }
    Text(sentence, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    Text(
        detail,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (place) {
            is LibraryPlace.HostStorage -> {
                place.folder?.let { left ->
                    OutlinedButton(onClick = onReconnect) { Text("Use \"${left.name}\" again", maxLines = 1) }
                }
                OutlinedButton(onClick = onChooseFolder) { Text("Choose a folder…", maxLines = 1) }
            }
            is LibraryPlace.InFolder -> {
                OutlinedButton(onClick = onChooseFolder) { Text("Choose another folder…", maxLines = 1) }
                OutlinedButton(onClick = onUseHostStorage) { Text("Use this browser's storage", maxLines = 1) }
                if (hostWorldCount > 0) {
                    val worlds = if (hostWorldCount == 1) "1 world" else "$hostWorldCount worlds"
                    OutlinedButton(onClick = onCopyIntoFolder) {
                        Text("Copy $worlds from this browser's storage here", maxLines = 1)
                    }
                }
            }
            is LibraryPlace.ReconnectNeeded -> {
                Button(onClick = onReconnect) { Text("Reconnect to \"${place.folder.name}\"", maxLines = 1) }
                OutlinedButton(onClick = onUseHostStorage) { Text("Use this browser's storage", maxLines = 1) }
            }
            is LibraryPlace.FolderUnavailable -> {
                OutlinedButton(onClick = onReconnect) { Text("Try \"${place.folder.name}\" again", maxLines = 1) }
                OutlinedButton(onClick = onChooseFolder) { Text("Choose a folder…", maxLines = 1) }
            }
        }
    }
}
