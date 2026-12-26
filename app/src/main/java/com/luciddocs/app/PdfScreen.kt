@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.luciddocs.app

import android.app.Application
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class PdfTool(val label: String, val icon: ImageVector, val markType: PdfMarkType?) {
    NONE("None", Icons.Rounded.Close, null),
    PEN("Pen", Icons.Rounded.Edit, PdfMarkType.INK),
    HIGHLIGHT("Highlight", Icons.Rounded.FormatColorFill, PdfMarkType.HIGHLIGHT),
    UNDERLINE("Underline", Icons.Rounded.FormatUnderlined, PdfMarkType.UNDERLINE),
    STRIKE("Strike", Icons.Rounded.FormatStrikethrough, PdfMarkType.STRIKEOUT),
    TEXT("Text", Icons.Rounded.TextFields, null),
    NOTE("Note", Icons.Rounded.StickyNote2, null),
    SIGN("Sign", Icons.Rounded.Gesture, PdfMarkType.SIGNATURE),
}

private fun pdfMarkLabel(type: PdfMarkType): String = when (type) {
    PdfMarkType.INK -> "Ink"
    PdfMarkType.HIGHLIGHT -> "Highlight"
    PdfMarkType.UNDERLINE -> "Underline"
    PdfMarkType.STRIKEOUT -> "Strikethrough"
    PdfMarkType.TEXT -> "Text stamp"
    PdfMarkType.SIGNATURE -> "Signature"
    PdfMarkType.NOTE -> "Note"
}

private val PdfInkColors = listOf(
    0xFF2563EB.toInt(),
    0xFF0F172A.toInt(),
    0xFFEF4444.toInt(),
    0xFFF59E0B.toInt(),
    0xFF16A34A.toInt(),
    0xFF7C3AED.toInt(),
)

private val PdfOverlayPill = Color(0xCC0F172A)

