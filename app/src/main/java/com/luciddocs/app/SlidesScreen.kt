@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.luciddocs.app

import android.app.Application
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.StickyNote2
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val SlideTextColors = listOf(
    0xFFFFFFFF.toInt(),
    0xFF171A18.toInt(),
    0xFFC7483B.toInt(),
    0xFF8A6A3B.toInt(),
    0xFF2F6FC4.toInt(),
    0xFFB7791F.toInt(),
    0xFF6B4FA3.toInt(),
)

private val SlideBackgrounds = listOf(
    0xFFFFFFFF.toInt(),
    0xFFF7EFE0.toInt(),
    0xFFEAD9BA.toInt(),
    0xFFDCE6F2.toInt(),
    0xFF2E3A47.toInt(),
    0xFF1D2430.toInt(),
    0xFF24303B.toInt(),
    0xFF1B1F22.toInt(),
)

@Composable
fun SlidesScreen(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val message: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) } }
    val factory = remember(doc.id, repo) { SlidesViewModelFactory(app, repo.fileFor(doc)) }
    val vm: SlidesViewModel = viewModel(key = "slides-${doc.id}", factory = factory)
    val io = rememberDocumentIo(doc = doc, repo = repo, scope = scope, onMessage = message) { vm.exportBytes() }
    val deck = vm.deck

    var showSlides by remember { mutableStateOf(false) }
    var showInsert by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showExportPdf by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var presenting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Int, SlideShape>?>(null) }
    var initialJumpDone by rememberSaveable { mutableStateOf(false) }

    val slideCount = deck?.slides?.size ?: 0
    val pagerState = rememberPagerState(pageCount = { maxOf(1, slideCount) })
    val currentPage = pagerState.currentPage.coerceIn(0, maxOf(0, slideCount - 1))

    LaunchedEffect(vm.loading, slideCount) {
        if (!vm.loading && slideCount > 0 && !initialJumpDone) {
            pagerState.scrollToPage(doc.position.coerceIn(0, slideCount - 1))
            initialJumpDone = true
        }
    }

    LaunchedEffect(pagerState.currentPage, slideCount) {
        if (slideCount > 0) {
            if (pagerState.currentPage > slideCount - 1) {
                pagerState.scrollToPage(slideCount - 1)
            } else {
                repo.updateProgress(doc.id, pagerState.currentPage, pagerState.currentPage.toFloat() / maxOf(1, slideCount - 1))
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null) vm.addImage(currentPage, bytes, message) else message("The selected image could not be read.")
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
            vm.loading -> "Opening presentation…"
            deck != null -> "Slide ${currentPage + 1} of ${maxOf(1, slideCount)} · ${if (deck.legacy) "PPT" else "PPTX"} · ${if (vm.dirty) "Unsaved changes" else "Offline"}"
            else -> "Presentation"
        },
        onBack = onBack,
        dirty = vm.dirty,
        snackbarHostState = snackbar,
        topActions = {
            IconButton(
                onClick = { if (slideCount > 0) presenting = true },
                enabled = deck != null && slideCount > 0,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Present slideshow", tint = LucidTheme.palette.primary)
            }
            IconButton(onClick = saveLocal, enabled = deck != null && !saving && vm.dirty) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Save presentation edits",
                    tint = if (vm.dirty) LucidTheme.palette.primary else LucidTheme.palette.textSecondary,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = deck != null) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More presentation actions", tint = LucidTheme.palette.text)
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
                        text = { Text("Speaker notes…") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; showNotesSheet = true },
                    )
                    DropdownMenuItem(
                        text = { Text("About slide editing") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = { menuOpen = false; showAbout = true },
                    )
                }
            }
        },
        bottomBar = {
            if (deck != null) {
                BottomActionBar {
                    BottomActionButton("Slides", Icons.Rounded.Slideshow, { showSlides = true }, Modifier.weight(1f))
                    BottomActionButton("Insert", Icons.Rounded.Add, { showInsert = true }, Modifier.weight(1f))
                    BottomActionButton("Notes", Icons.Rounded.StickyNote2, { showNotesSheet = true }, Modifier.weight(1f))
                    BottomActionButton(
                        label = "Present",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = { if (slideCount > 0) presenting = true },
                        enabled = slideCount > 0,
                        selected = presenting,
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
                    Text("Opening presentation…", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                }
                vm.error != null -> EmptyState(
                    icon = Icons.Rounded.Slideshow,
                    title = "Could not open this presentation",
                    message = vm.error ?: "The PowerPoint file could not be parsed.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )
                deck == null -> Unit
                deck.slides.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.Slideshow,
                    title = "No slides yet",
                    message = "Add a blank slide to start building this presentation.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Add slide",
                    onAction = { vm.addSlide(message) },
                )
                else -> {
                    Row(Modifier.fillMaxSize()) {
                        SlideThumbnailRail(
                            deck = deck,
                            currentPage = currentPage,
                            revision = vm.revision,
                            decodeImage = vm::decodeImage,
                            onSelect = { index ->
                                scope.launch {
                                    pagerState.animateScrollToPage(index.coerceIn(0, maxOf(0, deck.slides.size - 1)))
                                }
                            },
                            onMove = { from, to -> vm.moveSlide(from, to, message) },
                            modifier = Modifier
                                .width(90.dp)
                                .fillMaxHeight()
                                .padding(start = 10.dp, top = 10.dp, bottom = 8.dp),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                HorizontalPager(
                                    state = pagerState,
                                    userScrollEnabled = editing == null,
                                    modifier = Modifier.fillMaxSize(),
                                ) { pageIndex ->
                                    val slide = deck.slides.getOrNull(pageIndex)
                                    if (slide != null) {
                                        SlideStage(
                                            deck = deck,
                                            slide = slide,
                                            revision = vm.revision,
                                            decodeImage = vm::decodeImage,
                                            selectedShapeIndex = editing?.takeIf { it.first == pageIndex }?.second?.shapeIndex,
                                            onShapeTap = { shape ->
                                                if (shape.hasText) {
                                                    editing = pageIndex to shape
                                                } else {
                                                    message("Tap a text box to edit its text. Use Insert to add text, shapes or pictures.")
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(LucidSpace.md),
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC0F172A),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = LucidSpace.sm),
                                ) {
                                    Text(
                                        "${currentPage + 1} / $slideCount \u00B7 tap a text box to edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = LucidSpace.md, vertical = 6.dp),
                                    )
                                }
                            }
                            SpeakerNotesPreview(
                                slideNumber = currentPage + 1,
                                notes = deck.slides.getOrNull(currentPage)?.notes.orEmpty(),
                                onClick = { showNotesSheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = LucidSpace.md, vertical = LucidSpace.sm),
                            )
                        }
                    }
                }
            }
        }
    }

    editing?.let { (slideIndex, shape) ->
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SlideTextEditor(
                shape = shape,
                legacy = deck?.legacy == true,
                onApply = { text, style ->
                    vm.updateText(slideIndex, shape.shapeIndex, text, style, message)
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }
    }

    if (showInsert && deck != null) {
        ModalBottomSheet(
            onDismissRequest = { showInsert = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SlideInsertSheet(
                deck = deck,
                currentSlide = deck.slides.getOrNull(currentPage),
                onAddTextBox = {
                    vm.addTextBox(currentPage, "New text", message)
                    showInsert = false
                },
                onAddRect = {
                    vm.addShape(currentPage, ellipse = false, onMessage = message)
                    showInsert = false
                },
                onAddEllipse = {
                    vm.addShape(currentPage, ellipse = true, onMessage = message)
                    showInsert = false
                },
                onAddImage = {
                    showInsert = false
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onBackground = { argb ->
                    vm.setBackground(currentPage, argb, message)
                    showInsert = false
                },
            )
        }
    }

    if (showSlides && deck != null) {
        ModalBottomSheet(
            onDismissRequest = { showSlides = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SlideOrganizerSheet(
                deck = deck,
                currentPage = currentPage,
                revision = vm.revision,
                decodeImage = vm::decodeImage,
                onJump = { index ->
                    showSlides = false
                    scope.launch {
                        pagerState.animateScrollToPage(index.coerceIn(0, maxOf(0, deck.slides.size - 1)))
                    }
                },
                onAdd = { vm.addSlide(message) },
                onMove = { from, to -> vm.moveSlide(from, to, message) },
                onDelete = { index -> vm.deleteSlide(index, message) },
            )
        }
    }

    if (showNotesSheet && deck != null) {
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            SlideNotesSheet(
                slideNumber = currentPage + 1,
                notes = deck.slides.getOrNull(currentPage)?.notes.orEmpty(),
                legacy = deck.legacy,
                onApply = { text ->
                    vm.setNotes(currentPage, text, message)
                    showNotesSheet = false
                },
                onDismiss = { showNotesSheet = false },
            )
        }
    }

    if (presenting && deck != null && deck.slides.isNotEmpty()) {
        SlidePresenter(
            deck = deck,
            startIndex = currentPage.coerceIn(0, deck.slides.lastIndex),
            revision = vm.revision,
            decodeImage = vm::decodeImage,
            onDismiss = { presenting = false },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Offline slide editing", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Lucid Docs edits PPTX presentations natively with Apache POI on this device: text, shapes, pictures, backgrounds, speaker notes, slide add/delete/reorder, a thumbnail strip and full-screen preview. Legacy PPT supports text, picture display, backgrounds, existing speaker notes and slide organisation; its absolute drawing positions and creation of new shapes need PPTX. Fonts and complex effects may render differently from desktop PowerPoint. Animations, transitions, charts, SmartArt, audio and video are preserved when untouched but are not editable here.",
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
            DocumentPdfExporter.export(DocumentKind.POWERPOINT, vm.exportBytes(), font)
        },
    )
}

private const val SLIDE_STAGE_MAX_DIM = 1600
private const val SLIDE_THUMB_MAX_DIM = 320

@Composable
private fun SlideStage(
    deck: SlideDeck,
    slide: SlideModel,
    revision: Int,
    decodeImage: (String, ByteArray, Int) -> ImageBitmap?,
    selectedShapeIndex: Int?,
    onShapeTap: ((SlideShape) -> Unit)?,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val imageIds = remember(slide.shapes) { slide.shapes.mapNotNull { it.imageId }.distinct() }
    var bitmaps by remember(slide.index, revision) { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(slide.index, revision, imageIds) {
        bitmaps = if (imageIds.isEmpty()) emptyMap() else withContext(Dispatchers.Default) {
            imageIds.mapNotNull { id ->
                deck.images[id]?.let { bytes -> decodeImage(id, bytes, SLIDE_STAGE_MAX_DIM)?.let { id to it } }
            }.toMap()
        }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val aspect = (deck.widthPt / deck.heightPt.coerceAtLeast(1f)).coerceIn(0.2f, 5f)
        val fitWidth = minOf(maxWidth.value, maxHeight.value * aspect).dp
        val fitHeight = (fitWidth.value / aspect).dp
        Surface(
            shape = MaterialTheme.shapes.small,
            color = Color.White,
            shadowElevation = 1.dp,
            modifier = Modifier
                .width(fitWidth)
                .height(fitHeight),
        ) {
            SlideCanvas(
                deck = deck,
                slide = slide,
                bitmaps = bitmaps,
                selectedShapeIndex = selectedShapeIndex,
                onShapeTap = onShapeTap,
                modifier = Modifier.fillMaxSize(),
            )
        }
        overlay()
    }
}

@Composable
private fun SlideCanvas(
    deck: SlideDeck,
    slide: SlideModel,
    bitmaps: Map<String, ImageBitmap>,
    selectedShapeIndex: Int?,
    onShapeTap: ((SlideShape) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val palette = LucidTheme.palette
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val pxPerPt = size.width / deck.widthPt.coerceAtLeast(1f)
            drawRect(color = slide.background?.let { Color(it) } ?: Color.White, size = size)
            for (shape in slide.shapes) {
                val left = shape.x * pxPerPt
                val top = shape.y * pxPerPt
                val width = shape.w * pxPerPt
                val height = shape.h * pxPerPt
                when (shape.kind) {
                    SlideShapeKind.IMAGE -> {
                        val imageBitmap = shape.imageId?.let { bitmaps[it] }
                        if (imageBitmap != null) {
                            val scale = minOf(width / imageBitmap.width, height / imageBitmap.height)
                            val drawWidth = (imageBitmap.width * scale).roundToInt().coerceAtLeast(1)
                            val drawHeight = (imageBitmap.height * scale).roundToInt().coerceAtLeast(1)
                            drawImage(
                                image = imageBitmap,
                                dstOffset = IntOffset(
                                    (left + (width - drawWidth) / 2f).roundToInt(),
                                    (top + (height - drawHeight) / 2f).roundToInt(),
                                ),
                                dstSize = IntSize(drawWidth, drawHeight),
                            )
                        }
                    }
                    SlideShapeKind.LINE -> {
                        drawLine(
                            color = shape.lineColor?.let { Color(it) } ?: Color(0xFF8C9691),
                            start = Offset(left, top),
                            end = Offset(left + width, top + height),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    SlideShapeKind.RECT, SlideShapeKind.ELLIPSE -> {
                        shape.fillColor?.let { color ->
                            if (shape.kind == SlideShapeKind.ELLIPSE) {
                                drawOval(Color(color), Offset(left, top), Size(width, height))
                            } else {
                                drawRect(Color(color), Offset(left, top), Size(width, height))
                            }
                        }
                        shape.lineColor?.let { color ->
                            if (shape.kind == SlideShapeKind.ELLIPSE) {
                                drawOval(Color(color), Offset(left, top), Size(width, height), style = Stroke(1.5.dp.toPx()))
                            } else {
                                drawRect(Color(color), Offset(left, top), Size(width, height), style = Stroke(1.5.dp.toPx()))
                            }
                        }
                    }
                }
                if (shape.hasText) {
                    drawSlideText(shape, left, top, width, height, pxPerPt, slide.background, textMeasurer)
                }
            }
            if (selectedShapeIndex != null) {
                slide.shapes.firstOrNull { it.shapeIndex == selectedShapeIndex }?.let { shape ->
                    val left = shape.x * pxPerPt
                    val top = shape.y * pxPerPt
                    val width = shape.w * pxPerPt
                    val height = shape.h * pxPerPt
                    drawRect(
                        color = palette.primary,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = Stroke(2.dp.toPx()),
                    )
                }
            }
        }
        if (onShapeTap != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(slide.index, deck.widthPt, slide.shapes) {
                        detectTapGestures { offset ->
                            val pxPerPt = size.width.toFloat() / deck.widthPt.coerceAtLeast(1f)
                            val x = offset.x / pxPerPt
                            val y = offset.y / pxPerPt
                            val hit = slide.shapes.lastOrNull { shape ->
                                x >= shape.x && x <= shape.x + shape.w && y >= shape.y && y <= shape.y + shape.h
                            }
                            if (hit != null) onShapeTap(hit)
                        }
                    },
            )
        }
    }
}

private fun DrawScope.drawSlideText(
    shape: SlideShape,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    pxPerPt: Float,
    slideBackground: Int?,
    textMeasurer: TextMeasurer,
) {
    if (width < 2f || height < 2f) return
    val pad = (minOf(width, height) * 0.045f).coerceIn(1.5f, 10f)
    val contentWidth = (width - 2f * pad).coerceAtLeast(1f)
    val backdrop = shape.fillColor ?: slideBackground ?: 0xFFFFFFFF.toInt()
    val luminance = (AndroidColor.red(backdrop) * 0.299f + AndroidColor.green(backdrop) * 0.587f + AndroidColor.blue(backdrop) * 0.114f) / 255f
    val defaultColor = if (luminance < 0.48f) 0xFFF7FAF7.toInt() else 0xFF171A18.toInt()
    clipRect(left = left, top = top, right = left + width, bottom = top + height) {
        var y = top + pad
        for (paragraph in shape.paragraphs) {
            if (paragraph.runs.isEmpty()) continue
            val basePt = paragraph.runs.maxOf { it.fontSize }.coerceIn(5f, 120f)
            val annotated = buildAnnotatedString {
                if (paragraph.bullet) {
                    withStyle(SpanStyle(color = Color(defaultColor), fontWeight = FontWeight.Bold)) { append("\u2022  ") }
                }
                for (run in paragraph.runs) {
                    val decoration = when {
                        run.underline && run.strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        run.underline -> TextDecoration.Underline
                        run.strike -> TextDecoration.LineThrough
                        else -> null
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = if (run.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = decoration,
                            color = run.color?.let { Color(it) } ?: Color(defaultColor),
                            fontSize = (run.fontSize.coerceIn(5f, 120f) * pxPerPt).toSp(),
                        ),
                    ) { append(run.text) }
                }
            }
            val align = when (paragraph.alignment) {
                SlideAlign.LEFT -> TextAlign.Start
                SlideAlign.CENTER -> TextAlign.Center
                SlideAlign.RIGHT -> TextAlign.End
                SlideAlign.JUSTIFY -> TextAlign.Justify
            }
            val layout = textMeasurer.measure(
                text = annotated,
                style = TextStyle(
                    fontSize = (basePt * pxPerPt).toSp(),
                    lineHeight = (basePt * 1.22f * pxPerPt).toSp(),
                    fontFamily = FontFamily.SansSerif,
                    textAlign = align,
                    color = Color(defaultColor),
                ),
                overflow = TextOverflow.Clip,
                softWrap = true,
                maxLines = 64,
                constraints = Constraints(maxWidth = contentWidth.roundToInt().coerceAtLeast(1)),
            )
            if (y >= top + height - pad * 0.5f) break
            drawText(layout, topLeft = Offset(left + pad, y))
            y += layout.size.height + basePt * 0.22f * pxPerPt
        }
    }
}

@Composable
private fun SlideTextEditor(
    shape: SlideShape,
    legacy: Boolean,
    onApply: (String, SlideEditStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    val allRuns = shape.paragraphs.flatMap { it.runs }
    val firstRun = allRuns.firstOrNull()
    var text by remember(shape.shapeIndex, shape.text) { mutableStateOf(shape.text) }
    var bold by remember(shape.shapeIndex) { mutableStateOf(allRuns.isNotEmpty() && allRuns.all { it.bold }) }
    var italic by remember(shape.shapeIndex) { mutableStateOf(allRuns.isNotEmpty() && allRuns.all { it.italic }) }
    var underline by remember(shape.shapeIndex) { mutableStateOf(allRuns.isNotEmpty() && allRuns.all { it.underline }) }
    var strike by remember(shape.shapeIndex) { mutableStateOf(allRuns.isNotEmpty() && allRuns.all { it.strike }) }
    var fontSize by remember(shape.shapeIndex) { mutableFloatStateOf(firstRun?.fontSize?.coerceIn(8f, 72f) ?: 18f) }
    var color by remember(shape.shapeIndex) { mutableStateOf(firstRun?.color) }
    var alignment by remember(shape.shapeIndex) { mutableStateOf(shape.paragraphs.firstOrNull()?.alignment ?: SlideAlign.LEFT) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Edit text box", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (legacy) "Text and run formatting are written back to this legacy .ppt slide. Its position is preserved; layout is not changed."
            else "Formatting applies to all text in this box. Line breaks create new paragraphs.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Slide text") },
            minLines = 3,
            maxLines = 8,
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
            onValueChange = { fontSize = it.roundToInt().toFloat().coerceIn(8f, 72f) },
            valueRange = 8f..72f,
            steps = 63,
        )
        Spacer(Modifier.height(LucidSpace.sm))
        Text("Text colour", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LucidChoiceChip("Theme default", color == null, { color = null })
            SlideTextColors.forEachIndexed { index, value ->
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
                        border = if (color == value) BorderStroke(3.dp, palette.text) else BorderStroke(1.dp, palette.divider),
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
            SlideAlign.entries.forEach { value ->
                LucidChoiceChip(
                    label = value.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = alignment == value,
                    onClick = { alignment = value },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.lg))
        Button(
            onClick = {
                onApply(
                    text,
                    SlideEditStyle(
                        bold = bold,
                        italic = italic,
                        underline = underline,
                        strike = strike,
                        fontSize = fontSize,
                        color = color,
                        alignment = alignment,
                    ),
                )
            },
            enabled = shape.shapeIndex >= 0,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Apply changes") }
        Spacer(Modifier.height(LucidSpace.xs))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
    }
}

@Composable
private fun SlideInsertSheet(
    deck: SlideDeck,
    currentSlide: SlideModel?,
    onAddTextBox: () -> Unit,
    onAddRect: () -> Unit,
    onAddEllipse: () -> Unit,
    onAddImage: () -> Unit,
    onBackground: (Int) -> Unit,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Insert & background", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (deck.legacy) "Legacy .ppt supports text, background and slide-order edits here. Adding text boxes, shapes, pictures and new drawing positions needs .pptx."
            else "New items are placed near the centre of this slide. Tap a text box afterwards to edit it.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        if (!deck.legacy) {
            Spacer(Modifier.height(LucidSpace.md))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                LucidChoiceChip("Text box", false, onAddTextBox)
                LucidChoiceChip("Rectangle", false, onAddRect)
                LucidChoiceChip("Ellipse", false, onAddEllipse)
                LucidChoiceChip("Image", false, onAddImage)
            }
        }
        Spacer(Modifier.height(LucidSpace.lg))
        Text("Slide background", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
        ) {
            SlideBackgrounds.forEachIndexed { index, value ->
                Box(
                    modifier = Modifier
                        .size(LucidSpace.touch)
                        .clip(CircleShape)
                        .clickable { onBackground(value) }
                        .semantics { contentDescription = "Background colour ${index + 1}${if (currentSlide?.background == value) ", selected" else ""}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(value),
                        border = if (currentSlide?.background == value) BorderStroke(3.dp, palette.text) else BorderStroke(1.dp, palette.divider),
                        modifier = Modifier.size(32.dp),
                    ) {}
                }
            }
        }
        Spacer(Modifier.height(LucidSpace.sm))
        Text(
            "Background colours apply to this slide only. Images, master graphics and untouched objects stay in place.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun SlideOrganizerSheet(
    deck: SlideDeck,
    currentPage: Int,
    revision: Int,
    decodeImage: (String, ByteArray, Int) -> ImageBitmap?,
    onJump: (Int) -> Unit,
    onAdd: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val palette = LucidTheme.palette
    val aspect = (deck.widthPt / deck.heightPt.coerceAtLeast(1f)).coerceIn(0.2f, 5f)
    val thumbWidth = 92.dp
    val thumbHeight = (thumbWidth.value / aspect).coerceIn(44f, 118f).dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Slides", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "${deck.slides.size} ${if (deck.slides.size == 1) "slide" else "slides"} · tap a slide to jump, use arrows to change order. Drag the bottom strip to reorder.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        LucidChoiceChip("Add blank slide", false, onAdd)
        Spacer(Modifier.height(LucidSpace.md))
        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
            items(deck.slides.size, key = { "slide-row-$it" }) { index ->
                val slide = deck.slides[index]
                val title = slide.shapes.firstOrNull { it.hasText }?.text
                    ?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()?.take(52)
                    ?: "No text on this slide"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SlideThumbnail(
                        deck = deck,
                        slide = slide,
                        revision = revision,
                        decodeImage = decodeImage,
                        modifier = Modifier
                            .width(thumbWidth)
                            .height(thumbHeight)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onJump(index) },
                    )
                    Spacer(Modifier.width(LucidSpace.xs))
                    Surface(
                        onClick = { onJump(index) },
                        color = if (index == currentPage) palette.primarySoft else Color.Transparent,
                        contentColor = if (index == currentPage) palette.onPrimarySoft else palette.text,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(horizontal = LucidSpace.md, vertical = LucidSpace.sm)) {
                            Text("Slide ${index + 1}", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(
                                title,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (index == currentPage) palette.onPrimarySoft.copy(alpha = 0.8f) else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move slide ${index + 1} earlier")
                    }
                    IconButton(onClick = { onMove(index, index + 1) }, enabled = index < deck.slides.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move slide ${index + 1} later")
                    }
                    IconButton(onClick = { onDelete(index) }, enabled = deck.slides.size > 1) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete slide ${index + 1}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SlidePresenter(
    deck: SlideDeck,
    startIndex: Int,
    revision: Int,
    decodeImage: (String, ByteArray, Int) -> ImageBitmap?,
    onDismiss: () -> Unit,
) {
    var index by remember(startIndex) { mutableIntStateOf(startIndex.coerceIn(0, deck.slides.lastIndex)) }
    var showNotes by remember(startIndex) { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(index, deck.slides.size) {
                        detectTapGestures { offset ->
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            if (offset.x < width * 0.32f) {
                                if (index > 0) index--
                            } else if (offset.x > width * 0.68f) {
                                if (index < deck.slides.lastIndex) index++
                            }
                        }
                    },
            ) {
                SlideStage(
                    deck = deck,
                    slide = deck.slides[index],
                    revision = revision,
                    decodeImage = decodeImage,
                    selectedShapeIndex = null,
                    onShapeTap = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (showNotes) {
                Surface(
                    color = Color(0xCC000000),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(LucidSpace.md)
                        .widthIn(max = 360.dp),
                ) {
                    Text(
                        deck.slides.getOrNull(index)?.notes?.takeIf { it.isNotBlank() } ?: "No speaker notes for this slide.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(LucidSpace.md),
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(LucidSpace.md)
                    .background(Color(0x66000000), CircleShape),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit presentation", tint = Color.White)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = LucidSpace.lg)
                    .background(Color(0x99000000), CircleShape)
                    .padding(horizontal = LucidSpace.sm, vertical = LucidSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showNotes = !showNotes }) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = if (showNotes) "Hide speaker notes" else "Show speaker notes",
                        tint = Color.White.copy(alpha = if (showNotes) 1f else 0.6f),
                    )
                }
                IconButton(onClick = { if (index > 0) index-- }, enabled = index > 0) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous slide", tint = Color.White.copy(alpha = if (index > 0) 1f else 0.35f))
                }
                Text(
                    "${index + 1} / ${deck.slides.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = LucidSpace.sm),
                )
                IconButton(onClick = { if (index < deck.slides.lastIndex) index++ }, enabled = index < deck.slides.lastIndex) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next slide", tint = Color.White.copy(alpha = if (index < deck.slides.lastIndex) 1f else 0.35f))
                }
            }
        }
    }
}


/** Offline thumbnail drawn with the same Compose canvas renderer as the main stage. */
@Composable
private fun SlideThumbnail(
    deck: SlideDeck,
    slide: SlideModel,
    revision: Int,
    decodeImage: (String, ByteArray, Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val imageIds = remember(slide.shapes) { slide.shapes.mapNotNull { it.imageId }.distinct() }
    var bitmaps by remember(slide.index, revision) { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(slide.index, revision, imageIds) {
        bitmaps = if (imageIds.isEmpty()) emptyMap() else withContext(Dispatchers.Default) {
            imageIds.mapNotNull { id ->
                deck.images[id]?.let { bytes -> decodeImage(id, bytes, SLIDE_THUMB_MAX_DIM)?.let { id to it } }
            }.toMap()
        }
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        modifier = modifier,
    ) {
        SlideCanvas(
            deck = deck,
            slide = slide,
            bitmaps = bitmaps,
            selectedShapeIndex = null,
            onShapeTap = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun SlideThumbnailRail(
    deck: SlideDeck,
    currentPage: Int,
    revision: Int,
    decodeImage: (String, ByteArray, Int) -> ImageBitmap?,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val density = LocalDensity.current
    val aspect = (deck.widthPt / deck.heightPt.coerceAtLeast(1f)).coerceIn(0.2f, 5f)
    val thumbWidth = 62.dp
    val thumbHeight = (thumbWidth.value / aspect).coerceIn(34f, 92f).dp
    val slotPx = with(density) { (thumbHeight + LucidSpace.sm).toPx() }
    LucidCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = LucidSpace.sm),
            verticalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            items(deck.slides.size, key = { "thumb-$it" }) { index ->
                val slide = deck.slides[index]
                val selected = index == currentPage
                var dragOffset by remember(index, slide.index) { mutableFloatStateOf(0f) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = dragOffset }
                        .pointerInput(index, deck.slides.size, slotPx) {
                            detectDragGesturesAfterLongPress(
                                onDragEnd = {
                                    val steps = (dragOffset / slotPx).roundToInt()
                                    val target = (index + steps).coerceIn(0, deck.slides.lastIndex)
                                    if (target != index) onMove(index, target)
                                    dragOffset = 0f
                                },
                                onDragCancel = { dragOffset = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                },
                            )
                        }
                        .clickable { onSelect(index) }
                        .semantics {
                            contentDescription = "Slide ${index + 1}" +
                                (if (slide.notes.isNotBlank()) ", has speaker notes" else "") +
                                ". Tap to open, long press and drag to reorder."
                        }
                        .padding(horizontal = 2.dp),
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.primary else palette.textSecondary,
                        modifier = Modifier.width(14.dp),
                    )
                    SlideThumbnail(
                        deck = deck,
                        slide = slide,
                        revision = revision,
                        decodeImage = decodeImage,
                        modifier = Modifier
                            .width(thumbWidth)
                            .height(thumbHeight)
                            .border(
                                BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) palette.primary else palette.divider,
                                ),
                                MaterialTheme.shapes.small,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakerNotesPreview(
    slideNumber: Int,
    notes: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    LucidCard(
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = LucidSpace.md, vertical = LucidSpace.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Speaker Notes",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Text(
                    "Slide $slideNumber \u00B7 Tap to edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = notes.ifBlank { "No speaker notes for this slide. Tap to add." },
                style = MaterialTheme.typography.bodySmall,
                color = if (notes.isBlank()) palette.textSecondary else palette.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SlideNotesSheet(
    slideNumber: Int,
    notes: String,
    legacy: Boolean,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    var text by remember(slideNumber, notes) { mutableStateOf(notes) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Speaker notes · slide $slideNumber", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (legacy) "Edits the notes text that already exists on this .ppt slide. Creating notes for slides that have none needs .pptx."
            else "Notes are stored in the presentation's notes slide and travel with the file. They are never shown on the projected slide.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Notes for this slide") },
            minLines = 4,
            maxLines = 12,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.lg))
        Button(
            onClick = { onApply(text) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Save notes") }
        Spacer(Modifier.height(LucidSpace.xs))
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
    }
}
