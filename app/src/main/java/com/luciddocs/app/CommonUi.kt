package com.luciddocs.app

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun kindColor(kind: DocumentKind): Color = when (kind) {
    DocumentKind.PDF -> LucidTheme.palette.pdf
    DocumentKind.EPUB -> LucidTheme.palette.epub
    DocumentKind.WORD -> LucidTheme.palette.word
    DocumentKind.POWERPOINT -> LucidTheme.palette.slides
    DocumentKind.EXCEL -> LucidTheme.palette.excel
}

fun kindIcon(kind: DocumentKind): ImageVector = when (kind) {
    DocumentKind.PDF -> Icons.Rounded.PictureAsPdf
    DocumentKind.EPUB -> Icons.Rounded.MenuBook
    DocumentKind.WORD -> Icons.Rounded.Description
    DocumentKind.POWERPOINT -> Icons.Rounded.Slideshow
    DocumentKind.EXCEL -> Icons.Rounded.GridOn
}

fun kindBadgeRes(kind: DocumentKind): Int = when (kind) {
    DocumentKind.PDF -> R.drawable.ic_badge_pdf
    DocumentKind.EPUB -> R.drawable.ic_badge_epub
    DocumentKind.WORD -> R.drawable.ic_badge_word
    DocumentKind.POWERPOINT -> R.drawable.ic_badge_ppt
    DocumentKind.EXCEL -> R.drawable.ic_badge_excel
}

/** Original colour-coded document badge used everywhere a file type is shown. */
@Composable
fun DocumentThumb(
    kind: DocumentKind,
    modifier: Modifier = Modifier,
    size: Dp = LucidSpace.badge,
) {
    Image(
        painter = painterResource(kindBadgeRes(kind)),
        contentDescription = "${kind.title} document",
        modifier = modifier.size(size),
    )
}

/** Elevated surface used for every card: white tile, soft warm shadow, rounded corners. */
@Composable
fun LucidCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = LucidTheme.palette.card,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    content: @Composable () -> Unit,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            tonalElevation = 0.dp,
            shadowElevation = 1.dp,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            tonalElevation = 0.dp,
            shadowElevation = 1.dp,
            content = content,
        )
    }
}

@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = LucidTheme.palette.text,
            modifier = Modifier.semantics { heading() },
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(LucidSpace.xs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LucidTheme.palette.textSecondary,
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = LucidTheme.palette.text,
            modifier = Modifier.semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = LucidTheme.palette.primary)
            }
        }
    }
}

@Composable
fun DocumentCard(
    doc: DocEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFavourite: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    showFavourite: Boolean = true,
) {
    val palette = LucidTheme.palette
    LucidCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(LucidSpace.rowHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = LucidSpace.md, end = LucidSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DocumentThumb(doc.kind, size = LucidSpace.badge)
            Spacer(Modifier.width(LucidSpace.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = doc.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(LucidSpace.xxs))
                Text(
                    text = "${formatBytes(doc.size)} · ${formatRelative(doc.lastOpened)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showFavourite && onFavourite != null) {
                IconButton(onClick = onFavourite) {
                    Icon(
                        imageVector = if (doc.favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (doc.favourite) "Remove ${doc.name} from favourites" else "Add ${doc.name} to favourites",
                        tint = if (doc.favourite) palette.primary else palette.textTertiary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (onMore != null) {
                IconButton(onClick = onMore) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions for ${doc.name}",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LargeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = LucidTheme.palette.card,
) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        modifier = modifier.height(LucidSpace.tileHeight),
        shape = MaterialTheme.shapes.medium,
        color = container,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(LucidSpace.md),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    EmptyStateFrame(title = title, message = message, modifier = modifier, actionLabel = actionLabel, onAction = onAction) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(LucidTheme.palette.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = LucidTheme.palette.primary, modifier = Modifier.size(LucidSpace.iconLarge))
        }
    }
}

/** Illustrated empty state used by the library screens. */
@Composable
fun IllustratedEmptyState(
    imageRes: Int,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    EmptyStateFrame(title = title, message = message, modifier = modifier, actionLabel = actionLabel, onAction = onAction) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = null,
            modifier = Modifier.height(112.dp),
        )
    }
}

@Composable
private fun EmptyStateFrame(
    title: String,
    message: String,
    modifier: Modifier,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    illustration: @Composable () -> Unit,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LucidSpace.xxl, vertical = LucidSpace.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        illustration()
        Spacer(Modifier.height(LucidSpace.lg))
        Text(title, style = MaterialTheme.typography.titleLarge, color = palette.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(LucidSpace.xs))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { contentDescription = "$title. $message" },
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(LucidSpace.lg))
            Button(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = LucidTheme.palette.textSecondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) LucidTheme.palette.error else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = MaterialTheme.shapes.large,
        containerColor = LucidTheme.palette.card,
    )
}

