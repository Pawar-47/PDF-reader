package com.luciddocs.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private data class MainTab(val label: String, val icon: ImageVector)

private val MainTabs = listOf(
    MainTab("Home", Icons.Rounded.Home),
    MainTab("Recent", Icons.Rounded.History),
    MainTab("Files", Icons.Rounded.FolderOpen),
    MainTab("Tools", Icons.Rounded.Build),
    MainTab("Settings", Icons.Rounded.Settings),
)

/** The five supported formats in the order shown on the Home quick-access row. */
private val QuickAccessKinds = listOf(
    DocumentKind.PDF,
    DocumentKind.WORD,
    DocumentKind.POWERPOINT,
    DocumentKind.EXCEL,
    DocumentKind.EPUB,
)

@Composable
fun MainScaffold(
    docs: List<DocEntry>,
    repo: LibraryStore,
    snackbarHostState: SnackbarHostState,
    onOpenDoc: (DocEntry) -> Unit,
    onPickDocument: (DocumentKind?) -> Unit,
    onImportUri: (Uri, DocumentKind?) -> Unit,
    onCreateBlank: (DocumentKind) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by repo.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.theme) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val onToggleTheme: () -> Unit = remember(isDark, repo) {
        { repo.setTheme(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK) }
    }
    val message: (String) -> Unit = remember(scope, snackbarHostState) {
        { text -> scope.launch { snackbarHostState.showSnackbar(text) } }
    }
    val shareDoc: (DocEntry) -> Unit = remember(scope, context, repo, message) {
        { doc ->
            scope.launch {
                runCatching {
                    val intent = withContext(Dispatchers.IO) {
                        repo.shareFileIntent(doc.name, doc.mime, repo.fileFor(doc))
                    }
                    context.startActivity(intent)
                }.onFailure { message("Could not share: ${it.message ?: "unknown error"}") }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LucidTheme.palette.background),
    ) {
        val palette = LucidTheme.palette
        val expanded = maxWidth >= 840.dp
        if (expanded) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    containerColor = palette.chrome,
                ) {
                    MainTabs.forEachIndexed { index, tab ->
                        NavigationRailItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = palette.primary,
                                selectedTextColor = palette.primary,
                                indicatorColor = palette.primarySoft,
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary,
                            ),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding(),
                ) {
                    MainTabContent(
                        tab = selectedTab,
                        docs = docs,
                        repo = repo,
                        darkTheme = isDark,
                        onToggleTheme = onToggleTheme,
                        onOpenDoc = onOpenDoc,
                        onPickDocument = onPickDocument,
                        onImportUri = onImportUri,
                        onCreateBlank = onCreateBlank,
                        onGoRecent = { selectedTab = 1 },
                        onGoFiles = { selectedTab = 2 },
                        onMessage = message,
                        onShare = shareDoc,
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding(),
                    )
                }
            }
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar(
                        containerColor = palette.chrome,
                        tonalElevation = 0.dp,
                    ) {
                        MainTabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label, maxLines = 1) },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.onPrimarySoft,
                                    selectedTextColor = palette.primary,
                                    indicatorColor = palette.primarySoft,
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary,
                                ),
                            )
                        }
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = palette.background,
            ) { inner ->
                Box(
                    modifier = Modifier
                        .padding(inner)
                        .fillMaxSize(),
                ) {
                    MainTabContent(
                        tab = selectedTab,
                        docs = docs,
                        repo = repo,
                        darkTheme = isDark,
                        onToggleTheme = onToggleTheme,
                        onOpenDoc = onOpenDoc,
                        onPickDocument = onPickDocument,
                        onImportUri = onImportUri,
                        onCreateBlank = onCreateBlank,
                        onGoRecent = { selectedTab = 1 },
                        onGoFiles = { selectedTab = 2 },
                        onMessage = message,
                        onShare = shareDoc,
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    tab: Int,
    docs: List<DocEntry>,
    repo: LibraryStore,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenDoc: (DocEntry) -> Unit,
    onPickDocument: (DocumentKind?) -> Unit,
    onImportUri: (Uri, DocumentKind?) -> Unit,
    onCreateBlank: (DocumentKind) -> Unit,
    onGoRecent: () -> Unit,
    onGoFiles: () -> Unit,
    onMessage: (String) -> Unit,
    onShare: (DocEntry) -> Unit,
) {
    when (tab) {
        0 -> HomeScreen(
            docs = docs,
            darkTheme = darkTheme,
            onToggleTheme = onToggleTheme,
            onOpenDoc = onOpenDoc,
            onPickDocument = onPickDocument,
            onGoRecent = onGoRecent,
            onGoFiles = onGoFiles,
            onToggleFavourite = { doc -> repo.toggleFavourite(doc.id) },
        )
        1 -> RecentScreen(
            docs = docs,
            repo = repo,
            onOpenDoc = onOpenDoc,
            onPickDocument = onPickDocument,
            onShare = onShare,
            onMessage = onMessage,
        )
        2 -> FilesScreen(
            repo = repo,
            onPickDocument = onPickDocument,
            onImportUri = onImportUri,
        )
        3 -> ToolsScreen(
            onCreateBlank = onCreateBlank,
            docs = docs,
        )
        else -> SettingsScreen(
            docs = docs,
            repo = repo,
            onMessage = onMessage,
        )
    }
}

@Composable
private fun HomeScreen(
    docs: List<DocEntry>,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenDoc: (DocEntry) -> Unit,
    onPickDocument: (DocumentKind?) -> Unit,
    onGoRecent: () -> Unit,
    onGoFiles: () -> Unit,
    onToggleFavourite: (DocEntry) -> Unit,
) {
    val palette = LucidTheme.palette
    val recents = remember(docs) {
        docs.filter { it.lastOpened > 0L }.sortedByDescending { it.lastOpened }.take(5)
    }
    val favourites = remember(docs) { docs.filter { it.favourite }.sortedByDescending { it.lastOpened } }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Welcome back"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LucidSpace.page, end = LucidSpace.page, top = LucidSpace.md, bottom = LucidSpace.huge),
        verticalArrangement = Arrangement.spacedBy(LucidSpace.lg),
    ) {
        item(key = "topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_app_mark),
                    contentDescription = "Lucid Docs",
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(LucidSpace.sm))
                Column(Modifier.weight(1f)) {
                    Text("Lucid Docs", style = MaterialTheme.typography.titleLarge, color = palette.text, maxLines = 1)
                    Text("Read · Edit · Offline", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
                }
                Surface(shape = CircleShape, color = palette.primarySoft) {
                    Text(
                        "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onPrimarySoft,
                        modifier = Modifier.padding(horizontal = LucidSpace.md, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.width(LucidSpace.xs))
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
                        tint = palette.text,
                    )
                }
            }
        }
        item(key = "greeting") {
            Column {
                Text(greeting, style = MaterialTheme.typography.headlineLarge, color = palette.text)
                Spacer(Modifier.height(LucidSpace.xxs))
                Text(
                    "Manage your documents with ease.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        }
        item(key = "open") {
            HeroOpenCard(onClick = { onPickDocument(null) })
        }
        item(key = "quick-title") {
            SectionHeader("Quick Access", actionLabel = "See all", onAction = onGoFiles)
        }
        item(key = "quick") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                QuickAccessKinds.forEach { kind ->
                    QuickAccessTile(
                        kind = kind,
                        onClick = { onPickDocument(kind) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (favourites.isNotEmpty()) {
            item(key = "favourites-title") {
                SectionHeader("Favourites", actionLabel = "See all", onAction = onGoRecent)
            }
            item(key = "favourites") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(LucidSpace.md)) {
                    items(favourites, key = { "fav-${it.id}" }) { doc ->
                        DocumentCard(
                            doc = doc,
                            onClick = { onOpenDoc(doc) },
                            onFavourite = { onToggleFavourite(doc) },
                            modifier = Modifier.width(286.dp),
                        )
                    }
                }
            }
        }
        item(key = "recent-title") {
            SectionHeader(
                title = "Recent Documents",
                actionLabel = if (recents.isNotEmpty()) "See all" else null,
                onAction = if (recents.isNotEmpty()) onGoRecent else null,
            )
        }
        if (recents.isEmpty()) {
            item(key = "recent-empty") {
                LucidCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(LucidSpace.lg)) {
                        Text("No documents yet", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Spacer(Modifier.height(LucidSpace.xs))
                        Text(
                            "Open a PDF, EPUB, Word, PowerPoint or Excel file to begin. Files stay on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                        Spacer(Modifier.height(LucidSpace.sm))
                        TextButton(onClick = { onPickDocument(null) }) {
                            Text("Open a document", color = palette.primary)
                        }
                    }
                }
            }
        } else {
            items(recents, key = { it.id }) { doc ->
                DocumentCard(
                    doc = doc,
                    onClick = { onOpenDoc(doc) },
                    onFavourite = { onToggleFavourite(doc) },
                    onMore = onGoRecent,
                )
            }
        }
        item(key = "browse") {
            LucidCard(
                onClick = onGoFiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(LucidSpace.rowHeight),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = LucidSpace.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_folder_gold),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                    )
                    Spacer(Modifier.width(LucidSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text("Browse files", style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 1)
                        Text("Folders on this device", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
        }
    }
}

@Composable
private fun HeroOpenCard(onClick: () -> Unit) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(LucidSpace.heroHeight),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd)))
                .padding(horizontal = LucidSpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_folder_gold),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.width(LucidSpace.md))
            Column(Modifier.weight(1f)) {
                Text("Open Document", style = MaterialTheme.typography.titleLarge, color = palette.onGradient, maxLines = 1)
                Spacer(Modifier.height(LucidSpace.xxs))
                Text(
                    "Tap to browse files",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onGradient.copy(alpha = 0.86f),
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.onGradient.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ArrowForward, contentDescription = "Open document picker", tint = palette.onGradient, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    kind: DocumentKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = true) { onClick() }
            .semantics { contentDescription = "Open a ${kind.title} file" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LucidCard(modifier = Modifier.size(58.dp), shape = MaterialTheme.shapes.medium) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DocumentThumb(kind, size = 44.dp)
            }
        }
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            kind.shortTitle,
            style = MaterialTheme.typography.labelMedium,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentScreen(
    docs: List<DocEntry>,
    repo: LibraryStore,
    onOpenDoc: (DocEntry) -> Unit,
    onPickDocument: (DocumentKind?) -> Unit,
    onShare: (DocEntry) -> Unit,
    onMessage: (String) -> Unit,
) {
    val palette = LucidTheme.palette
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(SortMode.RECENT.name) }
    val sort = runCatching { SortMode.valueOf(sortName) }.getOrDefault(SortMode.RECENT)
    var menuDoc by remember { mutableStateOf<DocEntry?>(null) }
    var renameDoc by remember { mutableStateOf<DocEntry?>(null) }
    var deleteDoc by remember { mutableStateOf<DocEntry?>(null) }

    val visible = remember(docs, query, sort) {
        docs.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .let { list ->
                when (sort) {
                    SortMode.RECENT -> list.sortedWith(compareByDescending<DocEntry> { it.lastOpened }.thenByDescending { it.addedAt })
                    SortMode.NAME -> list.sortedBy { it.name.lowercase() }
                    SortMode.SIZE -> list.sortedByDescending { it.size }
                }
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LucidSpace.page, end = LucidSpace.page, top = LucidSpace.md, bottom = LucidSpace.huge),
        verticalArrangement = Arrangement.spacedBy(LucidSpace.md),
    ) {
        item(key = "header") {
            PageHeader("Recent", "${docs.size} ${if (docs.size == 1) "document" else "documents"} in your library")
        }
        item(key = "search") {
            LucidSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search documents",
                trailing = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textSecondary)
                        }
                    }
                },
            )
        }
        item(key = "sort") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                SortMode.entries.forEach { mode ->
                    LucidChoiceChip(
                        label = mode.label,
                        selected = sort == mode,
                        onClick = { sortName = mode.name },
                    )
                }
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty") {
                if (query.isBlank()) {
                    IllustratedEmptyState(
                        imageRes = R.drawable.ic_empty_docs,
                        title = "No documents yet",
                        message = "Open a document and it will be kept here for quick access, even offline.",
                        actionLabel = "Open a document",
                        onAction = { onPickDocument(null) },
                    )
                } else {
                    IllustratedEmptyState(
                        imageRes = R.drawable.ic_empty_search,
                        title = "No matches",
                        message = "Try a shorter name or clear the search.",
                        actionLabel = "Clear search",
                        onAction = { query = "" },
                    )
                }
            }
        } else {
            items(visible, key = { it.id }) { doc ->
                DocumentCard(
                    doc = doc,
                    onClick = { onOpenDoc(doc) },
                    onFavourite = { repo.toggleFavourite(doc.id) },
                    onMore = { menuDoc = doc },
                )
            }
        }
    }

    menuDoc?.let { doc ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { menuDoc = null },
            sheetState = sheetState,
            containerColor = palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DocumentThumb(doc.kind, size = LucidSpace.badge)
                    Spacer(Modifier.width(LucidSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text(doc.name, style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${doc.kind.title} · ${formatBytes(doc.size)}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
                Spacer(Modifier.height(LucidSpace.md))
                SheetAction(Icons.Rounded.ArrowForward, "Open") { menuDoc = null; onOpenDoc(doc) }
                SheetAction(
                    Icons.Rounded.Favorite,
                    if (doc.favourite) "Remove from favourites" else "Add to favourites",
                ) { repo.toggleFavourite(doc.id); menuDoc = null }
                SheetAction(Icons.Rounded.Edit, "Rename") { menuDoc = null; renameDoc = doc }
                SheetAction(Icons.Rounded.Share, "Share") { menuDoc = null; onShare(doc) }
                SheetAction(Icons.Rounded.Delete, "Delete working copy", destructive = true) { menuDoc = null; deleteDoc = doc }
            }
        }
    }

    renameDoc?.let { doc ->
        TextPromptDialog(
            title = "Rename document",
            label = "Document name",
            initial = doc.name,
            confirmLabel = "Rename",
            supportingText = "The file format and extension stay the same.",
            onConfirm = { name ->
                repo.rename(doc.id, name)
                renameDoc = null
                onMessage("Renamed to ${repo.doc(doc.id)?.name ?: name}.")
            },
            onDismiss = { renameDoc = null },
        )
    }

    deleteDoc?.let { doc ->
        ConfirmDialog(
            title = "Delete working copy?",
            text = "\u201C${doc.name}\u201D will be removed from Lucid Docs. The original file you opened stays untouched.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                repo.deleteDoc(doc.id)
                deleteDoc = null
                onMessage("Removed from Lucid Docs.")
            },
            onDismiss = { deleteDoc = null },
        )
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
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
            Icon(
                icon,
                contentDescription = null,
                tint = if (destructive) palette.error else palette.text,
                modifier = Modifier.size(LucidSpace.icon),
            )
            Spacer(Modifier.width(LucidSpace.lg))
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = if (destructive) palette.error else palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilesScreen(
    repo: LibraryStore,
    onPickDocument: (DocumentKind?) -> Unit,
    onImportUri: (Uri, DocumentKind?) -> Unit,
) {
    val palette = LucidTheme.palette
    val context = LocalContext.current
    val settings by repo.settings.collectAsStateWithLifecycle()
    val treeUri = remember(settings.folderTreeUri) { settings.folderTreeUri?.let(Uri::parse) }
    var folderItems by remember { mutableStateOf<List<FolderDocument>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf("ALL") }
    val filter = runCatching { DocumentKind.valueOf(filterName) }.getOrNull()
    val visibleItems = remember(folderItems, query, filter) {
        folderItems.filter { item ->
            (filter == null || item.kind == filter) && (query.isBlank() || item.name.contains(query.trim(), ignoreCase = true))
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            repo.setFolderTree(uri.toString())
        }
    }

    LaunchedEffect(treeUri, refresh) {
        if (treeUri == null) {
            folderItems = emptyList()
            error = null
            loading = false
        } else {
            loading = true
            error = null
            runCatching { withContext(Dispatchers.IO) { repo.listFolder(treeUri) } }
                .onSuccess { folderItems = it }
                .onFailure {
                    folderItems = emptyList()
                    error = it.message ?: "The folder could not be read."
                }
            loading = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LucidSpace.page, end = LucidSpace.page, top = LucidSpace.md, bottom = LucidSpace.huge),
        verticalArrangement = Arrangement.spacedBy(LucidSpace.md),
    ) {
        item(key = "header") {
            PageHeader("Files", "Browse this device with Android's document picker. No storage permission is needed.")
        }
        item(key = "search") {
            LucidSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search this folder",
                trailing = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textSecondary)
                        }
                    }
                },
            )
        }
        item(key = "filters") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                LucidChoiceChip("All", filterName == "ALL", { filterName = "ALL" })
                QuickAccessKinds.forEach { kind ->
                    LucidChoiceChip(kind.shortTitle, filter == kind, { filterName = kind.name })
                }
            }
        }
        item(key = "actions") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm),
            ) {
                LucidChoiceChip("Open file…", false, { onPickDocument(null) })
                LucidChoiceChip(if (treeUri == null) "Choose folder…" else "Change folder…", false, { folderPicker.launch(null) })
            }
        }
        item(key = "section") {
            SectionHeader(
                title = if (treeUri == null) "Folder browser" else "Supported documents",
                actionLabel = if (treeUri != null) "Refresh" else null,
                onAction = if (treeUri != null) ({ refresh++ }) else null,
            )
        }
        when {
            treeUri == null -> item(key = "no-folder") {
                IllustratedEmptyState(
                    imageRes = R.drawable.ic_empty_folder,
                    title = "Choose a folder to browse",
                    message = "Lucid Docs only reads the folder you select. Only files directly inside it are listed, and originals are never changed.",
                    actionLabel = "Choose folder",
                    onAction = { folderPicker.launch(null) },
                )
            }
            loading -> item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(LucidSpace.huge), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.primary)
                }
            }
            error != null -> item(key = "error") {
                EmptyState(
                    icon = Icons.Rounded.Close,
                    title = "Could not read this folder",
                    message = error ?: "Choose the folder again to renew access.",
                    actionLabel = "Choose another folder",
                    onAction = { folderPicker.launch(null) },
                )
            }
            visibleItems.isEmpty() -> item(key = "empty-folder") {
                if (folderItems.isEmpty()) {
                    IllustratedEmptyState(
                        imageRes = R.drawable.ic_empty_folder,
                        title = "No supported documents here",
                        message = "PDF, EPUB, Word, PowerPoint and Excel files directly in this folder will appear here. Nested folders are not scanned.",
                        actionLabel = "Change folder",
                        onAction = { folderPicker.launch(null) },
                    )
                } else {
                    IllustratedEmptyState(
                        imageRes = R.drawable.ic_empty_search,
                        title = "Nothing matches",
                        message = "Try another filter or clear the search.",
                        actionLabel = "Clear filters",
                        onAction = {
                            query = ""
                            filterName = "ALL"
                        },
                    )
                }
            }
            else -> items(visibleItems, key = { it.uri.toString() }) { item ->
                LucidCard(
                    onClick = { onImportUri(item.uri, item.kind) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(LucidSpace.rowHeight),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = LucidSpace.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DocumentThumb(item.kind, size = LucidSpace.badge)
                        Spacer(Modifier.width(LucidSpace.md))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatBytes(item.size)} · ${formatRelative(item.lastModified)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textTertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsScreen(
    docs: List<DocEntry>,
    onCreateBlank: (DocumentKind) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LucidSpace.page, end = LucidSpace.page, top = LucidSpace.md, bottom = LucidSpace.huge),
        verticalArrangement = Arrangement.spacedBy(LucidSpace.md),
    ) {
        item(key = "header") {
            PageHeader("Tools", "Create a clean document, then edit it without leaving your device.")
        }
        item(key = "create-title") {
            SectionHeader("Create a blank document")
        }
        item(key = "create-1") {
            Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.md)) {
                LargeActionTile("Blank PDF", ".pdf · one A4 page", kindIcon(DocumentKind.PDF), kindColor(DocumentKind.PDF), { onCreateBlank(DocumentKind.PDF) }, Modifier.weight(1f))
                LargeActionTile("Blank Word", ".docx document", kindIcon(DocumentKind.WORD), kindColor(DocumentKind.WORD), { onCreateBlank(DocumentKind.WORD) }, Modifier.weight(1f))
            }
        }
        item(key = "create-2") {
            Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.md)) {
                LargeActionTile("Blank Excel", ".xlsx workbook", kindIcon(DocumentKind.EXCEL), kindColor(DocumentKind.EXCEL), { onCreateBlank(DocumentKind.EXCEL) }, Modifier.weight(1f))
                LargeActionTile("Blank Slides", ".pptx presentation", kindIcon(DocumentKind.POWERPOINT), kindColor(DocumentKind.POWERPOINT), { onCreateBlank(DocumentKind.POWERPOINT) }, Modifier.weight(1f))
            }
        }
        item(key = "library-title") {
            SectionHeader("In your library")
        }
        item(key = "library-card") {
            InfoCard(
                icon = Icons.Rounded.History,
                title = "${docs.size} saved ${if (docs.size == 1) "document" else "documents"}",
                body = "Everything here is an app-private working copy. Tap any recent document to continue where you left off.",
            )
        }
        item(key = "capabilities-title") {
            SectionHeader("What the editors do")
        }
        item(key = "capabilities") {
            InfoCard(
                icon = Icons.Rounded.Build,
                title = "Purpose-built tools, not a ported desktop suite",
                body = "PDF: read, search, fill forms, draw and highlight, add text or images, rotate, reorder, delete, insert and merge pages. EPUB: themes, type controls, bookmarks, search, metadata and find-and-replace editing. Word, PowerPoint and Excel: edit real DOC/DOCX, PPT/PPTX and XLS/XLSX files, including paragraph formatting, slides and shapes, cells, formulas, styles, sorting and filtering where the format supports them.",
            )
        }
        item(key = "limits-title") {
            SectionHeader("Honest compatibility notes")
        }
        item(key = "limits") {
            InfoCard(
                icon = Icons.Rounded.Lock,
                title = "Complex Office features stay untouched",
                body = "Charts, macros, SmartArt, animations, audio/video and embedded objects are preserved when you do not edit them, but they are not editable in Lucid Docs. Legacy PPT layout editing is limited to text and slide organisation. Reflow on phones can differ from a desktop print layout.",
            )
        }
    }
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val palette = LucidTheme.palette
    LucidCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(LucidSpace.lg)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(palette.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(LucidSpace.icon))
            }
            Spacer(Modifier.width(LucidSpace.md))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
                Spacer(Modifier.height(LucidSpace.xs))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    docs: List<DocEntry>,
    repo: LibraryStore,
    onMessage: (String) -> Unit,
) {
    val palette = LucidTheme.palette
    val settings by repo.settings.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LucidSpace.page, end = LucidSpace.page, top = LucidSpace.md, bottom = LucidSpace.huge),
        verticalArrangement = Arrangement.spacedBy(LucidSpace.md),
    ) {
        item(key = "header") {
            PageHeader("Settings", "A quiet app that works the same without a connection.")
        }
        item(key = "appearance-title") {
            SectionHeader("Appearance")
        }
        item(key = "appearance") {
            LucidCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(LucidSpace.lg)) {
                    Text("Theme", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Spacer(Modifier.height(LucidSpace.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(LucidSpace.sm)) {
                        ThemeMode.entries.forEach { mode ->
                            LucidChoiceChip(
                                label = mode.label,
                                selected = settings.theme == mode,
                                onClick = { repo.setTheme(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(LucidSpace.sm))
                    Text("Light and dark palettes are tuned separately for comfortable reading.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }
        item(key = "library-title") {
            SectionHeader("Library")
        }
        item(key = "library") {
            LucidCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(LucidSpace.lg)) {
                    Text(
                        "${docs.size} ${if (docs.size == 1) "working copy" else "working copies"} · ${docs.count { it.favourite }} favourites",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(LucidSpace.xs))
                    Text(
                        "Lucid Docs keeps a private copy of each opened file so it remains available offline. Clearing the library removes only those copies; originals stay in their folders.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    Spacer(Modifier.height(LucidSpace.sm))
                    TextButton(onClick = { confirmClear = true }, enabled = docs.isNotEmpty()) {
                        Text("Clear Lucid Docs library", color = if (docs.isNotEmpty()) palette.error else palette.textSecondary)
                    }
                }
            }
        }
        item(key = "privacy-title") {
            SectionHeader("Privacy & offline")
        }
        item(key = "privacy") {
            InfoCard(
                icon = Icons.Rounded.Lock,
                title = "No internet permission",
                body = "Rendering, parsing, editing and saving happen on this device. There are no accounts, analytics, ads, cloud conversions or network calls. Lucid Docs has no INTERNET permission at all.",
            )
        }
        item(key = "about-title") {
            SectionHeader("About")
        }
        item(key = "about") {
            InfoCard(
                icon = Icons.Rounded.Settings,
                title = "Lucid Docs ${BuildConfig.VERSION_NAME}",
                body = "Built offline with Kotlin and Jetpack Compose. Office engines: Apache POI 5.2.5 Android port (Apache-2.0). PDF engine: PDFBox-Android 2.0.27.0 (Apache-2.0). EPUB reading and editing use Lucid Docs' own parser. AndroidX and Compose are Apache-2.0.",
            )
        }
    }
    if (confirmClear) {
        ConfirmDialog(
            title = "Clear library?",
            text = "Every working copy and favourite inside Lucid Docs will be removed. Original files in your folders are not touched.",
            confirmLabel = "Clear library",
            destructive = true,
            onConfirm = {
                repo.clearLibrary()
                confirmClear = false
                onMessage("Lucid Docs library cleared.")
            },
            onDismiss = { confirmClear = false },
        )
    }
}
