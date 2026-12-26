@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.luciddocs.app

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class WordCellEdit(
    val table: WordBlock.Table,
    val row: Int,
    val col: Int,
    val text: String,
)

private val WordInkColors = listOf(
    0xFF171A18.toInt(),
    0xFFC7483B.toInt(),
    0xFF8A6A3B.toInt(),
    0xFF2F6FC4.toInt(),
    0xFFB7791F.toInt(),
    0xFF6B4FA3.toInt(),
)

/** Word computes list markers from numbering definitions, so Lucid Docs mirrors them while showing blocks. */
private fun wordListLabels(blocks: List<WordBlock>): Map<String, String> {
    val labels = HashMap<String, String>()
    var number = 0
    for (block in blocks) {
        if (block !is WordBlock.Paragraph) {
            number = 0
            continue
        }
        when (block.list) {
            WordListStyle.BULLET -> {
                labels[block.key] = "•"
                number = 0
            }
            WordListStyle.NUMBERED -> {
                number += 1
                labels[block.key] = "$number."
            }
            WordListStyle.NONE -> number = 0
        }
    }
    return labels
}

private val MANUAL_LIST_PREFIX_REGEX = Regex("^\\s*\\d+[.)]\\s+")
private val STRIP_LIST_PREFIX_REGEX = Regex("^\\d+[.)]\\s+")

private fun hasManualListPrefix(text: String): Boolean =
    text.trimStart().startsWith("• ") || MANUAL_LIST_PREFIX_REGEX.containsMatchIn(text)

