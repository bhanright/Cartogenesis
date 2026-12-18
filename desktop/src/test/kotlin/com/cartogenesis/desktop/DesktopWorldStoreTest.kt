package com.cartogenesis.desktop

import com.cartogenesis.cartography.Compressor
import com.cartogenesis.cartography.LoadOutcome
import com.cartogenesis.cartography.OpeningLimit
import com.cartogenesis.cartography.SaveProblem
import com.cartogenesis.cartography.WorldCodec
import com.cartogenesis.cartography.WorldDocument
import com.cartogenesis.ui.WorldCeilings
import com.cartogenesis.worldgen.WorldGenerationEngine
import com.cartogenesis.worldgen.generateBlocking
import com.cartogenesis.worldgen.model.WorldGenConfig
import com.cartogenesis.worldgen.model.WorldMap
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.CRC32
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The desktop library against a real folder: the one it lists, opens, writes and deletes in, and
 * the one a reader may point at a folder a sync client keeps in step across machines.
 *
 * Each case is a file the library meets in the wild — a browser's download dropped in, the copies
 * a sync client makes, a save it has not finished bringing down, a crafted header — and each is
 * held to the same rule: it lists and opens as itself, or is refused with its reason, and nothing
 * outside the folder is ever written or removed.
 */
class DesktopWorldStoreTest {

    private val root: File = Files.createTempDirectory("cartogenesis-library").toFile()
    private val folder = File(root, "worlds")
    private val store = DesktopWorldStore(folder, GzipCompressor, "a test")

    private val world: WorldMap get() = sharedWorld

    private companion object {
        /**
         * One world for every case, made once: a case only reads it, and making it again for each
         * of them was nearly all of the time this class took.
         */
        val sharedWorld: WorldMap by lazy {
            WorldGenerationEngine.generateBlocking(WorldGenConfig(seed = 31L, width = 32, height = 32))
        }
    }

    private fun document(id: String = "w1", title: String = "One", savedAt: Long = 1L) =
        WorldDocument(id = id, title = title, config = world.config, savedAt = savedAt)

    private fun titleIn(outcome: LoadOutcome): String = assertIs<LoadOutcome.Loaded>(outcome).save.document.title

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun `a browser download dropped in the folder lists, opens and deletes by its own name`() = runBlocking<Unit> {
        // The old library listed this by its name, opened it as w1.cgw — which is not there — did
        // nothing, and Delete removed nothing.
        val bytes = WorldCodec.encode(document(), world, GzipCompressor)
        File(folder, "cartogenesis-w1.cgw").writeBytes(bytes)

        val entry = store.list().single()
        assertEquals("cartogenesis-w1.cgw", entry.key)
        assertEquals("One", titleIn(store.load(entry.key)))
        store.delete(entry.key)
        assertFalse(File(folder, "cartogenesis-w1.cgw").exists())
    }

    @Test
    fun `a delete that cannot remove the file says so`() = runBlocking<Unit> {
        // Something under a save's name that will not go: a folder with a file in it, which fails
        // the same way on every system, where a file held open fails only on Windows. The library
        // took File.delete's false for done and reported the world deleted.
        val held = File(folder, "held.cgw").apply { mkdirs() }
        File(held, "inside.txt").writeText("kept")
        assertFailsWith<java.nio.file.FileSystemException> { store.delete("held.cgw") }
        assertTrue(held.exists())
    }

    @Test
    fun `a sync client's copies of one world open as themselves and are saved separately`() = runBlocking<Unit> {
        store.save(document(title = "Here"), world)
        File(folder, "w1 (1).cgw").writeBytes(WorldCodec.encode(document(title = "There", savedAt = 2L), world, GzipCompressor))
        File(folder, "w1-DESKTOP-4F2.cgw").writeBytes(WorldCodec.encode(document(title = "Laptop", savedAt = 3L), world, GzipCompressor))

        val keys = store.list().map { it.key }
        assertEquals(listOf("w1-DESKTOP-4F2.cgw", "w1 (1).cgw", "w1.cgw"), keys)
        assertEquals(listOf("Laptop", "There", "Here"), keys.map { titleIn(store.load(it)) })

        val here = File(folder, "w1.cgw").readBytes()
        store.save(document(title = "There, mended"), world, "w1 (1).cgw")
        assertContentEquals(here, File(folder, "w1.cgw").readBytes(), "saving one copy wrote over another")
        assertEquals("There, mended", titleIn(store.load("w1 (1).cgw")))
    }