@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    supportingText: String? = null,
    singleLine: Boolean = true,
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(label) },
                    singleLine = singleLine,
                    minLines = if (singleLine) 1 else 4,
                    maxLines = if (singleLine) 1 else 10,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (supportingText != null) {
                    Spacer(Modifier.height(LucidSpace.sm))
                    Text(supportingText, style = MaterialTheme.typography.bodySmall, color = LucidTheme.palette.textSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.trim()) },
                enabled = value.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = MaterialTheme.shapes.large,
        containerColor = LucidTheme.palette.card,
    )
}

@Composable
fun LucidChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp),
        shape = CircleShape,
        color = if (selected) palette.primary else palette.cardMuted,
        contentColor = if (selected) palette.onPrimary else palette.textSecondary,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = LucidSpace.lg),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun LucidSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val palette = LucidTheme.palette
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = palette.textTertiary) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textTertiary, modifier = Modifier.size(20.dp)) },
        trailingIcon = trailing,
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.card,
            unfocusedContainerColor = palette.card,
            focusedBorderColor = palette.primary,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = palette.primary,
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun EditorTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = LucidTheme.palette
    Surface(color = palette.chrome) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = LucidSpace.topBar)
                    .padding(horizontal = LucidSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.text)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = LucidSpace.xs),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                actions()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider),
            )
        }
    }
}

@Composable
fun EditorScaffold(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    dirty: Boolean,
    snackbarHostState: SnackbarHostState? = null,
    topActions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    containerColor: Color = LucidTheme.palette.background,
    content: @Composable (PaddingValues) -> Unit,
) {
    var askDiscard by remember { mutableStateOf(false) }
    BackHandler(enabled = dirty) { askDiscard = true }
    Scaffold(
        topBar = {
            EditorTopBar(
                title = title,
                subtitle = subtitle,
                onBack = { if (dirty) askDiscard = true else onBack() },
                actions = topActions,
            )
        },
        bottomBar = bottomBar,
        snackbarHost = {
            if (snackbarHostState != null) SnackbarHost(snackbarHostState)
        },
        containerColor = containerColor,
        content = content,
    )
    if (askDiscard) {
        ConfirmDialog(
            title = "Discard changes?",
            text = "Your edits have not been saved to the Lucid Docs copy.",
            confirmLabel = "Discard",
            destructive = true,
            onConfirm = {
                askDiscard = false
                onBack()
            },
            onDismiss = { askDiscard = false },
        )
    }
}

@Composable
fun BottomActionBar(content: @Composable RowScope.() -> Unit) {
    val palette = LucidTheme.palette
    Surface(color = palette.chrome, tonalElevation = 0.dp) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = LucidSpace.sm, vertical = LucidSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LucidSpace.xs),
                content = content,
            )
        }
    }
}

@Composable
fun BottomActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val palette = LucidTheme.palette
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) palette.primarySoft else Color.Transparent,
        contentColor = if (selected) palette.onPrimarySoft else palette.textSecondary,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = LucidSpace.sm, vertical = LucidSpace.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.textSecondary,
                modifier = Modifier.size(LucidSpace.icon),
            )
            Spacer(Modifier.height(LucidSpace.xxs))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) palette.onPrimarySoft else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Shared, safe save/share workflow. Saving writes only to the app-private working copy; Save a
 * copy uses the system document picker and never overwrites the user's original.
 */
class DocumentIo internal constructor(
    val saveLocal: (onResult: (Boolean) -> Unit) -> Unit,
    val saveCopy: (suggestedName: String) -> Unit,
    val share: (name: String) -> Unit,
)

