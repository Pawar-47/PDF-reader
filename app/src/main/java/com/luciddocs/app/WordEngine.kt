package com.luciddocs.app

import android.app.Application
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.poi.hwpf.HWPFDocument
import org.apache.poi.hwpf.usermodel.Paragraph as HwpfParagraph
import org.apache.poi.util.Units
import org.apache.poi.xwpf.usermodel.Document as WordDocument
import org.apache.poi.xwpf.usermodel.IBodyElement
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import org.apache.poi.xwpf.usermodel.UnderlinePatterns
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFNumbering
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFPictureData
import org.apache.poi.xwpf.usermodel.XWPFRun
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.math.BigInteger
import java.util.IdentityHashMap
import kotlin.math.roundToInt

enum class WordAlign { LEFT, CENTER, RIGHT, JUSTIFY }

enum class WordListStyle { NONE, BULLET, NUMBERED }

data class WordRunStyle(
    val text: String,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strike: Boolean,
    val fontSize: Float,
    val color: Int?,
)

/**
 * Identifies a paragraph in the current snapshot. Body paragraphs use row = -1 and paragraphIndex
 * = -1; legacy .doc targets use bodyIndex as the paragraph index.
 */
data class WordParagraphTarget(
    val bodyIndex: Int,
    val row: Int = -1,
    val col: Int = -1,
    val paragraphIndex: Int = -1,
)

data class WordEditStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val fontSize: Float = 12f,
    val color: Int? = null,
    val alignment: WordAlign = WordAlign.LEFT,
    val heading: Int = 0,
    val list: WordListStyle = WordListStyle.NONE,
)

sealed interface WordBlock {
    val key: String

    data class Paragraph(
        override val key: String,
        val target: WordParagraphTarget,
        val runs: List<WordRunStyle>,
        val text: String,
        val alignment: WordAlign,
        val heading: Int,
        val list: WordListStyle,
        val images: List<String>,
    ) : WordBlock

    data class Table(
        override val key: String,
        val bodyIndex: Int,
        val rows: List<List<String>>,
    ) : WordBlock
}

data class WordSnapshot(
    val blocks: List<WordBlock>,
    val images: Map<String, ByteArray>,
    val legacy: Boolean,
)

/**
 * Apache POI-backed Word engine. DOCX uses XWPF (paragraphs, tables, images, run formatting);
 * legacy DOC uses HWPF (text, run formatting, alignment, find/replace). Only edited paragraphs are
 * rewritten; untouched styles, headers, footers and unknown Office parts are preserved.
 */
class WordSession : Closeable {
    private val xwpf: XWPFDocument?
    private val hwpf: HWPFDocument?
    val legacy: Boolean
    private val pictureIds = IdentityHashMap<XWPFPictureData, String>()
    private var nextPicture = 0

    constructor(input: ByteArray) {
        val zip = input.size >= 2 && input[0] == 'P'.code.toByte() && input[1] == 'K'.code.toByte()
        legacy = !zip
        if (zip) {
            xwpf = XWPFDocument(ByteArrayInputStream(input))
            hwpf = null
        } else {
            xwpf = null
            hwpf = HWPFDocument(ByteArrayInputStream(input))
        }
    }

    constructor(file: File) {
        BufferedInputStream(FileInputStream(file), 64 * 1024).use { input ->
            input.mark(4)
            val b0 = input.read()
            val b1 = input.read()
            input.reset()
            val zip = b0 == 'P'.code && b1 == 'K'.code
            legacy = !zip
            if (zip) {
                xwpf = XWPFDocument(input)
                hwpf = null
            } else {
                xwpf = null
                hwpf = HWPFDocument(input)
            }
        }
    }

    @Synchronized
    override fun close() {
        runCatching { xwpf?.close() }
        runCatching { hwpf?.close() }
    }

