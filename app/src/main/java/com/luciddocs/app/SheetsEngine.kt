package com.luciddocs.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellStyle
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.CellValue
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.FormulaEvaluator
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.ss.util.CellReference
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SheetAlign { LEFT, CENTER, RIGHT }

data class SheetCell(
    val display: String,
    val raw: String,
    val isFormula: Boolean,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strike: Boolean,
    val fontSize: Float,
    val textColor: Int?,
    val fillColor: Int?,
    val alignment: SheetAlign,
    val wrapText: Boolean,
    val borders: Boolean,
)

data class SheetFilter(val column: Int, val query: String)

data class SheetSnapshot(
    val sheetIndex: Int,
    val sheetNames: List<String>,
    val cells: Map<Long, SheetCell>,
    val rowMap: List<Int>,
    val colCount: Int,
    val rowHeightsDp: List<Float>,
    val colWidthsDp: List<Float>,
    val maxUsedRow: Int,
    val maxUsedCol: Int,
    val filter: SheetFilter?,
    val truncated: Boolean,
    private val filteredRowLookup: Map<Int, Int> = emptyMap(),
) {
    /** O(1) lookup from actual worksheet row index to display row index, or -1 if hidden. */
    fun displayRowOf(actualRow: Int): Int =
        if (filter == null) {
            if (actualRow in rowMap.indices) actualRow else -1
        } else {
            filteredRowLookup[actualRow] ?: -1
        }
}

data class SheetCellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val fontSize: Float = 11f,
    val textColorIndex: Short = IndexedColors.BLACK1.index,
    val fillColorIndex: Short? = null,
    val alignment: SheetAlign = SheetAlign.LEFT,
    val wrapText: Boolean = false,
    val borders: Boolean = false,
)

data class SheetSearchHit(
    val sheetIndex: Int,
    val sheetName: String,
    val row: Int,
    val col: Int,
    val snippet: String,
)

fun sheetCellKey(row: Int, col: Int): Long = (row.toLong() shl 20) or (col.toLong() and 0xFFFFFL)

/**
 * Apache POI workbook engine. Works identically for legacy XLS (HSSF) and XLSX (XSSF). Cells are
 * read with a bounded snapshot for smooth phone rendering; editing, formulas, styles, sorting,
 * filtering (view-only) and search/replace operate on the real workbook and save through POI.
 */
