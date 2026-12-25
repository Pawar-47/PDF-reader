package com.luciddocs.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns app-private working copies, recent/favourite metadata and all small preferences.
 * User-selected originals are never modified: edits are saved to the private copy or to a new
 * document chosen through the Storage Access Framework.
 */
class LibraryStore(private val app: Application) {

    private val prefs = app.getSharedPreferences("lucid_store", Context.MODE_PRIVATE)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    val libraryDir: File = File(app.filesDir, "library")
    private val sharedDir: File = File(app.cacheDir, "shared")

    private val _docs = MutableStateFlow<List<DocEntry>>(emptyList())
    val docs: StateFlow<List<DocEntry>> = _docs.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _readerSettings = MutableStateFlow(loadReaderSettings())
    val readerSettings: StateFlow<ReaderSettings> = _readerSettings.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<ReaderBookmark>>(emptyList())
    val bookmarks: StateFlow<List<ReaderBookmark>> = _bookmarks.asStateFlow()

    private val initialLoaded = AtomicBoolean(false)
    private var progressPersistJob: Job? = null

    init {
        ioScope.launch {
            libraryDir.mkdirs()
            sharedDir.mkdirs()
            cleanStaleSharedCache()
            val loadedDocs = loadDocs()
            var merged = false
            _docs.update { current ->
                if (current.isEmpty()) loadedDocs
                else {
                    merged = true
                    (current + loadedDocs).distinctBy { it.id }
                }
            }
            val loadedBookmarks = loadBookmarks()
            _bookmarks.update { current ->
                if (current.isEmpty()) loadedBookmarks
                else (current + loadedBookmarks).distinctBy { Triple(it.docId, it.chapter, it.paragraph) }
            }
            initialLoaded.set(true)
            if (merged) {
                writeDocsSnapshot()
            }
        }
    }

    fun doc(id: String): DocEntry? = _docs.value.firstOrNull { it.id == id }

    fun fileFor(doc: DocEntry): File = File(libraryDir, doc.localName)

    /** Copies a user-picked document into private storage and records it as recent. */
    fun importUri(uri: Uri, preferredKind: DocumentKind? = null): DocEntry {
        val resolver = app.contentResolver
        val displayName = queryName(uri) ?: "Untitled"
        val mime = resolver.getType(uri) ?: preferredKind?.defaultMime(displayName) ?: "application/octet-stream"
        val kind = DocumentKind.from(displayName, mime) ?: preferredKind ?: throw IllegalArgumentException("Unsupported file type. Choose a PDF, EPUB, Word, PowerPoint or Excel document.")
        val id = UUID.randomUUID().toString()
        val extension = extensionFor(displayName, kind)
        val localName = "$id.$extension"
        val dest = File(libraryDir, localName)
        libraryDir.mkdirs()
        val input = resolver.openInputStream(uri)
            ?: throw IllegalStateException("The selected file could not be opened.")
        input.use { source ->
            dest.outputStream().buffered(COPY_BUFFER_BYTES).use { target ->
                source.copyTo(target, bufferSize = COPY_BUFFER_BYTES)
            }
        }
        val now = System.currentTimeMillis()
        val entry = DocEntry(
            id = id,
            name = fileName(displayName, extension),
            kind = kind,
            mime = kind.defaultMime(displayName),
            size = dest.length(),
            localName = localName,
            addedAt = now,
            lastOpened = now,
        )
        _docs.update { listOf(entry) + it }
        persistDocs()
        return entry
    }

    /** Registers app-generated or exported bytes as a new private document. */
    fun registerBytes(
        name: String,
        kind: DocumentKind,
        bytes: ByteArray,
        open: Boolean = true,
    ): DocEntry {
        val display = ensureExtension(name.trim().ifBlank { "Untitled" }, kind)
        val id = UUID.randomUUID().toString()
        val extension = extensionFor(display, kind)
        val localName = "$id.$extension"
        val dest = File(libraryDir, localName)
        writeAtomically(dest, bytes)
        val now = System.currentTimeMillis()
        val entry = DocEntry(
            id = id,
            name = display,
            kind = kind,
            mime = kind.defaultMime(display),
            size = dest.length(),
            localName = localName,
            addedAt = now,
            lastOpened = if (open) now else 0L,
        )
        _docs.update { listOf(entry) + it }
        persistDocs()
        return entry
    }

