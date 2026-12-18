package com.cartogenesis.ui

import androidx.compose.ui.graphics.toArgb
import com.cartogenesis.ui.generated.resources.Res
import com.cartogenesis.worldgen.model.MapLabel
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.paragraph.FontCollection
import org.jetbrains.skia.paragraph.Paragraph
import org.jetbrains.skia.paragraph.ParagraphBuilder
import org.jetbrains.skia.paragraph.ParagraphStyle
import org.jetbrains.skia.paragraph.TextStyle
import org.jetbrains.skia.paragraph.TypefaceFontProvider

/**
 * The reader's labels, drawn on a sheet that is leaving the application.
 *
 * In the pane a label is a chip of the interface's own type laid over the map, which no picture
 * written to a file carries with it. Here the same chip is drawn into the sheet: the name in the
 * over-map ink on a chip of the over-map parchment, centered on the point the label marks, which
 * is where the pane puts it.
 *
 * These are a reader's words, in whatever script they were typed, so they are set as type and not
 * in the margin's stroked figures (`Numerals`), which have a glyph for a digit and a compass point
 * and nothing else. The face is the interface's own sans, read from the application's resources so
 * that it is the same on every machine; a script it has no glyphs for falls back to whatever the
 * machine has, as the pane's chip does.
 */
object SheetLabels {

    /**
     * Draws [labels] on [sheet], the whole true-shape sheet of the world they were placed on, each
     * at its own fraction of the sheet's width and height. Does nothing where there are none, so a
     * sheet nobody has written on is the sheet it always was, to the pixel.
     */
    suspend fun draw(sheet: Bitmap, labels: List<MapLabel>) {
        if (labels.isEmpty()) return
        val fonts = fonts()
        val canvas = Canvas(sheet)
        val sheetWidth = sheet.width.toFloat()
        val sheetHeight = sheet.height.toFloat()
        val typeSize = (sheetWidth / TYPE_SIZES_ACROSS_SHEET).coerceAtLeast(SMALLEST_TYPE_PIXELS)
        val padAcross = typeSize * CHIP_PADDING_ACROSS_SHARE
        val padDown = typeSize * CHIP_PADDING_DOWN_SHARE
        val chip = Paint().apply {
            isAntiAlias = true
            mode = PaintMode.FILL
            color = OverMap.ParchmentDim.toArgb()
        }
        labels.forEach { label ->
            val name = paragraph(label.text, typeSize, fonts)
            val chipWidth = name.maxIntrinsicWidth + 2 * padAcross
            val chipHeight = name.height + 2 * padDown
            // Centered on the label's point, and slid back inside the sheet where a name placed
            // near an edge would otherwise run off it.
            val left = (label.x * sheetWidth - chipWidth / 2)
                .coerceIn(0f, (sheetWidth - chipWidth).coerceAtLeast(0f))
            val top = (label.y * sheetHeight - chipHeight / 2)
                .coerceIn(0f, (sheetHeight - chipHeight).coerceAtLeast(0f))
            val corner = typeSize * CHIP_CORNER_SHARE
            canvas.drawRRect(RRect.makeXYWH(left, top, chipWidth, chipHeight, corner), chip)
            name.paint(canvas, left + padAcross, top + padDown)
            name.close()
        }
    }

    /** [text] on one line at [typeSize] pixels, in the over-map ink. */
    private fun paragraph(text: String, typeSize: Float, fonts: FontCollection): Paragraph {
        val style = TextStyle()
            .setColor(OverMap.Ink.toArgb())
            .setFontSize(typeSize)
            .setFontFamilies(arrayOf(FACE_NAME))
        val set = ParagraphBuilder(ParagraphStyle(), fonts)
            .pushStyle(style)
            .addText(text)
            .build()
        set.layout(Float.POSITIVE_INFINITY)
        return set
    }

    /**
     * The faces a label is set in: the interface's sans first, then the machine's own for a script
     * it does not cover. Read once and kept, since the bytes do not change while the program runs.
     */
    @OptIn(ExperimentalResourceApi::class)
    private suspend fun fonts(): FontCollection {
        loaded?.let { return it }
        val face = FontMgr.default.makeFromData(Data.makeFromBytes(Res.readBytes(FACE_RESOURCE)))
        val bundled = TypefaceFontProvider()
        if (face != null) bundled.registerTypeface(face, FACE_NAME)
        val collection = FontCollection()
            .setAssetFontManager(bundled)
            .setDefaultFontManager(FontMgr.default)
        loaded = collection
        return collection
    }

    @kotlin.concurrent.Volatile
    private var loaded: FontCollection? = null

    /** The pane's own label face (`labelLarge`): the interface's sans at its medium weight. */
    private const val FACE_RESOURCE = "font/plex_sans_medium.ttf"

    /** The name the face above is registered and asked for under. */
    private const val FACE_NAME = "Cartogenesis label"

    /**
     * How many times a name's type size goes into the sheet's width.
     *
     * The pane sets a name at 13 pixels on a map it shows about 1,400 pixels wide, a little under
     * a hundred-and-tenth of it; a share of the sheet rather than a count of pixels, as every mark
     * on a printed sheet is, so a name takes the same part of a 1,024 sheet as of an 8,192 one.
     */
    private const val TYPE_SIZES_ACROSS_SHEET = 110f

    /** Below this a name is a smudge, so the smallest sheets get a legible name, not a scaled one. */
    private const val SMALLEST_TYPE_PIXELS = 9f

    /** The chip's air round the name and its corner, as shares of the type size: the pane's 6, 2 and 2 at 13. */
    private const val CHIP_PADDING_ACROSS_SHARE = 6f / 13f
    private const val CHIP_PADDING_DOWN_SHARE = 2f / 13f
    private const val CHIP_CORNER_SHARE = 2f / 13f
}
