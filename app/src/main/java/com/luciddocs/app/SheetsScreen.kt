@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.luciddocs.app

import android.app.Application
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.apache.poi.ss.usermodel.IndexedColors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private data class SheetColorOption(val label: String, val index: Short?, val argb: Int)

private fun indexedOption(label: String, color: IndexedColors): SheetColorOption =
    SheetColorOption(label, color.index, indexedColorArgb(color.index) ?: 0xFF808080.toInt())

private val SheetTextOptions = listOf(
    indexedOption("Black", IndexedColors.BLACK1),
    indexedOption("Red", IndexedColors.RED),
    indexedOption("Green", IndexedColors.GREEN),
    indexedOption("Blue", IndexedColors.BLUE),
    indexedOption("Orange", IndexedColors.ORANGE),
    indexedOption("Violet", IndexedColors.VIOLET),
    indexedOption("Grey", IndexedColors.GREY_50_PERCENT),
    indexedOption("White", IndexedColors.WHITE),
)

private val SheetFillOptions = listOf(
    indexedOption("Light yellow", IndexedColors.LIGHT_YELLOW),
    indexedOption("Light green", IndexedColors.LIGHT_GREEN),
    indexedOption("Light blue", IndexedColors.LIGHT_BLUE),
    indexedOption("Light turquoise", IndexedColors.LIGHT_TURQUOISE),
    indexedOption("Rose", IndexedColors.ROSE),
    indexedOption("Light orange", IndexedColors.LIGHT_ORANGE),
    indexedOption("Tan", IndexedColors.TAN),
    indexedOption("Grey", IndexedColors.GREY_25_PERCENT),
)

private data class SheetGeometry(
    val colLefts: FloatArray,
    val rowTops: FloatArray,
    val colWidths: FloatArray,
    val rowHeights: FloatArray,
    val totalWidth: Float,
    val totalHeight: Float,
    val headerWidth: Float,
    val headerHeight: Float,
)

private fun buildSheetGeometry(snapshot: SheetSnapshot, density: Density): SheetGeometry {
    val headerWidth = 46.dp.value * density.density
    val headerHeight = 28.dp.value * density.density
    val cols = snapshot.colWidthsDp.size
    val rows = snapshot.rowMap.size
    val colWidths = FloatArray(cols) { index -> snapshot.colWidthsDp[index] * density.density }
    val rowHeights = FloatArray(rows) { index -> snapshot.rowHeightsDp.getOrElse(index) { 26f } * density.density }
    val colLefts = FloatArray(cols + 1)
    for (i in 0 until cols) colLefts[i + 1] = colLefts[i] + colWidths[i]
    val rowTops = FloatArray(rows + 1)
    for (i in 0 until rows) rowTops[i + 1] = rowTops[i] + rowHeights[i]
    return SheetGeometry(colLefts, rowTops, colWidths, rowHeights, colLefts.lastOrNull() ?: 0f, rowTops.lastOrNull() ?: 0f, headerWidth, headerHeight)
}

private fun firstVisible(prefix: FloatArray, count: Int, origin: Float): Int {
    if (count <= 0) return 0
    var low = 0
    var high = count - 1
    var answer = count - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (prefix[mid + 1] > origin) {
            answer = mid
            high = mid - 1
        } else {
            low = mid + 1
        }
    }
    return answer
}

private fun lastVisible(prefix: FloatArray, count: Int, end: Float, first: Int): Int {
    if (count <= 0) return 0
    var index = first
    while (index < count - 1 && prefix[index + 1] < end) index++
    return index
}

