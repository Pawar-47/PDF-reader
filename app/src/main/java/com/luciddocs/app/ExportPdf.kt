package com.luciddocs.app

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Approximate on-device PDF export for Word, PowerPoint, Excel and EPUB documents. Text is written
 * with the embedded Lucid Sans font so the result is searchable and stays offline. Complex layouts,
 * columns, images, charts, shapes and exact pagination are simplified into a readable flow.
 */
object DocumentPdfExporter {
    private val accent = floatArrayOf(0.11f, 0.37f, 0.33f)
    private val muted = floatArrayOf(0.42f, 0.45f, 0.43f)

    fun export(kind: DocumentKind, bytes: ByteArray, fontBytes: ByteArray): ByteArray {
        PDDocument().use { document ->
            val font = PDType0Font.load(document, ByteArrayInputStream(fontBytes))
            val layout = PdfLayout(document, font)
            try {
                when (kind) {
                    DocumentKind.WORD -> layoutWord(layout, bytes)
                    DocumentKind.POWERPOINT -> layoutSlides(layout, bytes)
                    DocumentKind.EXCEL -> layoutSheets(layout, bytes)
                    DocumentKind.EPUB -> layoutEpub(layout, bytes)
                    else -> error("Export as PDF is available for Word, PowerPoint, Excel and EPUB documents.")
                }
            } finally {
                layout.close()
            }
            val output = ByteArrayOutputStream()
            document.save(output)
            return output.toByteArray()
        }
    }

    private fun layoutWord(layout: PdfLayout, bytes: ByteArray) {
        val snapshot = WordSession(bytes).use { it.snapshot() }
        layout.paragraph("Word document", 20f, color = accent)
        layout.gap(4f)
        var numbered = 0
        for (block in snapshot.blocks) {
            when (block) {
                is WordBlock.Paragraph -> {
                    if (block.list == WordListStyle.NUMBERED) numbered++ else numbered = 0
                    val prefix = when (block.list) {
                        WordListStyle.BULLET -> "\u2022 "
                        WordListStyle.NUMBERED -> "$numbered. "
                        WordListStyle.NONE -> ""
                    }
                    val size = when (block.heading) {
                        1 -> 18f
                        2 -> 15f
                        3 -> 13f
                        else -> 11f
                    }
                    val indent = if (block.list == WordListStyle.NONE) 0f else 18f
                    layout.paragraph(prefix + block.text, size, indent = indent, color = if (block.heading > 0) accent else null)
                    if (block.images.isNotEmpty()) {
                        layout.paragraph("[Image not drawn in this PDF export]", 9f, indent = 12f, color = muted)
                    }
                }
                is WordBlock.Table -> {
                    layout.gap(3f)
                    for (row in block.rows) {
                        val line = row.joinToString("  |  ") { it.replace('\n', ' ') }
                        if (line.isNotBlank()) layout.paragraph(line, 9.5f, spacingAfter = 1.5f)
                    }
                    layout.gap(6f)
                }
            }
        }
    }

    private fun layoutSlides(layout: PdfLayout, bytes: ByteArray) {
        val deck = SlidesSession(bytes).use { it.snapshot() }
        layout.paragraph("Presentation", 20f, color = accent)
        layout.paragraph("One PDF page per slide, text only.", 10f, color = muted)
        deck.slides.forEachIndexed { index, slide ->
            layout.newPage()
            layout.paragraph("Slide ${index + 1}", 18f, color = accent)
            layout.gap(4f)
            var anyText = false
            for (shape in slide.shapes) {
                val text = shape.text.trim()
                if (text.isEmpty()) continue
                anyText = true
                layout.paragraph(text, 13f, indent = 6f)
            }
            if (!anyText) layout.paragraph("(This slide has no text.)", 10f, color = muted)
            if (slide.notes.isNotBlank()) {
                layout.gap(12f)
                layout.paragraph("Speaker notes", 10f, color = accent)
                layout.paragraph(slide.notes, 10f, indent = 6f, color = muted)
            }
        }
    }

    private fun layoutSheets(layout: PdfLayout, bytes: ByteArray) {
        SheetSession(bytes).use { session ->
            val firstSnap = session.snapshot(0, null)
            layout.paragraph("Spreadsheet", 20f, color = accent)
            for ((sheetIndex, name) in firstSnap.sheetNames.withIndex()) {
                if (sheetIndex > 0) layout.newPage()
                layout.paragraph("Sheet: $name", 15f, color = accent)
                layout.gap(4f)
                val snap = if (sheetIndex == 0) {
                    firstSnap
                } else {
                    session.setActiveSheet(sheetIndex)
                    session.snapshot(sheetIndex, null)
                }
                val lastCol = minOf(snap.maxUsedCol, 24)
                var printed = 0
                for (displayRow in snap.rowMap.indices) {
                    val cells = (0..lastCol).map { col -> snap.cells[sheetCellKey(displayRow, col)]?.display.orEmpty() }
                    if (cells.all { it.isBlank() }) continue
                    val line = cells.dropLastWhile { it.isBlank() }.joinToString("  |  ")
                    layout.paragraph(line, 9f, spacingAfter = 1.5f)
                    printed++
                    if (printed >= 2000) {
                        layout.paragraph("(Further rows omitted from this PDF export.)", 9f, color = muted)
                        break
                    }
                }
                if (printed == 0) layout.paragraph("This sheet is empty.", 10f, color = muted)
            }
        }
    }