    @Test
    fun `a save replaces its file in one step and leaves no half of it behind`() = runBlocking<Unit> {
        // A second name for the first save's bytes. Writing the file in place, as the old store did,
        // changes what this name reads too; renaming a new file over it leaves this one the old save.
        store.save(document(title = "First"), world)
        val target = File(folder, "w1.cgw")
        val witness = File(root, "witness.cgw")
        Files.createLink(witness.toPath(), target.toPath())
        val first = witness.readBytes()

        store.save(document(title = "Second"), world, "w1.cgw")
        assertContentEquals(first, witness.readBytes(), "the save was written over the old file in place")
        assertEquals("Second", titleIn(store.load("w1.cgw")))
        assertEquals(listOf("w1.cgw"), folder.list()!!.toList(), "a temporary file was left in the library")
    }

    @Test
    fun `a slow older save never lands over a newer one`() = runBlocking<Unit> {
        // Two Saves of one file, the first slow to compress. Unordered, the second was renamed
        // into place first and the first then renamed itself over it: the older world stayed.
        val held = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slowFirst = object : Compressor by GzipCompressor {
            @Volatile var first = true
            override suspend fun compress(data: ByteArray): ByteArray {
                if (first) {
                    first = false
                    held.complete(Unit)
                    release.await()
                }
                return GzipCompressor.compress(data)
            }
        }
        val slowStore = DesktopWorldStore(folder, slowFirst, "a test")
        val older = launch(Dispatchers.Default) { slowStore.save(document(title = "Older"), world, "w1.cgw") }
        held.await()
        val newer = launch(Dispatchers.Default) { slowStore.save(document(title = "Newer"), world, "w1.cgw") }
        // Long enough for the newer save to have been written many times over, were it let.
        delay(OVERTAKING_MILLIS)
        release.complete(Unit)
        joinAll(older, newer)
        assertEquals("Newer", titleIn(store.load("w1.cgw")))
        assertEquals(listOf("w1.cgw"), folder.list()!!.toList())
    }

    @Test
    fun `a world brought in from outside is saved beside the library's copy, never over it`() = runBlocking<Unit> {
        store.save(document(title = "In the library"), world)
        val original = File(folder, "w1.cgw").readBytes()
        // Filed as new, which is what the first Save of an uploaded file is: the same id inside.
        val key = store.save(document(title = "Brought in"), world)
        assertEquals("w1 (2).cgw", key)
        assertContentEquals(original, File(folder, "w1.cgw").readBytes())
        assertEquals("Brought in", titleIn(store.load(key)))
    }

    @Test
    fun `a save that fails partway leaves the previous one whole`() = runBlocking<Unit> {
        store.save(document(title = "Kept"), world)
        val kept = File(folder, "w1.cgw").readBytes()

        val failing = DesktopWorldStore(folder, FailsOnFirstChunk, "a test")
        assertFailsWith<IllegalStateException> { failing.save(document(title = "Lost"), world, "w1.cgw") }
        assertContentEquals(kept, File(folder, "w1.cgw").readBytes())
        assertEquals(listOf("w1.cgw"), folder.list()!!.toList(), "the failed save's temporary file was left behind")
    }

    @Test
    fun `no key or id reaches outside the folder`() = runBlocking<Unit> {
        val outside = File(root, "escape.cgw").apply { writeText("keep me") }

        assertFailsWith<IllegalArgumentException> { store.save(document(id = "../escape"), world) }
        assertFailsWith<IllegalArgumentException> { store.save(document(), world, "../escape.cgw") }
        assertFailsWith<IllegalArgumentException> { store.delete("..\\escape.cgw") }
        assertFailsWith<IllegalArgumentException> { store.load("../escape.cgw") }
        assertEquals("keep me", outside.readText())

        // A crafted header naming a path is listed with its reason and never opened, so its id
        // never becomes the name of anything Save writes.
        val crafted = WorldCodec.encode(document(id = "w9"), world)
        val at = crafted.indexOfSequence("\"id\":\"w9\"".encodeToByteArray())
        // Same length, so the header's own length still adds up: w9 becomes .., a path.
        crafted[at + 6] = '.'.code.toByte()
        crafted[at + 7] = '.'.code.toByte()
        File(folder, "crafted.cgw").writeBytes(crafted)
        val entry = store.list().single { it.key == "crafted.cgw" }
        assertEquals(SaveProblem.DAMAGED, entry.refusal?.problem)
        assertIs<LoadOutcome.Refused>(store.load("crafted.cgw"))
        assertTrue(outside.exists())
    }