    @Synchronized
    fun snapshot(): WordSnapshot {
        val images = LinkedHashMap<String, ByteArray>()
        val blocks = mutableListOf<WordBlock>()
        val x = xwpf
        if (x != null) {
            fun imageId(data: XWPFPictureData): String {
                val id = pictureIds.getOrPut(data) { "word-img-${nextPicture++}" }
                if (id !in images) {
                    images[id] = data.data
                }
                return id
            }
            for ((bodyIndex, element) in x.bodyElements.withIndex()) {
                when (element) {
                    is XWPFParagraph -> {
                        val heading = detectHeading(element.style)
                        val fallbackSize = if (heading > 0) headingPointSize(heading) else 12f
                        val runs = mutableListOf<WordRunStyle>()
                        val imageRefs = mutableListOf<String>()
                        for (run in element.runs) {
                            val text = run.text() ?: ""
                            for (picture in run.embeddedPictures) {
                                runCatching { imageId(picture.pictureData) }.getOrNull()?.let { imageRefs += it }
                            }
                            if (text.isNotEmpty()) {
                                runs += WordRunStyle(
                                    text = text,
                                    bold = run.isBold,
                                    italic = run.isItalic,
                                    underline = run.underline != UnderlinePatterns.NONE,
                                    strike = run.isStrikeThrough,
                                    fontSize = (run.fontSizeAsDouble ?: fallbackSize.toDouble()).toFloat().takeIf { it > 0f } ?: fallbackSize,
                                    color = parseWordColor(run.color),
                                )
                            }
                        }
                        val plain = element.text ?: runs.joinToString("") { it.text }
                        blocks += WordBlock.Paragraph(
                            key = "body-$bodyIndex",
                            target = WordParagraphTarget(bodyIndex),
                            runs = runs,
                            text = plain,
                            alignment = xwpfAlignment(element.alignment),
                            heading = heading,
                            list = xwpfListStyle(element, plain),
                            images = imageRefs,
                        )
                    }
                    is XWPFTable -> {
                        blocks += WordBlock.Table(
                            key = "table-$bodyIndex",
                            bodyIndex = bodyIndex,
                            rows = element.rows.map { row -> row.tableCells.map { it.text.orEmpty() } },
                        )
                    }
                }
            }
        } else {
            val legacyDoc = hwpf ?: error("The document is not loaded.")
            val range = legacyDoc.range
            for (index in 0 until range.numParagraphs()) {
                val paragraph = range.getParagraph(index)
                val heading = runCatching {
                    val level = paragraph.lvl
                    if (level in 1..8) level.coerceAtMost(4) else detectHeading(legacyDoc.styleSheet.getStyleDescription(paragraph.styleIndex.toInt())?.name)
                }.getOrDefault(0)
                val fallbackSize = if (heading > 0) headingPointSize(heading) else 12f
                val runs = mutableListOf<WordRunStyle>()
                val original = paragraph.text().orEmpty()
                for (r in 0 until paragraph.numCharacterRuns()) {
                    val run = paragraph.getCharacterRun(r) ?: continue
                    val text = cleanLegacyText(run.text().orEmpty())
                    if (text.isEmpty()) continue
                    val color = run.ico24.takeIf { it != 0 }?.let { (0xFF000000L or (it.toLong() and 0xFFFFFFL)).toInt() }
                    val size = (run.fontSize / 2f).takeIf { it > 0f } ?: fallbackSize
                    runs += WordRunStyle(
                        text = text,
                        bold = run.isBold,
                        italic = run.isItalic,
                        underline = run.underlineCode != 0,
                        strike = run.isStrikeThrough,
                        fontSize = size,
                        color = color,
                    )
                }
                val plain = cleanLegacyText(original)
                val align = when (paragraph.justification) {
                    1 -> WordAlign.CENTER
                    2 -> WordAlign.RIGHT
                    3 -> WordAlign.JUSTIFY
                    else -> WordAlign.LEFT
                }
                blocks += WordBlock.Paragraph(
                    key = "legacy-$index",
                    target = WordParagraphTarget(bodyIndex = index),
                    runs = runs,
                    text = plain,
                    alignment = align,
                    heading = heading,
                    list = prefixListStyle(plain),
                    images = emptyList(),
                )
            }
        }
        return WordSnapshot(blocks, images, legacy)
    }

