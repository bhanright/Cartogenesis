package com.cartogenesis.ui

import com.cartogenesis.cartography.RenderOptions
import com.cartogenesis.cartography.RiverSelection
import com.cartogenesis.worldgen.model.Acceleration
import com.cartogenesis.worldgen.model.WorldGenConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * What the reader has told the application to do by default, and where that is kept.
 *
 * The distinction that matters here, and the one the settings dialog is written around, is between
 * a **setting of a world** and a **setting of the application**. Ocean coverage, plate count and
 * seasonal tilt are settings of a world: they belong to the map on screen, they travel in the save
 * file, and they live in the panel. Nothing in this file is one of those. These are preferences —
 * which chrome the window wears, whether to reach for the graphics card without being asked —
 * and they belong to the person rather than to the map, so they persist
 * between sessions and never enter a save.
 *
 * The rule that follows from that, and that the dialog obeys throughout: **a preference is a
 * default, not a command.** Changing the export format a row starts at does not re-export
 * anything, and turning acceleration on at launch does not remake the world on screen. What is on
 * screen is the reader's; what is here is what the next one starts as. The two exceptions are the two that
 * are not defaults at all but properties of the running application — the chrome and the interface
 * scale — and those apply the moment they change.
 *
 * Each preference is stored under the key its `@SerialName` names, and [SettingsCodec.decode] reads
 * each key on its own. **A renamed key may reset its own preference**: the old key in a file
 * written before the rename is a key this build does not know, so that preference opens at its
 * default, and nothing reads the old name on its behalf. No other preference is touched by it.
 */
@Serializable
data class AppSettings(
    /** Which chrome. [ThemeChoice.SYSTEM] follows the host's own light/dark setting. */
    @SerialName("theme")
    val theme: ThemeChoice = ThemeChoice.SYSTEM,

    /**
     * Whether the graphics device is reached for without being asked.
     *
     * The stored key is the Kotlin name. It used to be `graphicsCardAtLaunch`, from before the
     * switch was reworded — "card" is wrong on a phone, where the device is a block of cores on
     * the processor's own die — and a wire name that disagrees with the property it carries is a
     * thing a reader has to hold in their head. A settings key may move, and a renamed key resets
     * its own preference to the default (the rule is on [AppSettings]); here the cost is that a
     * settings file written before this opens with the switch off, which is the safe end of it.
     */
    @SerialName("graphicsAccelerationAtLaunch")
    val graphicsAccelerationAtLaunch: Boolean = false,

    @SerialName("exportFormat")
    val exportFormat: ExportFormat = ExportFormat.PNG,

    /** Whether a picture export draws the reader's labels: the switch [ExportedLabels] starts at. */
    @SerialName("exportLabels")
    val exportLabels: Boolean = true,

    /** Empty means the platform's own library location. Only the desktop has anywhere else. */
    @SerialName("libraryFolder")
    val libraryFolder: String = "",

    /** 1.0 is the interface as designed. See [SCALES] for what the dialog offers. */
    @SerialName("interfaceScale")
    val interfaceScale: Float = 1f,

    /**
     * Off by default, and deliberately.
     *
     * An application that talks to GitHub because it was opened is doing something the reader did
     * not ask for, and on the web it would put a cross-origin request in the page's load path. So
     * the check is a menu item until someone turns this on.
     */
    @SerialName("checkForUpdatesOnLaunch")
    val checkForUpdatesOnLaunch: Boolean = false,

    /**
     * Which mark of the river-density scale the map is drawn at. See `RiverSelection`.
     *
     * A setting of the drawing rather than of the world, and the only one of those kept here: it
     * decides how much of the river network reaches the paper, which is a reader's standing
     * preference about maps and not a dressing of one map. A settings file written before this
     * existed opens at `EARTH_DENSITY_STEP`, which is the default and is what the application
     * draws when nobody has said otherwise.
     */
    @SerialName("riverInkStep")
    val riverInkStep: Int = RiverSelection.EARTH_DENSITY_STEP
) {
    companion object {
        /** What the scale control offers. Below 0.8 the type stops being readable at all. */
        val SCALES: List<Float> = listOf(0.8f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f)
    }
}

/**
 * Turning settings into text and back, and surviving whatever is found in the file.
 *
 * `ignoreUnknownKeys` and `coerceInputValues` between them mean that a file written by a later
 * build (with a setting this one has never heard of) and a file written by an earlier one (missing
 * half of these) both open, and a file with `"theme": "SEPIA"` in it comes back as the default
 * rather than throwing. That matters more here than anywhere else in the application: a settings
 * file is the one thing a reader might edit by hand, and the failure mode of a strict parser is an
 * application that will not start.
 *
 * Neither option covers a value of the wrong kind, `"interfaceScale": "large"`, which throws; so
 * [decode] reads the document a key at a time and a value that will not read costs its own
 * preference and no other. Decoded whole, one such value reset every preference, the library
 * folder among them, and the window opened on a library with none of the reader's worlds in it.
 *
 * Public, unlike most of this module, because a front end's own tests have to be able to put a
 * settings document into a store and see what the application makes of it — and writing that JSON
 * by hand in each of them would be a second, silently diverging copy of the format.
 */
object SettingsCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    fun encode(settings: AppSettings): String = json.encodeToString(AppSettings.serializer(), settings)

    /**
     * Whatever could be read, defaulted where it could not: each key of the stored object that
     * reads is kept, and each that does not is left at its default. A text that is not a JSON
     * object at all holds no key to keep, and is the defaults. Never throws.
     */
    fun decode(text: String?): AppSettings {
        if (text.isNullOrBlank()) return AppSettings()
        val stored = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return AppSettings()
        val readable = stored.filter { (key, value) -> read(JsonObject(mapOf(key to value))) != null }
        return (read(JsonObject(readable)) ?: AppSettings()).sane()
    }

    /** The settings [stored] holds, or null if any value in it will not read. */
    private fun read(stored: JsonObject): AppSettings? =
        runCatching { json.decodeFromJsonElement(AppSettings.serializer(), stored) }.getOrNull()

    /**
     * Clamps anything a hand-edited file could put out of range.
     *
     * `coerceInputValues` only replaces nulls and unknown enum constants; a scale of 40 is a
     * perfectly good float as far as the parser is concerned, and would leave a window in which a
     * single control filled the screen and there was no way back to the dialog.
     */
    private fun AppSettings.sane(): AppSettings = copy(
        interfaceScale = interfaceScale.coerceIn(AppSettings.SCALES.first(), AppSettings.SCALES.last()),
        riverInkStep = riverInkStep
            .coerceIn(RiverSelection.INK_STEPS.first, RiverSelection.INK_STEPS.last)
    )
}

/**
 * What each setting actually *does*, as a pure function.
 *
 * Every one of these exists so that the guard the spec asks for — "every setting has an effect a
 * test can observe" — can be written without driving a composition. Each function here is the
 * whole of one setting's effect, the application calls exactly these, and `SettingsTest` calls
 * exactly these; there is no second path by which a preference reaches the interface.
 */
internal object SettingsEffects {

    /**
     * The drawing a fresh window starts with: the reader's own river density and nothing else.
     *
     * The one render option a preference reaches. Everything else in `RenderOptions` is a dressing
     * of the map in front of the reader and starts at its own default every time the window opens;
     * how much of the river network a map draws is a standing preference about maps, so it is
     * carried. `SettingsTest` asserts that this is the whole of the path.
     */
    fun startingRenderOptions(settings: AppSettings): RenderOptions =
        RenderOptions(riverInkStep = settings.riverInkStep)

    /**
     * The preferences to store once the reader has set the drawing to [options]: [settings] with
     * the river density carried over, and nothing else of [options] with it.
     *
     * A world save carries no setting of the drawing at all - `WorldDocument` holds the world, its
     * edits and its labels - so the preferences are where a drawing setting can outlive the
     * window, and the river density is the one that earns it: it decides how much of the network
     * the map *says*, where the others dress one map. Equal to [settings] when the mark has not
     * moved, so the caller can tell there is nothing to write.
     */
    fun settingsAfterDrawing(settings: AppSettings, options: RenderOptions): AppSettings =
        if (options.riverInkStep == settings.riverInkStep) settings
        else settings.copy(riverInkStep = options.riverInkStep)

    /**
     * The grid every world is made at, by its rows: the platform's one grid, which no preference
     * moves. The application used to offer a choice of grids, and a settings file written then may
     * still name one; it is read and ignored (docs/DESIGN_LEDGER.md, G1).
     */
    fun resolution(platform: Platform): Int = platform.defaultResolution

    /**
     * The config the application opens with.
     *
     * `atResolution`, the one place a size change is made (see [Knobs.atResolution]), and the
     * acceleration preference is written through [Knobs.graphicsAcceleration] rather than by
     * reaching into the erosion config here — one writer per setting, so the switch in the header and the
     * preference in the dialog cannot come to disagree about what "on" means.
     */
    fun startingConfig(
        settings: AppSettings,
        platform: Platform,
        seed: Long
    ): WorldGenConfig {
        val size = resolution(platform)
        val base = Knobs.atResolution(WorldGenConfig(seed = seed), size)
        // A machine with no device gets the CPU whatever the preference says: a config claiming
        // GPU acceleration that silently ran on the CPU would be a lie told to the header switch.
        val accelerate = settings.graphicsAccelerationAtLaunch && platform.accelerator != null
        return Knobs.graphicsAcceleration.set(base, accelerate)
    }

    /** Whether [startingConfig] will have asked for the graphics device. */
    fun usesGraphicsAcceleration(config: WorldGenConfig): Boolean =
        config.erosion.acceleration == Acceleration.GPU

    /** Where the library is, in the reader's terms: their folder if they chose one. */
    fun libraryLocation(settings: AppSettings, platform: Platform): String =
        settings.libraryFolder.ifBlank { platform.libraryLocation }

    /** Whether the update check runs by itself when the application opens. */
    fun checksAtLaunch(settings: AppSettings): Boolean = settings.checkForUpdatesOnLaunch

    /**
     * Which colour scheme is in force, resolved the way [CartogenesisTheme] resolves it.
     *
     * Returned as the dark/light answer rather than as a `ColorScheme`, because that is the whole
     * of what a test can meaningfully assert about a palette without reading pixels — and the
     * screenshots in `ChromeGalleryTest` are what actually check the palettes.
     */
    fun isDark(settings: AppSettings, systemDark: Boolean): Boolean =
        settings.theme.isDark() ?: systemDark
}
