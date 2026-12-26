package com.luciddocs.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class MainTab(
    val label: String,
    val icon: ImageVector,
    val iconOutlined: ImageVector,
)

private val MainTabs = listOf(
    MainTab("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    MainTab("Recent", Icons.Rounded.History, Icons.Outlined.History),
    MainTab("Files", Icons.Rounded.FolderOpen, Icons.Outlined.FolderOpen),
    MainTab("Tools", Icons.Rounded.Build, Icons.Outlined.Build),
    MainTab("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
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
    var exportDoc by remember { mutableStateOf<DocEntry?>(null) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val palette = LucidTheme.palette
        LucidBackdrop()
        val expanded = maxWidth >= 840.dp
        if (expanded) {
            Row(Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    color = palette.chrome.copy(alpha = 0.88f),
                ) {
                    NavigationRail(containerColor = Color.Transparent) {
                        MainTabs.forEachIndexed { index, tab ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Icon(if (selectedTab == index) tab.icon else tab.iconOutlined, contentDescription = null) },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.onPrimary,
                                    selectedTextColor = palette.primary,
                                    indicatorColor = palette.primary,
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary,
                                ),
                            )
                        }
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
                        onOpenSettings = { selectedTab = 4 },
                        onMessage = message,
                        onShare = shareDoc,
                        onExportPdf = { exportDoc = it },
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
                    FloatingGlassNavBar(selected = selectedTab, onSelect = { selectedTab = it })
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = Color.Transparent,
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
                        onOpenSettings = { selectedTab = 4 },
                        onMessage = message,
                        onShare = shareDoc,
                        onExportPdf = { exportDoc = it },
                    )
                }
            }
        }
    }

    exportDoc?.let { doc ->
        PdfExportDialog(
            visible = true,
            suggestedName = doc.name,
            repo = repo,
            onDismiss = { exportDoc = null },
            onMessage = message,
            build = {
                val appContext = context.applicationContext
                LucidApp.ensurePdfBoxInitialized(appContext)
                val font = LucidApp.lucidFontBytes(appContext)
                val bytes = withContext(Dispatchers.IO) { repo.fileFor(doc).readBytes() }
                DocumentPdfExporter.export(doc.kind, bytes, font)
            },
        )
    }
}