    @Synchronized
    fun updateParagraph(target: WordParagraphTarget, text: String, style: WordEditStyle) {
        if (legacy) updateLegacyParagraph(target, text, style) else updateXwpfParagraph(target, text, style)
    }

    private fun updateXwpfParagraph(target: WordParagraphTarget, text: String, style: WordEditStyle) {
        val doc = xwpf ?: error("This is not a DOCX document.")
        val paragraph = findXwpfParagraph(doc, target) ?: error("The paragraph is no longer available.")
        // Real numbering supplies the marker itself, so text that carried a manual prefix loses it.
        val finalText = if (style.list != WordListStyle.NONE) stripListPrefix(text) else text

        while (paragraph.runs.isNotEmpty()) paragraph.removeRun(0)
        val run = paragraph.createRun()
        run.setText(finalText, 0)
        applyXwpfRunStyle(run, style)
        paragraph.alignment = xwpfAlignmentValue(style.alignment)
        applyXwpfList(doc, paragraph, style.list)

        if (style.heading > 0) {
            val styleId = "Heading${style.heading}"
            if (hasWordStyle(doc, styleId)) paragraph.style = styleId else clearParagraphStyle(paragraph)
        } else {
            val current = paragraph.style
            if (current != null && detectHeading(current) > 0) clearParagraphStyle(paragraph)
        }
    }

    private fun clearParagraphStyle(paragraph: XWPFParagraph) {
        runCatching {
            val properties = paragraph.ctp.pPr
            if (properties != null && properties.isSetPStyle()) properties.unsetPStyle()
        }
    }

    private fun updateLegacyParagraph(target: WordParagraphTarget, text: String, style: WordEditStyle) {
        val doc = hwpf ?: error("This is not a legacy DOC document.")
        val originalParagraph = doc.range.getParagraph(target.bodyIndex)
        val originalRaw = originalParagraph.text().orEmpty()
        val originalContent = cleanLegacyText(originalRaw)
        var finalText = text
        // Legacy .doc has no editable numbering definitions here, so list markers stay as plain prefixes.
        when (style.list) {
            WordListStyle.BULLET -> finalText = "• ${stripListPrefix(finalText)}"
            WordListStyle.NUMBERED -> finalText = "1. ${stripListPrefix(finalText)}"
            WordListStyle.NONE -> finalText = finalText.removePrefix("• ").replace(NUMBERED_LIST_REGEX, "")
        }
        if (finalText != originalContent) {
            if (originalContent.isEmpty()) {
                originalParagraph.insertBefore(finalText)
            } else {
                val at = originalRaw.indexOf(originalContent).coerceAtLeast(0)
                originalParagraph.replaceText(originalContent, finalText, at)
            }
        }
        val fresh = doc.range.getParagraph(target.bodyIndex)
        fresh.setJustification(
            when (style.alignment) {
                WordAlign.LEFT -> 0
                WordAlign.CENTER -> 1
                WordAlign.RIGHT -> 2
                WordAlign.JUSTIFY -> 3
            }.toByte(),
        )
        val size = effectiveFontSize(style)
        for (index in 0 until fresh.numCharacterRuns()) {
            val run = fresh.getCharacterRun(index) ?: continue
            run.isBold = style.bold || style.heading > 0
            run.isItalic = style.italic
            run.isStrikeThrough = style.strike
            run.setUnderlineCode(if (style.underline) 1 else 0)
            run.setFontSize((size * 2f).roundToInt().coerceAtLeast(2))
            style.color?.let { run.ico24 = it and 0xFFFFFF }
        }
    }

    private fun applyXwpfRunStyle(run: XWPFRun, style: WordEditStyle) {
        run.isBold = style.bold || style.heading > 0
        run.isItalic = style.italic
        run.isStrikeThrough = style.strike
        run.underline = if (style.underline) UnderlinePatterns.SINGLE else UnderlinePatterns.NONE
        run.setFontSize(effectiveFontSize(style).toDouble())
        style.color?.let { run.color = String.format("%06X", it and 0xFFFFFF) }
    }