    fun updateLocalCopy(id: String, bytes: ByteArray) {
        val entry = doc(id) ?: return
        writeAtomically(fileFor(entry), bytes)
        _docs.update { list ->
            list.map { if (it.id == id) it.copy(size = bytes.size.toLong()) else it }
        }
        persistDocs()
    }

    fun touch(id: String) {
        _docs.update { list ->
            list.map { if (it.id == id) it.copy(lastOpened = System.currentTimeMillis()) else it }
        }
        persistDocs()
    }

    fun updateProgress(id: String, position: Int, progress: Float) {
        val current = doc(id) ?: return
        val clamped = progress.coerceIn(0f, 1f)
        if (current.position == position && kotlin.math.abs(current.progress - clamped) < 0.005f) return
        _docs.update { list ->
            list.map { if (it.id == id) it.copy(position = position, progress = clamped) else it }
        }
        persistDocsDebounced()
    }

    fun toggleFavourite(id: String) {
        _docs.update { list -> list.map { if (it.id == id) it.copy(favourite = !it.favourite) else it } }
        persistDocs()
    }

    fun rename(id: String, rawName: String) {
        val entry = doc(id) ?: return
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return
        val updated = ensureExtension(trimmed, entry.kind)
        _docs.update { list -> list.map { if (it.id == id) it.copy(name = updated) else it } }
        persistDocs()
    }

    /** Removes the private working copy and metadata. The user's original file is untouched. */
    fun deleteDoc(id: String) {
        val entry = doc(id) ?: return
        val targetFile = fileFor(entry)
        _docs.update { list -> list.filterNot { it.id == id } }
        _bookmarks.update { list -> list.filterNot { it.docId == id } }
        persistDocs()
        persistBookmarks()
        ioScope.launch { runCatching { targetFile.delete() } }
    }

    fun clearLibrary() {
        val targetFiles = _docs.value.map { fileFor(it) }
        _docs.value = emptyList()
        _bookmarks.value = emptyList()
        persistDocs()
        persistBookmarks()
        ioScope.launch { targetFiles.forEach { runCatching { it.delete() } } }
    }

    fun flushProgress() {
        if (progressPersistJob?.isActive == true) {
            persistDocs()
        }
    }

    fun writeToUri(uri: Uri, bytes: ByteArray) {
        val out = runCatching { app.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: app.contentResolver.openOutputStream(uri, "w")
            ?: throw IllegalStateException("The destination could not be opened for writing.")
        out.buffered(COPY_BUFFER_BYTES).use { it.write(bytes) }
    }

    fun sharedFile(name: String, bytes: ByteArray): Uri {
        sharedDir.mkdirs()
        val safeName = sanitizeFileName(name)
        val file = File(sharedDir, safeName)
        file.outputStream().use { it.write(bytes) }
        return FileProvider.getUriForFile(app, "${BuildConfig.APPLICATION_ID}.files", file)
    }

    fun sharedFile(name: String, sourceFile: File): Uri {
        sharedDir.mkdirs()
        val safeName = sanitizeFileName(name)
        val dest = File(sharedDir, safeName)
        sourceFile.inputStream().buffered(COPY_BUFFER_BYTES).use { input ->
            dest.outputStream().buffered(COPY_BUFFER_BYTES).use { output ->
                input.copyTo(output, bufferSize = COPY_BUFFER_BYTES)
            }
        }
        return FileProvider.getUriForFile(app, "${BuildConfig.APPLICATION_ID}.files", dest)
    }

    fun shareIntent(name: String, mime: String, bytes: ByteArray): Intent {
        val uri = sharedFile(name, bytes)
        return buildShareChooser(name, mime, uri)
    }

    fun shareFileIntent(name: String, mime: String, sourceFile: File): Intent {
        val uri = sharedFile(name, sourceFile)
        return buildShareChooser(name, mime, uri)
    }

    private fun buildShareChooser(name: String, mime: String, uri: Uri): Intent {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Share $name")
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(UNSAFE_FILENAME_REGEX, "_").ifBlank { "Lucid-document" }

    private fun cleanStaleSharedCache() {
        val cutoff = System.currentTimeMillis() - SHARED_CACHE_TTL_MS
        sharedDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) file.delete()
        }
    }