@Composable
fun SheetsScreen(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val message: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) } }
    val factory = remember(doc.id, repo) { SheetViewModelFactory(app, repo.fileFor(doc)) }
    val vm: SheetViewModel = viewModel(key = "sheet-${doc.id}", factory = factory)
    val io = rememberDocumentIo(doc = doc, repo = repo, scope = scope, onMessage = message) { vm.exportBytes() }
    val snapshot = vm.snapshot

    var selectedRow by remember { mutableIntStateOf(0) }
    var selectedCol by remember { mutableIntStateOf(0) }
    var rangeEndRow by remember { mutableIntStateOf(0) }
    var rangeEndCol by remember { mutableIntStateOf(0) }
    var showFormat by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var showSheets by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showExportPdf by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var focusTick by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val selectedDisplayRow = snapshot?.displayRowOf(selectedRow)?.takeIf { it >= 0 } ?: 0
    val selectionTop = minOf(selectedRow, rangeEndRow)
    val selectionBottom = maxOf(selectedRow, rangeEndRow)
    val selectionLeft = minOf(selectedCol, rangeEndCol)
    val selectionRight = maxOf(selectedCol, rangeEndCol)
    val hasRange = selectionTop != selectionBottom || selectionLeft != selectionRight
    val rangeName = remember(selectionTop, selectionLeft, selectionBottom, selectionRight) {
        sheetRangeName(selectionTop, selectionLeft, selectionBottom, selectionRight)
    }

    fun selectCell(row: Int, col: Int) {
        selectedRow = row
        selectedCol = col
        rangeEndRow = row
        rangeEndCol = col
    }

    fun selectionText(current: SheetSnapshot): String = buildString {
        for (row in selectionTop..selectionBottom) {
            if (row > selectionTop) append('\n')
            val displayRow = current.displayRowOf(row)
            for (col in selectionLeft..selectionRight) {
                if (col > selectionLeft) append('\t')
                if (displayRow >= 0) append(current.cells[sheetCellKey(displayRow, col)]?.display.orEmpty())
            }
        }
    }

    fun copySelection(cut: Boolean) {
        val current = snapshot ?: return
        val text = selectionText(current)
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Lucid Docs cells", text))
        if (cut) {
            vm.clearRange(selectionTop, selectionLeft, selectionBottom, selectionRight, message)
            message("Cut $rangeName.")
        } else {
            message("Copied $rangeName.")
        }
    }

    fun pasteSelection() {
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        val raw = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (raw.isEmpty()) {
            message("The clipboard is empty.")
            return
        }
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val grid = lines.dropLastWhile { it.isEmpty() }.map { line -> line.split('\t') }
        if (grid.isEmpty()) {
            message("The clipboard is empty.")
            return
        }
        vm.pasteRange(selectedRow, selectedCol, grid, message)
        rangeEndRow = (selectedRow + grid.size - 1).coerceAtLeast(selectedRow)
        rangeEndCol = (selectedCol + (grid.maxOfOrNull { it.size } ?: 1) - 1).coerceAtLeast(selectedCol)
    }

    LaunchedEffect(snapshot?.sheetIndex, snapshot?.rowMap, snapshot?.colCount) {
        val current = snapshot ?: return@LaunchedEffect
        if (current.colCount > 0 && selectedCol !in 0 until current.colCount) selectedCol = 0
        if (current.rowMap.isNotEmpty() && current.displayRowOf(selectedRow) < 0) selectedRow = current.rowMap[0]
        if (current.colCount > 0 && rangeEndCol !in 0 until current.colCount) rangeEndCol = selectedCol
        if (current.rowMap.isNotEmpty() && current.displayRowOf(rangeEndRow) < 0) rangeEndRow = selectedRow
        repo.updateProgress(doc.id, current.sheetIndex, 0f)
    }

    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val currentCell = if (snapshot != null && snapshot.rowMap.isNotEmpty()) {
        snapshot.cells[sheetCellKey(selectedDisplayRow.coerceIn(0, snapshot.rowMap.lastIndex), selectedCol)]
    } else null

    var formulaText by remember(selectedRow, selectedCol, vm.revision, snapshot?.sheetIndex) {
        mutableStateOf(currentCell?.raw.orEmpty())
    }

    fun applyFormulaBar() {
        val current = snapshot ?: return
        val actualRow = current.rowMap.getOrNull(selectedDisplayRow) ?: return
        vm.setCellInput(actualRow, selectedCol, formulaText, message)
        keyboard?.hide()
        focusManager.clearFocus()
    }

    val saveLocal: () -> Unit = {
        if (!saving && vm.dirty) {
            saving = true
            io.saveLocal { ok ->
                saving = false
                if (ok) vm.markSaved()
            }
        }
    }

    EditorScaffold(
        title = doc.name,
        subtitle = when {
            vm.loading -> "Opening spreadsheet…"
            snapshot != null -> "${snapshot.sheetNames.getOrElse(snapshot.sheetIndex) { "Sheet" }} · $rangeName · ${if (vm.dirty) "Unsaved changes" else "Offline"}"
            else -> "Spreadsheet"
        },
        onBack = onBack,
        dirty = vm.dirty,
        snackbarHostState = snackbar,
        topActions = {
            IconButton(onClick = saveLocal, enabled = snapshot != null && !saving && vm.dirty) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Save spreadsheet edits",
                    tint = if (vm.dirty) LucidTheme.palette.primary else LucidTheme.palette.textSecondary,
                )
            }
            IconButton(onClick = { focusTick += 1 }, enabled = snapshot != null) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit cell value in the formula bar", tint = LucidTheme.palette.text)
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = snapshot != null) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More spreadsheet actions", tint = LucidTheme.palette.text)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = LucidTheme.palette.card,
                ) {
                    DropdownMenuItem(
                        text = { Text("Save a copy…") },
                        leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                        onClick = { menuOpen = false; io.saveCopy(doc.name) },
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                        onClick = { menuOpen = false; io.share(doc.name) },
                    )
                    DropdownMenuItem(
                        text = { Text("Export as PDF…") },
                        leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                        onClick = { menuOpen = false; showExportPdf = true },
                    )
                    DropdownMenuItem(
                        text = { Text("About spreadsheet editing") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = { menuOpen = false; showAbout = true },
                    )
                }
            }
        },
        bottomBar = {
            if (snapshot != null) {
                BottomActionBar {
                    BottomActionButton("Format", Icons.Rounded.Edit, { showFormat = true }, Modifier.weight(1f))
                    BottomActionButton("Sort", Icons.Rounded.SwapVert, { showSort = true }, Modifier.weight(1f))
                    BottomActionButton("Find", Icons.Rounded.Search, { showFind = true }, Modifier.weight(1f))
                    BottomActionButton("Sheets", Icons.Rounded.GridOn, { showSheets = true }, Modifier.weight(1f))
                    BottomActionButton(
                        label = if (saving) "Saving" else "Save",
                        icon = Icons.Rounded.Save,
                        onClick = saveLocal,
                        enabled = !saving,
                        selected = vm.dirty,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when {
                vm.loading -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = LucidTheme.palette.primary)
                    Spacer(Modifier.height(LucidSpace.md))
                    Text("Opening spreadsheet…", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                }
                vm.error != null -> EmptyState(
                    icon = Icons.Rounded.GridOn,
                    title = "Could not open this spreadsheet",
                    message = vm.error ?: "The workbook could not be parsed.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )
                snapshot == null -> Unit
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        Surface(color = LucidTheme.palette.card) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = LucidSpace.sm, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = LucidTheme.palette.primarySoft,
                                    modifier = Modifier.widthIn(min = 56.dp),
                                ) {
                                    Text(
                                        rangeName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LucidTheme.palette.primary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = LucidSpace.sm, vertical = 6.dp),
                                    )
                                }
                                Spacer(Modifier.width(LucidSpace.sm))
                                OutlinedTextField(
                                    value = formulaText,
                                    onValueChange = { formulaText = it },
                                    singleLine = true,
                                    leadingIcon = {
                                        Text(
                                            "fx",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = LucidTheme.palette.primary,
                                        )
                                    },
                                    placeholder = { Text("Value or =FORMULA", style = MaterialTheme.typography.bodySmall) },
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    shape = CircleShape,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { applyFormulaBar() }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focusRequester),
                                )
                                IconButton(onClick = { applyFormulaBar() }) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Apply cell value", tint = LucidTheme.palette.primary)
                                }
                            }
                        }
                        Surface(color = LucidTheme.palette.chrome) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = LucidSpace.sm),
                                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (hasRange) "$rangeName selected" else "Drag the selected cell to select a range",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (hasRange) LucidTheme.palette.primary else LucidTheme.palette.textSecondary,
                                )
                                LucidChoiceChip("Copy", false, { copySelection(false) })
                                LucidChoiceChip("Cut", false, { copySelection(true) })
                                LucidChoiceChip("Paste", false, { pasteSelection() })
                                LucidChoiceChip("Clear", false, {
                                    vm.clearRange(selectionTop, selectionLeft, selectionBottom, selectionRight, message)
                                    selectCell(selectedRow, selectedCol)
                                })
                            }
                        }
                        snapshot.filter?.let { filter ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LucidTheme.palette.primarySoft)
                                    .padding(horizontal = LucidSpace.md, vertical = LucidSpace.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Filter: column ${sheetColumnLabel(filter.column)} contains \u201C${filter.query}\u201D · ${snapshot.rowMap.size} rows shown (view only)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LucidTheme.palette.onPrimarySoft,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { vm.applyFilter(null) }) {
                                    Text("Clear", color = LucidTheme.palette.onPrimarySoft)
                                }
                            }
                        }
                        if (snapshot.truncated) {
                            Text(
                                "Large sheet: showing up to 5,000 rows and 256 columns for speed. Edits and saves still cover the whole workbook; cells beyond this view are preserved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LucidTheme.palette.textSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LucidTheme.palette.cardMuted)
                                    .padding(horizontal = LucidSpace.md, vertical = LucidSpace.xs),
                            )
                        }
                        SheetGrid(
                            snapshot = snapshot,
                            selectedRow = selectedRow,
                            selectedCol = selectedCol,
                            rangeEndRow = rangeEndRow,
                            rangeEndCol = rangeEndCol,
                            onSelect = { actualRow, col -> selectCell(actualRow, col) },
                            onExtendSelection = { actualRow, col ->
                                rangeEndRow = actualRow
                                rangeEndCol = col
                            },
                            onDoubleTap = { actualRow, col ->
                                selectCell(actualRow, col)
                                focusTick += 1
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        Surface(color = LucidTheme.palette.chrome) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = LucidSpace.sm, vertical = LucidSpace.xs),
                                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
                            ) {
                                snapshot.sheetNames.forEachIndexed { index, name ->
                                    LucidChoiceChip(
                                        label = name,
                                        selected = index == snapshot.sheetIndex,
                                        onClick = {
                                            if (index != snapshot.sheetIndex) {
                                                selectCell(0, 0)
                                                vm.selectSheet(index, message)
                                            }
                                        },
                                    )
                                }
                                LucidChoiceChip(
                                    label = "+ Add sheet",
                                    selected = false,
                                    onClick = {
                                        selectCell(0, 0)
                                        vm.addSheet(message)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormat && snapshot != null) {
        ModalBottomSheet(
            onDismissRequest = { showFormat = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SheetFormatSheet(
                snapshot = snapshot,
                row = selectedRow,
                col = selectedCol,
                displayRow = selectedDisplayRow,
                cell = currentCell,
                onApply = { style, rowHeightDp, colWidthDp ->
                    if (hasRange) {
                        vm.applyFormatRange(selectionTop, selectionLeft, selectionBottom, selectionRight, style, message)
                    } else {
                        vm.applyFormat(selectedRow, selectedCol, style, rowHeightDp, colWidthDp, message)
                    }
                    showFormat = false
                },
                onDismiss = { showFormat = false },
                rangeLabel = if (hasRange) rangeName else null,
            )
        }
    }

    if (showSort && snapshot != null) {
        ModalBottomSheet(
            onDismissRequest = { showSort = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SheetSortSheet(
                snapshot = snapshot,
                column = selectedCol,
                onSort = { ascending, keepHeader ->
                    vm.sortByColumn(selectedCol, ascending, keepHeader, message)
                    showSort = false
                },
                onFilter = { query ->
                    vm.applyFilter(SheetFilter(selectedCol, query.trim()))
                    showSort = false
                },
                onClearFilter = {
                    vm.applyFilter(null)
                    showSort = false
                },
                onDismiss = { showSort = false },
            )
        }
    }

    if (showFind && snapshot != null) {
        ModalBottomSheet(
            onDismissRequest = { showFind = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SheetFindSheet(
                vm = vm,
                snapshot = snapshot,
                onReplace = { query, replacement, wholeWorkbook ->
                    vm.replaceAll(query, replacement, wholeWorkbook, message)
                },
                onJump = { hit ->
                    showFind = false
                    if (snapshot.filter != null) vm.applyFilter(null)
                    if (hit.sheetIndex != snapshot.sheetIndex) {
                        selectCell(hit.row, hit.col)
                        vm.selectSheet(hit.sheetIndex, message)
                    } else {
                        selectCell(hit.row, hit.col)
                    }
                },
            )
        }
    }

    if (showSheets && snapshot != null) {
        ModalBottomSheet(
            onDismissRequest = { showSheets = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                Text("Worksheets", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(
                    "Tap a worksheet to open it. Existing worksheets, formulas and formatting are preserved when you save.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LucidTheme.palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.md))
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    itemsIndexed(snapshot.sheetNames) { index, name ->
                        Surface(
                            onClick = {
                                showSheets = false
                                if (index != snapshot.sheetIndex) {
                                    selectCell(0, 0)
                                    vm.selectSheet(index, message)
                                }
                            },
                            color = if (index == snapshot.sheetIndex) LucidTheme.palette.primarySoft else androidx.compose.ui.graphics.Color.Transparent,
                            contentColor = if (index == snapshot.sheetIndex) LucidTheme.palette.onPrimarySoft else LucidTheme.palette.text,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = LucidSpace.md, vertical = LucidSpace.md),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(LucidSpace.md))
                Button(
                    onClick = {
                        showSheets = false
                        selectCell(0, 0)
                        vm.addSheet(message)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(LucidSpace.sm))
                    Text("Add worksheet")
                }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Offline spreadsheet editing", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Lucid Docs edits XLS and XLSX workbooks with Apache POI on this device. Cell values, formulas and recalculation, common font and fill colours, borders, alignment, wrapping, row heights, column widths, sorting, view-only filtering, multiple worksheets and search/replace are supported. Drag out of the selected cell to select a rectangular range, then copy, cut, paste, clear or format it as one block. Charts, pivot tables, macros, conditional formatting, data validation and custom colour themes are preserved when untouched but are not editable here. Sorting moves formulas and styles as written; relative references inside moved formulas are not rewritten.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LucidTheme.palette.textSecondary,
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Got it") } },
            containerColor = LucidTheme.palette.card,
            shape = MaterialTheme.shapes.large,
        )
    }

    PdfExportDialog(
        visible = showExportPdf,
        suggestedName = doc.name,
        repo = repo,
        onDismiss = { showExportPdf = false },
        onMessage = message,
        build = {
            LucidApp.ensurePdfBoxInitialized(context)
            val font = LucidApp.lucidFontBytes(context)
            DocumentPdfExporter.export(DocumentKind.EXCEL, vm.exportBytes(), font)
        },
    )
}

@Composable
private fun SheetGrid(
    snapshot: SheetSnapshot,
    selectedRow: Int,
    selectedCol: Int,
    rangeEndRow: Int,
    rangeEndCol: Int,
    onSelect: (Int, Int) -> Unit,
    onExtendSelection: (Int, Int) -> Unit,
    onDoubleTap: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val geometry = remember(snapshot, density) { buildSheetGeometry(snapshot, density) }
    val scrollKey = snapshot.sheetIndex to snapshot.filter
    var scrollX by remember(scrollKey) { mutableFloatStateOf(0f) }
    var scrollY by remember(scrollKey) { mutableFloatStateOf(0f) }
    var lastTapKey by remember(snapshot.sheetIndex) { mutableStateOf(-1L) }
    var lastTapAt by remember(snapshot.sheetIndex) { mutableStateOf(0L) }
    val latestSelect = rememberUpdatedState(onSelect)
    val latestExtend = rememberUpdatedState(onExtendSelection)
    val latestDouble = rememberUpdatedState(onDoubleTap)
    val latestSelectedRow = rememberUpdatedState(selectedRow)
    val latestSelectedCol = rememberUpdatedState(selectedCol)
    val palette = LucidTheme.palette
    val cellPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
    val reusableLines = remember { ArrayList<String>(4) }
    val typefaces = remember {
        SheetTypefaces(
            normal = Typeface.create("sans-serif", Typeface.NORMAL),
            bold = Typeface.create("sans-serif", Typeface.BOLD),
            italic = Typeface.create("sans-serif", Typeface.ITALIC),
            boldItalic = Typeface.create("sans-serif", Typeface.BOLD_ITALIC),
            header = Typeface.create("sans-serif-medium", Typeface.NORMAL),
        )
    }

    Canvas(
        modifier = modifier.pointerInput(snapshot.sheetIndex, geometry, snapshot.rowMap) {
            val touchSlop = viewConfiguration.touchSlop
            val viewWidth = size.width.toFloat().coerceAtLeast(1f)
            val viewHeight = size.height.toFloat().coerceAtLeast(1f)
            val headerWidth = geometry.headerWidth
            val headerHeight = geometry.headerHeight
            val bodyWidth = (viewWidth - headerWidth).coerceAtLeast(1f)
            val bodyHeight = (viewHeight - headerHeight).coerceAtLeast(1f)

            fun tapAt(position: Offset) {
                val x = position.x
                val y = position.y
                if (x < headerWidth && y < headerHeight) return
                if (x < headerWidth) {
                    val row = rowAt(geometry, scrollY, y - headerHeight)
                    if (row >= 0) snapshot.rowMap.getOrNull(row)?.let { latestSelect.value(it, latestSelectedCol.value) }
                    return
                }
                if (y < headerHeight) {
                    val col = colAt(geometry, scrollX, x - headerWidth)
                    if (col >= 0) latestSelect.value(latestSelectedRow.value.coerceAtLeast(0), col)
                    return
                }
                val row = rowAt(geometry, scrollY, y - headerHeight)
                val col = colAt(geometry, scrollX, x - headerWidth)
                if (row < 0 || col < 0) return
                val actualRow = snapshot.rowMap.getOrNull(row) ?: return
                val now = System.currentTimeMillis()
                val tapKey = (actualRow.toLong() shl 20) or col.toLong()
                if (tapKey == lastTapKey && now - lastTapAt <= 360L) {
                    lastTapKey = -1L
                    lastTapAt = 0L
                    latestDouble.value(actualRow, col)
                } else {
                    lastTapKey = tapKey
                    lastTapAt = now
                    latestSelect.value(actualRow, col)
                }
            }

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var last = down.position
                var dragging = false
                val inBody = down.position.x >= headerWidth && down.position.y >= headerHeight
                val downRow = if (inBody) rowAt(geometry, scrollY, down.position.y - headerHeight) else -1
                val downCol = if (inBody) colAt(geometry, scrollX, down.position.x - headerWidth) else -1
                val selectedDisplay = snapshot.displayRowOf(latestSelectedRow.value)
                // Dragging out of the selected cell grows a rectangular selection; dragging anywhere else pans.
                val selecting = inBody && downRow >= 0 && downCol >= 0 && downRow == selectedDisplay && downCol == latestSelectedCol.value
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - last
                    last = change.position
                    if (!dragging && (change.position - down.position).getDistance() > touchSlop) dragging = true
                    if (dragging) {
                        change.consume()
                        if (selecting) {
                            val bodyY = (change.position.y - headerHeight).coerceIn(0f, maxOf(0f, geometry.totalHeight - 1f))
                            val bodyX = (change.position.x - headerWidth).coerceIn(0f, maxOf(0f, geometry.totalWidth - 1f))
                            val row = rowAt(geometry, scrollY, bodyY)
                            val col = colAt(geometry, scrollX, bodyX)
                            if (row >= 0 && col >= 0) snapshot.rowMap.getOrNull(row)?.let { latestExtend.value(it, col) }
                        } else {
                            scrollX = (scrollX - delta.x).coerceIn(0f, maxOf(0f, geometry.totalWidth - bodyWidth))
                            scrollY = (scrollY - delta.y).coerceIn(0f, maxOf(0f, geometry.totalHeight - bodyHeight))
                        }
                    }
                }
                if (!dragging) tapAt(down.position)
            }
        },
    ) {
        val headerWidth = geometry.headerWidth
        val headerHeight = geometry.headerHeight
        val bodyWidth = (size.width - headerWidth).coerceAtLeast(1f)
        val bodyHeight = (size.height - headerHeight).coerceAtLeast(1f)
        val maxScrollX = maxOf(0f, geometry.totalWidth - bodyWidth)
        val maxScrollY = maxOf(0f, geometry.totalHeight - bodyHeight)
        val sx = scrollX.coerceIn(0f, maxScrollX)
        val sy = scrollY.coerceIn(0f, maxScrollY)
        val rows = geometry.rowHeights.size
        val cols = geometry.colWidths.size
        val selectedDisplayRow = snapshot.displayRowOf(selectedRow)
        val endDisplayRow = snapshot.displayRowOf(rangeEndRow).takeIf { it >= 0 } ?: selectedDisplayRow
        val rangeTopRow = if (selectedDisplayRow < 0) 0 else minOf(selectedDisplayRow, endDisplayRow).coerceIn(0, maxOf(0, rows - 1))
        val rangeBottomRow = if (selectedDisplayRow < 0) -1 else maxOf(selectedDisplayRow, endDisplayRow).coerceIn(0, maxOf(0, rows - 1))
        val rangeLeftCol = minOf(selectedCol, rangeEndCol).coerceIn(0, maxOf(0, cols - 1))
        val rangeRightCol = maxOf(selectedCol, rangeEndCol).coerceIn(0, maxOf(0, cols - 1))
        val firstRow = firstVisible(geometry.rowTops, rows, sy)
        val lastRow = lastVisible(geometry.rowTops, rows, sy + bodyHeight, firstRow)
        val firstCol = firstVisible(geometry.colLefts, cols, sx)
        val lastCol = lastVisible(geometry.colLefts, cols, sx + bodyWidth, firstCol)

        drawRect(palette.card, topLeft = Offset(headerWidth, headerHeight), size = Size(bodyWidth, bodyHeight))

        // Cell fills first, so text and grid sit above them.
        for (r in firstRow..lastRow) {
            val top = headerHeight + geometry.rowTops[r] - sy
            val height = geometry.rowHeights[r]
            for (c in firstCol..lastCol) {
                val cell = snapshot.cells[sheetCellKey(r, c)] ?: continue
                val fill = cell.fillColor ?: continue
                drawRect(
                    color = Color(fill),
                    topLeft = Offset(headerWidth + geometry.colLefts[c] - sx, top),
                    size = Size(geometry.colWidths[c], height),
                )
            }
        }

        val gridStroke = 0.5.dp.toPx()
        val borderStroke = 1.dp.toPx()
        val cellPadPx = 2.5.dp.toPx()
        for (r in firstRow..lastRow) {
            val y = headerHeight + geometry.rowTops[r + 1] - sy
            drawLine(palette.divider, Offset(headerWidth, y), Offset(size.width, y), gridStroke)
        }
        for (c in firstCol..lastCol) {
            val x = headerWidth + geometry.colLefts[c + 1] - sx
            drawLine(palette.divider, Offset(x, headerHeight), Offset(x, size.height), gridStroke)
        }

        val native = drawContext.canvas.nativeCanvas
        cellPaint.textAlign = AndroidPaint.Align.LEFT
        val defaultTextArgb = palette.text.toArgb()
        for (r in firstRow..lastRow) {
            val top = headerHeight + geometry.rowTops[r] - sy
            val height = geometry.rowHeights[r]
            for (c in firstCol..lastCol) {
                val cell = snapshot.cells[sheetCellKey(r, c)] ?: continue
                val left = headerWidth + geometry.colLefts[c] - sx
                val width = geometry.colWidths[c]
                if (cell.borders) {
                    drawRect(
                        color = palette.outline,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = Stroke(borderStroke),
                    )
                }
                if (cell.display.isNotEmpty()) {
                    drawSheetCellText(native, cellPaint, typefaces, reusableLines, cell, left, top, width, height, cellPadPx, defaultTextArgb)
                }
            }
        }

        val selectionAccent = palette.excel
        if (selectedDisplayRow >= 0 && rangeBottomRow >= firstRow && rangeTopRow <= lastRow && rangeRightCol >= firstCol && rangeLeftCol <= lastCol) {
            val left = headerWidth + geometry.colLefts[rangeLeftCol] - sx
            val top = headerHeight + geometry.rowTops[rangeTopRow] - sy
            val right = headerWidth + geometry.colLefts[rangeRightCol + 1] - sx
            val bottom = headerHeight + geometry.rowTops[rangeBottomRow + 1] - sy
            if (rangeTopRow != rangeBottomRow || rangeLeftCol != rangeRightCol) {
                drawRect(
                    color = selectionAccent.copy(alpha = 0.14f),
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                )
            }
            drawRect(
                color = selectionAccent,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(2.dp.toPx()),
            )
        }

        // Frozen row/column headers.
        drawRect(palette.cardMuted, Offset(0f, 0f), Size(size.width, headerHeight))
        drawRect(palette.cardMuted, Offset(0f, 0f), Size(headerWidth, size.height))
        drawLine(palette.divider, Offset(0f, headerHeight), Offset(size.width, headerHeight), borderStroke)
        drawLine(palette.divider, Offset(headerWidth, 0f), Offset(headerWidth, size.height), borderStroke)

        cellPaint.textAlign = AndroidPaint.Align.CENTER
        cellPaint.textSize = 11.sp.toPx()
        cellPaint.typeface = typefaces.header
        val headerNormalArgb = palette.textSecondary.toArgb()
        val headerSelectedArgb = selectionAccent.toArgb()
        val metrics = cellPaint.fontMetrics
        val centerOffset = -(metrics.descent + metrics.ascent) / 2f
        val textOffset = headerHeight / 2f + centerOffset
        for (c in firstCol..lastCol) {
            val left = headerWidth + geometry.colLefts[c] - sx
            val width = geometry.colWidths[c]
            val inRange = c in rangeLeftCol..rangeRightCol
            if (inRange) drawRect(selectionAccent.copy(alpha = 0.12f), Offset(left, 0f), Size(width, headerHeight))
            drawLine(palette.divider, Offset(left, 0f), Offset(left, headerHeight), gridStroke)
            cellPaint.color = if (inRange) headerSelectedArgb else headerNormalArgb
            native.drawText(sheetColumnLabel(c), left + width / 2f, textOffset, cellPaint)
        }
        for (r in firstRow..lastRow) {
            val actualRow = snapshot.rowMap.getOrNull(r) ?: continue
            val top = headerHeight + geometry.rowTops[r] - sy
            val height = geometry.rowHeights[r]
            val inRange = r in rangeTopRow..rangeBottomRow
            if (inRange) drawRect(selectionAccent.copy(alpha = 0.12f), Offset(0f, top), Size(headerWidth, height))
            drawLine(palette.divider, Offset(0f, top + height), Offset(headerWidth, top + height), gridStroke)
            cellPaint.color = if (inRange) headerSelectedArgb else headerNormalArgb
            native.drawText((actualRow + 1).toString(), headerWidth / 2f, top + height / 2f + centerOffset, cellPaint)
        }
    }
}

private class SheetTypefaces(
    val normal: Typeface,
    val bold: Typeface,
    val italic: Typeface,
    val boldItalic: Typeface,
    val header: Typeface,
)

private fun rowAt(geometry: SheetGeometry, scrollY: Float, bodyY: Float): Int {
    val count = geometry.rowHeights.size
    if (count <= 0) return -1
    val contentY = scrollY + bodyY
    if (contentY < 0f || contentY >= geometry.totalHeight) return -1
    var low = 0
    var high = count - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        when {
            contentY < geometry.rowTops[mid] -> high = mid - 1
            contentY >= geometry.rowTops[mid + 1] -> low = mid + 1
            else -> return mid
        }
    }
    return -1
}

private fun colAt(geometry: SheetGeometry, scrollX: Float, bodyX: Float): Int {
    val count = geometry.colWidths.size
    if (count <= 0) return -1
    val contentX = scrollX + bodyX
    if (contentX < 0f || contentX >= geometry.totalWidth) return -1
    var low = 0
    var high = count - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        when {
            contentX < geometry.colLefts[mid] -> high = mid - 1
            contentX >= geometry.colLefts[mid + 1] -> low = mid + 1
            else -> return mid
        }
    }
    return -1
}

private fun DrawScope.drawSheetCellText(
    native: android.graphics.Canvas,
    paint: AndroidPaint,
    typefaces: SheetTypefaces,
    lines: ArrayList<String>,
    cell: SheetCell,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    pad: Float,
    defaultTextColor: Int,
) {
    paint.color = cell.textColor ?: defaultTextColor
    val textPx = (cell.fontSize.coerceIn(6f, 40f) * 1.333f).sp.toPx()
    paint.textSize = textPx
    paint.typeface = when {
        cell.bold && cell.italic -> typefaces.boldItalic
        cell.bold -> typefaces.bold
        cell.italic -> typefaces.italic
        else -> typefaces.normal
    }
    val available = (width - 2f * pad).coerceAtLeast(1f)
    lines.clear()
    val rawDisplay = cell.display
    val source = if ('\n' in rawDisplay) rawDisplay.replace('\n', ' ') else rawDisplay
    if (cell.wrapText) {
        val lineHeight = textPx * 1.22f
        val maxLines = ((height - 2f) / lineHeight).toInt().coerceAtLeast(1)
        var remaining = source
        while (remaining.isNotEmpty() && lines.size < maxLines) {
            val measured = paint.breakText(remaining, true, available, null).coerceAtLeast(1)
            if (measured >= remaining.length) {
                lines.add(remaining)
                remaining = ""
            } else if (lines.size == maxLines - 1) {
                lines.add(fitSheetText(remaining, paint, available))
                remaining = ""
            } else {
                var cut = remaining.lastIndexOf(' ', measured)
                if (cut <= 0) cut = measured
                lines.add(remaining.substring(0, cut).trimEnd())
                remaining = remaining.substring(cut).trimStart()
            }
        }
    } else {
        lines.add(fitSheetText(source, paint, available))
    }
    if (lines.isEmpty() || (lines.size == 1 && lines[0].isEmpty())) return
    val metrics = paint.fontMetrics
    val lineHeight = textPx * 1.22f
    var baseline = if (cell.wrapText) {
        y + pad - metrics.ascent
    } else {
        y + (height - (metrics.descent - metrics.ascent)) / 2f - metrics.ascent
    }
    for (i in 0 until lines.size) {
        val line = lines[i]
        if (line.isEmpty()) {
            baseline += lineHeight
            continue
        }
        val textX = when (cell.alignment) {
            SheetAlign.LEFT -> x + pad
            SheetAlign.CENTER -> x + (width - paint.measureText(line)) / 2f
            SheetAlign.RIGHT -> x + width - pad - paint.measureText(line)
        }
        if (baseline - textPx <= y + height) {
            native.drawText(line, textX.coerceIn(x + 1f, maxOf(x + 1f, x + width - 1f)), baseline, paint)
        }
        baseline += lineHeight
    }
}

private fun fitSheetText(text: String, paint: AndroidPaint, maxWidth: Float): String {
    if (text.isEmpty()) return ""
    if (paint.measureText(text) <= maxWidth) return text
    var count = paint.breakText(text, true, maxWidth, null).coerceAtLeast(1)
    while (count > 1 && paint.measureText(text.substring(0, count).trimEnd() + "\u2026") > maxWidth) count--
    return text.substring(0, count).trimEnd() + "\u2026"
}

@Composable
private fun SheetFormatSheet(
    snapshot: SheetSnapshot,
    row: Int,
    col: Int,
    displayRow: Int,
    cell: SheetCell?,
    onApply: (SheetCellStyle, Float, Float) -> Unit,
    onDismiss: () -> Unit,
    rangeLabel: String? = null,
) {
    val palette = LucidTheme.palette
    var bold by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.bold ?: false) }
    var italic by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.italic ?: false) }
    var underline by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.underline ?: false) }
    var strike by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.strike ?: false) }
    var wrap by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.wrapText ?: false) }
    var borders by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.borders ?: false) }
    var fontSize by remember(snapshot.sheetIndex, row, col) { mutableFloatStateOf((cell?.fontSize ?: 11f).coerceIn(8f, 36f)) }
    var textColorIndex by remember(snapshot.sheetIndex, row, col) {
        mutableStateOf(SheetTextOptions.firstOrNull { it.argb == cell?.textColor }?.index ?: IndexedColors.BLACK1.index)
    }
    var fillColorIndex by remember(snapshot.sheetIndex, row, col) {
        mutableStateOf(SheetFillOptions.firstOrNull { it.argb == cell?.fillColor }?.index)
    }
    var alignment by remember(snapshot.sheetIndex, row, col) { mutableStateOf(cell?.alignment ?: SheetAlign.LEFT) }
    var rowHeight by remember(snapshot.sheetIndex, row, col) {
        mutableFloatStateOf(snapshot.rowHeightsDp.getOrElse(displayRow) { 26f }.coerceIn(24f, 160f))
    }
    var colWidth by remember(snapshot.sheetIndex, row, col) {
        mutableFloatStateOf(snapshot.colWidthsDp.getOrElse(col) { 84f }.coerceIn(48f, 300f))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            if (rangeLabel != null) "Format $rangeLabel" else "Format cell ${sheetCellName(row, col)}",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
        )
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (rangeLabel != null) {
                "The style is applied to every cell in $rangeLabel. Row height and column width apply when a single cell is selected."
            } else {
                "Styles use Excel's portable indexed colour palette so both .xls and .xlsx stay compatible. Only the selected cell is formatted."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            LucidChoiceChip("Bold", bold, { bold = !bold })
            LucidChoiceChip("Italic", italic, { italic = !italic })
            LucidChoiceChip("Underline", underline, { underline = !underline })
            LucidChoiceChip("Strike", strike, { strike = !strike })
            LucidChoiceChip("Wrap", wrap, { wrap = !wrap })
            LucidChoiceChip("Borders", borders, { borders = !borders })
        }
        Spacer(Modifier.height(LucidSpace.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Font size", style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text("${fontSize.roundToInt()} pt", style = MaterialTheme.typography.labelLarge, color = palette.primary)
        }
        Slider(
            value = fontSize,
            onValueChange = { fontSize = it.roundToInt().toFloat().coerceIn(8f, 36f) },
            valueRange = 8f..36f,
            steps = 27,
        )
        Spacer(Modifier.height(LucidSpace.xs))
        Text("Text colour", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
        ) {
            SheetTextOptions.forEachIndexed { index, option ->
                SheetColorDot(
                    option = option,
                    selected = textColorIndex == option.index,
                    description = "Text colour ${option.label}",
                    onClick = { textColorIndex = option.index ?: IndexedColors.BLACK1.index },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.md))
        Text("Fill colour", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LucidChoiceChip("No fill", fillColorIndex == null, { fillColorIndex = null })
            SheetFillOptions.forEach { option ->
                SheetColorDot(
                    option = option,
                    selected = fillColorIndex == option.index,
                    description = "Fill colour ${option.label}",
                    onClick = { fillColorIndex = option.index },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.md))
        Text("Alignment", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            SheetAlign.entries.forEach { value ->
                LucidChoiceChip(
                    label = value.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = alignment == value,
                    onClick = { alignment = value },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Row height: ${rowHeight.roundToInt()} dp", style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text("Column width: ${colWidth.roundToInt()} dp", style = MaterialTheme.typography.titleSmall, color = palette.text)
        }
        Slider(
            value = rowHeight,
            onValueChange = { rowHeight = (it / 2f).roundToInt() * 2f },
            valueRange = 24f..160f,
            steps = 33,
        )
        Slider(
            value = colWidth,
            onValueChange = { colWidth = (it / 4f).roundToInt() * 4f },
            valueRange = 48f..300f,
            steps = 31,
        )
        Spacer(Modifier.height(LucidSpace.md))
        Button(
            onClick = {
                onApply(
                    SheetCellStyle(
                        bold = bold,
                        italic = italic,
                        underline = underline,
                        strike = strike,
                        fontSize = fontSize,
                        textColorIndex = textColorIndex,
                        fillColorIndex = fillColorIndex,
                        alignment = alignment,
                        wrapText = wrap,
                        borders = borders,
                    ),
                    rowHeight,
                    colWidth,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Apply formatting & size") }
        Spacer(Modifier.height(LucidSpace.xs))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
    }
}

@Composable
private fun SheetColorDot(
    option: SheetColorOption,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(LucidSpace.touch)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$description${if (selected) ", selected" else ""}" },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = Color(option.argb),
            border = if (selected) BorderStroke(3.dp, LucidTheme.palette.text) else BorderStroke(1.dp, LucidTheme.palette.divider),
            modifier = Modifier.size(30.dp),
        ) {}
    }
}

@Composable
private fun SheetSortSheet(
    snapshot: SheetSnapshot,
    column: Int,
    onSort: (Boolean, Boolean) -> Unit,
    onFilter: (String) -> Unit,
    onClearFilter: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    var keepHeader by remember { mutableStateOf(true) }
    var query by remember(column, snapshot.filter) {
        mutableStateOf(snapshot.filter?.takeIf { it.column == column }?.query.orEmpty())
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Sort & filter column ${sheetColumnLabel(column)}", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Sort or filter uses the column of the selected cell. To use another column, close this sheet, tap a cell there, then reopen.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        LucidChoiceChip("Keep first used row as header", keepHeader, { keepHeader = !keepHeader })
        Spacer(Modifier.height(LucidSpace.md))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            Button(
                onClick = { onSort(true, keepHeader) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Sort A → Z") }
            Button(
                onClick = { onSort(false, keepHeader) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Sort Z → A") }
        }
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Sorting moves values, formulas and styles within the used rows. Relative references inside moved formulas are kept as written.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.xxl))
        Text("Filter view", style = MaterialTheme.typography.titleMedium, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Shows only rows whose value in column ${sheetColumnLabel(column)} contains the text. Row 1 always stays visible. Filtering is a view and does not hide rows in the saved file.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Contains") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            Button(
                onClick = { onFilter(query) },
                enabled = query.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Apply filter") }
            TextButton(
                onClick = onClearFilter,
                enabled = snapshot.filter != null,
                modifier = Modifier.heightIn(min = 50.dp),
            ) { Text("Clear filter") }
        }
        Spacer(Modifier.height(LucidSpace.sm))
        Text(
            "Currently ${snapshot.rowMap.size} rows are shown${if (snapshot.filter != null) " with a filter" else ""}.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Close") }
    }
}

@Composable
private fun SheetFindSheet(
    vm: SheetViewModel,
    snapshot: SheetSnapshot,
    onReplace: (String, String, Boolean) -> Unit,
    onJump: (SheetSearchHit) -> Unit,
) {
    val palette = LucidTheme.palette
    var query by remember { mutableStateOf(vm.searchQuery) }
    var replacement by remember { mutableStateOf("") }
    var wholeWorkbook by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Search & replace", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Find works on displayed cell values. Replace updates text cells and formula text; numbers and booleans stay unchanged.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            LucidChoiceChip("This sheet", !wholeWorkbook, { wholeWorkbook = false })
            LucidChoiceChip("Whole workbook", wholeWorkbook, { wholeWorkbook = true })
        }
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Find") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search(query, wholeWorkbook) }),
            trailingIcon = {
                if (vm.searching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.primary,
                    )
                } else {
                    IconButton(onClick = { vm.search(query, wholeWorkbook) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search workbook")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = replacement,
            onValueChange = { replacement = it },
            label = { Text("Replace with") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        Button(
            onClick = { onReplace(query, replacement, wholeWorkbook) },
            enabled = query.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Replace all matches") }
        Spacer(Modifier.height(LucidSpace.md))
        when {
            vm.searchQuery.length == 1 -> Text("Type at least 2 characters to search.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            vm.searchQuery.isBlank() -> Text("Search ${if (wholeWorkbook) "every worksheet" else "this worksheet"} offline.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            !vm.searching && vm.searchResults.isEmpty() -> Text(
                "No matches for \u201C${vm.searchQuery}\u201D.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                modifier = Modifier.padding(vertical = LucidSpace.lg),
            )
            else -> {
                Text(
                    "${vm.searchResults.size}${if (vm.searchResults.size == 200) "+" else ""} ${if (vm.searchResults.size == 1) "match" else "matches"} · tap to jump",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.xs))
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    itemsIndexed(vm.searchResults.take(150)) { _, hit ->
                        Surface(
                            onClick = { onJump(hit) },
                            color = androidx.compose.ui.graphics.Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(vertical = LucidSpace.sm)) {
                                Text(
                                    "${hit.sheetName} · ${sheetCellName(hit.row, hit.col)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary,
                                )
                                Text(
                                    hit.snippet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