    @Synchronized
    fun setCellText(bodyIndex: Int, row: Int, col: Int, text: String) {
        val doc = xwpf ?: error("Table cells can only be edited in .docx documents.")
        val table = doc.bodyElements.getOrNull(bodyIndex) as? XWPFTable ?: error("The table is no longer available.")
        val cell = table.rows.getOrNull(row)?.tableCells?.getOrNull(col) ?: error("The table cell is no longer available.")
        val paragraphs = cell.paragraphs
        val first = paragraphs.firstOrNull() ?: cell.addParagraph()
        while (first.runs.isNotEmpty()) first.removeRun(0)
        first.createRun().setText(text, 0)
        for (index in 1 until cell.paragraphs.size) {
            val extra = cell.paragraphs[index]
            while (extra.runs.isNotEmpty()) extra.removeRun(0)
        }
    }

    @Synchronized
    fun addParagraph(text: String, style: WordEditStyle) {
        val doc = xwpf ?: error("Adding paragraphs is only available for .docx documents. Legacy .doc editing keeps the existing paragraph structure.")
        val paragraph = doc.createParagraph()
        val run = paragraph.createRun()
        val finalText = if (style.list == WordListStyle.NONE) text else stripListPrefix(text)
        run.setText(finalText, 0)
        applyXwpfRunStyle(run, style)
        paragraph.alignment = xwpfAlignmentValue(style.alignment)
        applyXwpfList(doc, paragraph, style.list)
        if (style.heading > 0) {
            val styleId = "Heading${style.heading}"
            if (hasWordStyle(doc, styleId)) paragraph.style = styleId
        }
    }

    /** Documents saved without a styles part expose no XWPFStyles, so heading styles must be probed defensively. */
    private fun hasWordStyle(doc: XWPFDocument, styleId: String): Boolean =
        runCatching { doc.styles?.getStyle(styleId) != null }.getOrDefault(false)

    /** Gives a DOCX paragraph a real Word list definition (w:numPr) instead of typed bullet characters. */
    private fun applyXwpfList(doc: XWPFDocument, paragraph: XWPFParagraph, style: WordListStyle) {
        if (style == WordListStyle.NONE) {
            val properties = paragraph.ctp.pPr
            if (properties != null && properties.isSetNumPr()) properties.unsetNumPr()
            return
        }
        val ordered = style == WordListStyle.NUMBERED
        val numbering = doc.createNumbering()
        val numId = findListNumbering(numbering, ordered) ?: createListNumbering(numbering, ordered)
        paragraph.setNumID(numId)
        paragraph.setNumILvl(BigInteger.ZERO)
    }

    private fun findListNumbering(numbering: XWPFNumbering, ordered: Boolean): BigInteger? {
        val marker = if (ordered) "decimal" else "bullet"
        for (num in numbering.nums) {
            val numId = runCatching { num.ctNum.numId }.getOrNull() ?: continue
            val abstractId = runCatching { numbering.getAbstractNumID(numId) }.getOrNull() ?: continue
            val abstractNum = runCatching { numbering.getAbstractNum(abstractId) }.getOrNull() ?: continue
            val xml = runCatching { abstractNum.abstractNum.xmlText() }.getOrNull() ?: continue
            if (xml.contains("w:val=\"$marker\"")) return numId
        }
        return null
    }

    private fun createListNumbering(numbering: XWPFNumbering, ordered: Boolean): BigInteger {
        val format = if (ordered) "decimal" else "bullet"
        val text = if (ordered) "%1." else "\u2022"
        val xml = "<w:abstractNum xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" w:abstractNumId=\"0\">" +
            "<w:multiLevelType w:val=\"singleLevel\"/>" +
            "<w:lvl w:ilvl=\"0\"><w:start w:val=\"1\"/><w:numFmt w:val=\"$format\"/>" +
            "<w:lvlText w:val=\"$text\"/><w:lvlJc w:val=\"left\"/>" +
            "<w:pPr><w:ind w:left=\"720\" w:hanging=\"360\"/></w:pPr></w:lvl></w:abstractNum>"
        val abstractNum = CTAbstractNum.Factory.parse(xml)
        val abstractId = numbering.addAbstractNum(XWPFAbstractNum(abstractNum))
        return numbering.addNum(abstractId)
    }