@Composable
fun rememberDocumentIo(
    doc: DocEntry,
    repo: LibraryStore,
    scope: CoroutineScope = rememberCoroutineScope(),
    onMessage: (String) -> Unit,
    bytes: suspend () -> ByteArray,
): DocumentIo {
    val context = LocalContext.current
    val latestBytes = rememberUpdatedState(bytes)
    val latestMessage = rememberUpdatedState(onMessage)
    val pendingName = remember(doc.id) { mutableStateOf(doc.name) }
    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(doc.mime),
    ) { uri ->
        if (uri != null) {
            val name = pendingName.value
            scope.launch {
                val result = runCatching {
                    val data = latestBytes.value()
                    withContext(Dispatchers.IO) {
                        repo.writeToUri(uri, data)
                        repo.registerBytes(name, doc.kind, data, open = false)
                    }
                }
                latestMessage.value(
                    result.fold(
                        onSuccess = { "Saved copy \u201C$name\u201D." },
                        onFailure = { "Could not save: ${it.message ?: "unknown error"}" },
                    ),
                )
            }
        }
    }
    return remember(doc.id, doc.mime, repo, scope) {
        DocumentIo(
            saveLocal = { onResult ->
                scope.launch {
                    val result = runCatching {
                        val data = latestBytes.value()
                        withContext(Dispatchers.IO) { repo.updateLocalCopy(doc.id, data) }
                    }
                    latestMessage.value(
                        result.fold(
                            onSuccess = { "Changes saved to your Lucid Docs copy." },
                            onFailure = { "Could not save: ${it.message ?: "unknown error"}" },
                        ),
                    )
                    onResult(result.isSuccess)
                }
            },
            saveCopy = { name ->
                pendingName.value = name
                saveAsLauncher.launch(name)
            },
            share = { name ->
                scope.launch {
                    val result = runCatching {
                        val data = latestBytes.value()
                        val intent = withContext(Dispatchers.IO) { repo.shareIntent(name, doc.mime, data) }
                        context.startActivity(intent)
                    }
                    result.onFailure { latestMessage.value("Could not share: ${it.message ?: "unknown error"}") }
                }
            },
        )
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 KB"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${String.format(Locale.US, "%.1f", kb).removeSuffix(".0")} KB"
    val mb = kb / 1024.0
    return "${String.format(Locale.US, "%.1f", mb).removeSuffix(".0")} MB"
}

fun formatRelative(timestamp: Long): String {
    if (timestamp <= 0L) return "Not opened"
    val now = System.currentTimeMillis()
    if (now - timestamp < TimeUnit.MINUTES.toMillis(1)) return "Just now"
    return DateUtils.getRelativeTimeSpanString(
        timestamp,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
}


fun pdfFileName(name: String): String {
    val base = name.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: name
    return "$base.pdf"
}

/**
 * Shared "Export as PDF" flow: lays the document out as an approximate PDF off the main thread,
 * then offers Save a copy or Share. The text stays searchable; complex layouts are approximated.
 */
@Composable
fun PdfExportDialog(
    visible: Boolean,
    suggestedName: String,
    repo: LibraryStore,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    build: suspend () -> ByteArray,
) {
    if (!visible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestBuild = rememberUpdatedState(build)
    var pdf by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var building by remember { mutableStateOf(true) }
    val targetName = remember(suggestedName) { pdfFileName(suggestedName) }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val data = pdf
        if (uri != null && data != null) {
            scope.launch {
                val result = runCatching { withContext(Dispatchers.IO) { repo.writeToUri(uri, data) } }
                onMessage(
                    result.fold(
                        onSuccess = { "Saved \u201C$targetName\u201D." },
                        onFailure = { "Could not save the PDF: ${it.message ?: "unknown error"}" },
                    ),
                )
            }
        }
    }
    LaunchedEffect(visible) {
        building = true
        val result = runCatching { withContext(Dispatchers.IO) { latestBuild.value() } }
        result.onSuccess { pdf = it }.onFailure { error = it.message ?: "The PDF could not be created." }
        building = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export as PDF", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                when {
                    building -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = LucidTheme.palette.primary,
                        )
                        Spacer(Modifier.width(LucidSpace.sm))
                        Text(
                            "Laying out the PDF on this device…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LucidTheme.palette.textSecondary,
                        )
                    }
                    error != null -> Text(
                        error ?: "The PDF could not be created.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LucidTheme.palette.textSecondary,
                    )
                    else -> Text(
                        "PDF ready (${formatBytes((pdf?.size ?: 0).toLong())}). Text is searchable, but complex layouts, images, charts and exact page breaks are approximated.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LucidTheme.palette.textSecondary,
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = { saveLauncher.launch(targetName) },
                    enabled = pdf != null,
                ) { Text("Save a copy…") }
                TextButton(
                    onClick = {
                        val data = pdf ?: return@TextButton
                        scope.launch {
                            val result = runCatching {
                                val intent = withContext(Dispatchers.IO) { repo.shareIntent(targetName, "application/pdf", data) }
                                context.startActivity(intent)
                            }
                            result.onFailure { onMessage("Could not share the PDF: ${it.message ?: "unknown error"}") }
                        }
                        onDismiss()
                    },
                    enabled = pdf != null,
                ) { Text("Share") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        containerColor = LucidTheme.palette.card,
        shape = MaterialTheme.shapes.large,
    )
}