    @Test
    fun `a file still arriving is refused as incomplete, and one that cannot be read as unreadable`() = runBlocking<Unit> {
        val bytes = WorldCodec.encode(document(), world, GzipCompressor)
        File(folder, "half.cgw").writeBytes(bytes.copyOf(bytes.size / 2))
        File(folder, "placeholder.cgw").writeBytes(ByteArray(bytes.size))
        // A name the folder holds and the storage will not read, as an online-only placeholder
        // whose client is not running will not: a directory, which no platform reads as a file.
        File(folder, "online-only.cgw").mkdirs()

        val listed = store.list().associateBy { it.key }
        assertNotNull(listed.getValue("half.cgw").document, "its header is whole, so it lists as its world")
        assertEquals(SaveProblem.INCOMPLETE, listed.getValue("placeholder.cgw").refusal?.problem)
        assertEquals(SaveProblem.UNREADABLE, listed.getValue("online-only.cgw").refusal?.problem)

        assertEquals(SaveProblem.INCOMPLETE, assertIs<LoadOutcome.Refused>(store.load("half.cgw")).refusal.problem)
        assertEquals(SaveProblem.INCOMPLETE, assertIs<LoadOutcome.Refused>(store.load("placeholder.cgw")).refusal.problem)
        assertEquals(SaveProblem.UNREADABLE, assertIs<LoadOutcome.Refused>(store.load("online-only.cgw")).refusal.problem)
        // And nothing was written in their place.
        assertContentEquals(bytes.copyOf(bytes.size / 2), File(folder, "half.cgw").readBytes())
    }

    /**
     * Another writer takes the new save's name while the save is still being written: a sync
     * client bringing a file down, or a second window saving the same world. The name was chosen
     * before the write and the finished file renamed over whatever held it by then.
     */
    @Test
    fun `a new save never replaces a file that took its name while it was being written`() = runBlocking<Unit> {
        val theirs = WorldCodec.encode(document(title = "Theirs"), world, GzipCompressor)
        val anotherWriterArrives = object : Compressor by GzipCompressor {
            override suspend fun compress(data: ByteArray): ByteArray {
                File(folder, "w1.cgw").takeUnless { it.exists() }?.writeBytes(theirs)
                return GzipCompressor.compress(data)
            }
        }

        val key = DesktopWorldStore(folder, anotherWriterArrives, "a test").save(document(title = "Ours"), world)
        assertContentEquals(theirs, File(folder, "w1.cgw").readBytes(), "the new save replaced the file that had taken its name")
        assertEquals("w1 (2).cgw", key)
        assertEquals("Ours", titleIn(store.load(key)))
        assertEquals(setOf("w1.cgw", "w1 (2).cgw"), folder.list()!!.toSet(), "a temporary file was left in the library")
    }

    /**
     * The same rule on a file system with no hard links, where the file is moved into place
     * instead: stood in for by a link that refuses as such a file system does.
     */
    @Test
    fun `a file is put in place without replacing where the folder has no hard links`() = runBlocking<Unit> {
        val noHardLinks = { _: Path, _: Path -> throw UnsupportedOperationException("no hard links here") }
        val taken = File(folder, "taken.cgw").apply { writeText("theirs") }
        val temporary = File(folder, "~new.tmp").apply { writeText("ours") }

        assertFalse(placeWithoutReplacing(temporary, taken, noHardLinks), "a name that was taken was reported as placed")
        assertEquals("theirs", taken.readText(), "the file holding the name was replaced")
        assertEquals("ours", temporary.readText())

        val free = File(folder, "free.cgw")
        assertTrue(placeWithoutReplacing(temporary, free, noHardLinks))
        assertEquals("ours", free.readText())
        assertFalse(temporary.exists(), "the file was copied into place, not moved")
    }

    /**
     * What a save killed partway leaves behind, removed by a later listing once it is old; and
     * what must not go with it: the temporary file of a save that may still be running, and a file
     * of the reader's own that only looks like scratch.
     */
    @Test
    fun `a listing removes the temporary file of a save that never finished, and nothing else`() = runBlocking<Unit> {
        store.save(document(), world)
        val longAgo = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
        val abandoned = temporaryBeside(File(folder, "w1.cgw")).apply { writeText("half a save"); setLastModified(longAgo) }
        val stillWriting = temporaryBeside(File(folder, "w1.cgw")).apply { writeText("half a save") }
        val readersOwn = File(folder, "~notes.tmp").apply { writeText("not a save's"); setLastModified(longAgo) }

        assertEquals(listOf("w1.cgw"), store.list().map { it.key })
        assertFalse(abandoned.exists(), "the temporary file of a save that never finished is still in the library")
        assertTrue(stillWriting.exists(), "a temporary file written a moment ago was removed")
        assertTrue(readersOwn.exists(), "a file that is not a save's temporary file was removed")
        assertEquals("One", titleIn(store.load("w1.cgw")))
    }

