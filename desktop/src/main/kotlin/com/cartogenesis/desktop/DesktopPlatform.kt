package com.cartogenesis.desktop

import com.cartogenesis.cartography.Compressor
import com.cartogenesis.cartography.DataLayer
import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.WorldLibrary
import com.cartogenesis.cartography.WorldOverrides
import com.cartogenesis.ui.ExportFormat
import com.cartogenesis.ui.ExportOutcome
import com.cartogenesis.ui.ExportSubjects
import com.cartogenesis.ui.Platform
import com.cartogenesis.ui.SettingsStore
import com.cartogenesis.ui.WorldCeilings
import com.cartogenesis.worldgen.model.MapLabel
import com.cartogenesis.worldgen.model.WorldMap
import com.cartogenesis.worldgen.pipeline.ErosionAccelerator
import com.cartogenesis.worldgen.pipeline.CrustMapAccelerator
import com.cartogenesis.worldgen.pipeline.IceSheetAccelerator
import com.cartogenesis.worldgen.pipeline.MoistureAccelerator
import com.cartogenesis.worldgen.pipeline.OceanAccelerator
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * What the desktop can do that the shared interface cannot assume.
 *
 * Files on disk, a native save dialog, and a real graphics device reached through OpenGL. The
 * browser build answers the same questions with local storage, a download, and WebGPU, and neither
 * front end knows the other exists.
 */