@Composable
fun PdfScreen(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val message: (String) -> Unit = remember(scope, snackbar) {
        { text -> scope.launch { snackbar.showSnackbar(text) } }
    }
    val factory = remember(doc.id, repo) { PdfViewModelFactory(app, repo.fileFor(doc)) }
    val vm: PdfViewModel = viewModel(key = "pdf-${doc.id}", factory = factory)
    val io = rememberDocumentIo(doc = doc, repo = repo, scope = scope, onMessage = message) { vm.exportBytes() }
    val reportClipboard = LocalClipboardManager.current
    val settings by repo.settings.collectAsState()
    val continuousScroll = settings.pdfContinuousScroll

    val zoomState = remember { mutableFloatStateOf(1f) }
    val zoomed by remember { derivedStateOf { zoomState.floatValue > 1.05f } }
    var continuousPan by remember { mutableStateOf(Offset.Zero) }
    var toolName by rememberSaveable { mutableStateOf(PdfTool.NONE.name) }
    val tool = runCatching { PdfTool.valueOf(toolName) }.getOrDefault(PdfTool.NONE)
    var colorIndex by rememberSaveable { mutableIntStateOf(0) }
    var showTools by remember { mutableStateOf(false) }
    var showPages by remember { mutableStateOf(false) }
    var showForms by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showGoToPage by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var initialJumpDone by rememberSaveable { mutableStateOf(false) }
    var textAnchor by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    var noteAnchor by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    var editingNote by remember { mutableStateOf<PdfMark?>(null) }
    var pageText by remember { mutableStateOf<String?>(null) }

    val pagerState = rememberPagerState(pageCount = { vm.pageCount.coerceAtLeast(1) })
    val listState = rememberLazyListState()

    val continuousCurrentPage by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            if (visible.isEmpty()) {
                listState.firstVisibleItemIndex
            } else {
                val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                visible.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - center) }?.index
                    ?: listState.firstVisibleItemIndex
            }
        }
    }

    val currentPage = (if (continuousScroll) continuousCurrentPage else pagerState.currentPage)
        .coerceIn(0, maxOf(0, vm.pageCount - 1))

    DisposableEffect(doc.id) {
        onDispose { repo.flushProgress() }
    }

    // Render at screen resolution: sharp at fit-to-page, cheap enough to keep scrolling smooth.
    val configuration = LocalConfiguration.current
    val renderWidth = remember(configuration.screenWidthDp, configuration.densityDpi) {
        val screenPx = configuration.screenWidthDp * configuration.densityDpi / 160f
        screenPx.roundToInt().coerceIn(720, 1280)
    }

    val jumpToPage: (Int) -> Unit = { target ->
        val safe = target.coerceIn(0, maxOf(0, vm.pageCount - 1))
        scope.launch {
            if (continuousScroll) {
                listState.scrollToItem(safe)
            } else {
                pagerState.animateScrollToPage(safe)
            }
        }
    }

    // Reset zoom when toggling continuous scroll or switching pages in single-page mode.
    LaunchedEffect(continuousScroll) {
        zoomState.floatValue = 1f
        continuousPan = Offset.Zero
        if (!vm.loading && vm.pageCount > 0) {
            val target = currentPage.coerceIn(0, vm.pageCount - 1)
            if (continuousScroll) {
                listState.scrollToItem(target)
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, continuousScroll) {
        if (!continuousScroll) {
            zoomState.floatValue = 1f
        }
    }

    LaunchedEffect(zoomState, continuousScroll) {
        snapshotFlow { zoomState.floatValue <= 1.05f }
            .distinctUntilChanged()
            .collect { atFit -> if (atFit) continuousPan = Offset.Zero }
    }

    LaunchedEffect(pagerState, listState, continuousScroll, vm.pageCount, vm.revision, renderWidth) {
        if (vm.pageCount <= 1) return@LaunchedEffect
        if (continuousScroll) {
            snapshotFlow { listState.isScrollInProgress to continuousCurrentPage }
                .distinctUntilChanged()
                .collectLatest { (scrolling, page) ->
                    if (scrolling || page !in 0 until vm.pageCount) return@collectLatest
                    delay(100L)
                    val neighbours = listOf(page + 1, page + 2, page - 1).filter { it in 0 until vm.pageCount }
                    if (neighbours.isNotEmpty()) vm.prefetchPages(neighbours, renderWidth)
                }
        } else {
            snapshotFlow { pagerState.isScrollInProgress to pagerState.currentPage }
                .distinctUntilChanged()
                .collectLatest { (scrolling, page) ->
                    if (scrolling || page !in 0 until vm.pageCount) return@collectLatest
                    delay(120L)
                    val neighbours = listOf(page + 1, page - 1).filter { it in 0 until vm.pageCount }
                    if (neighbours.isNotEmpty()) vm.prefetchPages(neighbours, renderWidth)
                }
        }
    }

    LaunchedEffect(vm.loading, vm.pageCount) {
        if (!vm.loading && vm.pageCount > 0 && !initialJumpDone) {
            val target = doc.position.coerceIn(0, vm.pageCount - 1)
            if (continuousScroll) {
                listState.scrollToItem(target)
            } else {
                pagerState.scrollToPage(target)
            }
            initialJumpDone = true
        }
    }

    LaunchedEffect(currentPage, vm.pageCount) {
        if (vm.pageCount > 0) {
            if (!continuousScroll && pagerState.currentPage > vm.pageCount - 1) {
                pagerState.scrollToPage(vm.pageCount - 1)
            } else {
                repo.updateProgress(
                    doc.id,
                    currentPage,
                    currentPage.toFloat() / maxOf(1, vm.pageCount - 1),
                )
            }
        }
    }

    LaunchedEffect(showText, currentPage, vm.revision) {
        if (showText) {
            pageText = null
            pageText = vm.pageText(currentPage)
        }
    }

    LaunchedEffect(showForms) {
        if (showForms) vm.loadForms()
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null) {
                    vm.addImage(bytes, currentPage, message)
                } else {
                    message("The selected image could not be read.")
                }
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null) {
                    vm.mergePdf(bytes, message)
                } else {
                    message("The selected PDF could not be read.")
                }
            }
        }
    }

    fun setTool(next: PdfTool) {
        toolName = next.name
        if (next == PdfTool.NONE) {
            zoomState.floatValue = 1f
            continuousPan = Offset.Zero
        }
    }

    val saveLocal: () -> Unit = {
        if (!saving) {
            saving = true
            io.saveLocal { ok ->
                saving = false
                if (ok) vm.markSaved()
            }
        }
    }

    val toggleScrollMode: () -> Unit = {
        val next = !continuousScroll
        repo.setPdfContinuousScroll(next)
        message(if (next) "Continuous scroll mode" else "Single-page swipe mode")
    }

    EditorScaffold(
        title = doc.name,
        subtitle = if (vm.loading) {
            "Opening PDF\u2026"
        } else {
            "Page ${currentPage + 1} of ${maxOf(1, vm.pageCount)} \u00B7 ${if (vm.dirty) "Unsaved changes" else "Offline PDF"}"
        },
        onBack = onBack,
        dirty = vm.dirty,
        snackbarHostState = snackbar,
        topActions = {
            if (vm.dirty) {
                IconButton(onClick = saveLocal, enabled = !saving) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save PDF edits", tint = LucidTheme.palette.primary)
                }
            }
            IconButton(onClick = { showSearch = true }, enabled = !vm.loading && vm.error == null) {
                Icon(Icons.Rounded.Search, contentDescription = "Search in PDF", tint = LucidTheme.palette.text)
            }
            IconButton(
                onClick = toggleScrollMode,
                enabled = !vm.loading && vm.error == null,
            ) {
                Icon(
                    imageVector = if (continuousScroll) Icons.Rounded.ViewCarousel else Icons.Rounded.ViewStream,
                    contentDescription = if (continuousScroll) "Switch to single-page swipe" else "Switch to continuous scroll",
                    tint = LucidTheme.palette.text,
                )
            }
            IconButton(
                onClick = {
                    val nextZoom = if (zoomed) 1f else 2f
                    zoomState.floatValue = nextZoom
                    if (nextZoom <= 1.05f) continuousPan = Offset.Zero
                },
                enabled = !vm.loading && vm.error == null && (zoomed || tool == PdfTool.NONE),
            ) {
                Icon(
                    imageVector = if (zoomed) Icons.Rounded.ZoomOut else Icons.Rounded.ZoomIn,
                    contentDescription = if (zoomed) "Zoom out to fit page" else "Zoom in to 200 percent",
                    tint = LucidTheme.palette.text,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = !vm.loading && vm.error == null) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More PDF actions", tint = LucidTheme.palette.text)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = LucidTheme.palette.card,
                ) {
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                        onClick = { menuOpen = false; io.share(doc.name) },
                    )
                    DropdownMenuItem(
                        text = { Text("Save a copy…") },
                        leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                        onClick = { menuOpen = false; io.saveCopy(doc.name) },
                    )
                    DropdownMenuItem(
                        text = { Text("Select & copy page text") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        onClick = { menuOpen = false; showText = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Arrange pages") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                        onClick = { menuOpen = false; showPages = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Search in document") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        onClick = { menuOpen = false; showSearch = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Fill form fields") },
                        leadingIcon = { Icon(Icons.Rounded.Assignment, contentDescription = null) },
                        onClick = { menuOpen = false; showForms = true },
                    )
                    if (vm.marks.any { it.page == currentPage } || vm.stamps.any { it.page == currentPage }) {
                        DropdownMenuItem(
                            text = { Text("Clear marks on this page") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; vm.clearAnnotations(currentPage) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Copy structure report") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            scope.launch {
                                val report = vm.structureReport()
                                reportClipboard.setText(AnnotatedString(report))
                                message("PDF structure report copied to the clipboard.")
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("About PDF editing") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = { menuOpen = false; showInfo = true },
                    )
                }
            }
        },
        bottomBar = {
            val markToolActive = tool == PdfTool.PEN || tool == PdfTool.HIGHLIGHT ||
                tool == PdfTool.UNDERLINE || tool == PdfTool.STRIKE || tool == PdfTool.SIGN
            Column {
                if (markToolActive && !vm.loading && vm.error == null) {
                    PdfQuickColorStrip(
                        selected = colorIndex,
                        onSelect = { colorIndex = it },
                        onMore = { showTools = true },
                    )
                }
                BottomActionBar {
                    BottomActionButton(
                        label = "Annotate",
                        icon = Icons.Rounded.Edit,
                        onClick = { showTools = true },
                        selected = tool != PdfTool.NONE,
                        enabled = !vm.loading && vm.error == null,
                        modifier = Modifier.weight(1f),
                    )
                    BottomActionButton(
                        label = "Highlight",
                        icon = Icons.Rounded.FormatColorFill,
                        onClick = { setTool(if (tool == PdfTool.HIGHLIGHT) PdfTool.NONE else PdfTool.HIGHLIGHT) },
                        selected = tool == PdfTool.HIGHLIGHT,
                        enabled = !vm.loading && vm.error == null,
                        modifier = Modifier.weight(1f),
                    )
                    BottomActionButton(
                        label = "Draw",
                        icon = Icons.Rounded.Gesture,
                        onClick = { setTool(if (tool == PdfTool.PEN) PdfTool.NONE else PdfTool.PEN) },
                        selected = tool == PdfTool.PEN,
                        enabled = !vm.loading && vm.error == null,
                        modifier = Modifier.weight(1f),
                    )
                    BottomActionButton(
                        label = "Text",
                        icon = Icons.Rounded.TextFields,
                        onClick = { setTool(if (tool == PdfTool.TEXT) PdfTool.NONE else PdfTool.TEXT) },
                        selected = tool == PdfTool.TEXT,
                        enabled = !vm.loading && vm.error == null,
                        modifier = Modifier.weight(1f),
                    )
                    BottomActionButton(
                        label = "More",
                        icon = Icons.Rounded.MoreVert,
                        onClick = { showMore = true },
                        enabled = !vm.loading && vm.error == null,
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
                    Text("Opening PDF…", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                }

                vm.error != null -> EmptyState(
                    icon = Icons.Rounded.Description,
                    title = "Could not open this PDF",
                    message = vm.error ?: "The file may be damaged.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )

                else -> {
                    if (tool != PdfTool.NONE) {
                        Surface(
                            shape = CircleShape,
                            color = LucidTheme.palette.primarySoft,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = LucidSpace.sm),
                        ) {
                            Text(
                                text = when (tool) {
                                    PdfTool.TEXT -> "Text tool: tap the page to place text"
                                    PdfTool.NOTE -> "Note tool: tap the page to add a sticky note"
                                    else -> "${tool.label} active · draw on the page"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = LucidTheme.palette.onPrimarySoft,
                                modifier = Modifier.padding(horizontal = LucidSpace.md, vertical = 7.dp),
                            )
                        }
                    }
                    if (continuousScroll) {
                        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                            val viewWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val viewHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val center = Offset(viewWidth / 2f, viewHeight / 2f)
                            fun clampPan(candidate: Offset, z: Float): Offset {
                                val maxX = (viewWidth * (z - 1f) / 2f).coerceAtLeast(0f)
                                val maxY = (viewHeight * (z - 1f) / 2f).coerceAtLeast(0f)
                                return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
                            }
                            val zoomGestureModifier = if (tool == PdfTool.NONE) {
                                Modifier
                                    .pointerInput(viewWidth, viewHeight) {
                                        detectTapGestures(
                                            onDoubleTap = { tap ->
                                                if (zoomState.floatValue > 1.05f) {
                                                    zoomState.floatValue = 1f
                                                    continuousPan = Offset.Zero
                                                } else {
                                                    val target = 2.2f
                                                    val focal = tap - center
                                                    zoomState.floatValue = target
                                                    continuousPan = clampPan(-focal * (target - 1f), target)
                                                }
                                            },
                                        )
                                    }
                                    .pointerInput(viewWidth, viewHeight) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            var transformed = false
                                            do {
                                                val event = awaitPointerEvent()
                                                val pressed = event.changes.filter { it.pressed }
                                                if (pressed.size >= 2) {
                                                    val first = pressed[0]
                                                    val second = pressed[1]
                                                    val prevDist = (first.previousPosition - second.previousPosition).getDistance()
                                                    val currDist = (first.position - second.position).getDistance()
                                                    if (prevDist > 0f && currDist > 0f) {
                                                        val oldZoom = zoomState.floatValue
                                                        val nextZoom = (oldZoom * (currDist / prevDist)).coerceIn(1f, 4f)
                                                        val ratio = nextZoom / oldZoom
                                                        val centroid = (first.position + second.position) / 2f
                                                        val prevCentroid = (first.previousPosition + second.previousPosition) / 2f
                                                        val panDelta = centroid - prevCentroid
                                                        val focal = centroid - center
                                                        zoomState.floatValue = nextZoom
                                                        continuousPan = if (nextZoom <= 1.02f) {
                                                            Offset.Zero
                                                        } else {
                                                            clampPan(focal - (focal - continuousPan) * ratio + panDelta, nextZoom)
                                                        }
                                                        transformed = true
                                                    }
                                                    pressed.forEach { it.consume() }
                                                } else if (pressed.size == 1 && (zoomState.floatValue > 1.01f || transformed)) {
                                                    val change = pressed[0]
                                                    continuousPan = clampPan(
                                                        continuousPan + (change.position - change.previousPosition),
                                                        zoomState.floatValue,
                                                    )
                                                    change.consume()
                                                } else if (pressed.isEmpty()) {
                                                    break
                                                }
                                            } while (event.changes.any { it.pressed })
                                        }
                                    }
                            } else {
                                Modifier
                            }
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = tool == PdfTool.NONE && !zoomed,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(zoomGestureModifier)
                                    .graphicsLayer {
                                        val z = zoomState.floatValue
                                        scaleX = z
                                        scaleY = z
                                        translationX = continuousPan.x
                                        translationY = continuousPan.y
                                    },
                            ) {
                                items(
                                    count = vm.pageCount,
                                    key = { idx -> "pdf-p-$idx-${vm.revision}" },
                                ) { pageIndex ->
                                    PdfContinuousPage(
                                        index = pageIndex,
                                        vm = vm,
                                        revision = vm.revision,
                                        baseRenderWidth = renderWidth,
                                        isZoomed = zoomState.floatValue > 1.45f,
                                        tool = tool,
                                        color = PdfInkColors[colorIndex.coerceIn(0, PdfInkColors.lastIndex)],
                                        onTextTap = { page, x, y ->
                                            if (tool == PdfTool.NOTE) noteAnchor = page to Offset(x, y) else textAnchor = page to Offset(x, y)
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = tool == PdfTool.NONE && !zoomed,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { pageIndex ->
                            PdfPage(
                                index = pageIndex,
                                vm = vm,
                                revision = vm.revision,
                                renderWidth = renderWidth,
                                isCurrent = pageIndex == currentPage,
                                zoomState = zoomState,
                                tool = tool,
                                color = PdfInkColors[colorIndex.coerceIn(0, PdfInkColors.lastIndex)],
                                onTextTap = { page, x, y ->
                                    if (tool == PdfTool.NOTE) noteAnchor = page to Offset(x, y) else textAnchor = page to Offset(x, y)
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Surface(
                        onClick = { if (vm.pageCount > 1) showGoToPage = true },
                        shape = CircleShape,
                        color = PdfOverlayPill,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = LucidSpace.md),
                    ) {
                        PdfPageCounter(
                            currentPage = currentPage,
                            pageCount = vm.pageCount,
                            zoomState = zoomState,
                            modifier = Modifier.padding(horizontal = LucidSpace.lg, vertical = 8.dp),
                        )
                    }
                    if (vm.busy) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LucidTheme.palette.scrim)
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = LucidTheme.palette.primary)
                        }
                    }
                }
            }
        }
    }

    if (showTools) {
        ModalBottomSheet(
            onDismissRequest = { showTools = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            PdfToolsSheet(
                vm = vm,
                page = currentPage,
                tool = tool,
                onToolChange = { setTool(it) },
                colorIndex = colorIndex,
                onColorChange = { colorIndex = it },
                onAddImage = {
                    showTools = false
                    setTool(PdfTool.NONE)
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onDone = { showTools = false },
                onJump = { target ->
                    showTools = false
                    jumpToPage(target)
                },
                onEditNote = { mark -> editingNote = mark },
            )
        }
    }

    if (showPages) {
        ModalBottomSheet(
            onDismissRequest = { showPages = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            PdfPagesSheet(
                vm = vm,
                currentPage = currentPage,
                sourceName = doc.name,
                onMessage = message,
                onJump = { target ->
                    showPages = false
                    jumpToPage(target)
                },
                onInsertBlank = {
                    val insertAt = (currentPage + 1).coerceAtMost(vm.pageCount)
                    vm.insertBlankAt(insertAt, message)
                    showPages = false
                    jumpToPage(insertAt)
                },
                onMerge = {
                    showPages = false
                    pdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        }
    }

    if (showForms) {
        ModalBottomSheet(
            onDismissRequest = { showForms = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            PdfFormsSheet(
                vm = vm,
                onMessage = message,
                onDismiss = { showForms = false },
            )
        }
    }

    if (showSearch) {
        ModalBottomSheet(
            onDismissRequest = { showSearch = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            PdfSearchSheet(
                vm = vm,
                onJump = { page ->
                    showSearch = false
                    jumpToPage(page)
                },
            )
        }
    }

    if (showText) {
        val clipboard = LocalClipboardManager.current
        ModalBottomSheet(
            onDismissRequest = { showText = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                Text("Page text", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(
                    "Select any part of page ${currentPage + 1} and copy it. The text layer comes from this PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LucidTheme.palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.md))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = LucidTheme.palette.cardMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(LucidSpace.lg),
                    ) {
                        val text = pageText
                        if (text == null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = LucidTheme.palette.primary,
                            )
                        } else if (text.isBlank()) {
                            Text("This page has no extractable text layer.", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                        } else {
                            SelectionContainer {
                                Text(text, style = MaterialTheme.typography.bodyLarge, color = LucidTheme.palette.text)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(LucidSpace.md))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(pageText.orEmpty()))
                            message("Page text copied.")
                        },
                        enabled = !pageText.isNullOrBlank(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(LucidSpace.sm))
                        Text("Copy page text")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showText = false }) { Text("Close") }
                }
            }
        }
    }

    textAnchor?.let { (page, point) ->
        TextPromptDialog(
            title = "Insert text",
            label = "Text to place on page ${page + 1}",
            initial = "",
            confirmLabel = "Place text",
            singleLine = false,
            supportingText = "Text is placed where you tapped. Long lines wrap automatically; unsupported symbols become “?”.",
            onConfirm = { value ->
                vm.addText(page, point.x, point.y, value)
                textAnchor = null
                setTool(PdfTool.NONE)
            },
            onDismiss = { textAnchor = null },
        )
    }

    noteAnchor?.let { (page, point) ->
        TextPromptDialog(
            title = "Add note",
            label = "Note text on page ${page + 1}",
            initial = "",
            confirmLabel = "Add note",
            singleLine = false,
            supportingText = "The note is stored as a real PDF sticky-note annotation at the place you tapped.",
            onConfirm = { value ->
                vm.addNote(page, point.x, point.y, value)
                noteAnchor = null
                setTool(PdfTool.NONE)
            },
            onDismiss = { noteAnchor = null },
        )
    }

    editingNote?.let { mark ->
        TextPromptDialog(
            title = "Edit note",
            label = "Note text on page ${mark.page + 1}",
            initial = mark.text,
            confirmLabel = "Save note",
            singleLine = false,
            supportingText = "Changes update this annotation in your working copy when you save.",
            onConfirm = { value ->
                vm.updateNoteText(mark.id, value)
                editingNote = null
            },
            onDismiss = { editingNote = null },
        )
    }

    if (showMore) {
        ModalBottomSheet(
            onDismissRequest = { showMore = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl)
                    .verticalScroll(rememberScrollState()),
            ) {
                SheetDocumentHeader(
                    doc = doc,
                    supporting = "PDF \u00B7 ${formatBytes(doc.size)} \u00B7 Page ${currentPage + 1} of ${maxOf(1, vm.pageCount)}",
                )
                Spacer(Modifier.height(LucidSpace.xs))
                SheetSectionLabel("Actions")
                SheetActionRow(Icons.Rounded.Share, "Share", onClick = { showMore = false; io.share(doc.name) })
                SheetActionRow(
                    icon = Icons.Rounded.Save,
                    label = "Save a Copy",
                    onClick = { showMore = false; io.saveCopy(doc.name) },
                    supporting = "Never overwrites your original file",
                )
                SheetSectionLabel("Page Management")
                SheetActionRow(
                    icon = Icons.Rounded.Add,
                    label = "Add Pages",
                    onClick = { showMore = false; showPages = true },
                    supporting = "Insert a blank page or merge another PDF",
                )
                SheetActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Extract Pages",
                    onClick = { showMore = false; showPages = true },
                    supporting = "Save a single page as a new PDF",
                )
                SheetActionRow(
                    icon = Icons.Rounded.Description,
                    label = "Merge Files",
                    onClick = { showMore = false; pdfPicker.launch(arrayOf("application/pdf")) },
                    supporting = "Add pages from another PDF",
                )
                SheetSectionLabel("View & Tools")
                SheetActionRow(
                    icon = if (continuousScroll) Icons.Rounded.ViewCarousel else Icons.Rounded.ViewStream,
                    label = if (continuousScroll) "Switch to single-page swipe" else "Switch to continuous scroll",
                    onClick = { showMore = false; toggleScrollMode() },
                )
                SheetActionRow(Icons.Rounded.Search, "Search in document", onClick = { showMore = false; showSearch = true })
                SheetActionRow(Icons.Rounded.Assignment, "Fill form fields", onClick = { showMore = false; showForms = true })
                SheetActionRow(Icons.Rounded.ContentCopy, "Select & copy page text", onClick = { showMore = false; showText = true })
                SheetActionRow(
                    icon = Icons.Rounded.Info,
                    label = "Copy structure report",
                    onClick = {
                        showMore = false
                        scope.launch {
                            reportClipboard.setText(AnnotatedString(vm.structureReport()))
                            message("PDF structure report copied to the clipboard.")
                        }
                    },
                )
                if (vm.marks.any { it.page == currentPage } || vm.stamps.any { it.page == currentPage }) {
                    SheetActionRow(
                        icon = Icons.Rounded.Delete,
                        label = "Clear marks on page ${currentPage + 1}",
                        onClick = {
                            showMore = false
                            vm.clearAnnotations(currentPage)
                        },
                        destructive = true,
                    )
                }
                SheetActionRow(Icons.Rounded.Info, "About PDF editing", onClick = { showMore = false; showInfo = true })
                Spacer(Modifier.height(LucidSpace.md))
                SheetCancelButton(onClick = { showMore = false })
            }
        }
    }

    if (showGoToPage && vm.pageCount > 1) {
        PdfGoToPageDialog(
            currentPage = currentPage,
            pageCount = vm.pageCount,
            onJump = { page ->
                showGoToPage = false
                jumpToPage(page)
            },
            onDismiss = { showGoToPage = false },
        )
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Offline PDF editing", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Double-tap or pinch anywhere to zoom smoothly from 1\u00D7 to 4\u00D7, and tap the page counter pill to jump to any page. Switch between continuous vertical scroll and single-page swipe from the top toolbar. Highlights, underlines, strikethroughs, ink strokes and sticky notes are stored as real PDF annotation objects, so other PDF readers list and show them too. Text stamps, signatures and images are added as a new page layer when you save.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LucidTheme.palette.textSecondary,
                )
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Got it") } },
            containerColor = LucidTheme.palette.card,
            shape = MaterialTheme.shapes.large,
        )
    }
}

@Composable
private fun PdfPageCounter(
    currentPage: Int,
    pageCount: Int,
    zoomState: MutableFloatState,
    modifier: Modifier = Modifier,
) {
    val z = zoomState.floatValue
    val pages = maxOf(1, pageCount)
    val label = if (z > 1.05f) {
        val rounded = (z * 10f).roundToInt() / 10f
        "${rounded}× · ${currentPage + 1} of $pages"
    } else {
        "${currentPage + 1} / $pages"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        modifier = modifier,
    )
}

@Composable
private fun PdfGoToPageDialog(
    currentPage: Int,
    pageCount: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val maxPage = maxOf(1, pageCount)
    var input by remember(currentPage) { mutableStateOf((currentPage + 1).toString()) }
    var sliderPage by remember(currentPage) { mutableFloatStateOf((currentPage + 1).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to page", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        input = digits
                        digits.toIntOrNull()?.let { n ->
                            sliderPage = n.coerceIn(1, maxPage).toFloat()
                        }
                    },
                    label = { Text("Page (1\u2013$maxPage)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val target = input.toIntOrNull()?.coerceIn(1, maxPage) ?: (currentPage + 1)
                            onJump(target - 1)
                        },
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(LucidSpace.md))
                Slider(
                    value = sliderPage,
                    onValueChange = { v ->
                        sliderPage = v
                        input = v.roundToInt().coerceIn(1, maxPage).toString()
                    },
                    valueRange = 1f..maxPage.toFloat(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { onJump(0) }) { Text("First") }
                    TextButton(onClick = { onJump(maxPage - 1) }) { Text("Last ($maxPage)") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val target = input.toIntOrNull()?.coerceIn(1, maxPage) ?: sliderPage.roundToInt().coerceIn(1, maxPage)
                    onJump(target - 1)
                },
            ) { Text("Go") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = LucidTheme.palette.card,
        shape = MaterialTheme.shapes.large,
    )
}

@Composable
private fun PdfContinuousPage(
    index: Int,
    vm: PdfViewModel,
    revision: Int,
    baseRenderWidth: Int,
    isZoomed: Boolean,
    tool: PdfTool,
    color: Int,
    onTextTap: (Int, Float, Float) -> Unit,
) {
    val aspect = vm.pageAspects.getOrElse(index) { 0.707f }.coerceIn(0.2f, 5f)
    val targetWidth = if (isZoomed) minOf(baseRenderWidth * 2, 2048) else baseRenderWidth
    var bitmap by remember(index, revision) {
        mutableStateOf(
            vm.cachedPage(index, targetWidth) ?: vm.cachedPage(index, baseRenderWidth),
        )
    }
    var failed by remember(index, revision) { mutableStateOf(false) }

    LaunchedEffect(index, revision, targetWidth) {
        val cached = vm.cachedPage(index, targetWidth)
        if (cached != null) {
            bitmap = cached
            failed = false
            return@LaunchedEffect
        }
        when (val outcome = vm.renderPageOutcome(index, targetWidth, foregroundOnly = false)) {
            is PdfRenderOutcome.Ready -> {
                bitmap = outcome.bitmap
                failed = false
            }
            PdfRenderOutcome.Failed -> {
                if (bitmap == null) failed = true
            }
            PdfRenderOutcome.Skipped -> Unit
        }
    }

    LaunchedEffect(index, revision, baseRenderWidth, vm.cacheVersion) {
        if (bitmap == null) {
            vm.cachedPage(index, baseRenderWidth)?.let {
                bitmap = it
                failed = false
            }
        }
    }

    val pageMarks = remember(vm.marks, index) { vm.marks.filter { it.page == index } }
    val pageStamps = remember(vm.stamps, index) { vm.stamps.filter { it.page == index } }
    val displayWidth = vm.pageDisplayWidths.getOrElse(index) { 595f }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect),
    ) {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            val current = bitmap
            if (current != null) {
                val imageBitmap = remember(current) { current.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize(),
                )
            } else if (failed) {
                Text(
                    "This page could not be rendered.",
                    color = LucidTheme.palette.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(LucidSpace.lg),
                )
            } else {
                CircularProgressIndicator(
                    color = LucidTheme.palette.primary,
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                    strokeWidth = 2.5.dp,
                )
            }
            PdfOverlay(
                pageIndex = index,
                marks = pageMarks,
                stamps = pageStamps,
                displayWidthPt = displayWidth,
                tool = tool,
                color = color,
                onAdd = { type, points -> vm.addMark(index, type, points, color) },
                onTextTap = { x, y -> onTextTap(index, x, y) },
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun PdfPage(
    index: Int,
    vm: PdfViewModel,
    revision: Int,
    renderWidth: Int,
    isCurrent: Boolean,
    zoomState: MutableFloatState,
    tool: PdfTool,
    color: Int,
    onTextTap: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val aspect = vm.pageAspects.getOrElse(index) { 0.707f }
    val wantHiRes by remember { derivedStateOf { zoomState.floatValue > 1.45f } }
    val activeWidth = if (wantHiRes && isCurrent) minOf(renderWidth * 2, 2048) else renderWidth

    var bitmap by remember(index, revision, renderWidth) {
        mutableStateOf(vm.cachedPage(index, renderWidth))
    }
    var failed by remember(index, revision, renderWidth) { mutableStateOf(false) }
    var pan by remember(index) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(index, revision, activeWidth, isCurrent) {
        if (!isCurrent) {
            if (bitmap == null) bitmap = vm.cachedPage(index, renderWidth)
            return@LaunchedEffect
        }
        vm.setForegroundPage(index)
        failed = false
        val cached = vm.cachedPage(index, activeWidth)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        when (val outcome = vm.renderPageOutcome(index, activeWidth, foregroundOnly = true)) {
            is PdfRenderOutcome.Ready -> bitmap = outcome.bitmap
            PdfRenderOutcome.Failed -> if (bitmap == null) failed = true
            PdfRenderOutcome.Skipped -> Unit
        }
    }

    LaunchedEffect(index, revision, renderWidth, vm.cacheVersion) {
        if (bitmap == null) {
            vm.cachedPage(index, renderWidth)?.let { bitmap = it }
        }
    }

    LaunchedEffect(zoomState, index) {
        snapshotFlow { zoomState.floatValue <= 1.05f }
            .distinctUntilChanged()
            .collect { atFit -> if (atFit) pan = Offset.Zero }
    }

    val pageMarks = remember(vm.marks, index) { vm.marks.filter { it.page == index } }
    val pageStamps = remember(vm.stamps, index) { vm.stamps.filter { it.page == index } }
    val displayWidth = vm.pageDisplayWidths.getOrElse(index) { 595f }

    val pageContent: @Composable (Modifier) -> Unit = { pageModifier ->
        Box(pageModifier.background(Color.White)) {
            val current = bitmap
            if (current != null) {
                val imageBitmap = remember(current) { current.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize(),
                )
            } else if (failed) {
                Text(
                    "This page could not be rendered.",
                    color = LucidTheme.palette.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(LucidSpace.lg),
                )
            } else {
                CircularProgressIndicator(
                    color = LucidTheme.palette.primary,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            PdfOverlay(
                pageIndex = index,
                marks = pageMarks,
                stamps = pageStamps,
                displayWidthPt = displayWidth,
                tool = tool,
                color = color,
                onAdd = { type, points -> vm.addMark(index, type, points, color) },
                onTextTap = { x, y -> onTextTap(index, x, y) },
                modifier = Modifier.matchParentSize(),
            )
        }
    }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val fitWidth = minOf(maxWidth.value, maxHeight.value * aspect).dp
        val fitHeight = (fitWidth.value / aspect).dp
        val fitWidthPx = with(density) { fitWidth.toPx() }
        val fitHeightPx = with(density) { fitHeight.toPx() }
        val padH = with(density) { 8.dp.toPx() }
        val padV = with(density) { 10.dp.toPx() }
        val viewWidth = (constraints.maxWidth - padH * 2f).coerceAtLeast(1f)
        val viewHeight = (constraints.maxHeight - padV * 2f).coerceAtLeast(1f)
        val center = Offset(constraints.maxWidth / 2f, constraints.maxHeight / 2f)
        fun clamped(candidate: Offset, zoomValue: Float): Offset {
            val maxX = ((fitWidthPx * zoomValue - viewWidth) / 2f).coerceAtLeast(0f)
            val maxY = ((fitHeightPx * zoomValue - viewHeight) / 2f).coerceAtLeast(0f)
            return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
        }
        val gestureModifier = if (tool == PdfTool.NONE) {
            Modifier
                .pointerInput(index, fitWidthPx, fitHeightPx, viewWidth, viewHeight) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (zoomState.floatValue > 1.05f) {
                                zoomState.floatValue = 1f
                                pan = Offset.Zero
                            } else {
                                val target = 2.2f
                                val focal = tap - center
                                zoomState.floatValue = target
                                pan = clamped(-focal * (target - 1f), target)
                            }
                        },
                    )
                }
                .pointerInput(index, fitWidthPx, fitHeightPx, viewWidth, viewHeight) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var transformed = false
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                val first = pressed[0]
                                val second = pressed[1]
                                val previousDistance = (first.previousPosition - second.previousPosition).getDistance()
                                val distance = (first.position - second.position).getDistance()
                                if (previousDistance > 0f && distance > 0f) {
                                    val oldZoom = zoomState.floatValue
                                    val nextZoom = (oldZoom * (distance / previousDistance)).coerceIn(1f, 4f)
                                    val ratio = nextZoom / oldZoom
                                    val centroid = (first.position + second.position) / 2f
                                    val prevCentroid = (first.previousPosition + second.previousPosition) / 2f
                                    val panDelta = centroid - prevCentroid
                                    val focal = centroid - center
                                    zoomState.floatValue = nextZoom
                                    pan = if (nextZoom <= 1.02f) {
                                        Offset.Zero
                                    } else {
                                        clamped(focal - (focal - pan) * ratio + panDelta, nextZoom)
                                    }
                                    transformed = true
                                }
                                pressed.forEach { it.consume() }
                            } else if (pressed.size == 1 && (zoomState.floatValue > 1.01f || transformed)) {
                                val change = pressed[0]
                                pan = clamped(pan + (change.position - change.previousPosition), zoomState.floatValue)
                                change.consume()
                            } else if (pressed.isEmpty()) {
                                break
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(gestureModifier)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .width(fitWidth)
                    .height(fitHeight)
                    .graphicsLayer {
                        val z = zoomState.floatValue
                        scaleX = z
                        scaleY = z
                        translationX = pan.x
                        translationY = pan.y
                    },
            ) {
                pageContent(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PdfOverlay(
    pageIndex: Int,
    marks: List<PdfMark>,
    stamps: List<PdfImageStamp>,
    displayWidthPt: Float,
    tool: PdfTool,
    color: Int,
    onAdd: (PdfMarkType, List<Offset>) -> Unit,
    onTextTap: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPoints = remember { mutableListOf<Offset>() }
    var previewTick by remember { mutableIntStateOf(0) }
    var previewType by remember { mutableStateOf<PdfMarkType?>(null) }
    var previewColor by remember { mutableIntStateOf(color) }
    val latestOnAdd = rememberUpdatedState(onAdd)
    val latestOnTextTap = rememberUpdatedState(onTextTap)
    val stampBitmaps = remember(stamps) {
        stamps.associate { it.id to it.bitmap.asImageBitmap() }
    }
    val reusablePath = remember { Path() }
    val reusablePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }

    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val tick = previewTick // subscribe to in-progress stroke updates without allocating List copies
            stamps.forEach { stamp ->
                val image = stampBitmaps[stamp.id] ?: return@forEach
                val left = (stamp.cx - stamp.w / 2f) * size.width
                val top = (stamp.cy - stamp.h / 2f) * size.height
                val width = (stamp.w * size.width).roundToInt().coerceAtLeast(1)
                val height = (stamp.h * size.height).roundToInt().coerceAtLeast(1)
                drawImage(
                    image = image,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(width, height),
                )
            }
            marks.forEach { mark -> drawPdfMark(mark, displayWidthPt, reusablePath, reusablePaint) }
            val activeType = previewType
            if (tick > 0 && activeType != null && previewPoints.isNotEmpty()) {
                drawPdfStrokePoints(previewPoints, activeType, previewColor, reusablePath)
            }
        }

        if (tool != PdfTool.NONE) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(tool, pageIndex, color) {
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        if (tool == PdfTool.TEXT || tool == PdfTool.NOTE) {
                            detectTapGestures { offset ->
                                latestOnTextTap.value(
                                    (offset.x / width).coerceIn(0f, 1f),
                                    (offset.y / height).coerceIn(0f, 1f),
                                )
                            }
                        } else {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    previewPoints.clear()
                                    previewPoints.add(Offset((offset.x / width).coerceIn(0f, 1f), (offset.y / height).coerceIn(0f, 1f)))
                                    previewType = tool.markType ?: PdfMarkType.INK
                                    previewColor = color
                                    previewTick++
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val point = Offset(
                                        (change.position.x / width).coerceIn(0f, 1f),
                                        (change.position.y / height).coerceIn(0f, 1f),
                                    )
                                    val last = previewPoints.lastOrNull()
                                    if (last == null || (point - last).getDistance() > 0.003f) {
                                        previewPoints.add(point)
                                        previewTick++
                                    }
                                },
                                onDragEnd = {
                                    val type = tool.markType
                                    if (type != null && previewPoints.isNotEmpty()) {
                                        val result = if (type == PdfMarkType.UNDERLINE || type == PdfMarkType.STRIKEOUT) {
                                            listOf(previewPoints.first(), previewPoints.last())
                                        } else {
                                            previewPoints.toList()
                                        }
                                        latestOnAdd.value(type, result)
                                    }
                                    previewPoints.clear()
                                    previewType = null
                                    previewTick = 0
                                },
                                onDragCancel = {
                                    previewPoints.clear()
                                    previewType = null
                                    previewTick = 0
                                },
                            )
                        }
                    },
            )
        }
    }
}

private fun DrawScope.drawPdfMark(
    mark: PdfMark,
    displayWidthPt: Float,
    path: Path,
    paint: Paint,
) {
    if (mark.points.isEmpty()) return
    if (mark.type == PdfMarkType.TEXT) {
        val scale = size.width / displayWidthPt.coerceAtLeast(1f)
        paint.color = mark.color
        paint.textSize = mark.fontSize * scale
        val native = drawContext.canvas.nativeCanvas
        val anchor = mark.points.first()
        var baseline = anchor.y * size.height + paint.textSize
        for (line in mark.text.split('\n')) {
            native.drawText(line, anchor.x * size.width, baseline, paint)
            baseline += paint.textSize * 1.25f
        }
        return
    }
    if (mark.type == PdfMarkType.NOTE) {
        val anchor = mark.points.first()
        val center = Offset(anchor.x * size.width, anchor.y * size.height)
        val radius = 9.dp.toPx()
        drawCircle(Color(0xCC000000), radius = radius + 1.5.dp.toPx(), center = center)
        drawCircle(Color(mark.color), radius = radius, center = center)
        drawCircle(Color(0xFF171A18), radius = radius * 0.32f, center = center)
        return
    }
    drawPdfStrokePoints(mark.points, mark.type, mark.color, path)
}

private fun DrawScope.drawPdfStrokePoints(
    points: List<Offset>,
    type: PdfMarkType,
    colorArgb: Int,
    path: Path,
) {
    val base = Color(colorArgb)
    val strokeWidth = when (type) {
        PdfMarkType.HIGHLIGHT -> 15.dp.toPx()
        PdfMarkType.INK, PdfMarkType.SIGNATURE -> 3.dp.toPx()
        else -> 2.5.dp.toPx()
    }
    val drawColor = if (type == PdfMarkType.HIGHLIGHT) base.copy(alpha = 0.45f) else base
    path.reset()
    val first = points.first()
    path.moveTo(first.x * size.width, first.y * size.height)
    if (points.size == 1) {
        path.lineTo(first.x * size.width + 0.6f, first.y * size.height)
    } else {
        for (i in 1 until points.size) {
            val point = points[i]
            path.lineTo(point.x * size.width, point.y * size.height)
        }
    }
    drawPath(
        path = path,
        color = drawColor,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

@Composable
private fun PdfToolsSheet(
    vm: PdfViewModel,
    page: Int,
    tool: PdfTool,
    onToolChange: (PdfTool) -> Unit,
    colorIndex: Int,
    onColorChange: (Int) -> Unit,
    onAddImage: () -> Unit,
    onDone: () -> Unit,
    onJump: (Int) -> Unit,
    onEditNote: (PdfMark) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Markup & insert", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Choose a tool, optionally pick a colour, then close this sheet and use page ${page + 1}. Everything is rendered offline and saved with the PDF.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            PdfTool.entries.filter { it != PdfTool.NONE }.forEach { option ->
                LucidChoiceChip(
                    label = option.label,
                    selected = tool == option,
                    onClick = { onToolChange(if (tool == option) PdfTool.NONE else option) },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.md))
        Text("Ink colour", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs)) {
            PdfInkColors.forEachIndexed { index, color ->
                Box(
                    modifier = Modifier
                        .size(LucidSpace.touch)
                        .clip(CircleShape)
                        .clickable { onColorChange(index) }
                        .semantics { contentDescription = "Ink colour ${index + 1}${if (index == colorIndex) ", selected" else ""}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(color),
                        border = if (index == colorIndex) BorderStroke(3.dp, LucidTheme.palette.text) else null,
                        modifier = Modifier.size(32.dp),
                    ) {}
                }
            }
        }
        Spacer(Modifier.height(LucidSpace.md))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            LucidChoiceChip(label = "Add image", selected = false, onClick = onAddImage)
            LucidChoiceChip(
                label = "Undo mark",
                selected = false,
                onClick = { vm.undoLastMark(page) },
            )
            LucidChoiceChip(
                label = "Clear page",
                selected = false,
                onClick = { vm.clearAnnotations(page) },
            )
        }
        Spacer(Modifier.height(LucidSpace.lg))
        if (vm.marks.isNotEmpty()) {
            Text("Annotations", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
            Spacer(Modifier.height(LucidSpace.xs))
            Text(
                "Highlights, underlines, strikeouts, ink and notes are saved as real PDF annotations. Tap one to jump to its page.",
                style = MaterialTheme.typography.bodySmall,
                color = LucidTheme.palette.textSecondary,
            )
            Spacer(Modifier.height(LucidSpace.sm))
            Column(verticalArrangement = Arrangement.spacedBy(LucidSpace.xs)) {
                vm.marks.forEach { mark ->
                    Surface(
                        onClick = { onJump(mark.page) },
                        shape = MaterialTheme.shapes.small,
                        color = LucidTheme.palette.cardMuted,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(LucidSpace.sm)) {
                            Text(
                                "${pdfMarkLabel(mark.type)} · page ${mark.page + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LucidTheme.palette.primary,
                            )
                            if (mark.text.isNotBlank()) {
                                Text(
                                    mark.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LucidTheme.palette.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
                            ) {
                                if (mark.type == PdfMarkType.NOTE) {
                                    LucidChoiceChip("Edit note", false, { onEditNote(mark) })
                                }
                                LucidChoiceChip("Delete", false, { vm.removeMark(mark.id) })
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(LucidSpace.lg))
        }
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(if (tool == PdfTool.NONE) "Close" else "Done — use ${tool.label.lowercase()} on the page")
        }
    }
}

@Composable
private fun PdfPagesSheet(
    vm: PdfViewModel,
    currentPage: Int,
    sourceName: String,
    onMessage: (String) -> Unit,
    onJump: (Int) -> Unit,
    onInsertBlank: () -> Unit,
    onMerge: () -> Unit,
) {
    val count = vm.pageCount
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Page Management", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "$count ${if (count == 1) "page" else "pages"} · changes are applied to your Lucid Docs copy when you save.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.sm))
        SheetActionRow(
            icon = Icons.Rounded.Add,
            label = "Add Pages",
            onClick = onInsertBlank,
            supporting = "Insert a blank page after page ${currentPage + 1}",
        )
        SheetActionRow(
            icon = Icons.Rounded.ContentCopy,
            label = "Extract Pages",
            onClick = { vm.extractPage(currentPage, sourceName, onMessage) },
            supporting = "Save page ${currentPage + 1} as a new PDF",
        )
        SheetActionRow(
            icon = Icons.Rounded.Description,
            label = "Merge Files",
            onClick = onMerge,
            supporting = "Add pages from another PDF",
        )
        Spacer(Modifier.height(LucidSpace.md))
        Text("All pages", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
            items(count, key = { "pdf-page-$it" }) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { onJump(index) },
                        color = if (index == currentPage) LucidTheme.palette.primarySoft else Color.Transparent,
                        contentColor = if (index == currentPage) LucidTheme.palette.onPrimarySoft else LucidTheme.palette.text,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            "Page ${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = LucidSpace.md, vertical = LucidSpace.md),
                        )
                    }
                    IconButton(
                        onClick = { vm.movePage(index, index - 1, onMessage) },
                        enabled = index > 0,
                    ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move page ${index + 1} earlier") }
                    IconButton(
                        onClick = { vm.movePage(index, index + 1, onMessage) },
                        enabled = index < count - 1,
                    ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move page ${index + 1} later") }
                    IconButton(onClick = { vm.rotatePage(index, onMessage) }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate page ${index + 1}")
                    }
                    IconButton(
                        onClick = { vm.deletePage(index, onMessage) },
                        enabled = count > 1,
                    ) { Icon(Icons.Rounded.Delete, contentDescription = "Delete page ${index + 1}") }
                }
            }
        }
    }
}