    @Synchronized
    fun insertTable(target: WordParagraphTarget?, rows: Int, cols: Int) {
        val doc = xwpf ?: error("Tables can only be inserted in .docx documents.")
        val table = doc.createTable(rows.coerceIn(1, 30), cols.coerceIn(1, 8))
        val anchor = target?.takeIf { it.row < 0 }?.let { findXwpfParagraph(doc, it) }
        if (anchor != null) moveTableAfterParagraph(doc, table, anchor)
    }

    /** Moves the freshly appended table XML behind the anchor paragraph and mirrors that in POI's body list. */
    private fun moveTableAfterParagraph(doc: XWPFDocument, table: XWPFTable, anchor: XWPFParagraph) {
        val destination = anchor.ctp.newCursor()
        try {
            destination.toEndToken()
            destination.toNextToken()
            table.ctTbl.newCursor().use { source -> source.moveXml(destination) }
        } finally {
            destination.close()
        }
        runCatching {
            val field = XWPFDocument::class.java.getDeclaredField("bodyElements")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val bodyElements = field.get(doc) as MutableList<IBodyElement>
            val anchorIndex = bodyElements.indexOfFirst { it === anchor }
            bodyElements.remove(table)
            if (anchorIndex >= 0) bodyElements.add(anchorIndex + 1, table) else bodyElements.add(table)
        }
    }

    @Synchronized
    fun addTableRow(bodyIndex: Int, afterRow: Int) {
        val table = tableAt(bodyIndex)
        val columns = table.rows.firstOrNull()?.tableCells?.size ?: 1
        val position = (afterRow + 1).coerceIn(0, table.rows.size)
        val row = table.insertNewTableRow(position) ?: error("The row could not be added.")
        repeat(columns) { row.createCell() }
    }

    @Synchronized
    fun removeTableRow(bodyIndex: Int, rowIndex: Int) {
        val table = tableAt(bodyIndex)
        if (table.rows.size <= 1) error("A table must keep at least one row.")
        table.removeRow(rowIndex.coerceIn(0, table.rows.size - 1))
    }

    @Synchronized
    fun addTableColumn(bodyIndex: Int) {
        val table = tableAt(bodyIndex)
        val columns = table.rows.firstOrNull()?.tableCells?.size ?: 0
        if (columns >= 8) error("A table can have at most 8 columns here.")
        table.addNewCol()
    }

    @Synchronized
    fun removeTableColumn(bodyIndex: Int, colIndex: Int) {
        val table = tableAt(bodyIndex)
        val columns = table.rows.firstOrNull()?.tableCells?.size ?: 0
        if (columns <= 1) error("A table must keep at least one column.")
        val column = colIndex.coerceIn(0, columns - 1)
        for (row in table.rows) row.removeCell(column)
    }

    private fun tableAt(bodyIndex: Int): XWPFTable {
        val doc = xwpf ?: error("Tables can only be edited in .docx documents.")
        return doc.bodyElements.getOrNull(bodyIndex) as? XWPFTable ?: error("The table is no longer available.")
    }

    @Synchronized
    fun deleteParagraph(target: WordParagraphTarget) {
        if (target.row >= 0) error("Use the table cell editor to clear a cell.")
        if (legacy) {
            val doc = hwpf ?: error("The document is not loaded.")
            if (doc.range.numParagraphs() <= 1) error("A document must keep at least one paragraph.")
            doc.range.getParagraph(target.bodyIndex).delete()
        } else {
            val doc = xwpf ?: error("The document is not loaded.")
            if (doc.bodyElements.size <= 1) error("A document must keep at least one block.")
            if (target.bodyIndex !in doc.bodyElements.indices) error("The paragraph is no longer available.")
            doc.removeBodyElement(target.bodyIndex)
        }
    }