class DesktopPlatform(
    /**
     * How File ▸ Quit closes the window.
     *
     * Handed in rather than calling `exitProcess` here, so that the real front end can use
     * Compose's own `exitApplication` (which lets the window close properly) while a test that
     * happens to construct a platform cannot bring the test JVM down by mistake.
     */
    private val onQuit: () -> Unit = {},
    /**
     * The largest heap this runtime will hold, in bytes: the JVM's own answer, which in the
     * packaged app is three quarters of the machine's memory. Handed in so a test can ask what a
     * machine of another size is offered.
     */
    override val heapBytes: Long = Runtime.getRuntime().maxMemory()
) : Platform {

    /**
     * 2048 rows on every desktop, 4096 where the heap holds it; see [WorldCeilings.forDesktopHeap].
     * The guard on a world that arrives at another grid; the interface makes [defaultResolution].
     */
    override val generationCeiling: Int get() = WorldCeilings.forDesktopHeap(heapBytes)

    // The one grid the desktop makes (docs/DESIGN_LEDGER.md, G1): 1024 rows, a grid 2048 by 1024,
    // about fifty seconds on the processor with every core. See docs/DESIGN_LEDGER.md, Q5.
    override val defaultResolution: Int = 1024

    /**
     * Where saved worlds live, which the reader can move — see [useLibraryFolder].
     *
     * A `var` behind a getter rather than a `val`, because the library folder is a setting now and
     * a setting that could only be applied by restarting is a setting nobody trusts. It starts on
     * the default folder; the application moves it to the reader's own before it lists anything.
     */
    private var store: DesktopWorldStore = storeIn(null)

    /**
     * The store over [directory], or over the default folder for null, opening saves up to the
     * largest world this platform's heap makes ([WorldCeilings.desktopOpeningLimit]).
     */
    private fun storeIn(directory: File?): DesktopWorldStore {
        val openingLimit = WorldCeilings.desktopOpeningLimit(heapBytes)
        return if (directory == null) DesktopWorldStore(openingLimit = openingLimit)
        else DesktopWorldStore(directory, openingLimit = openingLimit)
    }

    override val library: WorldLibrary get() = store

    override val compressor: Compressor = GzipCompressor

    override val libraryLocation: String get() = store.location

    /**
     * Moves the library to [path], or back to the default folder when [path] is blank — which is
     * what "Reset to defaults" asks for. False, and the library left where it was, when the folder
     * cannot be made or written to.
     */
    override suspend fun useLibraryFolder(path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.isBlank()) {
            store = storeIn(null)
            return@withContext true
        }
        val directory = File(path)
        if (!directory.isDirectory && !directory.mkdirs()) return@withContext false
        if (!directory.canWrite()) return@withContext false
        store = storeIn(directory)
        true
    }

    /**
     * `%APPDATA%\Cartogenesis\settings.json` on Windows, and the equivalent elsewhere.
     *
     * The user's configuration directory rather than beside the library or beside the jar: a
     * preference belongs to the person, not to their worlds and not to this installation, so it
     * survives moving the library, reinstalling, and running the portable build from a stick.
     */
    override val settingsStore: SettingsStore = FileSettings(configDirectory().resolve("settings.json"))

    override val canQuit: Boolean = true

    override fun quit() = onQuit()

    override val canOpenLinks: Boolean = Desktop.isDesktopSupported() &&
        Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)

    override fun openLink(url: String) {
        runCatching { Desktop.getDesktop().browse(URI(url)) }
    }

    /**
     * AWT's own clipboard, which exists on any desktop that has a display.
     *
     * Headless is the case that has to be asked about rather than assumed: the tests compose the
     * whole interface offscreen and the site's figures are rendered by a JVM with no display at
     * all, and `getSystemClipboard` throws there rather than returning nothing.
     */
    override val canCopyToClipboard: Boolean = !GraphicsEnvironment.isHeadless()

    override fun copyToClipboard(text: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
    }

    override val canRevealFolder: Boolean = Desktop.isDesktopSupported() &&
        Desktop.getDesktop().isSupported(Desktop.Action.OPEN)

    override fun revealFolder(path: String) {
        runCatching { Desktop.getDesktop().open(File(path)) }
    }

    /**
     * One `GET`, with short timeouts, on a thread that is not the interface's.
     *
     * `java.net.http` rather than a dependency: this is the only HTTP the desktop build does, and
     * the JDK has had a perfectly good client since 11. Every failure — offline, DNS, a proxy, a
     * rate limit, a body that never arrives — comes back as null, because the caller has exactly
     * one question and null is one of its two answers.
     */
    override suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build()
            val request = HttpRequest.newBuilder(URI(url))
                .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Cartogenesis")
                .GET()
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() in HTTP_SUCCESS) response.body() else null
        }.getOrNull()
    }

    // Probed once, at startup. A machine with no usable device gets the switch disabled and told
    // why, which is more use than a switch that silently does nothing.
    private val erosionProbe = GpuErosion.createOrNull()

    // The export raster shares that device and the context it runs on. It is deliberately not
    // behind the same switch: the erosion one is a promise about whether the world can be
    // regenerated from its seed, and drawing pixels makes no such promise either way.
    private val rasterProbe = GpuRaster.createOrNull()

    // The stream-function solve shares them too, and is behind the switch, because a gyre solved
    // on the card is a different world in the same sense erosion's terrain is.
    private val oceanProbe = GpuOcean.createOrNull()

    // And the ice sheet's profile, on the same device and behind the same switch, because the
    // sheet's surface is the elevation every stage after it reads. Offered whatever the switch
    // says: the glaciation stage reads the switch where it would call the card, as erosion and
    // the ocean do, so with it off the sheet is the processor's on every machine.
    private val iceProbe = GpuIceSheet.createOrNull()

    // And the climate's rain, on the same device and behind the same switch: the march's laps on the
    // card round in single precision, so its rain is the processor's within the coupled loop's own
    // tolerance and not to the bit, and the erosion reads that rain.
    private val moistureProbe = GpuMoisture.createOrNull()

    // And the tectonic history's crust read onto the map, on the same device and behind the same
    // switch: the card weighs the history's points in single precision, so its crust is the
    // processor's within `CrustMapParity`'s bars and not to the bit.
    private val crustProbe = GpuCrustMap.createOrNull()

    override val accelerator: ErosionAccelerator? get() = erosionProbe.accelerator

    override val oceanAccelerator: OceanAccelerator? get() = oceanProbe.accelerator

    override val iceAccelerator: IceSheetAccelerator? get() = iceProbe.accelerator

    override val moistureAccelerator: MoistureAccelerator? get() = moistureProbe.accelerator

    override val crustAccelerator: CrustMapAccelerator? get() = crustProbe.accelerator

    override val accelerationUnavailableBecause: String? get() = erosionProbe.unavailableBecause

    override suspend fun export(
        world: WorldMap,
        options: RenderOptions,
        size: Int,
        format: ExportFormat,
        labels: List<MapLabel>
    ): ExportOutcome? {
        // The dialog is native and has to run on the caller's thread; the rendering behind it must
        // not, or the window stops answering for the best part of a minute.
        val destination = chooseSaveFile(Exporter.defaultName(world.config, size, format)) ?: return null
        val started = System.currentTimeMillis()
        return withContext(Dispatchers.Default) {
            val subject = ExportSubjects.at(world, size, accelerator, oceanAccelerator, iceAccelerator, moistureAccelerator, crustAccelerator)
            val result = Exporter.export(subject.world, options, destination, format, rasterProbe.accelerator, labels)
            ExportOutcome(result.file.name, System.currentTimeMillis() - started, result.bytes, subject.source)
        }
    }

    /**
     * One dialog, two files, side by side in the directory the reader chose.
     *
     * The alternative — a second dialog for the sidecar — was not seriously considered: the JSON is
     * not a file anybody has an opinion about the location of, it is the label on the PNG, and
     * asking twice invites somebody to put the label somewhere else and lose it. The notice names
     * both so nobody is surprised by a file they did not ask for.
     */
    override suspend fun exportData(
        world: WorldMap,
        size: Int,
        layer: DataLayer,
        overrides: WorldOverrides,
        labels: List<MapLabel>
    ): ExportOutcome? {
        val destination = chooseSaveFile(Exporter.defaultDataName(world.config, size, layer)) ?: return null
        val started = System.currentTimeMillis()
        return withContext(Dispatchers.Default) {
            val subject = ExportSubjects.at(world, size, accelerator, oceanAccelerator, iceAccelerator, moistureAccelerator, crustAccelerator)
            val result = Exporter.exportData(subject.world, destination, layer, subject.source, overrides, labels)
            val sidecar = Exporter.sidecarNameFor(result.file.name)
            ExportOutcome(
                "${result.file.name} and $sidecar", System.currentTimeMillis() - started, result.bytes,
                subject.source
            )
        }
    }

    private companion object {
        /** Long enough for a slow DNS lookup, short enough that an offline check gives up. */
        const val CONNECT_TIMEOUT_SECONDS = 8L

        /** The whole request. A release document is a few kilobytes; this is generous. */
        const val REQUEST_TIMEOUT_SECONDS = 12L

        /** 2xx. A redirect is followed by the client, so anything else here is a refusal. */
        val HTTP_SUCCESS = 200..299
    }
}

