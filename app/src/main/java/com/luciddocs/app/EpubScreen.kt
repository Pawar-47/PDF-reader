@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.luciddocs.app

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class ReaderTone(
    val bg: Color,
    val bgSecondary: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val divider: Color,
    val border: Color,
)

private fun readerTone(theme: ReaderSettings.ReaderTheme): ReaderTone = when (theme) {
    ReaderSettings.ReaderTheme.PAPER -> ReaderTone(
        bg = Color(0xFFFDF7EC),
        bgSecondary = Color(0xFFF8EBDD),
        surface = Color(0xFFF6ECDD),
        ink = Color(0xFF1F2937),
        muted = Color(0xFF6F6557),
        accent = Color(0xFF1D6BFF),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0xFFDBEAFE),
        onAccentSoft = Color(0xFF1E3A8A),
        divider = Color(0xFFEADBC3),
        border = Color(0xFFE2CFB3),
    )
    ReaderSettings.ReaderTheme.SEPIA -> ReaderTone(
        bg = Color(0xFFF4E7D2),
        bgSecondary = Color(0xFFEEDCC0),
        surface = Color(0xFFEAD8BC),
        ink = Color(0xFF372B1B),
        muted = Color(0xFF67543D),
        accent = Color(0xFF2563EB),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0xFFFDE8C8),
        onAccentSoft = Color(0xFF5A3B10),
        divider = Color(0xFFD5C19F),
        border = Color(0xFFC9B38C),
    )
    ReaderSettings.ReaderTheme.NIGHT -> ReaderTone(
        bg = Color(0xFF070C17),
        bgSecondary = Color(0xFF0D1628),
        surface = Color(0xFF131D30),
        ink = Color(0xFFF1F5F9),
        muted = Color(0xFFA8B6CC),
        accent = Color(0xFF64C8FF),
        onAccent = Color(0xFF0A1220),
        accentSoft = Color(0xFF122C54),
        onAccentSoft = Color(0xFFDCEBFF),
        divider = Color(0xFF26344D),
        border = Color(0xFF3A4C6B),
    )
}

private fun readerPalette(base: LucidPalette, theme: ReaderSettings.ReaderTheme): LucidPalette {
    val tone = readerTone(theme)
    return base.copy(
        background = tone.bg,
        backgroundSecondary = tone.bgSecondary,
        chrome = tone.bg,
        card = tone.surface,
        surfaceRaised = tone.surface,
        cardMuted = tone.surface,
        text = tone.ink,
        textSecondary = tone.muted,
        textTertiary = tone.muted.copy(alpha = 0.8f),
        divider = tone.divider,
        outline = tone.border,
        primary = tone.accent,
        onPrimary = tone.onAccent,
        primarySoft = tone.accentSoft,
        onPrimarySoft = tone.onAccentSoft,
        gradientStart = tone.accent,
        gradientEnd = tone.accent,
        accent = tone.accent,
        accentSoft = tone.accentSoft,
        glassFillTop = tone.surface.copy(alpha = 0.96f),
        glassFillMid = tone.surface.copy(alpha = 0.94f),
        glassFillBottom = tone.surface,
        glassSheen = Color.Transparent,
        glassBorderStart = tone.border,
        glassBorderMid = tone.divider,
        glassBorderEnd = tone.border,
        navFillTop = tone.surface,
        navFillBottom = tone.surface,
        navBorderStart = tone.border,
        navBorderEnd = tone.border,
    )
}

@Composable
fun EpubScreen(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val message: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) } }
    val factory = remember(doc.id, repo) { EpubViewModelFactory(app, repo.fileFor(doc)) }
    val vm: EpubViewModel = viewModel(key = "epub-${doc.id}", factory = factory)
    val io = rememberDocumentIo(doc = doc, repo = repo, scope = scope, onMessage = message) { vm.exportBytes() }
    val settings by repo.readerSettings.collectAsStateWithLifecycle()
    val bookmarks by repo.bookmarks.collectAsStateWithLifecycle()

    val outerPalette = LucidTheme.palette
    val palette = remember(outerPalette, settings.readingTheme) { readerPalette(outerPalette, settings.readingTheme) }

    CompositionLocalProvider(LocalLucidPalette provides palette) {
        EpubReader(
            doc = doc,
            repo = repo,
            vm = vm,
            io = io,
            settings = settings,
            bookmarks = bookmarks,
            snackbar = snackbar,
            message = message,
            onBack = onBack,
        )
    }
}