@Composable
fun WordScreen(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val message: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) } }
    val factory = remember(doc.id, repo) { WordViewModelFactory(app, repo.fileFor(doc)) }
    val vm: WordViewModel = viewModel(key = "word-${doc.id}", factory = factory)
    val io = rememberDocumentIo(doc = doc, repo = repo, scope = scope, onMessage = message) { vm.exportBytes() }
    val snapshot = vm.snapshot

    var selectedTarget by remember { mutableStateOf<WordParagraphTarget?>(null) }
    var editingBlock by remember { mutableStateOf<WordBlock.Paragraph?>(null) }
    var addingParagraph by remember { mutableStateOf(false) }
    var cellEdit by remember { mutableStateOf<WordCellEdit?>(null) }
    var showFind by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showExportPdf by remember { mutableStateOf(false) }
    var showInsertTable by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val listLabels = remember(snapshot) { snapshot?.let { wordListLabels(it.blocks) } ?: emptyMap() }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes == null) {
                    message("The selected image could not be read.")
                } else if (snapshot?.legacy == true) {
                    message("Image insertion is available for .docx documents. Legacy .doc images are preserved but cannot be added here.")
                } else {
                    val fallback = snapshot?.blocks?.filterIsInstance<WordBlock.Paragraph>()?.lastOrNull()?.target
                    vm.insertImage(selectedTarget ?: fallback, bytes, message)
                }
            }
        }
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
            vm.loading -> "Opening Word document…"
            snapshot != null -> "${snapshot.blocks.size} ${if (snapshot.blocks.size == 1) "block" else "blocks"} · ${if (snapshot.legacy) "DOC" else "DOCX"} · ${if (vm.dirty) "Unsaved changes" else "Offline"}"
            else -> "Word"
        },
        onBack = onBack,
        dirty = vm.dirty,
        snackbarHostState = snackbar,
        topActions = {
            IconButton(onClick = saveLocal, enabled = snapshot != null && !saving && vm.dirty) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Save Word edits",
                    tint = if (vm.dirty) LucidTheme.palette.primary else LucidTheme.palette.textSecondary,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = snapshot != null) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More Word actions", tint = LucidTheme.palette.text)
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
                        text = { Text("Insert table…") },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        onClick = { menuOpen = false; showInsertTable = true },
                    )
                    DropdownMenuItem(
                        text = { Text("About Word editing") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = { menuOpen = false; showAbout = true },
                    )
                }
            }
        },
        bottomBar = {
            if (snapshot != null) {
                BottomActionBar {
                    BottomActionButton(
                        label = "Add",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            if (snapshot.legacy) {
                                message("Adding paragraphs is only available for .docx. Legacy .doc keeps its paragraph structure.")
                            } else {
                                addingParagraph = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    BottomActionButton("Find", Icons.Rounded.Search, { showFind = true }, Modifier.weight(1f))
                    BottomActionButton(
                        label = "Image",
                        icon = Icons.Rounded.Photo,
                        onClick = {
                            if (snapshot.legacy) {
                                message("Image insertion is available for .docx documents.")
                            } else {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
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
                    Text("Opening Word document…", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                }
                vm.error != null -> EmptyState(
                    icon = kindIcon(DocumentKind.WORD),
                    title = "Could not open this document",
                    message = vm.error ?: "The Word file could not be parsed.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )
                snapshot == null -> Unit
                else -> {
                    val selectedParagraph = remember(snapshot, selectedTarget) {
                        snapshot.blocks.firstOrNull {
                            it is WordBlock.Paragraph && it.target == selectedTarget
                        } as? WordBlock.Paragraph
                    }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WordFormatBar(
                            block = selectedParagraph,
                            onApply = { target, text, style -> vm.updateParagraph(target, text, style, message) },
                        )
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .padding(horizontal = LucidSpace.md, vertical = LucidSpace.sm)
                                .clip(MaterialTheme.shapes.medium)
                                .background(LucidTheme.palette.card)
                                .border(1.dp, LucidTheme.palette.divider, MaterialTheme.shapes.medium),
                            contentPadding = PaddingValues(horizontal = LucidSpace.lg, vertical = LucidSpace.lg),
                            verticalArrangement = Arrangement.spacedBy(LucidSpace.sm),
                        ) {
                            item(key = "word-hint") {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = LucidTheme.palette.primarySoft,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(LucidSpace.md),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = LucidTheme.palette.onPrimarySoft,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(LucidSpace.sm))
                                        Text(
                                            if (snapshot.legacy) {
                                                "Tap a paragraph to edit text, formatting or alignment. Legacy .doc supports text edits and find & replace; table structure and image insertion need .docx."
                                            } else {
                                                "Tap a paragraph or table cell to edit it. Insert a table from the ⋮ menu; tap a cell to add rows or columns. Tap Image to place a picture in the selected paragraph."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LucidTheme.palette.onPrimarySoft,
                                        )
                                    }
                                }
                            }
                            items(snapshot.blocks, key = { it.key }) { block ->
                                when (block) {
                                    is WordBlock.Paragraph -> WordParagraphView(
                                        block = block,
                                        images = snapshot.images,
                                        listLabel = listLabels[block.key],
                                        selected = block.target == selectedTarget,
                                        cachedImage = vm::cachedImage,
                                        decodeImage = vm::decodeImage,
                                        onClick = {
                                            selectedTarget = block.target
                                            editingBlock = block
                                        },
                                    )
                                    is WordBlock.Table -> WordTableBlockView(
                                        block = block,
                                        onCellClick = { row, col, text ->
                                            cellEdit = WordCellEdit(block, row, col, text)
                                        },
                                    )
                                }
                            }
                            if (snapshot.blocks.isEmpty()) {
                                item(key = "word-empty") {
                                    EmptyState(
                                        icon = kindIcon(DocumentKind.WORD),
                                        title = "This document is empty",
                                        message = "Add a paragraph to begin writing.",
                                        actionLabel = if (snapshot.legacy) null else "Add paragraph",
                                        onAction = if (snapshot.legacy) null else ({ addingParagraph = true }),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingBlock != null) {
        ModalBottomSheet(
            onDismissRequest = { editingBlock = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            WordParagraphEditor(
                block = editingBlock,
                legacy = snapshot?.legacy == true,
                onApply = { text, style ->
                    val current = editingBlock
                    if (current != null) {
                        vm.updateParagraph(current.target, text, style, message)
                        selectedTarget = current.target
                    }
                    editingBlock = null
                },
                onDelete = editingBlock?.let { block ->
                    {
                        vm.deleteParagraph(block.target, message)
                        selectedTarget = null
                        editingBlock = null
                    }
                },
                onDismiss = { editingBlock = null },
            )
        }
    }

    if (addingParagraph) {
        ModalBottomSheet(
            onDismissRequest = { addingParagraph = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            WordParagraphEditor(
                block = null,
                legacy = false,
                onApply = { text, style ->
                    vm.addParagraph(text, style, message)
                    addingParagraph = false
                },
                onDelete = null,
                onDismiss = { addingParagraph = false },
            )
        }
    }

    cellEdit?.let { edit ->
        ModalBottomSheet(
            onDismissRequest = { cellEdit = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            WordCellEditor(
                edit = edit,
                columns = edit.table.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1,
                rowCount = edit.table.rows.size,
                onApply = { value ->
                    vm.setCellText(edit.table.bodyIndex, edit.row, edit.col, value, message)
                    cellEdit = null
                },
                onAddRow = {
                    vm.addTableRow(edit.table.bodyIndex, edit.row, message)
                    cellEdit = null
                },
                onRemoveRow = {
                    vm.removeTableRow(edit.table.bodyIndex, edit.row, message)
                    cellEdit = null
                },
                onAddColumn = {
                    vm.addTableColumn(edit.table.bodyIndex, message)
                    cellEdit = null
                },
                onRemoveColumn = {
                    vm.removeTableColumn(edit.table.bodyIndex, edit.col, message)
                    cellEdit = null
                },
                onDismiss = { cellEdit = null },
            )
        }
    }

    if (showInsertTable) {
        WordInsertTableDialog(
            hasAnchor = selectedTarget != null,
            onInsert = { rows, cols ->
                showInsertTable = false
                if (snapshot?.legacy == true) {
                    message("Tables can only be inserted in .docx documents.")
                } else {
                    val fallback = snapshot?.blocks?.lastOrNull()?.let { block ->
                        when (block) {
                            is WordBlock.Paragraph -> block.target
                            is WordBlock.Table -> WordParagraphTarget(block.bodyIndex)
                        }
                    }
                    vm.insertTable(selectedTarget ?: fallback, rows, cols, message)
                }
            },
            onDismiss = { showInsertTable = false },
        )
    }

    if (showFind) {
        ModalBottomSheet(
            onDismissRequest = { showFind = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            WordFindSheet(
                legacy = snapshot?.legacy == true,
                onReplace = { find, replacement ->
                    vm.replaceAll(find, replacement, message)
                    showFind = false
                },
            )
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Offline Word editing", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Lucid Docs edits real DOC and DOCX files with Apache POI on this device. DOCX supports paragraph text and formatting, headings, real Word bulleted and numbered lists, alignment, tables you can insert and restructure cell by cell, and images. Legacy DOC supports text, run formatting, alignment, list prefixes and find & replace. Complex layouts, SmartArt, charts, macros and embedded objects are preserved when untouched but are not editable here. Fonts you do not have on the phone may reflow visually.",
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
            DocumentPdfExporter.export(DocumentKind.WORD, vm.exportBytes(), LucidApp.lucidFontBytes(context))
        },
    )
}

@Composable
private fun WordParagraphView(
    block: WordBlock.Paragraph,
    images: Map<String, ByteArray>,
    listLabel: String?,
    selected: Boolean,
    cachedImage: (String) -> ImageBitmap?,
    decodeImage: suspend (String, ByteArray) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val palette = LucidTheme.palette
    val baseSize = when (block.heading) {
        1 -> 26f
        2 -> 21f
        3 -> 18f
        else -> 16f
    }
    val lineHeight = baseSize * 1.42f
    val align = when (block.alignment) {
        WordAlign.LEFT -> TextAlign.Start
        WordAlign.CENTER -> TextAlign.Center
        WordAlign.RIGHT -> TextAlign.End
        WordAlign.JUSTIFY -> TextAlign.Justify
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = baseSize.sp,
        lineHeight = lineHeight.sp,
        fontWeight = when {
            block.heading > 0 -> FontWeight.Bold
            block.boldSummary() -> FontWeight.SemiBold
            else -> FontWeight.Normal
        },
    )
    val annotated = remember(block.text, block.runs, block.heading, listLabel, palette.text, palette.primary) {
        buildAnnotatedString {
            if (listLabel != null && !hasManualListPrefix(block.text)) {
                withStyle(SpanStyle(color = palette.primary, fontWeight = FontWeight.Bold)) { append("$listLabel  ") }
            }
            if (block.runs.isEmpty()) {
                append(block.text.removePrefix("• "))
            } else {
                block.runs.forEach { run ->
                    withStyle(
                        SpanStyle(
                            fontWeight = if (run.bold || block.heading > 0) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = when {
                                run.underline && run.strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                                run.underline -> TextDecoration.Underline
                                run.strike -> TextDecoration.LineThrough
                                else -> null
                            },
                            color = run.color?.let { Color(it) } ?: palette.text,
                            fontSize = (run.fontSize.coerceIn(7f, 44f) * 1.32f).sp,
                        ),
                    ) { append(run.text) }
                }
            }
        }
    }
    val isEmpty = block.text.isBlank() && block.images.isEmpty()
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) palette.primarySoft.copy(alpha = 0.7f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (isEmpty) "Empty paragraph. Tap to edit." else {
                    "${if (block.heading > 0) "Heading" else "Paragraph"}: ${block.text.take(180)}. Tap to edit."
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LucidSpace.sm, vertical = LucidSpace.sm),
        ) {
            if (isEmpty) {
                Text(
                    "Empty paragraph · tap to edit",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.78f),
                )
            } else if (block.text.isNotBlank()) {
                Text(
                    text = annotated,
                    style = textStyle,
                    color = palette.text,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            block.images.forEach { imageId ->
                images[imageId]?.let { bytes ->
                    Spacer(Modifier.height(LucidSpace.sm))
                    WordImage(imageId, bytes, cachedImage, decodeImage)
                }
            }
        }
    }
}

private fun WordBlock.Paragraph.boldSummary(): Boolean =
    runs.isNotEmpty() && runs.all { it.bold }

@Composable
private fun WordImage(
    id: String,
    bytes: ByteArray,
    cachedImage: (String) -> ImageBitmap?,
    decodeImage: suspend (String, ByteArray) -> ImageBitmap?,
) {
    var image by remember(id) { mutableStateOf(cachedImage(id)) }
    LaunchedEffect(id) {
        if (image == null) {
            image = decodeImage(id, bytes)
        }
    }
    val current = image
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = "Image embedded in this Word document",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio((current.width.toFloat() / current.height.coerceAtLeast(1)).coerceIn(0.35f, 3.4f))
                .clip(MaterialTheme.shapes.small),
        )
    }
}

@Composable
private fun WordTableBlockView(
    block: WordBlock.Table,
    onCellClick: (Int, Int, String) -> Unit,
) {
    val palette = LucidTheme.palette
    val columns = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(BorderStroke(1.dp, palette.divider), MaterialTheme.shapes.medium)
            .background(palette.card),
    ) {
        block.rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                for (colIndex in 0 until columns) {
                    val text = row.getOrNull(colIndex).orEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (rowIndex == 0) palette.cardMuted else Color.Transparent)
                            .border(BorderStroke(0.5.dp, palette.divider))
                            .clickable { onCellClick(rowIndex, colIndex, text) }
                            .padding(LucidSpace.sm)
                            .semantics { contentDescription = "Table cell row ${rowIndex + 1}, column ${colIndex + 1}: ${text.ifBlank { "empty" }}. Tap to edit." },
                    ) {
                        Text(
                            text = text.ifBlank { " " },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = palette.text,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordCellEditor(
    edit: WordCellEdit,
    columns: Int,
    rowCount: Int,
    onApply: (String) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: () -> Unit,
    onAddColumn: () -> Unit,
    onRemoveColumn: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    var text by remember(edit) { mutableStateOf(edit.text) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Edit table cell", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Row ${edit.row + 1} of $rowCount, column ${edit.col + 1} of $columns. Save to keep the edit.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Cell text") },
            minLines = 2,
            maxLines = 6,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.md))
        Text("Table structure", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            LucidChoiceChip("Add row below", false, onAddRow)
            LucidChoiceChip("Add column", false, onAddColumn)
            LucidChoiceChip("Delete row", false, onRemoveRow)
            if (columns > 1) LucidChoiceChip("Delete column", false, onRemoveColumn)
        }
        Spacer(Modifier.height(LucidSpace.lg))
        Button(
            onClick = { onApply(text) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Apply") }
        Spacer(Modifier.height(LucidSpace.xs))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
    }
}

@Composable
private fun WordInsertTableDialog(
    hasAnchor: Boolean,
    onInsert: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    var rows by remember { mutableIntStateOf(2) }
    var cols by remember { mutableIntStateOf(2) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert table", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    if (hasAnchor) "The table is placed after the selected paragraph. Tap any cell to edit it."
                    else "The table is added at the end of the document. Tap any cell to edit it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.md))
                WordStepperRow("Rows", rows, 1, 20) { rows = it }
                WordStepperRow("Columns", cols, 1, 6) { cols = it }
            }
        },
        confirmButton = { TextButton(onClick = { onInsert(rows, cols) }) { Text("Insert") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = palette.card,
        shape = MaterialTheme.shapes.large,
    )
}

@Composable
private fun WordStepperRow(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange(value - 1) }, enabled = value > min) { Text("−") }
            Text("$value", style = MaterialTheme.typography.titleMedium, color = LucidTheme.palette.text)
            TextButton(onClick = { onChange(value + 1) }, enabled = value < max) { Text("+") }
        }
    }
}

@Composable
private fun WordParagraphEditor(
    block: WordBlock.Paragraph?,
    legacy: Boolean,
    onApply: (String, WordEditStyle) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    val firstRun = block?.runs?.firstOrNull()
    var text by remember(block?.key) {
        mutableStateOf(
            block?.text?.let { raw ->
                if (block.list == WordListStyle.NONE) raw
                else raw.trimStart().removePrefix("• ").replace(STRIP_LIST_PREFIX_REGEX, "")
            }.orEmpty(),
        )
    }
    var bold by remember(block?.key) {
        mutableStateOf(block?.runs?.let { runs -> runs.isNotEmpty() && runs.all { it.bold } } ?: false)
    }
    var italic by remember(block?.key) {
        mutableStateOf(block?.runs?.let { runs -> runs.isNotEmpty() && runs.all { it.italic } } ?: false)
    }
    var underline by remember(block?.key) {
        mutableStateOf(block?.runs?.let { runs -> runs.isNotEmpty() && runs.all { it.underline } } ?: false)
    }
    var strike by remember(block?.key) {
        mutableStateOf(block?.runs?.let { runs -> runs.isNotEmpty() && runs.all { it.strike } } ?: false)
    }
    var fontSize by remember(block?.key) { mutableFloatStateOf(firstRun?.fontSize ?: if (block?.heading == 1) 18f else 12f) }
    var color by remember(block?.key) { mutableStateOf(firstRun?.color) }
    var alignment by remember(block?.key) { mutableStateOf(block?.alignment ?: WordAlign.LEFT) }
    var heading by remember(block?.key) { mutableIntStateOf(block?.heading ?: 0) }
    var bullet by remember(block?.key) { mutableStateOf(block?.list ?: WordListStyle.NONE) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            if (block == null) "Add paragraph" else "Edit paragraph",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
        )
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (legacy) "Legacy .doc formatting is applied to this paragraph's runs." else "Formatting applies to the whole paragraph. Fine-grained mixed formatting inside it is simplified when you edit it.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Paragraph text") },
            minLines = 4,
            maxLines = 10,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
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
        }
        Spacer(Modifier.height(LucidSpace.md))

        Text("List", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            LucidChoiceChip("None", bullet == WordListStyle.NONE, { bullet = WordListStyle.NONE })
            LucidChoiceChip("Bulleted", bullet == WordListStyle.BULLET, { bullet = WordListStyle.BULLET })
            LucidChoiceChip("Numbered", bullet == WordListStyle.NUMBERED, { bullet = WordListStyle.NUMBERED })
        }
        if (legacy) {
            Spacer(Modifier.height(LucidSpace.xs))
            Text(
                "Legacy .doc paragraphs keep list markers as typed prefixes instead of Word numbering definitions.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(LucidSpace.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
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
        Spacer(Modifier.height(LucidSpace.sm))

        Text("Text colour", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LucidChoiceChip("Auto", color == null, { color = null })
            WordInkColors.forEachIndexed { index, value ->
                Box(
                    modifier = Modifier
                        .size(LucidSpace.touch)
                        .clip(CircleShape)
                        .clickable { color = value }
                        .semantics { contentDescription = "Text colour ${index + 1}${if (color == value) ", selected" else ""}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(value),
                        border = if (color == value) BorderStroke(3.dp, palette.text) else null,
                        modifier = Modifier.size(30.dp),
                    ) {}
                }
            }
        }
        Spacer(Modifier.height(LucidSpace.md))

        Text("Alignment", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            WordAlign.entries.forEach { value ->
                LucidChoiceChip(
                    label = value.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = alignment == value,
                    onClick = { alignment = value },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.md))

        Text("Paragraph style", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            listOf(0 to "Body", 1 to "Heading 1", 2 to "Heading 2", 3 to "Heading 3").forEach { (level, label) ->
                LucidChoiceChip(
                    label = label,
                    selected = heading == level,
                    onClick = {
                        heading = level
                        if (level > 0 && fontSize <= 12.1f) {
                            fontSize = when (level) {
                                1 -> 18f
                                2 -> 15f
                                else -> 13f
                            }
                        }
                    },
                )
            }
        }
        if (legacy) {
            Spacer(Modifier.height(LucidSpace.xs))
            Text(
                "Legacy DOC cannot create new heading styles; heading choices here apply larger bold run formatting. Table structure and images cannot be added in .doc.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(LucidSpace.lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    onApply(
                        text.trim(),
                        WordEditStyle(
                            bold = bold,
                            italic = italic,
                            underline = underline,
                            strike = strike,
                            fontSize = fontSize,
                            color = color,
                            alignment = alignment,
                            heading = heading,
                            list = bullet,
                        ),
                    )
                },
                enabled = text.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text(if (block == null) "Add paragraph" else "Apply changes") }
            if (onDelete != null) {
                Spacer(Modifier.width(LucidSpace.sm))
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete", color = palette.error)
                }
            }
        }
        Spacer(Modifier.height(LucidSpace.xs))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
    }

    if (confirmDelete && onDelete != null) {
        ConfirmDialog(
            title = "Delete paragraph?",
            text = "This removes the paragraph from your Lucid Docs working copy when you save. Original files are never changed.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun WordFindSheet(
    legacy: Boolean,
    onReplace: (String, String) -> Unit,
) {
    val palette = LucidTheme.palette
    var find by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Find & replace", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (legacy) "Replaces text across every legacy .doc paragraph while keeping the file valid."
            else "Replaces text across body paragraphs and table cells. Untouched runs and document structure stay intact.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = find,
            onValueChange = { find = it },
            label = { Text("Find") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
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
        Spacer(Modifier.height(LucidSpace.md))
        Button(
            onClick = { onReplace(find, replacement) },
            enabled = find.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Replace all") }
    }
}


/** Contextual formatting bar for the selected paragraph, applied through the real Word engine. */
@Composable
private fun WordFormatBar(
    block: WordBlock.Paragraph?,
    onApply: (WordParagraphTarget, String, WordEditStyle) -> Unit,
) {
    val palette = LucidTheme.palette
    if (block == null) return
    val runs = block.runs
    val allBold = runs.isNotEmpty() && runs.all { it.bold }
    val allItalic = runs.isNotEmpty() && runs.all { it.italic }
    val allUnderline = runs.isNotEmpty() && runs.all { it.underline }
    val firstRun = runs.firstOrNull()

    fun style(): WordEditStyle = WordEditStyle(
        bold = allBold,
        italic = allItalic,
        underline = allUnderline,
        strike = runs.isNotEmpty() && runs.all { it.strike },
        fontSize = firstRun?.fontSize ?: 12f,
        color = firstRun?.color,
        alignment = block.alignment,
        heading = block.heading,
        list = block.list,
    )

    fun apply(change: (WordEditStyle) -> WordEditStyle) {
        onApply(block.target, block.text, change(style()))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.md, vertical = LucidSpace.sm),
        contentAlignment = Alignment.Center,
    ) {
        LucidCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = LucidSpace.sm, vertical = LucidSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.xxs),
            ) {
                WordFormatButton(Icons.Rounded.FormatBold, "Bold", allBold) { apply { it.copy(bold = !it.bold) } }
                WordFormatButton(Icons.Rounded.FormatItalic, "Italic", allItalic) { apply { it.copy(italic = !it.italic) } }
                WordFormatButton(Icons.Rounded.FormatUnderlined, "Underline", allUnderline) { apply { it.copy(underline = !it.underline) } }
                WordFormatButton(Icons.Rounded.FormatStrikethrough, "Strikethrough", runs.isNotEmpty() && runs.all { it.strike }) { apply { it.copy(strike = !it.strike) } }
                WordFormatButton(Icons.Rounded.FormatAlignLeft, "Align left", block.alignment == WordAlign.LEFT) { apply { it.copy(alignment = WordAlign.LEFT) } }
                WordFormatButton(Icons.Rounded.FormatAlignCenter, "Align centre", block.alignment == WordAlign.CENTER) { apply { it.copy(alignment = WordAlign.CENTER) } }
                WordFormatButton(Icons.Rounded.FormatAlignRight, "Align right", block.alignment == WordAlign.RIGHT) { apply { it.copy(alignment = WordAlign.RIGHT) } }
                WordFormatButton(Icons.Rounded.FormatListBulleted, "Bulleted list", block.list == WordListStyle.BULLET) {
                    apply { it.copy(list = if (block.list == WordListStyle.BULLET) WordListStyle.NONE else WordListStyle.BULLET) }
                }
                WordFormatButton(Icons.Rounded.FormatListNumbered, "Numbered list", block.list == WordListStyle.NUMBERED) {
                    apply { it.copy(list = if (block.list == WordListStyle.NUMBERED) WordListStyle.NONE else WordListStyle.NUMBERED) }
                }
            }
        }
    }
}

@Composable
private fun WordFormatButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (active) palette.primarySoft else Color.Transparent,
        modifier = Modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) palette.primary else palette.textSecondary,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