    /**
     * A folder whose file times run behind this machine's clock: a network share whose server's
     * clock is slow, commonly by the hours of a time zone. There the file a save has just written
     * reads as hours old, and the listing a new save makes to find its name must not take that
     * save's own temporary file for one that was abandoned.
     */
    @Test
    fun `a save lands in a folder whose file times run hours behind the clock`() = runBlocking<Unit> {
        val twoHours = 2 * 60 * 60 * 1000L
        val aheadOfTheFolder = DesktopWorldStore(folder, now = { System.currentTimeMillis() + twoHours })

        assertEquals("w1.cgw", aheadOfTheFolder.save(document(), world), "a new save's own temporary file was swept before it was placed")
        assertEquals("One", titleIn(aheadOfTheFolder.load("w1.cgw")))
        assertEquals(listOf("w1.cgw"), folder.list()!!.toList(), "a save left something beside its file")
    }

    @Test
    fun `a library folder that has gone away fails to list, and an empty one lists as empty`() = runBlocking<Unit> {
        assertEquals(emptyList(), store.list(), "an empty folder is not an empty library")

        assertTrue(folder.deleteRecursively())
        val failure = assertFailsWith<IOException>("a folder that is not there listed as an empty library") { store.list() }
        assertTrue(folder.path in failure.message.orEmpty(), "the failure does not name the folder: ${failure.message}")
        assertFailsWith<IOException> { store.save(document(), world) }
        assertFalse(folder.exists(), "the store made the missing folder again without being asked")
    }

    @Test
    fun `a save larger than the store's opening limit is listed as refused and is not opened`() = runBlocking<Unit> {
        store.save(document(), world)
        val saved = File(folder, "w1.cgw").readBytes()
        val fewerRows = OpeningLimit(largestRows = world.height - 1, because = "this machine holds less")
        val smaller = DesktopWorldStore(folder, GzipCompressor, "a test", fewerRows)

        val refusal = assertNotNull(smaller.list().single().refusal, "a save above the store's limit was listed as one it opens")
        assertEquals(SaveProblem.TOO_LARGE, refusal.problem)
        assertTrue("its grid is ${world.width} by ${world.height}" in refusal.detail, refusal.detail)
        assertTrue("this machine holds less" in refusal.detail, refusal.detail)
        assertEquals(SaveProblem.TOO_LARGE, assertIs<LoadOutcome.Refused>(smaller.load("w1.cgw")).refusal.problem)

        assertContentEquals(saved, File(folder, "w1.cgw").readBytes())
        assertEquals("One", titleIn(store.load("w1.cgw")), "the same file no longer opens where it fits")
    }

    /**
     * The desktop opens the sizes it makes and no larger, whatever its heap would hold.
     *
     * An opened world is drawn by the effect that makes worlds, and that effect refuses a size
     * above the ceiling before it draws. A limit above the ceiling therefore lists a save as one
     * that opens, reads all of its arrays, and shows the reader the refusal over the map that was
     * there before. A 16 GB machine's 12 GiB heap holds a 4096-row world once it is read, and is
     * the case that went wrong.
     */
    @Test
    fun `the desktop opens no save larger than the worlds it makes`() {
        val gibibyte = 1L shl 30
        assertEquals(2048, WorldCeilings.desktopOpeningLimit(12 * gibibyte).largestRows, "a 16 GB machine's heap")
        assertEquals(4096, WorldCeilings.desktopOpeningLimit(24 * gibibyte).largestRows, "a 32 GB machine's heap")
        for (heap in listOf(gibibyte, 9 * gibibyte, 12 * gibibyte, 16 * gibibyte, WorldCeilings.HEAP_FOR_LARGEST_DESKTOP_BYTES)) {
            val opens = WorldCeilings.desktopOpeningLimit(heap).largestRows
            assertNull(
                WorldCeilings.whyOutOfReach(opens, WorldCeilings.forDesktopHeap(heap), heap),
                "a heap of $heap bytes opens a $opens-row save and then refuses to draw it"
            )
        }
    }