class SheetSession private constructor(
    private val workbook: Workbook,
) : Closeable {
    constructor(input: ByteArray) : this(openWorkbook(input))
    constructor(file: File) : this(openWorkbook(file))

    private val evaluator: FormulaEvaluator = workbook.creationHelper.createFormulaEvaluator()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    @Synchronized
    fun snapshot(sheetIndex: Int, filter: SheetFilter?): SheetSnapshot {
        val safeIndex = sheetIndex.coerceIn(0, maxOf(0, workbook.numberOfSheets - 1))
        val sheet = workbook.getSheetAt(safeIndex)
        val names = (0 until workbook.numberOfSheets).map { workbook.getSheetName(it) }
        val cells = HashMap<Long, SheetCell>(256)
        val styleCache = HashMap<Short, ResolvedCellStyle>(32)
        val rowMap = ArrayList<Int>(64)
        val rowHeights = ArrayList<Float>(64)
        var filteredLookup: HashMap<Int, Int>? = null
        val lastUsedRow = sheet.lastRowNum
        var maxUsedCol = 0
        var truncated = false
        var storedCount = 0

        fun resolveStyle(style: CellStyle?): ResolvedCellStyle {
            if (style == null) return ResolvedCellStyle.DEFAULT
            val index = style.index
            styleCache[index]?.let { return it }
            val font = runCatching { workbook.getFontAt(style.fontIndex) }.getOrNull()
            val fillIndex = if (style.fillPattern != FillPatternType.NO_FILL) style.fillForegroundColor else null
            val textIndex = font?.let { runCatching { it.color }.getOrNull() }
            val borders = style.borderTop != BorderStyle.NONE ||
                style.borderBottom != BorderStyle.NONE ||
                style.borderLeft != BorderStyle.NONE ||
                style.borderRight != BorderStyle.NONE
            val resolved = ResolvedCellStyle(
                bold = font?.bold ?: false,
                italic = font?.italic ?: false,
                underline = font?.let { fontUnderline(it) } ?: false,
                strike = font?.strikeout ?: false,
                fontSize = (font?.fontHeightInPoints?.toFloat() ?: 11f).coerceIn(6f, 48f),
                textColor = textIndex?.let { indexedArgb(it) },
                fillColor = fillIndex?.let { indexedArgb(it) },
                alignment = when (style.alignment) {
                    HorizontalAlignment.CENTER -> SheetAlign.CENTER
                    HorizontalAlignment.RIGHT -> SheetAlign.RIGHT
                    else -> SheetAlign.LEFT
                },
                wrapText = style.wrapText,
                borders = borders,
                dataFormat = runCatching { style.dataFormatString }.getOrNull().orEmpty(),
            )
            styleCache[index] = resolved
            return resolved
        }

        fun scanRow(actualRow: Int, displayRow: Int) {
            val row = sheet.getRow(actualRow) ?: return
            for (cell in row) {
                val col = cell.columnIndex
                if (col >= MAX_COLS) {
                    truncated = true
                    continue
                }
                if (col > maxUsedCol) maxUsedCol = col
                val resolved = resolveStyle(cell.cellStyle)
                val type = cell.cellType
                if (type == CellType.BLANK && !resolved.hasVisualStyle) continue
                val display = displayValue(cell, resolved.dataFormat)
                if (display.isEmpty() && !resolved.hasVisualStyle) continue
                if (storedCount >= MAX_CELLS) {
                    truncated = true
                    return
                }
                cells[sheetCellKey(displayRow, col)] = SheetCell(
                    display = display,
                    raw = rawInput(cell),
                    isFormula = type == CellType.FORMULA,
                    bold = resolved.bold,
                    italic = resolved.italic,
                    underline = resolved.underline,
                    strike = resolved.strike,
                    fontSize = resolved.fontSize,
                    textColor = resolved.textColor,
                    fillColor = resolved.fillColor,
                    alignment = resolved.alignment,
                    wrapText = resolved.wrapText,
                    borders = resolved.borders,
                )
                storedCount++
            }
        }

        if (filter != null) {
            val lookup = HashMap<Int, Int>()
            filteredLookup = lookup
            rowMap.add(0)
            lookup[0] = 0
            rowHeights.add(heightFor(sheet.getRow(0)))
            if (lastUsedRow >= 1) {
                for (actualRow in 1..lastUsedRow) {
                    if (actualRow >= MAX_ROWS) {
                        truncated = true
                        break
                    }
                    val row = sheet.getRow(actualRow)
                    val cell = row?.getCell(filter.column)
                    val text = if (cell != null) displayValue(cell, resolveStyle(cell.cellStyle).dataFormat) else ""
                    if (text.contains(filter.query, ignoreCase = true)) {
                        val displayRow = rowMap.size
                        rowMap.add(actualRow)
                        lookup[actualRow] = displayRow
                        rowHeights.add(heightFor(row))
                        scanRow(actualRow, displayRow)
                    }
                }
            }
        } else {
            val rows = minOf(MAX_ROWS, maxOf(lastUsedRow + 31, 60))
            for (actualRow in 0 until rows) {
                val displayRow = rowMap.size
                rowMap.add(actualRow)
                val row = sheet.getRow(actualRow)
                rowHeights.add(heightFor(row))
                scanRow(actualRow, displayRow)
            }
            if (lastUsedRow + 1 > MAX_ROWS) truncated = true
        }

        val colCount = minOf(MAX_COLS, maxOf(maxUsedCol + 8, 26))
        val colWidths = List(colCount) { col ->
            val chars = runCatching { sheet.getColumnWidth(col) / 256f }.getOrDefault(8.43f)
            (chars * 8f + 10f).coerceIn(44f, 320f)
        }
        return SheetSnapshot(
            sheetIndex = safeIndex,
            sheetNames = names,
            cells = cells,
            rowMap = rowMap,
            colCount = colCount,
            rowHeightsDp = rowHeights,
            colWidthsDp = colWidths,
            maxUsedRow = lastUsedRow,
            maxUsedCol = maxUsedCol,
            filter = filter,
            truncated = truncated,
            filteredRowLookup = filteredLookup ?: emptyMap(),
        )
    }

    @Synchronized
    fun setCellInput(rowIndex: Int, colIndex: Int, input: String) {
        val sheet = workbook.getSheetAt(activeSheetIndex)
        writeCellInput(cellAt(sheet, rowIndex, colIndex), input)
        recalculate()
    }

    private fun writeCellInput(cell: Cell, input: String) {
        val trimmed = input.trim()
        when {
            trimmed.startsWith("=") -> {
                val formula = trimmed.drop(1)
                require(formula.isNotBlank()) { "Enter a formula after =." }
                cell.setCellFormula(formula)
                evaluator.evaluateFormulaCell(cell)
            }
            trimmed.isEmpty() -> cell.setBlank()
            trimmed.equals("TRUE", ignoreCase = true) -> cell.setCellValue(true)
            trimmed.equals("FALSE", ignoreCase = true) -> cell.setCellValue(false)
            else -> {
                val number = trimmed.toDoubleOrNull()
                if (number != null) cell.setCellValue(number) else cell.setCellValue(input)
            }
        }
    }

    private fun recalculate() {
        workbook.setForceFormulaRecalculation(true)
        evaluator.clearAllCachedResultValues()
    }

    /** Pastes a clipboard grid starting at the anchor cell, recalculating formulas once at the end. */
    @Synchronized
    fun pasteRange(startRow: Int, startCol: Int, values: List<List<String>>): Int {
        val sheet = workbook.getSheetAt(activeSheetIndex)
        var written = 0
        for ((rowOffset, rowValues) in values.withIndex()) {
            val rowIndex = startRow + rowOffset
            if (rowIndex < 0 || rowIndex >= MAX_ROWS) break
            val row = sheet.getRow(rowIndex) ?: sheet.createRow(rowIndex)
            for ((colOffset, value) in rowValues.withIndex()) {
                val colIndex = startCol + colOffset
                if (colIndex < 0 || colIndex >= MAX_COLS) break
                val cell = row.getCell(colIndex) ?: row.createCell(colIndex)
                writeCellInput(cell, value)
                written++
            }
        }
        if (written > 0) recalculate()
        return written
    }

    /** Clears cell contents in a rectangle while keeping the formatting of each cell. */
    @Synchronized
    fun clearRange(firstRow: Int, firstCol: Int, lastRow: Int, lastCol: Int): Int {
        val sheet = workbook.getSheetAt(activeSheetIndex)
        var cleared = 0
        for (rowIndex in firstRow..lastRow) {
            val row = sheet.getRow(rowIndex) ?: continue
            for (colIndex in firstCol..lastCol) {
                val cell = row.getCell(colIndex) ?: continue
                if (cell.cellType == CellType.BLANK) continue
                cell.setBlank()
                cleared++
            }
        }
        if (cleared > 0) recalculate()
        return cleared
    }

    @Synchronized
    fun applyFormatRange(firstRow: Int, firstCol: Int, lastRow: Int, lastCol: Int, style: SheetCellStyle) {
        val count = (lastRow - firstRow + 1) * (lastCol - firstCol + 1)
        require(count <= 600) { "Select up to 600 cells to format at once." }
        val sheet = workbook.getSheetAt(activeSheetIndex)
        val createdByBaseStyle = HashMap<Short, CellStyle>(8)
        for (rowIndex in firstRow..lastRow) {
            val row = sheet.getRow(rowIndex) ?: sheet.createRow(rowIndex)
            for (colIndex in firstCol..lastCol) {
                val cell = row.getCell(colIndex) ?: row.createCell(colIndex)
                val baseStyle = cell.cellStyle
                val key = baseStyle?.index ?: (-1).toShort()
                val styled = createdByBaseStyle.getOrPut(key) { buildStyledCell(baseStyle, style) }
                cell.cellStyle = styled
            }
        }
    }

    @Synchronized
    fun applyFormat(rowIndex: Int, colIndex: Int, style: SheetCellStyle, rowHeightDp: Float?, colWidthDp: Float?) {
        val sheet = workbook.getSheetAt(activeSheetIndex)
        val row = sheet.getRow(rowIndex) ?: sheet.createRow(rowIndex)
        if (rowHeightDp != null) {
            row.heightInPoints = (rowHeightDp / 1.333f).coerceIn(10f, 160f)
        }
        if (colWidthDp != null) {
            val chars = ((colWidthDp - 10f) / 8f).coerceIn(2f, 80f)
            sheet.setColumnWidth(colIndex, (chars * 256f).roundToInt())
        }
        val cell = row.getCell(colIndex) ?: row.createCell(colIndex)
        cell.cellStyle = buildStyledCell(cell.cellStyle, style)
    }

    private fun buildStyledCell(baseStyle: CellStyle?, style: SheetCellStyle): CellStyle {
        val newStyle = workbook.createCellStyle()
        baseStyle?.let { newStyle.cloneStyleFrom(it) }
        val oldFont = baseStyle?.let { runCatching { workbook.getFontAt(it.fontIndex) }.getOrNull() }
        val newFont = workbook.createFont()
        oldFont?.let { existing ->
            runCatching { newFont.setFontName(existing.fontName) }
        }
        val font = newFont
        font.setBold(style.bold)
        font.setItalic(style.italic)
        font.setStrikeout(style.strike)
        font.setFontHeightInPoints(style.fontSize.roundToInt().coerceIn(6, 48).toShort())
        font.setColor(style.textColorIndex)
        setFontUnderline(font, style.underline)
        newStyle.setFont(newFont)
        newStyle.setFillForegroundColor(style.fillColorIndex ?: IndexedColors.WHITE.index)
        newStyle.setFillPattern(if (style.fillColorIndex == null) FillPatternType.NO_FILL else FillPatternType.SOLID_FOREGROUND)
        newStyle.setAlignment(
            when (style.alignment) {
                SheetAlign.LEFT -> HorizontalAlignment.LEFT
                SheetAlign.CENTER -> HorizontalAlignment.CENTER
                SheetAlign.RIGHT -> HorizontalAlignment.RIGHT
            },
        )
        newStyle.wrapText = style.wrapText
        val border = if (style.borders) BorderStyle.THIN else BorderStyle.NONE
        newStyle.borderTop = border
        newStyle.borderBottom = border
        newStyle.borderLeft = border
        newStyle.borderRight = border
        if (style.borders) {
            val borderColor = IndexedColors.GREY_50_PERCENT.index
            newStyle.topBorderColor = borderColor
            newStyle.bottomBorderColor = borderColor
            newStyle.leftBorderColor = borderColor
            newStyle.rightBorderColor = borderColor
        }
        return newStyle
    }

    @Synchronized
    fun sortByColumn(column: Int, ascending: Boolean, keepFirstRowAsHeader: Boolean) {
        val sheet = workbook.getSheetAt(activeSheetIndex)
        val rows = mutableListOf<Int>()
        for (row in sheet) {
            if (rows.size >= MAX_ROWS) break
            rows += row.rowNum
        }
        if (rows.isEmpty()) error("This sheet has no rows to sort.")
        val sortedRows = rows.sorted()
        val startRow = if (keepFirstRowAsHeader && sortedRows.size > 1) 1 else 0
        val dataRows = sortedRows.drop(startRow)
        if (dataRows.size < 2) error("There are too few rows to sort.")
        val comparator = Comparator<Int> { left, right ->
            val leftCell = sheet.getRow(left)?.getCell(column)
            val rightCell = sheet.getRow(right)?.getCell(column)
            val leftText = if (leftCell != null) displayValue(leftCell) else ""
            val rightText = if (rightCell != null) displayValue(rightCell) else ""
            if (leftText.isBlank() && rightText.isBlank()) return@Comparator 0
            if (leftText.isBlank()) return@Comparator if (ascending) 1 else -1
            if (rightText.isBlank()) return@Comparator if (ascending) -1 else 1
            val leftNum = leftText.toDoubleOrNull()
            val rightNum = rightText.toDoubleOrNull()
            val order = if (leftNum != null && rightNum != null) leftNum.compareTo(rightNum) else leftText.compareTo(rightText, ignoreCase = true)
            if (ascending) order else -order
        }
        val newlyOrdered = dataRows.sortedWith(comparator)
        if (newlyOrdered == dataRows) return

        val capturedRows = HashMap<Int, CapturedRow>()
        for (rowIndex in dataRows) {
            val row = sheet.getRow(rowIndex) ?: continue
            val cells = row.mapNotNull { cell ->
                val snap = cellSnapshot(cell)
                if (snap != null || cell.cellStyle != null) CapturedCell(cell.columnIndex, rawInput(cell), cell.cellStyle) else null
            }
            capturedRows[rowIndex] = CapturedRow(row.height, row.zeroHeight, cells)
        }
        val sourceByDestination = dataRows.zip(newlyOrdered)
        for ((destination, source) in sourceByDestination) {
            if (destination == source) continue
            val captured = capturedRows[source] ?: continue
            sheet.removeRow(sheet.getRow(destination) ?: continue)
            val newRow = sheet.createRow(destination)
            newRow.height = captured.height
            newRow.zeroHeight = captured.zeroHeight
            for (capturedCell in captured.cells) {
                val cell = newRow.createCell(capturedCell.col)
                setRawInput(cell, capturedCell.raw)
                capturedCell.style?.let { cell.cellStyle = it }
            }
        }
        workbook.setForceFormulaRecalculation(true)
        evaluator.clearAllCachedResultValues()
    }

    @Synchronized
    fun addSheet(): Int {
        var number = workbook.numberOfSheets + 1
        var name = "Sheet$number"
        while (workbook.getSheet(name) != null) {
            number++
            name = "Sheet$number"
        }
        val index = workbook.numberOfSheets
        workbook.createSheet(name)
        return index
    }

    @Synchronized
    fun search(query: String, wholeWorkbook: Boolean, activeSheetIndex: Int): List<SheetSearchHit> {
        val term = query.trim()
        if (term.length < 2) return emptyList()
        val hits = mutableListOf<SheetSearchHit>()
        val indices = if (wholeWorkbook) (0 until workbook.numberOfSheets).toList() else listOf(activeSheetIndex.coerceIn(0, workbook.numberOfSheets - 1))
        for (sheetIndex in indices) {
            val sheet = workbook.getSheetAt(sheetIndex)
            val name = workbook.getSheetName(sheetIndex)
            for (row in sheet) {
                if (row.rowNum >= MAX_ROWS) break
                for (cell in row) {
                    if (cell.columnIndex >= MAX_COLS) continue
                    val text = displayValue(cell)
                    val at = text.indexOf(term, ignoreCase = true)
                    if (at >= 0) {
                        val start = (at - 30).coerceAtLeast(0)
                        val end = (at + term.length + 50).coerceAtMost(text.length)
                        hits += SheetSearchHit(
                            sheetIndex = sheetIndex,
                            sheetName = name,
                            row = row.rowNum,
                            col = cell.columnIndex,
                            snippet = text.substring(start, end).replace(WHITESPACE_REGEX, " ").trim(),
                        )
                        if (hits.size >= 200) return hits
                    }
                }
            }
        }
        return hits
    }

    @Synchronized
    fun replaceAll(query: String, replacement: String, wholeWorkbook: Boolean, activeSheetIndex: Int): Int {
        if (query.isEmpty()) return 0
        val indices = if (wholeWorkbook) (0 until workbook.numberOfSheets).toList() else listOf(activeSheetIndex.coerceIn(0, workbook.numberOfSheets - 1))
        var count = 0
        for (sheetIndex in indices) {
            val sheet = workbook.getSheetAt(sheetIndex)
            for (row in sheet) {
                if (row.rowNum >= MAX_ROWS) break
                for (cell in row) {
                    if (cell.columnIndex >= MAX_COLS) continue
                    when (cell.cellType) {
                        CellType.STRING -> {
                            val old = cell.stringCellValue
                            if (old.contains(query)) {
                                count += occurrences(old, query)
                                cell.setCellValue(old.replace(query, replacement))
                            }
                        }
                        CellType.FORMULA -> {
                            val formula = runCatching { cell.cellFormula }.getOrNull() ?: continue
                            if (formula.contains(query)) {
                                count += occurrences(formula, query)
                                runCatching {
                                    cell.setCellFormula(formula.replace(query, replacement))
                                    evaluator.evaluateFormulaCell(cell)
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        if (count > 0) {
            workbook.setForceFormulaRecalculation(true)
            evaluator.clearAllCachedResultValues()
        }
        return count
    }

    @Synchronized
    fun bytes(): ByteArray {
        workbook.setForceFormulaRecalculation(true)
        runCatching { evaluator.clearAllCachedResultValues(); evaluator.evaluateAll() }
        val output = ByteArrayOutputStream()
        workbook.write(output)
        return output.toByteArray()
    }

    private var activeSheetIndex: Int = 0

    fun setActiveSheet(index: Int) {
        activeSheetIndex = index.coerceIn(0, maxOf(0, workbook.numberOfSheets - 1))
    }

    private fun cellAt(sheet: org.apache.poi.ss.usermodel.Sheet, rowIndex: Int, colIndex: Int): Cell {
        val row = sheet.getRow(rowIndex) ?: sheet.createRow(rowIndex)
        return row.getCell(colIndex) ?: row.createCell(colIndex)
    }

    private fun cellSnapshot(cell: Cell): SheetCell? {
        val style = cell.cellStyle
        val font = style?.let { runCatching { workbook.getFontAt(it.fontIndex) }.getOrNull() }
        val display = displayValue(cell)
        val raw = rawInput(cell)
        val fillIndex = style?.takeIf { it.fillPattern != FillPatternType.NO_FILL }?.fillForegroundColor
        val textIndex = font?.let { runCatching { it.color }.getOrNull() }
        val borders = style != null && (style.borderTop != BorderStyle.NONE || style.borderBottom != BorderStyle.NONE || style.borderLeft != BorderStyle.NONE || style.borderRight != BorderStyle.NONE)
        return SheetCell(
            display = display,
            raw = raw,
            isFormula = cell.cellType == CellType.FORMULA,
            bold = font?.bold ?: false,
            italic = font?.italic ?: false,
            underline = font?.let { fontUnderline(it) } ?: false,
            strike = font?.strikeout ?: false,
            fontSize = (font?.fontHeightInPoints?.toFloat() ?: 11f).coerceIn(6f, 48f),
            textColor = textIndex?.let { indexedArgb(it) },
            fillColor = fillIndex?.let { indexedArgb(it) },
            alignment = when (style?.alignment) {
                HorizontalAlignment.CENTER -> SheetAlign.CENTER
                HorizontalAlignment.RIGHT -> SheetAlign.RIGHT
                else -> SheetAlign.LEFT
            },
            wrapText = style?.wrapText ?: false,
            borders = borders,
        )
    }

    private fun displayValue(cell: Cell, cachedFormat: String? = null): String {
        return runCatching {
            when (cell.cellType) {
                CellType.FORMULA -> {
                    val value = evaluator.evaluate(cell)
                    formatValue(value, cell, cachedFormat)
                }
                CellType.NUMERIC -> formatNumeric(cell, cachedFormat)
                CellType.STRING -> cell.stringCellValue
                CellType.BOOLEAN -> if (cell.booleanCellValue) "TRUE" else "FALSE"
                CellType.ERROR -> errorText(cell.errorCellValue)
                else -> ""
            }
        }.getOrElse {
            if (cell.cellType == CellType.FORMULA) {
                val formula = runCatching { cell.cellFormula }.getOrNull()
                if (!formula.isNullOrBlank()) "=$formula" else ""
            } else ""
        }
    }

    private fun formatValue(value: CellValue, source: Cell, cachedFormat: String? = null): String {
        return when (value.cellType) {
            CellType.NUMERIC -> {
                val format = cachedFormat ?: runCatching { source.cellStyle?.dataFormatString }.getOrNull().orEmpty()
                val number = value.numberValue
                when {
                    format.contains("%") -> "${trimNumber(number * 100)}%"
                    format.contains("$") -> "$${trimNumber(number)}"
                    else -> trimNumber(number)
                }
            }
            CellType.STRING -> value.stringValue ?: ""
            CellType.BOOLEAN -> if (value.booleanValue) "TRUE" else "FALSE"
            CellType.ERROR -> errorText(value.errorValue)
            else -> ""
        }
    }

    private fun formatNumeric(cell: Cell, cachedFormat: String? = null): String {
        val value = cell.numericCellValue
        if (DateUtil.isCellDateFormatted(cell)) {
            val date = runCatching { cell.dateCellValue }.getOrNull() ?: Date((value * 86400000L).toLong())
            return if (value % 1.0 == 0.0) dateFormat.format(date) else dateTimeFormat.format(date)
        }
        val format = cachedFormat ?: runCatching { cell.cellStyle?.dataFormatString }.getOrNull().orEmpty()
        return when {
            format.contains("%") -> "${trimNumber(value * 100)}%"
            format.contains("$") -> "$${trimNumber(value)}"
            else -> trimNumber(value)
        }
    }

    private fun trimNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        if (value == value.toLong().toDouble()) return value.toLong().toString()
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    private fun rawInput(cell: Cell): String = runCatching {
        when (cell.cellType) {
            CellType.FORMULA -> "=" + cell.cellFormula
            CellType.NUMERIC -> cell.numericCellValue.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() }
            CellType.STRING -> cell.stringCellValue
            CellType.BOOLEAN -> if (cell.booleanCellValue) "TRUE" else "FALSE"
            else -> ""
        }
    }.getOrDefault("")

    private fun setRawInput(cell: Cell, raw: String) {
        val trimmed = raw.trim()
        when {
            trimmed.startsWith("=") && trimmed.length > 1 -> runCatching {
                cell.setCellFormula(trimmed.drop(1))
                evaluator.evaluateFormulaCell(cell)
            }
            trimmed.isEmpty() -> cell.setBlank()
            trimmed.equals("TRUE", ignoreCase = true) -> cell.setCellValue(true)
            trimmed.equals("FALSE", ignoreCase = true) -> cell.setCellValue(false)
            else -> {
                val number = trimmed.toDoubleOrNull()
                if (number != null) cell.setCellValue(number) else cell.setCellValue(raw)
            }
        }
    }

    private fun heightFor(row: Row?): Float {
        val points = runCatching { row?.heightInPoints }.getOrNull() ?: 15f
        return (points * 1.333f).coerceIn(22f, 180f)
    }

    private fun indexedArgb(index: Short): Int? = indexedColorArgb(index)

    override fun close() {
        runCatching { workbook.close() }
    }

    private data class ResolvedCellStyle(
        val bold: Boolean,
        val italic: Boolean,
        val underline: Boolean,
        val strike: Boolean,
        val fontSize: Float,
        val textColor: Int?,
        val fillColor: Int?,
        val alignment: SheetAlign,
        val wrapText: Boolean,
        val borders: Boolean,
        val dataFormat: String,
    ) {
        val hasVisualStyle: Boolean
            get() = fillColor != null || borders || bold || italic || underline || strike

        companion object {
            val DEFAULT = ResolvedCellStyle(
                bold = false,
                italic = false,
                underline = false,
                strike = false,
                fontSize = 11f,
                textColor = null,
                fillColor = null,
                alignment = SheetAlign.LEFT,
                wrapText = false,
                borders = false,
                dataFormat = "",
            )
        }
    }

    private data class CapturedCell(val col: Int, val raw: String, val style: CellStyle?)
    private data class CapturedRow(val height: Short, val zeroHeight: Boolean, val cells: List<CapturedCell>)

    private companion object {
        const val MAX_ROWS = 5000
        const val MAX_COLS = 256
        const val MAX_CELLS = 80_000
        val WHITESPACE_REGEX = Regex("\\s+")
        private val getUnderlineCache = HashMap<Class<*>, java.lang.reflect.Method?>()
        private val setUnderlineCache = HashMap<Class<*>, java.lang.reflect.Method?>()

        fun openWorkbook(input: ByteArray): Workbook {
            val zip = input.size >= 2 && input[0] == 'P'.code.toByte() && input[1] == 'K'.code.toByte()
            return if (zip) XSSFWorkbook(ByteArrayInputStream(input)) else HSSFWorkbook(ByteArrayInputStream(input))
        }

        fun openWorkbook(file: File): Workbook {
            BufferedInputStream(file.inputStream(), 32 * 1024).use { stream ->
                stream.mark(2)
                val b0 = stream.read()
                val b1 = stream.read()
                stream.reset()
                val zip = b0 == 'P'.code && b1 == 'K'.code
                return if (zip) XSSFWorkbook(stream) else HSSFWorkbook(stream)
            }
        }

        fun errorText(code: Byte): String = when (code.toInt() and 0xFF) {
            0x00 -> "#NULL!"
            0x07 -> "#DIV/0!"
            0x0F -> "#VALUE!"
            0x17 -> "#REF!"
            0x1D -> "#NAME?"
            0x24 -> "#NUM!"
            0x2A -> "#N/A"
            else -> "#ERROR"
        }

        fun occurrences(text: String, query: String): Int {
            var count = 0
            var at = 0
            while (true) {
                at = text.indexOf(query, at)
                if (at < 0) break
                count++
                at += query.length
            }
            return count
        }

        fun fontUnderline(font: org.apache.poi.ss.usermodel.Font): Boolean {
            val clazz = font.javaClass
            val method = synchronized(getUnderlineCache) {
                getUnderlineCache.getOrPut(clazz) { runCatching { clazz.getMethod("getUnderline") }.getOrNull() }
            } ?: return false
            val value = runCatching { method.invoke(font) }.getOrNull()
            return when (value) {
                is Number -> value.toInt() != 0
                is Enum<*> -> value.name != "NONE"
                else -> false
            }
        }

        fun setFontUnderline(font: org.apache.poi.ss.usermodel.Font, underline: Boolean) {
            val clazz = font.javaClass
            val method = synchronized(setUnderlineCache) {
                setUnderlineCache.getOrPut(clazz) {
                    clazz.methods.firstOrNull { it.name == "setUnderline" && it.parameterCount == 1 }
                }
            } ?: return
            val type = method.parameterTypes[0]
            val argument: Any? = when {
                type == java.lang.Byte.TYPE || type == java.lang.Byte::class.java -> if (underline) 1.toByte() else 0.toByte()
                type == Integer.TYPE || type == java.lang.Integer::class.java -> if (underline) 1 else 0
                type.isEnum -> type.enumConstants?.firstOrNull { (it as? Enum<*>)?.name == if (underline) "SINGLE" else "NONE" }
                else -> null
            }
            if (argument != null) runCatching { method.invoke(font, argument) }
        }

        fun cellName(row: Int, col: Int): String = CellReference(row, col).formatAsString()
    }
}

/** Visual RGB approximations for the portable indexed Excel palette (index -> ARGB). */
fun indexedColorArgb(index: Short): Int? = when (index.toInt()) {
    0, 8 -> 0xFF000000.toInt()
    1, 9 -> 0xFFFFFFFF.toInt()
    2, 10 -> 0xFFFF0000.toInt()
    3, 11 -> 0xFF00FF00.toInt()
    4, 12 -> 0xFF0000FF.toInt()
    5, 13 -> 0xFFFFFF00.toInt()
    6, 14 -> 0xFFFF00FF.toInt()
    7, 15 -> 0xFF00FFFF.toInt()
    16 -> 0xFF800000.toInt()
    17 -> 0xFF008000.toInt()
    18 -> 0xFF000080.toInt()
    19 -> 0xFF808000.toInt()
    20 -> 0xFF800080.toInt()
    21 -> 0xFF008080.toInt()
    22 -> 0xFFC0C0C0.toInt()
    23 -> 0xFF808080.toInt()
    40 -> 0xFF00B0F0.toInt()
    41 -> 0xFFCCFFFF.toInt()
    42 -> 0xFFCCFFCC.toInt()
    43 -> 0xFFFFFF99.toInt()
    44 -> 0xFF99CCFF.toInt()
    45 -> 0xFFFFCCFF.toInt()
    46 -> 0xFFCC99FF.toInt()
    47 -> 0xFFFFCC99.toInt()
    48 -> 0xFF80CCFF.toInt()
    49 -> 0xFF00FFFF.toInt()
    50 -> 0xFF99CC00.toInt()
    51 -> 0xFFFFCC00.toInt()
    52 -> 0xFFFFCC99.toInt()
    53 -> 0xFFFF6600.toInt()
    54 -> 0xFF6699CC.toInt()
    55 -> 0xFF969696.toInt()
    56 -> 0xFF003366.toInt()
    57 -> 0xFF339966.toInt()
    58 -> 0xFF006600.toInt()
    59 -> 0xFF666600.toInt()
    60 -> 0xFF993300.toInt()
    61 -> 0xFF993366.toInt()
    62 -> 0xFF333399.toInt()
    63 -> 0xFF333333.toInt()
    else -> null
}

fun sheetColumnLabel(index: Int): String {
    var value = index.coerceAtLeast(0)
    val builder = StringBuilder()
    while (true) {
        builder.insert(0, ('A'.code + value % 26).toChar())
        value = value / 26 - 1
        if (value < 0) break
    }
    return builder.toString()
}

fun sheetCellName(row: Int, col: Int): String = CellReference(row, col).formatAsString()

/** Excel-style address for a selection, collapsing a single cell to its own name. */
fun sheetRangeName(rowA: Int, colA: Int, rowB: Int, colB: Int): String {
    val top = minOf(rowA, rowB)
    val bottom = maxOf(rowA, rowB)
    val left = minOf(colA, colB)
    val right = maxOf(colA, colB)
    return if (top == bottom && left == right) sheetCellName(top, left) else "${sheetCellName(top, left)}:${sheetCellName(bottom, right)}"
}

class SheetViewModelFactory(
    private val app: Application,
    private val file: File,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = SheetViewModel(app, file) as T
}

class SheetViewModel(app: Application, private val file: File) : AndroidViewModel(app) {
    private var session: SheetSession? = null
    private var activeSheet = 0
    private var searchJob: Job? = null

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var snapshot by mutableStateOf<SheetSnapshot?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set
    var dirty by mutableStateOf(false)
        private set
    var searching by mutableStateOf(false)
        private set
    var searchResults by mutableStateOf<List<SheetSearchHit>>(emptyList())
        private set
    var searchQuery by mutableStateOf("")
        private set

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val loaded = SheetSession(file)
                    loaded to loaded.snapshot(0, null)
                }
            }
            result.onSuccess { (loaded, snap) ->
                session = loaded
                snapshot = snap
                loading = false
            }.onFailure { throwable ->
                loading = false
                error = throwable.message ?: "The spreadsheet could not be opened."
            }
        }
    }

    suspend fun exportBytes(): ByteArray {
        val loaded = session ?: error("The spreadsheet is not loaded.")
        return withContext(Dispatchers.IO) { loaded.bytes() }
    }

    fun markSaved() {
        dirty = false
    }

    fun selectSheet(index: Int, onMessage: (String) -> Unit = {}) {
        val loaded = session ?: return
        activeSheet = index.coerceIn(0, maxOf(0, (snapshot?.sheetNames?.size ?: 1) - 1))
        loaded.setActiveSheet(activeSheet)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { loaded.snapshot(activeSheet, null) } }
            result.onSuccess { snapshot = it; revision += 1 }
                .onFailure { onMessage("Could not open worksheet: ${it.message ?: "unknown error"}") }
        }
    }

    fun applyFilter(filter: SheetFilter?) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { loaded.snapshot(activeSheet, filter) } }
            result.onSuccess { snapshot = it; revision += 1 }
        }
    }

    fun setCellInput(row: Int, col: Int, input: String, onMessage: (String) -> Unit) {
        mutate("Cell ${sheetCellName(row, col)} updated.", onMessage) { it.setCellInput(row, col, input) }
    }

    fun applyFormat(
        row: Int,
        col: Int,
        style: SheetCellStyle,
        rowHeightDp: Float?,
        colWidthDp: Float?,
        onMessage: (String) -> Unit,
    ) = mutate("Formatting applied.", onMessage) { it.applyFormat(row, col, style, rowHeightDp, colWidthDp) }

    fun sortByColumn(column: Int, ascending: Boolean, keepHeader: Boolean, onMessage: (String) -> Unit) =
        mutate("Sorted by column ${sheetColumnLabel(column)}.", onMessage) { it.sortByColumn(column, ascending, keepHeader) }

    fun applyFormatRange(
        firstRow: Int,
        firstCol: Int,
        lastRow: Int,
        lastCol: Int,
        style: SheetCellStyle,
        onMessage: (String) -> Unit,
    ) = mutate("Formatting applied to ${sheetRangeName(firstRow, firstCol, lastRow, lastCol)}.", onMessage) {
        it.applyFormatRange(firstRow, firstCol, lastRow, lastCol, style)
    }

    fun pasteRange(startRow: Int, startCol: Int, values: List<List<String>>, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        val currentFilter = snapshot?.filter
        val targetSheet = activeSheet
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    loaded.setActiveSheet(targetSheet)
                    val count = loaded.pasteRange(startRow, startCol, values)
                    count to loaded.snapshot(targetSheet, currentFilter)
                }
            }
            result.onSuccess { (count, updated) ->
                if (count > 0) {
                    snapshot = updated
                    dirty = true
                    revision += 1
                    onMessage("Pasted $count ${if (count == 1) "cell" else "cells"}.")
                } else {
                    onMessage("Nothing could be pasted here.")
                }
            }.onFailure { onMessage("Could not paste: ${it.message ?: "unknown error"}") }
        }
    }

    fun clearRange(firstRow: Int, firstCol: Int, lastRow: Int, lastCol: Int, onMessage: (String) -> Unit) =
        mutate("Cleared ${sheetRangeName(firstRow, firstCol, lastRow, lastCol)}.", onMessage) {
            it.clearRange(firstRow, firstCol, lastRow, lastCol)
        }

    fun addSheet(onMessage: (String) -> Unit) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val newIndex = loaded.addSheet()
                    loaded.setActiveSheet(newIndex)
                    newIndex to loaded.snapshot(newIndex, null)
                }
            }
            result.onSuccess { (newIndex, snap) ->
                activeSheet = newIndex
                snapshot = snap
                dirty = true
                revision += 1
                onMessage("Worksheet added.")
            }.onFailure { onMessage("Could not add worksheet: ${it.message ?: "unknown error"}") }
        }
    }

    fun search(query: String, wholeWorkbook: Boolean) {
        searchJob?.cancel()
        val loaded = session ?: return
        val trimmed = query.trim()
        searchQuery = trimmed
        if (trimmed.length < 2) {
            searchResults = emptyList()
            searching = false
            return
        }
        val targetSheet = activeSheet
        searchJob = viewModelScope.launch {
            searching = true
            val result = withContext(Dispatchers.Default) { runCatching { loaded.search(trimmed, wholeWorkbook, targetSheet) } }
            currentCoroutineContext().ensureActive()
            searching = false
            result.onSuccess { searchResults = it }.onFailure { searchResults = emptyList() }
        }
    }

    fun replaceAll(query: String, replacement: String, wholeWorkbook: Boolean, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        if (query.isEmpty()) {
            onMessage("Enter text to find first.")
            return
        }
        val currentFilter = snapshot?.filter
        val targetSheet = activeSheet
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val count = loaded.replaceAll(query, replacement, wholeWorkbook, targetSheet)
                    count to loaded.snapshot(targetSheet, currentFilter)
                }
            }
            result.onSuccess { (count, snap) ->
                snapshot = snap
                if (count > 0) {
                    dirty = true
                    revision += 1
                    onMessage("Replaced $count ${if (count == 1) "occurrence" else "occurrences"}.")
                } else {
                    onMessage("No replaceable text matches were found.")
                }
            }.onFailure { onMessage("Could not replace: ${it.message ?: "unknown error"}") }
        }
    }

    private fun mutate(
        success: String,
        onMessage: (String) -> Unit,
        block: (SheetSession) -> Unit,
    ) {
        val loaded = session ?: return
        val currentFilter = snapshot?.filter
        val targetSheet = activeSheet
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    loaded.setActiveSheet(targetSheet)
                    block(loaded)
                    loaded.snapshot(targetSheet, currentFilter)
                }
            }
            result.onSuccess { updated ->
                snapshot = updated
                revision += 1
                dirty = true
                onMessage(success)
            }.onFailure { onMessage("Could not edit spreadsheet: ${it.message ?: "unknown error"}") }
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        session?.close()
        session = null
        super.onCleared()
    }
}