    @Synchronized
    fun replaceAll(query: String, replacement: String): Int {
        if (query.isEmpty()) return 0
        var total = 0
        val doc = xwpf
        if (doc != null) {
            for (element in doc.bodyElements) {
                when (element) {
                    is XWPFParagraph -> total += replaceInXwpfParagraph(element, query, replacement)
                    is XWPFTable -> for (row in element.rows) for (cell in row.tableCells) {
                        for (paragraph in cell.paragraphs) total += replaceInXwpfParagraph(paragraph, query, replacement)
                    }
                }
            }
        } else if (hwpf != null) {
            val range = hwpf.range
            for (index in 0 until range.numParagraphs()) {
                val paragraph = range.getParagraph(index)
                val original = paragraph.text().orEmpty()
                val positions = mutableListOf<Int>()
                var from = 0
                while (true) {
                    val at = original.indexOf(query, from)
                    if (at < 0) break
                    positions += at
                    from = at + query.length
                }
                for (position in positions.asReversed()) {
                    paragraph.replaceText(query, replacement, position)
                    total++
                }
            }
        }
        return total
    }

    private fun replaceInXwpfParagraph(paragraph: XWPFParagraph, query: String, replacement: String): Int {
        var count = 0
        for (run in paragraph.runs) {
            val old = run.text() ?: ""
            if (old.contains(query)) {
                count += countOccurrences(old, query)
                run.setText(old.replace(query, replacement), 0)
            }
        }
        if (count == 0) {
            val old = paragraph.text ?: ""
            if (old.contains(query)) {
                val runs = paragraph.runs
                if (runs.isNotEmpty()) {
                    count += countOccurrences(old, query)
                    runs[0].setText(old.replace(query, replacement), 0)
                    for (index in 1 until runs.size) runs[index].setText("", 0)
                }
            }
        }
        return count
    }