    /**
     * A store built without a limit of its own has the desktop's, not none.
     *
     * The file claims twice the rows of the largest world any desktop makes, two cells across: few
     * enough cells for the format, a power of two each way as a grid must be, and more rows than
     * any heap is given, so it is refused whatever heap this test runs under. It is a real save
     * with its header's grid rewritten and the header's checksum made good, so the header reads
     * and only the limit stands between it and the arrays it claims.
     */
    @Test
    fun `a store given no limit refuses a grid no desktop makes, by name`() = runBlocking<Unit> {
        val rows = 2 * WorldCeilings.LARGEST_DESKTOP
        File(folder, "tall.cgw").writeBytes(claimingGrid(WorldCodec.encode(document(), world), width = 2, height = rows))
        val unlimited = DesktopWorldStore(folder)

        val refusal = assertNotNull(unlimited.list().single().refusal, "a grid no desktop makes was listed as one this opens")
        assertEquals(SaveProblem.TOO_LARGE, refusal.problem, refusal.detail)
        assertTrue("its grid is 2 by $rows" in refusal.detail, refusal.detail)
        assertTrue("rows" in refusal.detail.substringAfter(';'), "the refusal does not say what this machine opens: ${refusal.detail}")
        assertEquals(SaveProblem.TOO_LARGE, assertIs<LoadOutcome.Refused>(unlimited.load("tall.cgw")).refusal.problem)
    }

    /**
     * [save] with its header claiming a grid [width] by [height] and nothing else changed: the
     * header's length and checksum, which sit in front of it, are written again to match.
     */
    private fun claimingGrid(save: ByteArray, width: Int, height: Int): ByteArray {
        val headerLength = littleEndianInt(save, WorldCodec.HEADER_LENGTH_OFFSET)
        val headerEnd = WorldCodec.PREFIX_BYTES + headerLength
        val header = save.copyOfRange(WorldCodec.PREFIX_BYTES, headerEnd).decodeToString()
        val saved = "\"width\":${world.width},\"height\":${world.height}"
        assertTrue(saved in header, "the header does not state its grid as $saved")
        val claimed = header.replace(saved, "\"width\":$width,\"height\":$height").encodeToByteArray()

        val prefix = save.copyOf(WorldCodec.PREFIX_BYTES)
        putLittleEndianInt(prefix, WorldCodec.HEADER_LENGTH_OFFSET, claimed.size)
        putLittleEndianInt(prefix, WorldCodec.HEADER_CHECKSUM_OFFSET, CRC32().apply { update(claimed) }.value.toInt())
        return prefix + claimed + save.copyOfRange(headerEnd, save.size)
    }

    @Test
    fun `the settings file is replaced in one step and never rewritten in place`() = runBlocking<Unit> {
        val file = File(root, "settings.json").apply { writeText("{\"old\":true}") }
        val witness = File(root, "settings-witness.json")
        Files.createLink(witness.toPath(), file.toPath())

        FileSettings(file).write("{\"new\":true}")
        assertEquals("{\"new\":true}", file.readText())
        assertEquals("{\"old\":true}", witness.readText(), "the settings were rewritten in place")
        assertEquals(setOf("settings.json", "settings-witness.json", "worlds"), root.list()!!.toSet())
    }

    @Test
    fun `the default folder comes back when the chosen one is cleared`() = runBlocking<Unit> {
        val platform = DesktopPlatform()
        val home = platform.libraryLocation
        assertTrue(platform.useLibraryFolder(folder.path))
        assertEquals(folder.absolutePath, platform.libraryLocation)
        assertTrue(platform.useLibraryFolder(""))
        assertEquals(home, platform.libraryLocation)
    }
}

/** Throws on the first chunk it is given, as a disk that fills up partway through a save would. */
private object FailsOnFirstChunk : Compressor {
    override val name: String get() = "gzip"
    override suspend fun compress(data: ByteArray): ByteArray = error("the disk filled up")
    override suspend fun decompress(data: ByteArray, limitBytes: Int): ByteArray? = null
}

private fun littleEndianInt(bytes: ByteArray, at: Int): Int =
    (0 until Int.SIZE_BYTES).fold(0) { value, index -> value or ((bytes[at + index].toInt() and 0xFF) shl (8 * index)) }

private fun putLittleEndianInt(bytes: ByteArray, at: Int, value: Int) {
    repeat(Int.SIZE_BYTES) { index -> bytes[at + index] = (value ushr (8 * index)).toByte() }
}

private fun ByteArray.indexOfSequence(sequence: ByteArray): Int =
    (0..size - sequence.size).first { start -> sequence.indices.all { this[start + it] == sequence[it] } }

/** Two seconds: a 32 world saves in milliseconds, so a newer save let past would have landed. */
private const val OVERTAKING_MILLIS = 2_000L