/**
 * The user's configuration directory, by the convention of whichever system this is.
 *
 * `%APPDATA%\Cartogenesis` on Windows, `~/Library/Application Support/Cartogenesis` on macOS, and
 * `$XDG_CONFIG_HOME/cartogenesis` (falling back to `~/.config/cartogenesis`) elsewhere. Not made
 * here: [FileSettings] makes it, and says so where it cannot.
 */
internal fun configDirectory(): File = configDirectoryFor(
    systemName = System.getProperty("os.name").orEmpty(),
    home = System.getProperty("user.home"),
    environment = { variable -> System.getenv(variable) }
)

/**
 * [configDirectory] on a system named [systemName] whose user's home folder is [home], with the
 * variables read through [environment], so a test can ask what another machine is given.
 *
 * A variable that is empty, or that holds anything but an absolute path, counts as unset. The XDG
 * Base Directory Specification says both of `XDG_CONFIG_HOME`; and an empty one taken at its word
 * put the settings in `/cartogenesis`, at the root of the file system, where the folder could not
 * be made. `APPDATA` is held to the same rule, since an empty one names the root of a drive in the
 * same way.
 */
internal fun configDirectoryFor(systemName: String, home: String, environment: (String) -> String?): File {
    fun absoluteFolderIn(variable: String): String? = environment(variable)?.takeIf { File(it).isAbsolute }
    val system = systemName.lowercase()
    return when {
        system.contains("win") -> File(absoluteFolderIn("APPDATA") ?: "$home\\AppData\\Roaming", "Cartogenesis")
        system.contains("mac") -> File(home, "Library/Application Support/Cartogenesis")
        else -> File(absoluteFolderIn("XDG_CONFIG_HOME") ?: "$home/.config", "cartogenesis")
    }
}