    fun setTheme(mode: ThemeMode) {
        _settings.update { it.copy(theme = mode) }
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setFolderTree(uri: String?) {
        _settings.update { it.copy(folderTreeUri = uri) }
        prefs.edit().putString(KEY_TREE, uri).apply()
    }

    fun setPdfContinuousScroll(enabled: Boolean) {
        _settings.update { it.copy(pdfContinuousScroll = enabled) }
        prefs.edit().putBoolean(KEY_PDF_CONTINUOUS, enabled).apply()
    }

    fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        _readerSettings.update(transform)
        val value = _readerSettings.value
        prefs.edit()
            .putFloat(KEY_READER_SIZE, value.fontSize)
            .putInt(KEY_READER_FONT, value.fontFamily)
            .putFloat(KEY_READER_LINE, value.lineHeight)
            .putInt(KEY_READER_THEME, value.theme)
            .apply()
    }

    fun addBookmark(docId: String, chapter: Int, paragraph: Int, label: String) {
        if (_bookmarks.value.any { it.docId == docId && it.chapter == chapter && it.paragraph == paragraph }) return
        val bookmark = ReaderBookmark(docId, chapter, paragraph, label.ifBlank { "Chapter ${chapter + 1}" }, System.currentTimeMillis())
        _bookmarks.update { listOf(bookmark) + it }
        persistBookmarks()
    }

    fun removeBookmark(bookmark: ReaderBookmark) {
        _bookmarks.update { list -> list.filterNot { it == bookmark } }
        persistBookmarks()
    }

