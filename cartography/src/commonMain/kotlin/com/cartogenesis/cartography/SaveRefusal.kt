package com.cartogenesis.cartography

/**
 * Why a save was refused, in the kinds a reader is owed different sentences for.
 *
 * A save is refused whole or opened whole: nothing here is regenerated to cover a gap, because a
 * world quietly remade on this machine from the settings in a damaged file is a different world
 * wearing the saved one's name. Each kind says what the reader can do about it, which is why they
 * are kinds and not one "could not open".
 */
enum class SaveProblem(private val sentence: String) {
    /** Not a Cartogenesis save at all. */
    NOT_A_SAVE("it is not a Cartogenesis save"),

    /**
     * The file stops before its world does, or holds only zeros where a save begins: what a copy
     * cut short looks like, and what a file a sync client has not finished bringing down looks like.
     */
    INCOMPLETE(
        "it is incomplete; if the library is in a synced folder, the file may not have finished " +
            "downloading yet"
    ),

    /** The bytes are all there and disagree with themselves or with this build's format. */
    DAMAGED("it is damaged"),

    /** A save from another build, older or newer, refused by name rather than misread. */
    WRONG_VERSION("it was written by a different version of Cartogenesis"),

    /** Larger than this build can hold, refused before anything that size is allocated. */
    TOO_LARGE("it is larger than this build can open"),

    /** Compressed in a way this platform cannot expand. */
    CANNOT_EXPAND("it is compressed in a way this platform cannot expand"),

    /**
     * The storage itself refused to read the file: gone, locked, or an online-only placeholder
     * whose sync client cannot fetch it.
     */
    UNREADABLE(
        "it could not be read; if the library is in a synced folder, the file may be online-only " +
            "and not yet downloaded"
    );

    /** The whole sentence for a reader, with [detail] saying which part of the file it was. */
    fun describe(detail: String): String = if (detail.isBlank()) sentence else "$sentence ($detail)"
}

/**
 * Which published build wrote each save format, for the sentence a reader gets when a save from
 * another build is refused.
 *
 * A save belongs to the build that wrote it. The codec opens one format, its own
 * ([WorldCodec.FORMAT_VERSION]), and no build reads another's; every release stays available to
 * download, so the build that wrote a file is the one that opens it. That is the whole of what the
 * refusal has to say, and naming the build is what makes it something a reader can act on.
 *
 * Two kinds of build are published. The releases are downloaded, and each one's figure is the
 * `FORMAT_VERSION` in its tagged source. The browser preview is not a release: it is one stored
 * copy, served as it was built at the tag `web-frozen` (docs/WEB_VERSION.md), and it wrote
 * [BROWSER_PREVIEW_FORMAT], a format the development line passed through between two releases. No
 * release opens a preview save, so that reader is told the preview still does and is not sent to
 * the downloads. It is the save from another build a reader is most likely to bring here.
 *
 * Any other format was written between releases by a build of the development line, and no
 * published build opens it. Releases 1.0.0 and 1.0.1 wrote format 2, which is plain JSON with no
 * number to read, so the codec knows it by its first byte instead and it is not in this table.
 *
 * A release adds its own format here in the commit that numbers it (`gradle.properties`). The build
 * being released never reads the entry, since its own format opens; it is for every build after it.
 * A stored preview replaced by one from a later build moves [BROWSER_PREVIEW_FORMAT] the same way.
 */
internal object ReleasedFormats {

    private val releasesByFormat: Map<Int, String> = mapOf(
        3 to "a version from 1.1.0 to 2.0.7",
        10 to "a version from 3.0.0 to 3.0.3",
        12 to "version 3.1.0",
        13 to "version 3.2.0",
        26 to "version 3.3.0"
    )

    /** What the stored browser preview writes: `FORMAT_VERSION` at the tag `web-frozen`. */
    private const val BROWSER_PREVIEW_FORMAT = 20

    /**
     * Why a save in [format] does not open in a build that reads [readable], as the detail of a
     * [SaveProblem.WRONG_VERSION] refusal: who wrote the file, in which format, and where a save
     * like it still opens.
     *
     * Who wrote it is the release when [format] is one a release wrote, the browser preview for
     * [BROWSER_PREVIEW_FORMAT], "a newer build" when the number is past this build's own, and
     * "another build" for anything else. [format] and [readable] are format numbers, and they
     * differ: a save in this build's own format is not refused for its version.
     */
    fun refusalOf(format: Int, readable: Int): String {
        val fromPreview = format == BROWSER_PREVIEW_FORMAT
        val writer = when {
            fromPreview -> "the browser preview"
            else -> releasesByFormat[format] ?: if (format > readable) "a newer build" else "another build"
        }
        val whereItOpens = if (fromPreview) {
            "the preview still opens the saves it wrote"
        } else {
            "every release remains available to download"
        }
        return "$writer wrote it, in format $format, and this build reads only format $readable; " +
            "a save opens in the build that wrote it, and $whereItOpens"
    }
}

/**
 * Thrown inside the codec when a save is refused, carrying which [problem] it was. [LoadOutcome]
 * is how it leaves the codec: a caller never has to catch this to learn why a file did not open.
 */
class WorldFormatException(val problem: SaveProblem, val detail: String) :
    IllegalArgumentException(problem.describe(detail))

/** A refusal as a reader sees it: the kind, and the sentence that explains it. */
data class SaveRefusal(val problem: SaveProblem, val detail: String) {
    val message: String get() = problem.describe(detail)
}

/**
 * What opening a save came to: the world, or the reason it was refused.
 *
 * A cancelled load is neither. It is not caught anywhere on the way here, so it reaches the caller
 * as the cancellation it is instead of as "no such save".
 */
sealed interface LoadOutcome {
    class Loaded(val save: WorldSave) : LoadOutcome
    class Refused(val refusal: SaveRefusal) : LoadOutcome
}