/**
 * One JSON file, read and written whole.
 *
 * Written to a temporary file beside it and renamed over it in one step, so a crash halfway
 * through a write leaves the previous settings rather than half a document, and a sync client
 * keeping the folder in step never uploads half of one either. The rename is the only way the file
 * is ever changed: where it cannot be made — another program holding the file past
 * [replaceAtomically]'s retries — the write fails and the old settings stay, rather than the file
 * being rewritten in place.
 *
 * Writes are taken one at a time and the newest asked for wins. The river density slider writes on
 * every mark it passes, so a quick drag is a burst of writes, and unordered they raced through the
 * one temporary file: an older one could land last, or two could interleave. Each call is numbered
 * as it arrives, before it suspends; under the lock a call writes the newest text asked for so far
 * and skips outright if a later call has already written, so the file ends on the last call's text
 * whichever order the waiters are let in, and a burst that arrives during one write costs one more
 * write rather than one each. `FileSettingsTest` fires such a burst at a real file.
 *
 * A write that fails still stops nothing, but it is no longer silent: the folder is made when the
 * store is, and a folder that cannot be made, or a file that cannot be written, is what
 * [notKeptBecause] says and what is printed once to the error stream.
 */
internal class FileSettings(private val file: File) : SettingsStore {

    override val location: String get() = file.absolutePath

    @Volatile
    override var notKeptBecause: String? = null
        private set

    init {
        report(folderProblem())
    }

    /** Why the file's folder is not there to write in, having tried to make it, or null if it is. */
    private fun folderProblem(): String? {
        val folder = file.absoluteFile.parentFile ?: return null
        val there = folder.isDirectory || folder.mkdirs() || folder.isDirectory
        return if (there) null else "the folder ${folder.path} could not be made"
    }

    /** Holds [problem] as the store's state, and prints it when it is a new one. */
    private fun report(problem: String?) {
        if (problem != null && problem != notKeptBecause) System.err.println("Settings are not being kept: $problem")
        notKeptBecause = problem
    }

    /** One writer at a time, so the temporary file is never shared. */
    private val writing = Mutex()

    /** How many writes have been asked for; the number a call is given is its place in line. */
    private val asked = AtomicLong()

    /** The newest text asked for and its number, read and replaced together. */
    private val newest = AtomicReference(Asked(number = 0L, text = ""))

    /** The number of the text now on disk, touched only while [writing] is held. */
    private var writtenNumber = 0L

    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        runCatching { file.takeIf { it.isFile }?.readText() }.getOrNull()
    }

    override suspend fun write(text: String) {
        val number = asked.incrementAndGet()
        newest.accumulateAndGet(Asked(number, text)) { held, offered ->
            if (offered.number > held.number) offered else held
        }
        writing.withLock {
            val pending = newest.get()
            if (pending.number <= writtenNumber) return
            withContext(Dispatchers.IO) { replaceWhole(pending.text) }
            writtenNumber = pending.number
        }
    }

    /** A write asked for: its place in line and the whole document it asked to store. */
    private class Asked(val number: Long, val text: String)

    private suspend fun replaceWhole(text: String) {
        val problem = folderProblem() ?: try {
            val temporary = temporaryBeside(file)
            try {
                temporary.writeText(text)
                replaceAtomically(temporary, file)
            } finally {
                temporary.delete()
            }
            null
        } catch (failed: java.io.IOException) {
            // A preference that could not be written is not a reason to stop the application;
            // the one on disk is still whole.
            "the file ${file.path} could not be written: ${failed.message ?: failed::class.simpleName}"
        }
        report(problem)
    }
}
