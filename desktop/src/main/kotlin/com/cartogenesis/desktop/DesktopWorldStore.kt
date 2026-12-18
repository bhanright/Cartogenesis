package com.cartogenesis.desktop

import com.cartogenesis.cartography.ByteWorldLibrary
import com.cartogenesis.cartography.Compressor
import com.cartogenesis.cartography.LibraryKeys
import com.cartogenesis.cartography.OpeningLimit
import com.cartogenesis.cartography.SaveProblem
import com.cartogenesis.cartography.SaveSink
import com.cartogenesis.cartography.SaveSource
import com.cartogenesis.cartography.WorldFormatException
import com.cartogenesis.ui.WorldCeilings
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Saved worlds in a folder: under the user's home directory unless the reader chose another.
 *
 * Format comes from `:cartography`, so a world saved in a browser opens here and vice versa. A
 * file carries the world itself, which at 1024 is tens of megabytes gzipped — the price of a save
 * that does not depend on this machine generating the same world as the one that wrote it.
 *
 * The folder may be one a sync client keeps in step with other machines, which is how a reader
 * keeps their worlds in the cloud, and everything here is written to behave in one:
 *
 * - A save is written to a temporary file beside its target and renamed over it only once it is
 *   whole, so neither a reader nor a sync client ever sees half of one. The temporary file's name
 *   does not end in `.cgw`, so the listing never shows it.
 * - A new save's name is chosen once its bytes are written and taken only if it is still free, so
 *   a file another writer put there while the save was being written is never replaced: see
 *   [creating].
 * - A temporary file whose save was killed before it could remove it is removed by a later
 *   listing, once it is old enough that no save can still be writing it: see
 *   [ABANDONED_AFTER_MILLIS]. The store's own saves in flight are never among them, whatever age
 *   the folder gives their files.
 * - A folder that has gone away is not an empty library: listing it throws, with the folder and
 *   what is wrong with it in the message.
 * - Every file ending in `.cgw` is listed under its own name, whatever world it holds, so the
 *   copies a sync client makes when two machines edit one world open, and save, as themselves.
 * - A file that is still arriving, or an online-only placeholder its client cannot fetch, is read
 *   as far as it goes and refused with that reason — see [SaveProblem.INCOMPLETE] and
 *   [SaveProblem.UNREADABLE] — never opened as something else.
 *
 * Every key is resolved inside the folder and checked to have stayed there, so no name, from the
 * listing or from a file's own header, reaches anywhere else. All file work runs on
 * [Dispatchers.IO], and a save's reading and writing run there too, a chunk at a time.
 *
 * A save whose grid is larger than [openingLimit] allows is listed as refused and refused again if
 * opened, from its header, before any array is allocated for it. The limit is this runtime's own
 * unless one is handed in ([WorldCeilings.desktopOpeningLimit]), never none: a folder is where a
 * file from another machine, or from nowhere, arrives.
 *
 * [now] is this machine's clock in milliseconds, which a temporary file's age is reckoned from; a
 * test hands in another to stand for a folder whose file times disagree with it.
 */