    private fun layoutEpub(layout: PdfLayout, bytes: ByteArray) {
        val book = EpubSession(bytes).use { it.book }
        layout.paragraph(book.title.ifBlank { "EPUB" }, 22f, color = accent)
        if (book.author.isNotBlank()) layout.paragraph(book.author, 12f, color = muted)
        for (chapter in book.chapters) {
            layout.newPage()
            layout.paragraph(chapter.title.ifBlank { "Chapter ${chapter.index + 1}" }, 18f, color = accent)
            layout.gap(4f)
            for (block in chapter.blocks) {
                when (block.kind) {
                    EpubBlockKind.TITLE -> layout.paragraph(block.text, 16f, color = accent)
                    EpubBlockKind.HEADING -> layout.paragraph(block.text, 14f, color = accent)
                    EpubBlockKind.QUOTE -> layout.paragraph(block.text, 11f, indent = 18f, color = muted)
                    EpubBlockKind.LIST -> layout.paragraph("\u2022 ${block.text}", 11f, indent = 18f)
                    EpubBlockKind.CODE -> layout.paragraph(block.text, 9f, indent = 12f, color = muted)
                    EpubBlockKind.IMAGE -> layout.paragraph(
                        "[Image: ${block.imagePath.orEmpty().substringAfterLast('/')}]",
                        9f,
                        indent = 12f,
                        color = muted,
                    )
                    EpubBlockKind.BODY -> layout.paragraph(block.text, 11f)
                }
            }
        }
    }
}

/** Minimal flowing text layout: A4 pages, wrapped lines and automatic page breaks. */
private class PdfLayout(private val document: PDDocument, private val font: PDType0Font) {
    private var stream: PDPageContentStream? = null
    private var cursorY = PAGE_HEIGHT - MARGIN
    private val glyphWidthCache = HashMap<Int, Float>(256)
    private val hasGlyphCache = HashMap<Int, Boolean>(256)

    fun newPage() {
        stream?.close()
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        stream = PDPageContentStream(document, page)
        cursorY = PAGE_HEIGHT - MARGIN
    }

    fun gap(amount: Float) {
        cursorY -= amount
    }

    fun paragraph(text: String, size: Float, indent: Float = 0f, color: FloatArray? = null, spacingAfter: Float = size * 0.55f) {
        val lines = wrap(text, size, CONTENT_WIDTH - indent)
        if (lines.isEmpty()) {
            gap(size)
            return
        }
        for (line in lines) {
            if (stream == null || cursorY - size * 1.35f < BOTTOM_MARGIN) newPage()
            val current = stream ?: continue
            if (line.isNotEmpty()) {
                current.beginText()
                current.setFont(font, size)
                if (color != null) {
                    current.setNonStrokingColor(color[0], color[1], color[2])
                } else {
                    current.setNonStrokingColor(0.09f, 0.1f, 0.09f)
                }
                current.newLineAtOffset(MARGIN + indent, cursorY - size)
                current.showText(line)
                current.endText()
            }
            cursorY -= size * 1.35f
        }
        cursorY -= spacingAfter
    }

    fun close() {
        stream?.close()
        stream = null
    }

    private fun wrap(text: String, size: Float, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        for (rawLine in text.split('\n')) {
            val clean = sanitize(rawLine)
            if (clean.isBlank()) {
                result += ""
                continue
            }
            var remaining = clean.trimEnd()
            while (remaining.isNotEmpty()) {
                var index = 0
                var width = 0f
                var count = 0
                while (index < remaining.length) {
                    val codePoint = remaining.codePointAt(index)
                    val units = glyphWidthCache.getOrPut(codePoint) {
                        runCatching { font.getStringWidth(String(Character.toChars(codePoint))) }.getOrDefault(500f)
                    }
                    val glyphWidth = units / 1000f * size
                    val advance = Character.charCount(codePoint)
                    if (count > 0 && width + glyphWidth > maxWidth) break
                    width += glyphWidth
                    count += advance
                    index += advance
                }
                if (index >= remaining.length) {
                    result += remaining
                    break
                }
                var cut = index
                val space = remaining.lastIndexOf(' ', startIndex = (cut - 1).coerceAtLeast(0))
                if (space > 0 && space >= cut / 2) cut = space
                val piece = remaining.substring(0, cut).trimEnd()
                if (piece.isNotEmpty()) result += piece
                remaining = remaining.substring(cut).trimStart()
            }
        }
        return result
    }

    private fun sanitize(text: String): String {
        val builder = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            when {
                codePoint == '\t'.code -> builder.append("    ")
                codePoint == 0x00A0 -> builder.append(' ')
                codePoint < 32 -> Unit
                else -> {
                    val supported = hasGlyphCache.getOrPut(codePoint) {
                        runCatching { font.hasGlyph(codePoint) }.getOrDefault(false)
                    }
                    if (supported) builder.appendCodePoint(codePoint) else builder.append('?')
                }
            }
            index += Character.charCount(codePoint)
        }
        return builder.toString()
    }

    private companion object {
        val PAGE_HEIGHT = PDRectangle.A4.height
        const val MARGIN = 48f
        const val BOTTOM_MARGIN = 52f
        val CONTENT_WIDTH = PDRectangle.A4.width - MARGIN * 2f
    }
}