    @Synchronized
    fun insertImage(target: WordParagraphTarget?, bytes: ByteArray) {
        val doc = xwpf ?: error("Image insertion is available for .docx documents. Legacy .doc images are preserved but cannot be added here.")
        val paragraph = if (target != null) {
            findXwpfParagraph(doc, target) ?: error("The selected paragraph is no longer available.")
        } else {
            doc.paragraphs.lastOrNull() ?: doc.createParagraph()
        }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected image could not be decoded." }
        val widthPt = 330.0
        val heightPt = widthPt * bounds.outHeight / bounds.outWidth
        val cappedHeight = heightPt.coerceAtMost(440.0)
        val cappedWidth = cappedHeight * bounds.outWidth / bounds.outHeight
        val pictureType = when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> WordDocument.PICTURE_TYPE_JPEG
            else -> WordDocument.PICTURE_TYPE_PNG
        }
        paragraph.createRun().addPicture(
            ByteArrayInputStream(bytes),
            pictureType,
            if (pictureType == WordDocument.PICTURE_TYPE_JPEG) "lucid-image.jpg" else "lucid-image.png",
            Units.toEMU(cappedWidth),
            Units.toEMU(cappedHeight),
        )
    }

    @Synchronized
    fun bytes(): ByteArray {
        val output = ByteArrayOutputStream()
        if (xwpf != null) xwpf.write(output) else hwpf?.write(output)
        return output.toByteArray()
    }

    private fun findXwpfParagraph(doc: XWPFDocument, target: WordParagraphTarget): XWPFParagraph? {
        return if (target.row < 0) {
            doc.bodyElements.getOrNull(target.bodyIndex) as? XWPFParagraph
        } else {
            val table = doc.bodyElements.getOrNull(target.bodyIndex) as? XWPFTable ?: return null
            val cell = table.rows.getOrNull(target.row)?.tableCells?.getOrNull(target.col) ?: return null
            val index = target.paragraphIndex.takeIf { it >= 0 } ?: 0
            cell.paragraphs.getOrNull(index) ?: cell.paragraphs.firstOrNull()
        }
    }

    private fun effectiveFontSize(style: WordEditStyle): Float {
        return if (style.heading > 0 && style.fontSize <= 12.1f) headingPointSize(style.heading) else style.fontSize
    }

    private fun cleanLegacyText(raw: String): String {
        return raw.replace('\u000b', '\n')
            .replace("\u0007", "")
            .trimEnd { it == '\r' || it == '\n' || it == '\u000c' }
    }

    private fun countOccurrences(text: String, term: String): Int {
        if (term.isEmpty()) return 0
        var count = 0
        var from = 0
        while (true) {
            val at = text.indexOf(term, from)
            if (at < 0) break
            count++
            from = at + term.length
        }
        return count
    }

    private companion object {
        val STRIP_LIST_REGEX = Regex("^\\d+[.)]\\s+")
        val NUMBERED_LIST_REGEX = Regex("^\\s*\\d+[.)]\\s+")
        val HEADING_DIGIT_REGEX = Regex("([1-9])")

        fun stripListPrefix(text: String): String =
            text.trimStart().removePrefix("• ").replace(STRIP_LIST_REGEX, "")

        fun prefixListStyle(text: String): WordListStyle = when {
            text.trimStart().startsWith("• ") -> WordListStyle.BULLET
            NUMBERED_LIST_REGEX.containsMatchIn(text) -> WordListStyle.NUMBERED
            else -> WordListStyle.NONE
        }

        fun xwpfListStyle(paragraph: XWPFParagraph, text: String): WordListStyle {
            val numId = runCatching { paragraph.numID }.getOrNull() ?: return prefixListStyle(text)
            if (numId == BigInteger.ZERO) return prefixListStyle(text)
            val format = runCatching { paragraph.numFmt }.getOrNull()
            return if (format == null || format.contains("bullet", ignoreCase = true)) WordListStyle.BULLET else WordListStyle.NUMBERED
        }

        fun parseWordColor(value: String?): Int? {
            if (value.isNullOrBlank() || value.equals("auto", true)) return null
            val hex = value.removePrefix("#")
            if (hex.length != 6) return null
            return runCatching { (0xFF000000L or hex.toLong(16)).toInt() }.getOrNull()
        }

        fun detectHeading(style: String?): Int {
            if (style.isNullOrBlank()) return 0
            val lower = style.lowercase()
            if ("heading" in lower || "überschrift" in lower || "título" in lower || "titolo" in lower) {
                val digit = HEADING_DIGIT_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
                return (digit ?: 1).coerceIn(1, 4)
            }
            if (lower == "title" || lower == "titel" || lower == "titre") return 1
            return 0
        }

        fun headingPointSize(level: Int): Float = when (level) {
            1 -> 18f
            2 -> 15f
            3 -> 13f
            else -> 12f
        }

        fun xwpfAlignment(alignment: ParagraphAlignment?): WordAlign = when (alignment) {
            ParagraphAlignment.CENTER -> WordAlign.CENTER
            ParagraphAlignment.RIGHT -> WordAlign.RIGHT
            ParagraphAlignment.BOTH, ParagraphAlignment.DISTRIBUTE -> WordAlign.JUSTIFY
            else -> WordAlign.LEFT
        }

        fun xwpfAlignmentValue(alignment: WordAlign): ParagraphAlignment = when (alignment) {
            WordAlign.LEFT -> ParagraphAlignment.LEFT
            WordAlign.CENTER -> ParagraphAlignment.CENTER
            WordAlign.RIGHT -> ParagraphAlignment.RIGHT
            WordAlign.JUSTIFY -> ParagraphAlignment.BOTH
        }
    }
}

class WordViewModelFactory(
    private val app: Application,
    private val file: File,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = WordViewModel(app, file) as T
}