@Composable
private fun FloatingGlassNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = LucidTheme.palette
    val haptics = LocalHapticFeedback.current
    val capsule = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(capsule)
                .background(Brush.verticalGradient(listOf(palette.navFillTop, palette.navFillBottom)))
                .background(
                    Brush.verticalGradient(
                        0f to palette.glassSheen,
                        0.45f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                    capsule,
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(palette.navBorderStart, palette.glassBorderMid, palette.navBorderEnd),
                    ),
                    capsule,
                )
                .padding(horizontal = 4.dp, vertical = 5.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainTabs.forEachIndexed { index, tab ->
                    val isSelected = selected == index
                    val pill = RoundedCornerShape(21.dp)
                    val itemModifier = Modifier
                        .weight(1f)
                        .clip(pill)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                lerp(palette.primary, Color.White, 0.08f),
                                                palette.primary,
                                            ),
                                        ),
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), pill)
                            } else {
                                Modifier
                            },
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelect(index)
                            },
                        )
                        .padding(vertical = 7.dp)
                    Column(
                        modifier = itemModifier,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.icon else tab.iconOutlined,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else palette.textSecondary,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) Color.White else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
    onShare: (DocEntry) -> Unit,
    onExportPdf: (DocEntry) -> Unit,
) {
    when (tab) {
        0 -> HomeScreen(
            docs = docs,
            repo = repo,
            darkTheme = darkTheme,
            onToggleTheme = onToggleTheme,
            onOpenDoc = onOpenDoc,
            onPickDocument = onPickDocument,
            onGoRecent = onGoRecent,
            onGoFiles = onGoFiles,
            onOpenSettings = onOpenSettings,
            onToggleFavourite = { doc -> repo.toggleFavourite(doc.id) },
            onShare = onShare,
            onExportPdf = onExportPdf,
            onMessage = onMessage,
        )
        1 -> RecentScreen(
            docs = docs,
            repo = repo,
            onOpenDoc = onOpenDoc,
            onPickDocument = onPickDocument,
            onShare = onShare,
            onExportPdf = onExportPdf,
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
    repo: LibraryStore,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenDoc: (DocEntry) -> Unit,
    onPickDocument: (DocumentKind?) -> Unit,
    onGoRecent: () -> Unit,
    onGoFiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavourite: (DocEntry) -> Unit,
    onShare: (DocEntry) -> Unit,
    onExportPdf: (DocEntry) -> Unit,
    onMessage: (String) -> Unit,
) {
    val palette = LucidTheme.palette
    var query by rememberSaveable { mutableStateOf("") }
    var menuDoc by remember { mutableStateOf<DocEntry?>(null) }
    val recents = remember(docs) {
        docs.filter { it.lastOpened > 0L }.sortedByDescending { it.lastOpened }
    }
    val favourites = remember(docs) { docs.filter { it.favourite }.sortedByDescending { it.lastOpened } }
    val searchResults = remember(docs, query) {
        if (query.isBlank()) {
            emptyList()
        } else {
            docs.filter { it.name.contains(query.trim(), ignoreCase = true) }
                .sortedByDescending { it.lastOpened }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = LucidSpace.page,
                end = LucidSpace.page,
                top = LucidSpace.md,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(LucidSpace.lg),
        ) {
            item(key = "topbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Lucid Docs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.text,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
                            tint = palette.text,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open settings",
                            tint = palette.text,
                        )
                    }
                }
            }
            item(key = "search") {
                LucidSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search your documents...",
                    trailing = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary,
                                )
                            }
                        }
                    },
                )
            }
            item(key = "hero") {
                MountainLakeHero(onClick = { onPickDocument(null) })
            }
            if (query.isNotBlank()) {
                item(key = "search-title") {
                    SectionHeader(
                        title = "Search Results",
                        actionLabel = if (searchResults.isNotEmpty()) "Clear" else null,
                        onAction = if (searchResults.isNotEmpty()) ({ query = "" }) else null,
                    )
                }
                if (searchResults.isEmpty()) {
                    item(key = "search-empty") {
                        LucidCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(LucidSpace.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("No matches", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Spacer(Modifier.height(LucidSpace.xs))
                                Text(
                                    "Try another name or clear the search.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    items(searchResults, key = { it.id }) { doc ->
                        DocumentCard(
                            doc = doc,
                            onClick = { onOpenDoc(doc) },
                            onFavourite = { onToggleFavourite(doc) },
                            onMore = { menuDoc = doc },
                        )
                    }
                }
            } else {
                item(key = "recent-title") {
                    SectionHeader(
                        title = "Recent Files",
                        actionLabel = if (recents.isNotEmpty()) "See All \u203A" else null,
                        onAction = if (recents.isNotEmpty()) onGoRecent else null,
                    )
                }
                if (recents.isEmpty()) {
                    item(key = "recent-empty") {
                        LucidCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(LucidSpace.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(palette.primarySoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Spacer(Modifier.height(LucidSpace.md))
                                Text(
                                    "No documents yet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.text,
                                )
                                Spacer(Modifier.height(LucidSpace.xs))
                                Text(
                                    "Open a PDF, EPUB, Word, PowerPoint or Excel file to begin. Files stay on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(LucidSpace.lg))
                                Button(onClick = { onPickDocument(null) }, shape = CircleShape) {
                                    Text("Open a document")
                                }
                            }
                        }
                    }
                } else {
                    items(recents.take(5), key = { it.id }) { doc ->
                        DocumentCard(
                            doc = doc,
                            onClick = { onOpenDoc(doc) },
                            onFavourite = { onToggleFavourite(doc) },
                            onMore = { menuDoc = doc },
                        )
                    }
                }
                item(key = "quick-title") {
                    SectionHeader("Quick Access")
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
                        SectionHeader("Favourites", actionLabel = "See All \u203A", onAction = onGoRecent)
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
                item(key = "browse") {
                    LucidCard(
                        onClick = onGoFiles,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = LucidSpace.rowHeight)
                                .padding(horizontal = LucidSpace.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.primarySoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(LucidSpace.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Browse files",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "Folders on this device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.textTertiary,
                            )
                        }
                    }
                }
            }
        }
        LucidFab(
            onClick = { onPickDocument(null) },
            contentDescription = "Open a document",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = LucidSpace.page, bottom = LucidSpace.lg),
        )
    }

    menuDoc?.let { doc ->
        DocumentMenuHost(
            doc = doc,
            repo = repo,
            onDismiss = { menuDoc = null },
            onOpen = {
                menuDoc = null
                onOpenDoc(doc)
            },
            onShare = {
                menuDoc = null
                onShare(doc)
            },
            onExportPdf = if (doc.kind != DocumentKind.PDF) {
                {
                    menuDoc = null
                    onExportPdf(doc)
                }
            } else {
                null
            },
            onMessage = onMessage,
        )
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
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Open a ${kind.title} file" }
            .padding(vertical = LucidSpace.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(kindColor(kind).copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            DocumentThumb(kind, size = 38.dp)
        }
        Spacer(Modifier.height(6.dp))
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
private fun DocumentMenuHost(
    doc: DocEntry,
    repo: LibraryStore,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onExportPdf: (() -> Unit)?,
    onMessage: (String) -> Unit,
) {
    val palette = LucidTheme.palette
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    if (!rename && !delete) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LucidSpace.page)
                    .padding(bottom = LucidSpace.xxl),
            ) {
                SheetDocumentHeader(doc)
                Spacer(Modifier.height(LucidSpace.xs))
                SheetSectionLabel("Actions")
                SheetActionRow(Icons.Rounded.ArrowForward, "Open", onOpen)
                SheetActionRow(
                    Icons.Rounded.Favorite,
                    if (doc.favourite) "Remove from favourites" else "Add to favourites",
                    onClick = {
                        repo.toggleFavourite(doc.id)
                        onDismiss()
                    },
                )
                if (onExportPdf != null) {
                    SheetActionRow(
                        icon = Icons.Rounded.PictureAsPdf,
                        label = "Export as PDF",
                        onClick = onExportPdf,
                        supporting = "Create a searchable PDF copy to save or share",
                    )
                }
                SheetActionRow(Icons.Rounded.Share, "Share", onShare)
                SheetActionRow(Icons.Rounded.Edit, "Rename", onClick = { rename = true })
                SheetActionRow(
                    icon = Icons.Rounded.Delete,
                    label = "Delete working copy",
                    onClick = { delete = true },
                    destructive = true,
                    supporting = "The original file in its folder stays untouched",
                )
                Spacer(Modifier.height(LucidSpace.md))
                SheetCancelButton(onClick = onDismiss)
            }
        }
    }
    if (rename) {
        TextPromptDialog(
            title = "Rename document",
            label = "Document name",
            initial = doc.name,
            confirmLabel = "Rename",
            supportingText = "The file format and extension stay the same.",
            onConfirm = { name ->
                repo.rename(doc.id, name)
                rename = false
                onMessage("Renamed to ${repo.doc(doc.id)?.name ?: name}.")
                onDismiss()
            },
            onDismiss = {
                rename = false
                onDismiss()
            },
        )
    }
    if (delete) {
        ConfirmDialog(
            title = "Delete working copy?",
            text = "\u201C${doc.name}\u201D will be removed from Lucid Docs. The original file you opened stays untouched.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                repo.deleteDoc(doc.id)
                delete = false
                onMessage("Removed from Lucid Docs.")
                onDismiss()
            },
            onDismiss = {
                delete = false
                onDismiss()
            },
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
    onExportPdf: (DocEntry) -> Unit,
    onMessage: (String) -> Unit,
) {
    val palette = LucidTheme.palette
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(SortMode.RECENT.name) }
    val sort = runCatching { SortMode.valueOf(sortName) }.getOrDefault(SortMode.RECENT)
    var menuDoc by remember { mutableStateOf<DocEntry?>(null) }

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
        contentPadding = PaddingValues(
            start = LucidSpace.page,
            end = LucidSpace.page,
            top = LucidSpace.md,
            bottom = LucidSpace.huge,
        ),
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
        DocumentMenuHost(
            doc = doc,
            repo = repo,
            onDismiss = { menuDoc = null },
            onOpen = {
                menuDoc = null
                onOpenDoc(doc)
            },
            onShare = {
                menuDoc = null
                onShare(doc)
            },
            onExportPdf = if (doc.kind != DocumentKind.PDF) {
                {
                    menuDoc = null
                    onExportPdf(doc)
                }
            } else {
                null
            },
            onMessage = onMessage,
        )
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
        contentPadding = PaddingValues(
            start = LucidSpace.page,
            end = LucidSpace.page,
            top = LucidSpace.md,
            bottom = LucidSpace.huge,
        ),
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
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(LucidSpace.rowHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(kindColor(item.kind)),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = LucidSpace.md, end = LucidSpace.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DocumentThumb(item.kind, size = LucidSpace.badge)
                            Spacer(Modifier.width(LucidSpace.md))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatDocumentDate(item.lastModified)} \u2022 ${formatBytes(item.size)}",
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
}

@Composable
private fun ToolsScreen(
    docs: List<DocEntry>,
    onCreateBlank: (DocumentKind) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LucidSpace.page,
            end = LucidSpace.page,
            top = LucidSpace.md,
            bottom = LucidSpace.huge,
        ),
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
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
        contentPadding = PaddingValues(
            start = LucidSpace.page,
            end = LucidSpace.page,
            top = LucidSpace.md,
            bottom = LucidSpace.huge,
        ),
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
