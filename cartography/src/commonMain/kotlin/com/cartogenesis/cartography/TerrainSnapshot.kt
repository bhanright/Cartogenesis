package com.cartogenesis.cartography

import com.cartogenesis.worldgen.model.FloatField
import com.cartogenesis.worldgen.pipeline.ErosionAccelerator
import com.cartogenesis.worldgen.pipeline.ErosionResult
import com.cartogenesis.worldgen.pipeline.ThermalLimits
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.Serializable

/**
 * The erosion stage's result, taken after the stage: the eroded heights and everything the stage
 * hands the sea stage beside them.
 *
 * **Unused by the application, and kept deliberately.** A save carries every stage of the world,
 * so nothing needs one to reopen a world, and since format 14 a save has no field to carry one in:
 * the empty field it had was a way for a crafted file to replace a world's terrain, and it went.
 * What remains is the seam [StoredTerrain] replays one through, which `TerrainSnapshotTest` keeps
 * honest for the day a caller has a snapshot to give. Nothing writes one to a file, so its shape
 * is not a save format's and moves without one.
 *
 * What it is *for*: every stage is deterministic on the CPU, so a seed and a config would pin a
 * world down — but the erosion sweeps round differently on a graphics card, and differently again
 * on another card, and a world should not change under the reader because the hardware did. The
 * difference is six parts in a million of the elevation range, which moved no coastline cell, no
 * river and no border on the machine it was measured on; "very small" is still not "none". The
 * cost of pinning it is four bytes a cell for each of the three fields, base64'd wherever it
 * travels.
 *
 * Three fields and not one, because the heights alone do not rebuild the world: the sea stage lays
 * the sediment the rounds delivered before it stands the water, and a replay that had only the
 * heights ran the rounds again on finished ground and delivered elsewhere (docs/DESIGN_LEDGER.md,
 * SN1).
 *
 * One stage does not pin a whole world any more. Erosion is no longer the last stage a graphics
 * card touches: the ice sheet and the ocean's solve can run on one after it, so a world made with
 * acceleration on is pinned only by carrying those stages too, which is what a save does.
 */
@Serializable
data class TerrainSnapshot(
    val width: Int,
    val height: Int,
    /** [ErosionResult.height]: base64 of the raw float bits, little-endian, one per cell in row-major order. */
    val data: String,
    /** [ErosionResult.seaDeliveryMetres], encoded as [data] is; null where the stage laid none. */
    val seaDeliveryMetres: String?,
    /** [ErosionResult.lakeDeliveryMetres], encoded as [data] is; null where the stage laid none. */
    val lakeDeliveryMetres: String?,
    /**
     * [ErosionResult.provisionalOceanShare], 0..1, by its raw float bits, as the fields are: no
     * decimal rendering stands between the share that was taken and the share that is restored.
     */
    val provisionalOceanShareBits: Int
) {

    /**
     * The heights, one per cell of [width] by [height], row-major.
     *
     * Throws [IllegalArgumentException] unless the grid is a real one and [data] holds exactly four
     * bytes for each of its cells: a snapshot that disagrees with its own dimensions is not a
     * shorter terrain, it is not this terrain at all.
     */
    fun decode(): FloatArray = decodeCells(data, "heights")

    /**
     * The erosion stage as it was taken, on fresh arrays: each field decoded and held to the grid
     * as [decode] holds the heights. [ErosionResult.sweptOnDevice] is false, because nothing swept
     * anywhere; it is a fact about a run and not about the world.
     */
    fun restore(): ErosionResult = ErosionResult(
        height = FloatField(width, height, decode()),
        seaDeliveryMetres = seaDeliveryMetres?.let { FloatField(width, height, decodeCells(it, "sea delivery")) },
        lakeDeliveryMetres = lakeDeliveryMetres?.let { FloatField(width, height, decodeCells(it, "lake delivery")) },
        provisionalOceanShare = Float.fromBits(provisionalOceanShareBits)
    )

    private fun decodeCells(text: String, field: String): FloatArray {
        require(width > 0 && height > 0) { "a snapshot of $width by $height cells" }
        val expectedBytes = width.toLong() * height * BYTES_PER_FLOAT
        require(expectedBytes <= Int.MAX_VALUE) { "a snapshot of $width by $height cells is larger than an array" }
        val bytes = decodeBase64(text)
        require(bytes.size.toLong() == expectedBytes) {
            "a $width by $height snapshot's $field hold ${bytes.size} bytes where they need $expectedBytes"
        }
        return FloatArray(width * height) { cell ->
            val at = cell * BYTES_PER_FLOAT
            Float.fromBits(
                (bytes[at].toInt() and 0xFF) or
                    ((bytes[at + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[at + 2].toInt() and 0xFF) shl 16) or
                    ((bytes[at + 3].toInt() and 0xFF) shl 24)
            )
        }
    }

    companion object {
        /** A float is four bytes, little-endian, and each field is that many bytes a cell. */
        private const val BYTES_PER_FLOAT = 4

        /** A snapshot of [erosion], whose fields are one per cell of its height field's grid. */
        fun of(erosion: ErosionResult): TerrainSnapshot {
            val heights = erosion.height
            return TerrainSnapshot(
                width = heights.width,
                height = heights.height,
                data = encodeCells(heights.data),
                seaDeliveryMetres = erosion.seaDeliveryMetres?.let { encodeCells(it.data) },
                lakeDeliveryMetres = erosion.lakeDeliveryMetres?.let { encodeCells(it.data) },
                provisionalOceanShareBits = erosion.provisionalOceanShare.toRawBits()
            )
        }

        private fun encodeCells(values: FloatArray): String {
            val bytes = ByteArray(values.size * BYTES_PER_FLOAT)
            for (cell in values.indices) {
                val bits = values[cell].toRawBits()
                val at = cell * BYTES_PER_FLOAT
                bytes[at] = (bits and 0xFF).toByte()
                bytes[at + 1] = ((bits shr 8) and 0xFF).toByte()
                bytes[at + 2] = ((bits shr 16) and 0xFF).toByte()
                bytes[at + 3] = ((bits shr 24) and 0xFF).toByte()
            }
            return encodeBase64(bytes)
        }

        @OptIn(ExperimentalEncodingApi::class)
        private fun encodeBase64(bytes: ByteArray): String = Base64.encode(bytes)

        @OptIn(ExperimentalEncodingApi::class)
        private fun decodeBase64(text: String): ByteArray = Base64.decode(text)
    }
}

/**
 * Replays a stored erosion stage instead of computing one.
 *
 * It arrives through the same seam an accelerator does, which is exactly right: from the engine's
 * point of view "the graphics card produced this" and "this was recorded earlier" are the same
 * kind of answer, and both are reasons the CPU should not recompute it. See [TerrainSnapshot] for
 * why nothing currently has one to replay.
 *
 * It answers [recordedStage], the whole stage, and sweeps nothing: handed back as a thermal batch
 * the record had the rounds run again over it. Returns null for any grid the snapshot was not
 * taken at, so exporting at a larger size falls through to generating properly rather than trying
 * to stretch what was stored.
 */
class StoredTerrain(private val snapshot: TerrainSnapshot) : ErosionAccelerator {

    override val name: String get() = "a stored erosion stage"

    override suspend fun recordedStage(width: Int, height: Int): ErosionResult? =
        if (width == snapshot.width && height == snapshot.height) snapshot.restore() else null

    override suspend fun erode(
        width: Int,
        height: Int,
        heights: FloatArray,
        limits: ThermalLimits,
        passes: Int,
        rate: Float
    ): FloatArray? = null
}