class DesktopWorldStore(
    directory: File = File(System.getProperty("user.home"), ".cartogenesis/worlds"),
    compressor: Compressor = GzipCompressor,
    writtenBy: String = desktopSignature(),
    override val openingLimit: OpeningLimit = WorldCeilings.desktopOpeningLimit(Runtime.getRuntime().maxMemory()),
    private val now: () -> Long = System::currentTimeMillis
) : ByteWorldLibrary(compressor, writtenBy) {

    private val directory: File = directory.absoluteFile

    /**
     * The names of the temporary files this store is writing or has yet to place. The sweep of
     * abandoned ones leaves them, because age alone does not tell them apart: a file's time is the
     * folder's, and on a share whose clock runs hours behind this machine's a file written a
     * moment ago reads as hours old. A new save lists the folder to find its name once its
     * temporary file is written, and that listing swept the file it was about to place.
     */
    private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

    init {
        this.directory.mkdirs()
    }

    val location: String get() = directory.path

    /**
     * Throws [IOException] when the folder cannot be listed. `File.list` answers null for a folder
     * that is missing, unreadable or on a drive that is not connected, and read as an empty list
     * that was a library with nothing in it and no word of why, until a save into it failed.
     */
    override suspend fun names(): List<String> = withContext(Dispatchers.IO) {
        val held = directory.list() ?: throw IOException(whyNotListed())
        removeAbandonedTemporaries(held)
        held.filter { it.endsWith(LibraryKeys.EXTENSION) }
    }

    private fun whyNotListed(): String = when {
        !directory.exists() ->
            "the folder ${directory.path} is not there; it may have been moved or deleted, or be on a drive that is not connected"
        !directory.isDirectory -> "${directory.path} is not a folder"
        else -> "the folder ${directory.path} cannot be read"
    }

    /**
     * Deletes, among the names [held] in the folder, the temporary files of saves that never
     * finished: files named as [temporaryBeside] names a save's, last written more than
     * [ABANDONED_AFTER_MILLIS] ago. A file whose age cannot be read is left, and so is one of this
     * store's own [inFlight]. Another process saving into a folder whose times run more than that
     * far behind this machine's clock is not known here, and its temporary file is not spared.
     */
    private fun removeAbandonedTemporaries(held: Array<String>) {
        val abandonedBefore = now() - ABANDONED_AFTER_MILLIS
        held.filter { SAVE_TEMPORARY.matches(it) && it !in inFlight }
            .map { File(directory, it) }
            .filter { it.isFile && it.lastModified() in 1L until abandonedBefore }
            .forEach { it.delete() }
    }

    override suspend fun <T> reading(name: String, block: suspend (SaveSource) -> T): T? =
        withContext(Dispatchers.IO) {
            val file = fileFor(name)
            if (!file.exists()) return@withContext null
            val input = try {
                BufferedInputStream(FileInputStream(file), BUFFER_BYTES)
            } catch (refused: IOException) {
                throw unreadable(refused)
            }
            input.use { block(StreamSource(it)) }
        }

    /**
     * The front of a file, which is where the header is.
     *
     * Without this, listing a library of 1024 worlds would read every array in every one of them
     * to put a title and a date on screen.
     */
    override suspend fun readPrefix(name: String, limitBytes: Int): ByteArray? = withContext(Dispatchers.IO) {
        val file = fileFor(name)
        if (!file.exists()) return@withContext null
        try {
            RandomAccessFile(file, "r").use { handle ->
                val wanted = minOf(limitBytes.toLong(), handle.length()).toInt()
                val bytes = ByteArray(wanted)
                var filled = 0
                while (filled < wanted) {
                    val count = handle.read(bytes, filled, wanted - filled)
                    if (count < 0) break
                    filled += count
                }
                if (filled == wanted) bytes else bytes.copyOf(filled)
            }
        } catch (refused: IOException) {
            throw unreadable(refused)
        }
    }

    override suspend fun replacing(name: String, contents: suspend (SaveSink) -> Unit) = withContext(Dispatchers.IO) {
        val target = fileFor(name)
        val temporary = temporaryBeside(target)
        inFlight += temporary.name
        try {
            writeWhole(temporary, contents)
            replaceAtomically(temporary, target)
        } finally {
            temporary.delete()
            inFlight -= temporary.name
        }
    }

    /**
     * Writes a new save and returns the name it took: [wanted], or the next free name after it.
     *
     * The name is chosen once the bytes are on the disk, and the file is put there by
     * [placeWithoutReplacing], which takes a name only if nothing holds it. Chosen before the
     * write and renamed over, as the shared library does it, the save replaced whatever had taken
     * its name in the seconds it was being written: the file a sync client brought down, or the
     * save of another window. A name found taken is not asked for again, listed or not, so a
     * folder that reads `W1.cgw` and `w1.cgw` as one name ends the search too.
     */
    override suspend fun creating(wanted: String, contents: suspend (SaveSink) -> Unit): String =
        withContext(Dispatchers.IO) {
            val temporary = temporaryBeside(fileFor(wanted))
            inFlight += temporary.name
            try {
                writeWhole(temporary, contents)
                val foundTaken = mutableSetOf<String>()
                var name = freeName(wanted, foundTaken)
                while (!placeWithoutReplacing(temporary, fileFor(name))) {
                    foundTaken += name
                    name = freeName(wanted, foundTaken)
                }
                name
            } finally {
                temporary.delete()
                inFlight -= temporary.name
            }
        }

    private suspend fun writeWhole(temporary: File, contents: suspend (SaveSink) -> Unit) {
        FileOutputStream(temporary).use { output ->
            val buffered = output.buffered(BUFFER_BYTES)
            contents(StreamSink(buffered))
            buffered.flush()
            // On the disk before the rename makes it the save, so a crash after the rename
            // cannot leave a whole-looking file with nothing in it.
            output.channel.force(true)
        }
    }

    override suspend fun remove(name: String) {
        withContext(Dispatchers.IO) { deleteOrSayWhy(fileFor(name)) }
    }

    /**
     * The file [name] names, which must be inside the folder once every link and `..` in the path
     * has been followed: a key is checked for separators before it gets here, and this is the
     * check that does not depend on having thought of every way a name can leave a folder.
     */
    private fun fileFor(name: String): File {
        require(LibraryKeys.isValid(name)) { "'$name' is not a library key" }
        val file = File(directory, name)
        require(file.canonicalFile.parentFile == directory.canonicalFile) { "'$name' is not inside the library" }
        return file
    }

    private class StreamSource(private val input: InputStream) : SaveSource {
        override suspend fun read(into: ByteArray, offset: Int, length: Int): Int =
            try {
                input.read(into, offset, length)
            } catch (refused: IOException) {
                throw unreadable(refused)
            }
    }

    private class StreamSink(private val output: OutputStream) : SaveSink {
        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) = output.write(bytes, offset, length)
    }

    private companion object {
        /** 64 KB between the codec's chunks and the disk. */
        const val BUFFER_BYTES = 1 shl 16

        fun unreadable(cause: IOException) =
            WorldFormatException(SaveProblem.UNREADABLE, cause.message ?: cause::class.simpleName.orEmpty())
    }
}