    /** Lists supported documents directly inside the user-chosen SAF folder in a single cursor query. */
    fun listFolder(treeUri: Uri): List<FolderDocument> {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val results = ArrayList<FolderDocument>()
        app.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                if (idIdx < 0 || nameIdx < 0) continue
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx) else null
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val kind = DocumentKind.from(name, mime) ?: continue
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results.add(FolderDocument(name, docUri, size, lastMod, kind))
            }
        }
        results.sortBy { it.name.lowercase() }
        return results
    }

    fun readBytes(uri: Uri): ByteArray {
        val input: InputStream = app.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("The file could not be opened.")
        return input.use { it.readBytes() }
    }

    private fun queryName(uri: Uri): String? {
        var name: String? = null
        runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) name = cursor.getString(index)
                }
            }
        }
        return name ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun extensionFor(name: String, kind: DocumentKind): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext in kind.extensions) ext else kind.defaultExtension
    }

    private fun ensureExtension(name: String, kind: DocumentKind): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext in kind.extensions) name else "$name.${kind.defaultExtension}"
    }

    private fun fileName(name: String, extension: String): String {
        val clean = name.trim().ifBlank { "Untitled.$extension" }
        return if (clean.substringAfterLast('.', "").lowercase() == extension) clean else "$clean.$extension"
    }

    private fun writeAtomically(dest: File, bytes: ByteArray) {
        val temp = File(dest.parentFile, "${dest.name}.tmp")
        temp.outputStream().use { it.write(bytes) }
        if (dest.exists()) dest.delete()
        if (!temp.renameTo(dest)) {
            dest.outputStream().use { it.write(bytes) }
            temp.delete()
        }
    }

    private fun loadDocs(): List<DocEntry> {
        val raw = prefs.getString(KEY_DOCS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val entry = obj.toDocEntry() ?: continue
                    if (File(libraryDir, entry.localName).exists()) add(entry)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistDocsDebounced() {
        progressPersistJob?.cancel()
        progressPersistJob = ioScope.launch {
            delay(PROGRESS_PERSIST_DEBOUNCE_MS)
            writeDocsSnapshot()
        }
    }

    private fun persistDocs() {
        progressPersistJob?.cancel()
        ioScope.launch {
            writeDocsSnapshot()
        }
    }

    private fun writeDocsSnapshot() {
        if (!initialLoaded.get()) return
        val snapshot = _docs.value
        val array = JSONArray()
        snapshot.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY_DOCS, array.toString()).apply()
    }

    private fun DocEntry.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("kind", kind.name)
        put("mime", mime)
        put("size", size)
        put("localName", localName)
        put("addedAt", addedAt)
        put("lastOpened", lastOpened)
        put("favourite", favourite)
        put("position", position)
        put("progress", progress.toDouble())
    }

    private fun JSONObject.toDocEntry(): DocEntry? = runCatching {
        val kind = DocumentKind.valueOf(getString("kind"))
        DocEntry(
            id = getString("id"),
            name = getString("name"),
            kind = kind,
            mime = optString("mime", kind.defaultMime(getString("name"))),
            size = optLong("size", 0L),
            localName = getString("localName"),
            addedAt = optLong("addedAt", 0L),
            lastOpened = optLong("lastOpened", 0L),
            favourite = optBoolean("favourite", false),
            position = optInt("position", 0),
            progress = optDouble("progress", 0.0).toFloat(),
        )
    }.getOrNull()

    private fun loadSettings(): AppSettings = AppSettings(
        theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "") }
            .getOrDefault(ThemeMode.SYSTEM),
        folderTreeUri = prefs.getString(KEY_TREE, null),
        pdfContinuousScroll = prefs.getBoolean(KEY_PDF_CONTINUOUS, true),
    )

    private fun loadReaderSettings(): ReaderSettings = ReaderSettings(
        fontSize = prefs.getFloat(KEY_READER_SIZE, 18f),
        fontFamily = prefs.getInt(KEY_READER_FONT, 0),
        lineHeight = prefs.getFloat(KEY_READER_LINE, 1.5f),
        theme = prefs.getInt(KEY_READER_THEME, 0),
    )

    private fun loadBookmarks(): List<ReaderBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        ReaderBookmark(
                            docId = obj.optString("docId"),
                            chapter = obj.optInt("chapter"),
                            paragraph = obj.optInt("paragraph"),
                            label = obj.optString("label"),
                            createdAt = obj.optLong("createdAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistBookmarks() {
        ioScope.launch {
            val snapshot = _bookmarks.value
            val array = JSONArray()
            snapshot.forEach { bookmark ->
                array.put(
                    JSONObject().apply {
                        put("docId", bookmark.docId)
                        put("chapter", bookmark.chapter)
                        put("paragraph", bookmark.paragraph)
                        put("label", bookmark.label)
                        put("createdAt", bookmark.createdAt)
                    },
                )
            }
            prefs.edit().putString(KEY_BOOKMARKS, array.toString()).apply()
        }
    }

    private companion object {
        const val KEY_DOCS = "docs"
        const val KEY_THEME = "theme"
        const val KEY_TREE = "tree_uri"
        const val KEY_PDF_CONTINUOUS = "pdf_continuous_scroll"
        const val KEY_READER_SIZE = "reader_size"
        const val KEY_READER_FONT = "reader_font"
        const val KEY_READER_LINE = "reader_line"
        const val KEY_READER_THEME = "reader_theme"
        const val KEY_BOOKMARKS = "bookmarks"
        const val COPY_BUFFER_BYTES = 64 * 1024
        const val PROGRESS_PERSIST_DEBOUNCE_MS = 450L
        const val SHARED_CACHE_TTL_MS = 60L * 60L * 1000L
        val UNSAFE_FILENAME_REGEX = Regex("""[\\/:*?"<>|]""")
    }
}