@Composable
private fun EpubReader(
    doc: DocEntry,
    repo: LibraryStore,
    vm: EpubViewModel,
    io: DocumentIo,
    settings: ReaderSettings,
    bookmarks: List<ReaderBookmark>,
    snackbar: SnackbarHostState,
    message: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val book = vm.book
    var chapterIndex by rememberSaveable { mutableIntStateOf(doc.position.coerceAtLeast(0)) }
    var scrollTarget by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    var showToc by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showChapterEditor by remember { mutableStateOf(false) }
    var showExportPdf by remember { mutableStateOf(false) }
    val exportContext = androidx.compose.ui.platform.LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val chapters = book?.chapters.orEmpty()
    val safeChapter = if (chapters.isEmpty()) 0 else chapterIndex.coerceIn(0, chapters.lastIndex)
    val current = chapters.getOrNull(safeChapter)

    fun goToChapter(index: Int, block: Int = 0) {
        if (chapters.isEmpty()) return
        val target = index.coerceIn(0, chapters.lastIndex)
        if (target == safeChapter) {
            scope.launch { listState.scrollToItem(block.coerceAtLeast(0)) }
        } else {
            scrollTarget = block.coerceAtLeast(0)
            chapterIndex = target
        }
    }

    LaunchedEffect(chapters.size) {
        if (chapters.isNotEmpty() && chapterIndex > chapters.lastIndex) chapterIndex = chapters.lastIndex
    }

    LaunchedEffect(safeChapter, book) {
        if (current != null) {
            val target = scrollTarget ?: 0
            listState.scrollToItem(target.coerceIn(0, maxOf(0, current.blocks.size - 1)))
            scrollTarget = null
            repo.updateProgress(
                doc.id,
                safeChapter,
                (safeChapter.toFloat() / maxOf(1, chapters.size - 1)).coerceIn(0f, 1f),
            )
        }
    }

    LaunchedEffect(safeChapter, book) {
        if (current == null) return@LaunchedEffect
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 0) 0f else {
                val first = listState.firstVisibleItemIndex.coerceIn(0, total - 1)
                ((first + 1).toFloat() / total).coerceIn(0f, 1f)
            }
        }.distinctUntilChanged().collect { fraction ->
            val bookFraction = ((safeChapter + fraction) / maxOf(1, chapters.size)).coerceIn(0f, 1f)
            repo.updateProgress(doc.id, safeChapter, bookFraction)
        }
    }

    val chapterBookmark = remember(bookmarks, doc.id, safeChapter) {
        bookmarks.firstOrNull { it.docId == doc.id && it.chapter == safeChapter }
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
        title = book?.title ?: doc.name,
        subtitle = if (vm.loading) {
            "Opening EPUB…"
        } else if (current != null) {
            "${current.title} · ${safeChapter + 1} of ${chapters.size}"
        } else {
            "EPUB"
        },
        onBack = onBack,
        dirty = vm.dirty,
        snackbarHostState = snackbar,
        topActions = {
            if (!vm.loading && vm.error == null) {
                IconButton(
                    onClick = {
                        if (chapterBookmark != null) {
                            repo.removeBookmark(chapterBookmark)
                            message("Bookmark removed.")
                        } else {
                            repo.addBookmark(
                                docId = doc.id,
                                chapter = safeChapter,
                                paragraph = listState.firstVisibleItemIndex,
                                label = current?.title ?: "Chapter ${safeChapter + 1}",
                            )
                            message("Bookmarked ${current?.title ?: "this chapter"}.")
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (chapterBookmark != null) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (chapterBookmark != null) "Remove bookmark for this chapter" else "Bookmark this chapter",
                        tint = if (chapterBookmark != null) LucidTheme.palette.primary else LucidTheme.palette.text,
                    )
                }
                if (vm.dirty) {
                    IconButton(onClick = saveLocal, enabled = !saving) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save EPUB edits", tint = LucidTheme.palette.primary)
                    }
                }
                IconButton(onClick = { showEdit = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit publication details or text", tint = LucidTheme.palette.text)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More EPUB actions", tint = LucidTheme.palette.text)
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = LucidTheme.palette.card,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit this chapter…") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = { menuOpen = false; showChapterEditor = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Export as PDF…") },
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                            onClick = { menuOpen = false; showExportPdf = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Save changes") },
                            enabled = vm.dirty,
                            leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                            onClick = { menuOpen = false; saveLocal() },
                        )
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
                    }
                }
            }
        },
        bottomBar = {
            if (!vm.loading && vm.error == null) {
                BottomActionBar {
                    BottomActionButton("Contents", Icons.Rounded.MenuBook, { showToc = true }, Modifier.weight(1f))
                    BottomActionButton("Search", Icons.Rounded.Search, { showSearch = true }, Modifier.weight(1f))
                    BottomActionButton("Appearance", Icons.Rounded.Tune, { showAppearance = true }, Modifier.weight(1f))
                    BottomActionButton("Marks", Icons.Rounded.BookmarkBorder, { showBookmarks = true }, Modifier.weight(1f))
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(LucidTheme.palette.background, LucidTheme.palette.backgroundSecondary),
                    ),
                ),
        ) {
            when {
                vm.loading -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = LucidTheme.palette.primary)
                    Spacer(Modifier.height(LucidSpace.md))
                    Text("Opening EPUB…", style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary)
                }
                vm.error != null -> EmptyState(
                    icon = Icons.Rounded.MenuBook,
                    title = "Could not open this EPUB",
                    message = vm.error ?: "The publication may be damaged or use DRM that Lucid Docs cannot read.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )
                current == null -> EmptyState(
                    icon = Icons.Rounded.MenuBook,
                    title = "No chapters found",
                    message = "This EPUB does not contain any readable XHTML content.",
                    modifier = Modifier.align(Alignment.Center),
                    actionLabel = "Back to library",
                    onAction = onBack,
                )
                else -> {
                    val blocks = current.blocks
                    if (blocks.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(LucidSpace.page), contentAlignment = Alignment.Center) {
                            Text(
                                "This chapter has no readable text.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = LucidTheme.palette.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = LucidSpace.readerMaxWidth)
                                .align(Alignment.TopCenter),
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 124.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(
                                items = blocks,
                                key = { index, _ -> "${safeChapter}-$index" },
                            ) { _, block ->
                                EpubBlockView(block = block, vm = vm, settings = settings)
                            }
                        }
                    }
                }
            }
            if (chapters.isNotEmpty()) {
                val fraction = ((safeChapter + 1f) / chapters.size).coerceIn(0f, 1f)
                var scrubChapter by remember(safeChapter, chapters.size) { mutableStateOf(safeChapter.toFloat()) }
                val readerPalette = LucidTheme.palette
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = readerPalette.card.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, readerPalette.divider),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = LucidSpace.sm, vertical = 4.dp),
                ) {
                    Column(Modifier.padding(horizontal = LucidSpace.md, vertical = 2.dp)) {
                        Slider(
                            value = scrubChapter.coerceIn(0f, maxOf(0, chapters.size - 1).toFloat()),
                            onValueChange = { scrubChapter = it },
                            onValueChangeFinished = { goToChapter(scrubChapter.roundToInt()) },
                            valueRange = 0f..maxOf(1, chapters.size - 1).toFloat(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = readerPalette.primary,
                                activeTrackColor = readerPalette.primary,
                                inactiveTrackColor = readerPalette.divider,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.width(LucidSpace.touch))
                            Text(
                                "Chapter ${safeChapter + 1} / ${chapters.size} \u00B7 ${(fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = readerPalette.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    val nextTheme = if (settings.readingTheme == ReaderSettings.ReaderTheme.NIGHT) {
                                        ReaderSettings.ReaderTheme.PAPER
                                    } else {
                                        ReaderSettings.ReaderTheme.NIGHT
                                    }
                                    repo.updateReaderSettings { it.copy(theme = nextTheme.ordinal) }
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = if (settings.readingTheme == ReaderSettings.ReaderTheme.NIGHT) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (settings.readingTheme == ReaderSettings.ReaderTheme.NIGHT) "Switch to paper reading" else "Switch to night reading",
                                    tint = if (settings.readingTheme == ReaderSettings.ReaderTheme.NIGHT) readerPalette.primary else readerPalette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showToc && book != null) {
        ModalBottomSheet(
            onDismissRequest = { showToc = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                Text("Contents", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(
                    "${book.title} · ${book.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LucidTheme.palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(LucidSpace.md))
                LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
                    items(book.toc) { entry ->
                        Surface(
                            onClick = {
                                showToc = false
                                goToChapter(entry.chapterIndex, 0)
                            },
                            color = if (entry.chapterIndex == safeChapter) LucidTheme.palette.primarySoft else Color.Transparent,
                            contentColor = if (entry.chapterIndex == safeChapter) LucidTheme.palette.onPrimarySoft else LucidTheme.palette.text,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                entry.title,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(
                                    start = (LucidSpace.md + (entry.level.coerceIn(0, 3) * 16).dp),
                                    end = LucidSpace.md,
                                    top = LucidSpace.sm,
                                    bottom = LucidSpace.sm,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSearch) {
        ModalBottomSheet(
            onDismissRequest = { showSearch = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            EpubSearchSheet(
                vm = vm,
                onJump = { hit ->
                    showSearch = false
                    goToChapter(hit.chapter, hit.block)
                },
            )
        }
    }

    if (showAppearance) {
        ModalBottomSheet(
            onDismissRequest = { showAppearance = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            EpubAppearanceSheet(
                settings = settings,
                onChange = { transform -> repo.updateReaderSettings(transform) },
            )
        }
    }

    if (showBookmarks) {
        val forDoc = remember(bookmarks, doc.id) { bookmarks.filter { it.docId == doc.id } }
        ModalBottomSheet(
            onDismissRequest = { showBookmarks = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                Text("Bookmarks", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(
                    "Bookmarks stay on this device and remember your place inside the book.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LucidTheme.palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.md))
                if (forDoc.isEmpty()) {
                    Text(
                        "No bookmarks yet. Tap the bookmark icon while reading to add one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LucidTheme.palette.textSecondary,
                        modifier = Modifier.padding(vertical = LucidSpace.xl),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(forDoc, key = { "${it.chapter}-${it.paragraph}-${it.createdAt}" }) { bookmark ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    onClick = {
                                        showBookmarks = false
                                        goToChapter(bookmark.chapter, bookmark.paragraph)
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(vertical = LucidSpace.sm)) {
                                        Text(
                                            bookmark.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = LucidTheme.palette.text,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "Chapter ${bookmark.chapter + 1} · ${formatRelative(bookmark.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LucidTheme.palette.textSecondary,
                                        )
                                    }
                                }
                                IconButton(onClick = { repo.removeBookmark(bookmark) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove bookmark ${bookmark.label}",
                                        tint = LucidTheme.palette.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEdit && book != null) {
        ModalBottomSheet(
            onDismissRequest = { showEdit = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            EpubEditSheet(
                book = book,
                currentChapter = safeChapter,
                onMetadata = { title, author, language ->
                    vm.updateMetadata(title, author, language, message)
                    showEdit = false
                },
                onReplace = { find, replacement, thisChapterOnly ->
                    vm.replaceText(find, replacement, if (thisChapterOnly) safeChapter else null, message)
                    showEdit = false
                },
            )
        }
    }

    if (showChapterEditor && current != null) {
        ModalBottomSheet(
            onDismissRequest = { showChapterEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LucidTheme.palette.card,
        ) {
            EpubChapterEditorSheet(
                chapterIndex = safeChapter,
                chapterTitle = current.title,
                vm = vm,
                message = message,
                onDismiss = { showChapterEditor = false },
            )
        }
    }

    PdfExportDialog(
        visible = showExportPdf,
        suggestedName = doc.name,
        repo = repo,
        onDismiss = { showExportPdf = false },
        onMessage = message,
        build = {
            LucidApp.ensurePdfBoxInitialized(exportContext)
            DocumentPdfExporter.export(DocumentKind.EPUB, vm.exportBytes(), LucidApp.lucidFontBytes(exportContext))
        },
    )
}

@Composable
private fun EpubBlockView(
    block: EpubBlock,
    vm: EpubViewModel,
    settings: ReaderSettings,
) {
    val palette = LucidTheme.palette
    val family = if (settings.font == ReaderSettings.Font.SERIF) FontFamily.Serif else FontFamily.SansSerif
    val base = settings.fontSize.coerceIn(13f, 32f).sp
    val leading = (settings.fontSize * settings.lineHeight).coerceIn(18f, 64f).sp

    when (block.kind) {
        EpubBlockKind.TITLE -> Text(
            text = block.text,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = (settings.fontSize * 1.55f).sp,
                lineHeight = (settings.fontSize * settings.lineHeight * 1.22f).sp,
                textAlign = TextAlign.Center,
            ),
            color = palette.text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LucidSpace.sm, bottom = LucidSpace.xs),
        )
        EpubBlockKind.HEADING -> Text(
            text = block.text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = (settings.fontSize * 1.24f).sp,
                lineHeight = (settings.fontSize * settings.lineHeight * 1.12f).sp,
            ),
            color = palette.text,
        )
        EpubBlockKind.QUOTE -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.primary.copy(alpha = 0.55f)),
            )
            Spacer(Modifier.width(LucidSpace.md))
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = family,
                    fontStyle = FontStyle.Italic,
                    fontSize = base,
                    lineHeight = leading,
                ),
                color = palette.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
        EpubBlockKind.LIST -> Row(Modifier.fillMaxWidth()) {
            Text(
                text = "•",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = family,
                    fontSize = base,
                    lineHeight = leading,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.primary,
                modifier = Modifier.width(20.dp),
            )
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = family,
                    fontSize = base,
                    lineHeight = leading,
                ),
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
        }
        EpubBlockKind.CODE -> Surface(
            shape = MaterialTheme.shapes.small,
            color = palette.card,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (settings.fontSize * 0.86f).sp,
                    lineHeight = (settings.fontSize * settings.lineHeight * 0.95f).sp,
                ),
                color = palette.text,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(LucidSpace.md),
            )
        }
        EpubBlockKind.IMAGE -> {
            val path = block.imagePath
            if (path != null) EpubImage(path = path, vm = vm)
        }
        EpubBlockKind.BODY -> Text(
            text = block.text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = family,
                fontSize = base,
                lineHeight = leading,
            ),
            color = palette.text,
        )
    }
}

@Composable
private fun EpubImage(path: String, vm: EpubViewModel) {
    var image by remember(path) { mutableStateOf(vm.cachedImage(path)) }
    var loaded by remember(path) { mutableStateOf(image != null) }
    LaunchedEffect(path) {
        if (!loaded) {
            image = vm.loadImage(path)
            loaded = true
        }
    }
    val current = image
    when {
        !loaded -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = LucidTheme.palette.primary,
            )
        }
        current != null -> Image(
            bitmap = current,
            contentDescription = "Illustration from this EPUB",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio((current.width.toFloat() / current.height.coerceAtLeast(1)).coerceIn(0.35f, 3.2f))
                .clip(MaterialTheme.shapes.small),
        )
    }
}

@Composable
private fun EpubSearchSheet(
    vm: EpubViewModel,
    onJump: (EpubSearchHit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<EpubSearchHit>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }

    fun runSearch() {
        val term = query.trim()
        if (term.length < 2) {
            results = emptyList()
            searched = true
            return
        }
        scope.launch {
            searching = true
            results = vm.search(term)
            searched = true
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Search this book", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.md))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Find in chapters") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
            trailingIcon = {
                if (searching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = LucidTheme.palette.primary,
                    )
                } else {
                    IconButton(onClick = { runSearch() }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search EPUB")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        when {
            !searched -> Text(
                "Search every chapter offline. Results lead straight to the paragraph.",
                style = MaterialTheme.typography.bodySmall,
                color = LucidTheme.palette.textSecondary,
            )
            query.trim().length < 2 -> Text(
                "Type at least 2 characters.",
                style = MaterialTheme.typography.bodySmall,
                color = LucidTheme.palette.textSecondary,
            )
            results.isEmpty() && !searching -> Text(
                "No matches for \u201C${query.trim()}\u201D.",
                style = MaterialTheme.typography.bodyMedium,
                color = LucidTheme.palette.textSecondary,
                modifier = Modifier.padding(vertical = LucidSpace.xl),
            )
            results.isNotEmpty() -> {
                Text(
                    "${results.size}${if (results.size == 200) "+" else ""} ${if (results.size == 1) "match" else "matches"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LucidTheme.palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.xs))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(results.take(150)) { _, hit ->
                        Surface(
                            onClick = { onJump(hit) },
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(vertical = LucidSpace.sm)) {
                                Text(
                                    vm.book?.chapters?.getOrNull(hit.chapter)?.title ?: "Chapter ${hit.chapter + 1}",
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
private fun EpubAppearanceSheet(
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Reading appearance", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.md))

        Text("Theme", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
        ) {
            ReaderSettings.ReaderTheme.entries.forEach { theme ->
                LucidChoiceChip(
                    label = theme.label,
                    selected = settings.readingTheme == theme,
                    onClick = { onChange { it.copy(theme = theme.ordinal) } },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.lg))

        Text("Typeface", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            ReaderSettings.Font.entries.forEach { font ->
                LucidChoiceChip(
                    label = font.label,
                    selected = settings.font == font,
                    onClick = { onChange { it.copy(fontFamily = font.ordinal) } },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.lg))

        Text("Line spacing", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            listOf("Tight" to 1.3f, "Comfortable" to 1.5f, "Airy" to 1.8f).forEach { (label, value) ->
                LucidChoiceChip(
                    label = label,
                    selected = kotlin.math.abs(settings.lineHeight - value) < 0.05f,
                    onClick = { onChange { it.copy(lineHeight = value) } },
                )
            }
        }
        Spacer(Modifier.height(LucidSpace.lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Text size", style = MaterialTheme.typography.titleSmall, color = LucidTheme.palette.text)
            Text("${settings.fontSize.roundToInt()} pt", style = MaterialTheme.typography.labelLarge, color = LucidTheme.palette.primary)
        }
        Slider(
            value = settings.fontSize,
            onValueChange = { value ->
                onChange { it.copy(fontSize = (value.coerceIn(14f, 30f) * 2f).roundToInt() / 2f) }
            },
            valueRange = 14f..30f,
            steps = 31,
        )
        Text(
            "Reading theme, typeface, spacing and size apply to every EPUB you open and are remembered on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
    }
}

@Composable
private fun EpubEditSheet(
    book: EpubBook,
    currentChapter: Int,
    onMetadata: (String, String, String) -> Unit,
    onReplace: (String, String, Boolean) -> Unit,
) {
    var title by remember(book.title) { mutableStateOf(book.title) }
    var author by remember(book.author) { mutableStateOf(book.author) }
    var language by remember(book.language) { mutableStateOf(book.language) }
    var find by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var thisChapterOnly by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Edit publication", style = MaterialTheme.typography.titleLarge, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Only your in-app copy changes. Styles, images, navigation and untouched chapters are preserved.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.lg))

        Text("Publication details", style = MaterialTheme.typography.titleMedium, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = author,
            onValueChange = { author = it },
            label = { Text("Author") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        OutlinedTextField(
            value = language,
            onValueChange = { language = it },
            label = { Text("Language code") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LucidSpace.sm))
        Button(
            onClick = { onMetadata(title, author, language) },
            enabled = title.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Save publication details") }

        Spacer(Modifier.height(LucidSpace.xxl))
        Text("Find and replace text", style = MaterialTheme.typography.titleMedium, color = LucidTheme.palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "Edits text nodes in XHTML chapters without touching tags, scripts or stylesheets.",
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.sm))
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
        Spacer(Modifier.height(LucidSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
            LucidChoiceChip(
                label = "This chapter",
                selected = thisChapterOnly,
                onClick = { thisChapterOnly = true },
            )
            LucidChoiceChip(
                label = "Whole book",
                selected = !thisChapterOnly,
                onClick = { thisChapterOnly = false },
            )
        }
        Spacer(Modifier.height(LucidSpace.sm))
        Button(
            onClick = { onReplace(find, replacement, thisChapterOnly) },
            enabled = find.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Replace text") }
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            if (thisChapterOnly) {
                "Scope: chapter ${currentChapter + 1} only."
            } else {
                "Scope: every spine chapter in the book."
            },
            style = MaterialTheme.typography.bodySmall,
            color = LucidTheme.palette.textSecondary,
        )
    }
}


private fun epubEditKindLabel(kind: EpubEditKind): String = when (kind) {
    EpubEditKind.PARAGRAPH -> "Paragraph"
    EpubEditKind.HEADING_1 -> "Heading 1"
    EpubEditKind.HEADING_2 -> "Heading 2"
    EpubEditKind.HEADING_3 -> "Heading 3"
    EpubEditKind.BULLET -> "Bulleted list"
    EpubEditKind.NUMBERED -> "Numbered list"
    EpubEditKind.IMAGE -> "Image"
}

@Composable
private fun EpubChapterEditorSheet(
    chapterIndex: Int,
    chapterTitle: String,
    vm: EpubViewModel,
    message: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LucidTheme.palette
    var blocks by remember(chapterIndex) { mutableStateOf<List<EpubEditBlock>>(emptyList()) }
    var loaded by remember(chapterIndex) { mutableStateOf(false) }
    var active by remember(chapterIndex) { mutableIntStateOf(-1) }
    var saving by remember(chapterIndex) { mutableStateOf(false) }

    LaunchedEffect(chapterIndex) {
        blocks = vm.editableChapter(chapterIndex)
        loaded = true
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.page)
            .padding(bottom = LucidSpace.xxl),
    ) {
        Text("Edit chapter", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            "${chapterTitle.ifBlank { "Chapter ${chapterIndex + 1}" }} · paragraphs, headings, lists and inline styles are written back as clean XHTML. Images and the chapter's stylesheet links stay in place.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(LucidSpace.md))
        if (!loaded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.primary)
                Spacer(Modifier.width(LucidSpace.sm))
                Text("Reading chapter…", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        } else {
            if (blocks.isEmpty()) {
                Text(
                    "This chapter has no editable text yet. Add a paragraph to start writing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(LucidSpace.sm))
            }
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                itemsIndexed(blocks) { index, block ->
                    EpubEditableBlockCard(
                        block = block,
                        active = index == active,
                        onActivate = { active = if (active == index) -1 else index },
                        onChange = { updated ->
                            blocks = blocks.toMutableList().also { it[index] = updated }
                        },
                        onRemove = {
                            blocks = blocks.filterIndexed { position, _ -> position != index }
                            active = -1
                        },
                    )
                }
            }
            Spacer(Modifier.height(LucidSpace.sm))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                LucidChoiceChip("Add paragraph", false, {
                    blocks = blocks + EpubEditBlock(EpubEditKind.PARAGRAPH)
                    active = blocks.lastIndex
                })
                LucidChoiceChip("Add heading", false, {
                    blocks = blocks + EpubEditBlock(EpubEditKind.HEADING_2)
                    active = blocks.lastIndex
                })
                LucidChoiceChip("Add bullet", false, {
                    blocks = blocks + EpubEditBlock(EpubEditKind.BULLET)
                    active = blocks.lastIndex
                })
            }
            Spacer(Modifier.height(LucidSpace.md))
            Button(
                onClick = {
                    if (!saving) {
                        saving = true
                        vm.saveChapter(chapterIndex, blocks, message)
                        saving = false
                        onDismiss()
                    }
                },
                enabled = blocks.isNotEmpty() && !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Save chapter") }
            Spacer(Modifier.height(LucidSpace.xs))
            Text(
                "Saving rewrites only this chapter's body. Untouched chapters, images and navigation are copied byte-for-byte.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun EpubEditableBlockCard(
    block: EpubEditBlock,
    active: Boolean,
    onActivate: () -> Unit,
    onChange: (EpubEditBlock) -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LucidTheme.palette
    val cardColor = if (active) palette.primarySoft.copy(alpha = 0.45f) else palette.cardMuted
    val shape = MaterialTheme.shapes.medium
    if (!active) {
        Surface(
            onClick = onActivate,
            shape = shape,
            color = cardColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(LucidSpace.sm)) {
                Text(epubEditKindLabel(block.kind), style = MaterialTheme.typography.labelSmall, color = palette.primary)
                if (block.kind == EpubEditKind.IMAGE) {
                    Text(
                        block.imageSrc.substringAfterLast('/'),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        block.text.ifBlank { "Empty text · tap to write" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (block.text.isBlank()) palette.textSecondary else palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }
    Surface(shape = shape, color = cardColor, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LucidSpace.sm),
        ) {
            if (block.kind == EpubEditKind.IMAGE) {
                Text("Image", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(block.imageSrc, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(
                    "Images keep their original file. Removing one only drops its tag from this chapter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            } else {
                OutlinedTextField(
                    value = block.text,
                    onValueChange = { onChange(block.copy(text = it)) },
                    label = { Text(epubEditKindLabel(block.kind)) },
                    minLines = 2,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(LucidSpace.xs))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
                ) {
                    LucidChoiceChip("Paragraph", block.kind == EpubEditKind.PARAGRAPH, { onChange(block.copy(kind = EpubEditKind.PARAGRAPH)) })
                    LucidChoiceChip("H1", block.kind == EpubEditKind.HEADING_1, { onChange(block.copy(kind = EpubEditKind.HEADING_1)) })
                    LucidChoiceChip("H2", block.kind == EpubEditKind.HEADING_2, { onChange(block.copy(kind = EpubEditKind.HEADING_2)) })
                    LucidChoiceChip("H3", block.kind == EpubEditKind.HEADING_3, { onChange(block.copy(kind = EpubEditKind.HEADING_3)) })
                    LucidChoiceChip("Bullet", block.kind == EpubEditKind.BULLET, { onChange(block.copy(kind = EpubEditKind.BULLET)) })
                    LucidChoiceChip("Numbered", block.kind == EpubEditKind.NUMBERED, { onChange(block.copy(kind = EpubEditKind.NUMBERED)) })
                }
                Spacer(Modifier.height(LucidSpace.xs))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
                ) {
                    LucidChoiceChip("Bold", block.bold, { onChange(block.copy(bold = !block.bold)) })
                    LucidChoiceChip("Italic", block.italic, { onChange(block.copy(italic = !block.italic)) })
                    LucidChoiceChip("Underline", block.underline, { onChange(block.copy(underline = !block.underline)) })
                }
            }
            Spacer(Modifier.height(LucidSpace.xs))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                LucidChoiceChip("Done", false, onActivate)
                LucidChoiceChip("Remove block", false, onRemove)
            }
        }
    }
}