class WordViewModel(app: Application, private val file: File) : AndroidViewModel(app) {
    private var session: WordSession? = null
    private val imageCache = object : LruCache<String, ImageBitmap>(
        ((Runtime.getRuntime().maxMemory() / 16L).coerceIn(8L * 1024L * 1024L, 24L * 1024L * 1024L)).toInt(),
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var snapshot by mutableStateOf<WordSnapshot?>(null)
        private set
    var dirty by mutableStateOf(false)
        private set

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val loaded = WordSession(file)
                    loaded to loaded.snapshot()
                }
            }
            result.onSuccess { (loaded, snap) ->
                session = loaded
                snapshot = snap
                loading = false
            }.onFailure { throwable ->
                loading = false
                error = throwable.message ?: "The Word document could not be opened."
            }
        }
    }

    fun cachedImage(id: String): ImageBitmap? = imageCache.get(id)

    suspend fun decodeImage(id: String, bytes: ByteArray): ImageBitmap? {
        imageCache.get(id)?.let { return it }
        val decoded = withContext(Dispatchers.Default) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.also { it.prepareToDraw() }?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) imageCache.put(id, decoded)
        return decoded
    }

    override fun onCleared() {
        session?.close()
        session = null
        imageCache.evictAll()
        super.onCleared()
    }

    suspend fun exportBytes(): ByteArray {
        val loaded = session ?: error("The Word document is not loaded.")
        return withContext(Dispatchers.IO) { loaded.bytes() }
    }

    fun markSaved() {
        dirty = false
    }

    private fun mutate(
        success: String,
        onMessage: (String) -> Unit,
        block: (WordSession) -> Unit,
    ) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    block(loaded)
                    loaded.snapshot()
                }
            }
            result.onSuccess { updated ->
                snapshot = updated
                dirty = true
                if (success.isNotBlank()) onMessage(success)
            }.onFailure { onMessage("Could not edit Word document: ${it.message ?: "unknown error"}") }
        }
    }

    fun updateParagraph(target: WordParagraphTarget, text: String, style: WordEditStyle, onMessage: (String) -> Unit) =
        mutate("Paragraph updated. Save to keep the change.", onMessage) { it.updateParagraph(target, text, style) }

    fun addParagraph(text: String, style: WordEditStyle, onMessage: (String) -> Unit) =
        mutate("Paragraph added at the end of the document.", onMessage) { it.addParagraph(text, style) }

    fun deleteParagraph(target: WordParagraphTarget, onMessage: (String) -> Unit) =
        mutate("Paragraph deleted.", onMessage) { it.deleteParagraph(target) }

    fun setCellText(bodyIndex: Int, row: Int, col: Int, text: String, onMessage: (String) -> Unit) =
        mutate("Table cell updated.", onMessage) { it.setCellText(bodyIndex, row, col, text) }

    fun insertTable(target: WordParagraphTarget?, rows: Int, cols: Int, onMessage: (String) -> Unit) =
        mutate("Table inserted.", onMessage) { it.insertTable(target, rows, cols) }

    fun addTableRow(bodyIndex: Int, afterRow: Int, onMessage: (String) -> Unit) =
        mutate("Row added below.", onMessage) { it.addTableRow(bodyIndex, afterRow) }

    fun removeTableRow(bodyIndex: Int, rowIndex: Int, onMessage: (String) -> Unit) =
        mutate("Row deleted.", onMessage) { it.removeTableRow(bodyIndex, rowIndex) }

    fun addTableColumn(bodyIndex: Int, onMessage: (String) -> Unit) =
        mutate("Column added.", onMessage) { it.addTableColumn(bodyIndex) }

    fun removeTableColumn(bodyIndex: Int, colIndex: Int, onMessage: (String) -> Unit) =
        mutate("Column deleted.", onMessage) { it.removeTableColumn(bodyIndex, colIndex) }

    fun replaceAll(query: String, replacement: String, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val count = loaded.replaceAll(query, replacement)
                    count to loaded.snapshot()
                }
            }
            result.onSuccess { (count, updated) ->
                if (count > 0) {
                    snapshot = updated
                    dirty = true
                    onMessage("Replaced $count ${if (count == 1) "occurrence" else "occurrences"}.")
                } else {
                    onMessage("No matches found.")
                }
            }.onFailure { onMessage("Could not replace text: ${it.message ?: "unknown error"}") }
        }
    }

    fun insertImage(target: WordParagraphTarget?, bytes: ByteArray, onMessage: (String) -> Unit) =
        mutate("Image inserted into the document.", onMessage) { it.insertImage(target, bytes) }
}