@Composable
private fun PdfSearchSheet(
    vm: PdfViewModel,
    onJump: (Int) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Search this PDF", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Find in document") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search(query) }),
            trailingIcon = {
                if (vm.searching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = LucidTheme.palette.primary,
                    )
                } else {
                    IconButton(onClick = { vm.search(query) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search PDF")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        when {
            vm.searchQuery.length == 1 -> Text(
                "Type at least 2 characters.",
                style = MaterialTheme.typography.bodySmall,
                color = LucidTheme.palette.textSecondary,
            )
            vm.searchQuery.isBlank() -> Text(
                "Search scans every page's text layer without using the internet.",
                style = MaterialTheme.typography.bodySmall,
                color = LucidTheme.palette.textSecondary,
            )
            !vm.searching && vm.searchResults.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = LucidSpace.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No matches", style = MaterialTheme.typography.titleMedium, color = LucidTheme.palette.text)
                Text(
                    "Nothing matched \u201C${vm.searchQuery}\u201D. Scanned image PDFs need OCR text to be searchable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LucidTheme.palette.textSecondary,
                )
            }
            else -> {
                Text(
                    "${vm.searchResults.size}${if (vm.searchResults.size == 200) "+" else ""} ${if (vm.searchResults.size == 1) "match" else "matches"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LucidTheme.palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.xs))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(vm.searchResults.take(150)) { _, hit ->
                        Surface(
                            onClick = { onJump(hit.page) },
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(vertical = LucidSpace.sm)) {
                                Text(
                                    "Page ${hit.page + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LucidTheme.palette.primary,
                                )
                                Text(
                                    hit.snippet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LucidTheme.palette.text,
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

@Composable
private fun PdfFormsSheet(
    vm: PdfViewModel,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var values by remember(vm.forms) { mutableStateOf(vm.forms.associate { it.name to it.value }) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Fill form fields", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Text boxes, checkboxes and list fields are supported. Values are written to the PDF when you save.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        if (vm.forms.isEmpty()) {
            Text(
                "No fillable AcroForm fields were found. XFA-only forms and signature fields are not edited here.",
                style = MaterialTheme.typography.bodyMedium,
                color = LucidTheme.palette.textSecondary,
                modifier = Modifier.padding(vertical = LucidSpace.lg),
            )
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Close") }
        } else {
            vm.forms.forEach { field ->
                when (field.type) {
                    PdfFormFieldType.TEXT -> {
                        OutlinedTextField(
                            value = values[field.name].orEmpty(),
                            onValueChange = { if (!field.readOnly) values = values + (field.name to it) },
                            label = { Text(field.label) },
                            enabled = !field.readOnly,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = LucidSpace.sm),
                        )
                    }
                    PdfFormFieldType.CHECKBOX -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = LucidSpace.touch),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = values[field.name] == "1",
                                onCheckedChange = { checked ->
                                    if (!field.readOnly) values = values + (field.name to if (checked) "1" else "0")
                                },
                                enabled = !field.readOnly,
                            )
                            Text(field.label, style = MaterialTheme.typography.bodyLarge, color = LucidTheme.palette.text)
                        }
                    }
                    PdfFormFieldType.COMBO -> {
                        Text(field.label, style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
                        Spacer(Modifier.height(LucidSpace.xs))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
                        ) {
                            field.options.forEach { option ->
                                LucidChoiceChip(
                                    label = option,
                                    selected = values[field.name] == option,
                                    onClick = { if (!field.readOnly) values = values + (field.name to option) },
                                )
                            }
                        }
                        Spacer(Modifier.height(LucidSpace.sm))
                    }
                    PdfFormFieldType.UNSUPPORTED -> {
                        Text(
                            "${field.label}: ${field.value.ifBlank { "This field type is read-only in Lucid Docs." }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LucidTheme.palette.textSecondary,
                            modifier = Modifier.padding(bottom = LucidSpace.sm),
                        )
                    }
                }
            }
            Button(
                onClick = {
                    vm.applyForms(values, onMessage)
                    onDismiss()
                },
                enabled = vm.forms.any { !it.readOnly },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(LucidSpace.sm))
                Text("Apply form values")
            }
        }
    }
}


@Composable
private fun PdfSheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = LucidSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(LucidSpace.icon))
            Spacer(Modifier.width(LucidSpace.lg))
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


@Composable
private fun PdfQuickColorStrip(
    selected: Int,
    onSelect: (Int) -> Unit,
    onMore: () -> Unit,
) {
    val palette = LucidTheme.palette
    Surface(color = palette.chrome) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = LucidSpace.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                PdfInkColors.forEachIndexed { index, color ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onSelect(index) }
                            .semantics {
                                contentDescription = "Ink colour ${index + 1}${if (index == selected) ", selected" else ""}"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(color),
                            border = if (index == selected) {
                                BorderStroke(2.5.dp, palette.primary)
                            } else {
                                BorderStroke(1.dp, palette.divider)
                            },
                            modifier = Modifier.size(26.dp),
                        ) {}
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMore)
                        .semantics { contentDescription = "More colours and tools" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider.copy(alpha = 0.8f)),
            )
        }
    }
}