/**
 * A fresh temporary file beside [target], named so no listing takes it for a save: it starts with
 * a tilde and ends in `.tmp`, which is also the shape sync clients leave alone as scratch.
 */
internal fun temporaryBeside(target: File): File =
    File(target.parentFile, "~${target.name}.${UUID.randomUUID()}$TEMPORARY_SUFFIX")

private const val TEMPORARY_SUFFIX = ".tmp"

/**
 * The names [temporaryBeside] gives the temporary file of a save, and no others: the tilde, a
 * library key, a random UUID as `UUID.toString` writes one, and the suffix. Held this tightly
 * because a name that matches is deleted once it is old, and a reader's own `~notes.tmp` in the
 * folder is not the library's to delete.
 */
private val SAVE_TEMPORARY = Regex(
    "~.+" + Regex.escape(LibraryKeys.EXTENSION) + "\\.[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}" +
        Regex.escape(TEMPORARY_SUFFIX)
)

/**
 * How long a save's temporary file must have gone unwritten before a listing removes it: an hour.
 *
 * A save under way writes its temporary file from start to finish, so the file's last-written time
 * is moments old for as long as its save is alive, in this window or in another on the same
 * folder, and only a save that was killed leaves one that stops moving. An hour is a judgment,
 * not a measurement: far longer than any pause inside a live save, and short enough that what a
 * crash left is gone by the next day's first listing. Erring long costs a stale file one more
 * listing; erring short would delete the file a live save is about to rename.
 */
private const val ABANDONED_AFTER_MILLIS = 60L * 60L * 1000L

/**
 * Renames [temporary] over [target] in one step: there is never a moment when [target] is half
 * written, missing, or anything but the old file or the new one.
 *
 * Tried a few times, because a sync client that has just seen [target] change may hold it open
 * for a moment to read it, and on Windows a file held open cannot be replaced. Never falls back
 * to writing [target] in place, which is the half-written file this exists to prevent.
 */
internal suspend fun replaceAtomically(temporary: File, target: File) {
    retryingWhileHeld {
        Files.move(
            temporary.toPath(), target.toPath(),
            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
        )
    }
}

/**
 * Puts [temporary] at [target] only if nothing is there, and returns whether it did: false, with
 * both files as they were, when [target] is taken.
 *
 * By a hard link first, [link], which a file system makes or refuses in a single step, so nothing
 * that takes the name a moment earlier is ever replaced; the caller then deletes [temporary],
 * which is by then a second name for the same file. Where the file system has no hard links (FAT
 * and exFAT, and some network shares) by a move that does not replace: Windows refuses that in a
 * single step as well, and other systems look for [target] and then rename, which leaves the
 * instant between the two. Either way [target] appears whole or not at all.
 */
internal suspend fun placeWithoutReplacing(
    temporary: File,
    target: File,
    link: (Path, Path) -> Unit = { newName, existing -> Files.createLink(newName, existing) }
): Boolean {
    val linked = try {
        link(target.toPath(), temporary.toPath())
        true
    } catch (taken: FileAlreadyExistsException) {
        return false
    } catch (unsupported: UnsupportedOperationException) {
        false
    } catch (refused: IOException) {
        // How a file system without hard links answers on most systems. If the disk itself is
        // what refused, the move below fails too and says so.
        false
    }
    if (linked) return true
    return try {
        retryingWhileHeld { Files.move(temporary.toPath(), target.toPath()) }
        true
    } catch (taken: FileAlreadyExistsException) {
        false
    }
}

/**
 * Runs [move], again after a pause when a file it needs is held open by another program, and
 * gives up with that program's refusal after [REPLACE_ATTEMPTS] tries. A target that is taken and
 * a file system that cannot move in one step are answers, not holds, and are thrown at once.
 */
private suspend fun retryingWhileHeld(move: () -> Unit) {
    var attempt = 1
    while (true) {
        try {
            move()
            return
        } catch (unsupported: AtomicMoveNotSupportedException) {
            throw unsupported
        } catch (taken: FileAlreadyExistsException) {
            throw taken
        } catch (held: FileSystemException) {
            if (attempt == REPLACE_ATTEMPTS) throw held
            attempt++
            delay(REPLACE_RETRY_MILLIS)
        }
    }
}

/**
 * Deletes [file], or throws the reason it could not be: the file held open, the folder read-only,
 * something other than a save under its name. A file already gone is deleted.
 *
 * `File.delete` answers only false, which the library took for done, so a delete that failed said
 * it had deleted the world while its file stayed in the folder. Tried as often as
 * [replaceAtomically] tries, for the same reason: a sync client reading a file it has just seen
 * change holds it open for a moment, and on Windows a file held open cannot be deleted.
 */
internal suspend fun deleteOrSayWhy(file: File) {
    var attempt = 1
    while (true) {
        try {
            Files.deleteIfExists(file.toPath())
            return
        } catch (notAFile: DirectoryNotEmptyException) {
            // Not a hold that time releases: a folder with something in it is not a save.
            throw notAFile
        } catch (held: FileSystemException) {
            if (attempt == REPLACE_ATTEMPTS) throw held
            attempt++
            delay(REPLACE_RETRY_MILLIS)
        }
    }
}

/**
 * Five tries, a fifth of a second apart: a second in all. Long enough to outlast a sync client
 * reading a file it has just seen change, short enough that a save which cannot be written says
 * so while the reader is still looking. A judgement, not a measurement: no client's hold time is
 * published.
 */
private const val REPLACE_ATTEMPTS = 5
private const val REPLACE_RETRY_MILLIS = 200L

/**
 * Which build wrote a save, for the header.
 *
 * The packaged build carries its version in the jar manifest; a development run has none, and
 * says so rather than inventing one.
 */
private fun desktopSignature(): String {
    val version = DesktopWorldStore::class.java.`package`?.implementationVersion ?: "dev"
    return "desktop $version"
}
