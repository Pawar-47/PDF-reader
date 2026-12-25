package com.luciddocs.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Entities
import org.jsoup.parser.Parser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class EpubBlockKind { TITLE, HEADING, BODY, QUOTE, LIST, CODE, IMAGE }

data class EpubBlock(
    val kind: EpubBlockKind,
    val text: String = "",
    val imagePath: String? = null,
)

data class EpubChapter(
    val index: Int,
    val id: String,
    val title: String,
    val path: String,
    val blocks: List<EpubBlock>,
)

data class EpubTocEntry(val title: String, val chapterIndex: Int, val level: Int)

data class EpubBook(
    val title: String,
    val author: String,
    val language: String,
    val chapters: List<EpubChapter>,
    val toc: List<EpubTocEntry>,
)

data class EpubSearchHit(val chapter: Int, val block: Int, val snippet: String)

enum class EpubEditKind { PARAGRAPH, HEADING_1, HEADING_2, HEADING_3, BULLET, NUMBERED, IMAGE }

data class EpubEditBlock(
    val kind: EpubEditKind,
    val text: String = "",
    val imageSrc: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
)

private data class EpubManifestItem(
    val id: String,
    val href: String,
    val path: String,
    val mediaType: String,
    val properties: String,
)

private data class RawTocEntry(val title: String, val path: String, val level: Int)

/**
 * Offline EPUB 2/3 reader and basic editor. Parses the OPF, spine, EPUB3 nav / EPUB2 NCX and
 * XHTML chapters with jsoup. Editing changes only untouched XML needed; all other archive entries
 * are copied byte-for-byte when rebuilding the container.
 */
class EpubSession : Closeable {
    private val zipFile: ZipFile?
    private val entryNames = LinkedHashSet<String>()
    private val overrides = LinkedHashMap<String, ByteArray>()
    private val opfPath: String
    private val opfDir: String

    var book: EpubBook
        private set

    constructor(input: ByteArray) {
        zipFile = null
        loadEntries(input)
        val (path, dir) = parseContainer()
        opfPath = path
        opfDir = dir
        book = parseBook()
    }

    constructor(file: File) {
        val opened = ZipFile(file)
        try {
            val entriesEnum = opened.entries()
            var count = 0
            var total = 0L
            while (entriesEnum.hasMoreElements()) {
                val entry = entriesEnum.nextElement()
                if (entry.isDirectory) continue
                count++
                if (count > 5000) error("This EPUB contains too many files to open safely.")
                if (entry.size > 0L) {
                    total += entry.size
                    if (total > MAX_EPUB_BYTES) error("This EPUB is larger than the safe offline limit of 120 MB.")
                }
                entryNames.add(entry.name)
            }
            require(entryNames.isNotEmpty()) { "The file is empty or not a ZIP-based EPUB." }
            zipFile = opened
            val (path, dir) = parseContainer()
            opfPath = path
            opfDir = dir
            book = parseBook()
        } catch (t: Throwable) {
            runCatching { opened.close() }
            throw t
        }
    }

    private fun parseContainer(): Pair<String, String> {
        val container = readEntryText("META-INF/container.xml")
            ?: error("This file is missing META-INF/container.xml, so it is not a valid EPUB.")
        val containerDoc = Jsoup.parse(container, "", Parser.xmlParser())
        val rootFile = containerDoc.allElements.firstOrNull { localName(it).equals("rootfile", true) }
            ?: error("The EPUB container does not name a package document.")
        val path = rootFile.attr("full-path").trim()
        require(path.isNotEmpty()) { "The EPUB package path is empty." }
        return path to path.substringBeforeLast('/', "")
    }

    private fun hasEntry(name: String): Boolean = overrides.containsKey(name) || entryNames.contains(name)

    private fun readEntryBytes(name: String): ByteArray? {
        overrides[name]?.let { return it }
        val zf = zipFile ?: return null
        val entry = zf.getEntry(name) ?: return null
        return zf.getInputStream(entry).use { stream ->
            val buffer = ByteArrayOutputStream(entry.size.takeIf { it in 1..4_194_304 }?.toInt() ?: 8192)
            val chunk = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(chunk)
                if (read <= 0) break
                total += read
                if (total > MAX_EPUB_BYTES) error("This EPUB is larger than the safe offline limit of 120 MB.")
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private fun readEntryText(name: String): String? = readEntryBytes(name)?.toString(Charsets.UTF_8)

    private fun loadEntries(input: ByteArray) {
        var total = 0L
        var count = 0
        ZipInputStream(ByteArrayInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                count++
                if (count > 5000) error("This EPUB contains too many files to open safely.")
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val read = zip.read(chunk)
                    if (read <= 0) break
                    buffer.write(chunk, 0, read)
                    total += read
                    if (total > MAX_EPUB_BYTES) error("This EPUB is larger than the safe offline limit of 120 MB.")
                }
                entryNames.add(entry.name)
                overrides[entry.name] = buffer.toByteArray()
                zip.closeEntry()
            }
        }
        require(entryNames.isNotEmpty()) { "The file is empty or not a ZIP-based EPUB." }
    }

    @Synchronized
    override fun close() {
        runCatching { zipFile?.close() }
    }

    @Synchronized
    fun bytes(): ByteArray {
        val output = ByteArrayOutputStream()
        val copyBuffer = ByteArray(16 * 1024)
        ZipOutputStream(output).use { zip ->
            val mime = readEntryBytes("mimetype") ?: "application/epub+zip".toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(mime) }
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mime.size.toLong()
                compressedSize = mime.size.toLong()
                this.crc = crc.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mime)
            zip.closeEntry()
            fun writeEntry(name: String) {
                if (name == "mimetype") return
                val override = overrides[name]
                if (override != null) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(override)
                    zip.closeEntry()
                } else {
                    val zf = zipFile ?: return
                    val entry = zf.getEntry(name) ?: return
                    zip.putNextEntry(ZipEntry(name))
                    zf.getInputStream(entry).use { stream ->
                        while (true) {
                            val read = stream.read(copyBuffer)
                            if (read <= 0) break
                            zip.write(copyBuffer, 0, read)
                        }
                    }
                    zip.closeEntry()
                }
            }
            for (name in entryNames) writeEntry(name)
            for (name in overrides.keys) if (name !in entryNames) writeEntry(name)
        }
        return output.toByteArray()
    }

    @Synchronized
    fun editableChapter(chapterIndex: Int): List<EpubEditBlock> {
        val blocks = mutableListOf<EpubEditBlock>()
        val body = chapterDocument(chapterIndex).first.body() ?: error("This chapter has no body element.")
        val blockTags = setOf(
            "h1", "h2", "h3", "h4", "h5", "h6", "p", "blockquote", "li", "pre", "img",
            "ul", "ol", "div", "section", "article", "main", "header", "footer", "aside",
            "figure", "figcaption", "table",
        )
        fun addImage(element: Element) {
            val src = element.attr("src").trim()
            if (src.isNotEmpty()) blocks += EpubEditBlock(EpubEditKind.IMAGE, imageSrc = src)
        }
        fun addText(kind: EpubEditKind, element: Element) {
            val text = element.text().replace(WHITESPACE_REGEX, " ").trim()
            if (text.isEmpty()) return
            val plainLength = text.count { !it.isWhitespace() }
            fun covered(selector: String): Boolean {
                if (plainLength == 0) return false
                return element.select(selector).text().count { !it.isWhitespace() } >= plainLength
            }
            blocks += EpubEditBlock(
                kind = kind,
                text = text,
                bold = covered("strong, b"),
                italic = covered("em, i"),
                underline = covered("u, ins"),
            )
        }
        fun handle(element: Element) {
            when (element.tagName().lowercase()) {
                "h1" -> addText(EpubEditKind.HEADING_1, element)
                "h2" -> addText(EpubEditKind.HEADING_2, element)
                "h3", "h4", "h5", "h6" -> addText(EpubEditKind.HEADING_3, element)
                "p", "blockquote", "pre" -> {
                    addText(EpubEditKind.PARAGRAPH, element)
                    element.select("img").forEach { addImage(it) }
                }
                "ul" -> element.children().filter { localName(it).equals("li", true) }.forEach { addText(EpubEditKind.BULLET, it) }
                "ol" -> element.children().filter { localName(it).equals("li", true) }.forEach { addText(EpubEditKind.NUMBERED, it) }
                "li" -> addText(EpubEditKind.BULLET, element)
                "img" -> addImage(element)
                else -> {
                    val children = element.children()
                    if (children.any { it.tagName().lowercase() in blockTags }) {
                        children.forEach { child ->
                            if (child.tagName().lowercase() in blockTags) {
                                handle(child)
                            } else {
                                addText(EpubEditKind.PARAGRAPH, child)
                                child.select("img").forEach { addImage(it) }
                            }
                        }
                    } else {
                        addText(EpubEditKind.PARAGRAPH, element)
                        element.select("img").forEach { addImage(it) }
                    }
                }
            }
        }
        body.children().forEach { handle(it) }
        return blocks
    }

    /** Rewrites one chapter's body as clean XHTML, keeping its head, stylesheets, links and other entries. */
    @Synchronized
    fun saveChapter(chapterIndex: Int, blocks: List<EpubEditBlock>) {
        require(blocks.size <= 1500) { "This chapter has too many blocks to rewrite safely." }
        val (doc, path) = chapterDocument(chapterIndex)
        val body = doc.body() ?: error("This chapter has no body element.")
        body.empty()
        var listElement: Element? = null
        var listKind: EpubEditKind? = null
        for (block in blocks) {
            if (block.kind == EpubEditKind.IMAGE) {
                listElement = null
                listKind = null
                val src = block.imageSrc.trim()
                if (src.isNotEmpty()) body.appendElement("p").appendElement("img").attr("src", src)
                continue
            }
            if (block.kind == EpubEditKind.BULLET || block.kind == EpubEditKind.NUMBERED) {
                if (listElement == null || listKind != block.kind) {
                    listElement = body.appendElement(if (block.kind == EpubEditKind.BULLET) "ul" else "ol")
                    listKind = block.kind
                }
                listElement.appendElement("li").also { appendEpubInline(it, block) }
                continue
            }
            listElement = null
            listKind = null
            val text = block.text.trim()
            if (text.isEmpty() && block.kind == EpubEditKind.PARAGRAPH) continue
            val tag = when (block.kind) {
                EpubEditKind.HEADING_1 -> "h1"
                EpubEditKind.HEADING_2 -> "h2"
                EpubEditKind.HEADING_3 -> "h3"
                else -> "p"
            }
            appendEpubInline(body.appendElement(tag), block)
        }
        overrides[path] = serializeXhtml(doc).toByteArray(Charsets.UTF_8)
        entryNames.add(path)
        book = parseBook()
    }

    private fun chapterDocument(chapterIndex: Int): Pair<Document, String> {
        val chapter = book.chapters.getOrNull(chapterIndex) ?: error("The chapter is no longer available.")
        val raw = readEntryText(chapter.path) ?: error("The chapter file is missing from this EPUB.")
        return Jsoup.parse(raw, "") to chapter.path
    }

    private fun appendEpubInline(parent: Element, block: EpubEditBlock) {
        var container = parent
        if (block.bold) container = container.appendElement("strong")
        if (block.italic) container = container.appendElement("em")
        if (block.underline) container = container.appendElement("u")
        container.appendText(block.text.trim())
    }

    @Synchronized
    fun loadImage(path: String): Bitmap? {
        val data = readEntryBytes(path) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeByteArray(data, 0, data.size, options) }.getOrNull()
    }

    @Synchronized
    fun updateMetadata(title: String, author: String, language: String) {
        val raw = readEntryText(opfPath) ?: error("The EPUB package document is missing.")
        val doc = Jsoup.parse(raw, "", Parser.xmlParser())
        val packageEl = doc.allElements.firstOrNull { localName(it).equals("package", true) }
            ?: error("The EPUB package document is malformed.")
        val metadata = packageEl.children().firstOrNull { localName(it).equals("metadata", true) }
            ?: error("The EPUB package has no metadata section.")
        fun setMeta(name: String, value: String) {
            val existing = metadata.children().firstOrNull { localName(it).equals(name, true) }
            if (existing != null) {
                existing.text(value)
            } else {
                val prefix = metadata.children().firstOrNull()?.tagName()?.substringBefore(':', "")?.takeIf { it.isNotEmpty() }
                val tag = if (prefix != null) "$prefix:$name" else "dc:$name"
                metadata.appendElement(tag).text(value)
            }
        }
        setMeta("title", title)
        setMeta("creator", author)
        setMeta("language", language)
        overrides[opfPath] = serializeXml(doc).toByteArray(Charsets.UTF_8)
        entryNames.add(opfPath)
        book = parseBook()
    }

    @Synchronized
    fun replaceText(query: String, replacement: String, onlyChapter: Int?): Int {
        if (query.isEmpty()) return 0
        val chapters = if (onlyChapter != null) listOfNotNull(book.chapters.getOrNull(onlyChapter)) else book.chapters
        var total = 0
        for (chapter in chapters) {
            val raw = readEntryText(chapter.path) ?: continue
            val doc = Jsoup.parse(raw, "")
            val body = doc.body() ?: continue
            val nodes = buildList {
                body.select("*").forEach { addAll(it.textNodes()) }
            }
            var changed = false
            for (node in nodes) {
                val parentTag = (node.parent() as? Element)?.tagName()?.lowercase().orEmpty()
                if (parentTag == "script" || parentTag == "style") continue
                val old = node.wholeText
                if (old.contains(query)) {
                    total += countOccurrences(old, query)
                    node.text(old.replace(query, replacement))
                    changed = true
                }
            }
            if (changed) {
                overrides[chapter.path] = serializeXhtml(doc).toByteArray(Charsets.UTF_8)
                entryNames.add(chapter.path)
            }
        }
        if (total > 0) book = parseBook()
        return total
    }

    fun search(query: String): List<EpubSearchHit> {
        val term = query.trim()
        if (term.length < 2) return emptyList()
        val hits = mutableListOf<EpubSearchHit>()
        for (chapter in book.chapters) {
            for ((index, block) in chapter.blocks.withIndex()) {
                if (block.kind == EpubBlockKind.IMAGE) continue
                val at = block.text.indexOf(term, ignoreCase = true)
                if (at >= 0) {
                    val start = (at - 42).coerceAtLeast(0)
                    val end = (at + term.length + 62).coerceAtMost(block.text.length)
                    val snippet = block.text.substring(start, end).replace(WHITESPACE_REGEX, " ").trim()
                    hits += EpubSearchHit(chapter.index, index, snippet)
                    if (hits.size >= 200) return hits
                }
            }
        }
        return hits
    }

    private fun parseBook(): EpubBook {
        val raw = readEntryText(opfPath)
            ?: error("The EPUB package document is missing.")
        val doc = Jsoup.parse(raw, "", Parser.xmlParser())
        val packageEl = doc.allElements.firstOrNull { localName(it).equals("package", true) }
            ?: error("The EPUB package document is malformed.")
        val metadata = packageEl.children().firstOrNull { localName(it).equals("metadata", true) }
        fun meta(name: String): String =
            metadata?.children()?.firstOrNull { localName(it).equals(name, true) }?.text()?.trim().orEmpty()

        val title = meta("title").ifBlank { "Untitled EPUB" }
        val author = meta("creator").ifBlank { "Unknown author" }
        val language = meta("language").ifBlank { "en" }

        val manifestEl = packageEl.children().firstOrNull { localName(it).equals("manifest", true) }
        val manifestItems = manifestEl?.children()
            ?.filter { localName(it).equals("item", true) }
            ?.mapNotNull { el ->
                val id = el.attr("id").trim()
                val href = el.attr("href").trim()
                if (id.isEmpty() || href.isEmpty()) return@mapNotNull null
                EpubManifestItem(
                    id = id,
                    href = href,
                    path = resolvePath(opfDir, href),
                    mediaType = el.attr("media-type").lowercase(),
                    properties = el.attr("properties"),
                )
            }
            .orEmpty()
        val manifest = manifestItems.associateBy { it.id }

        val spineEl = packageEl.children().firstOrNull { localName(it).equals("spine", true) }
        val spineRefs = spineEl?.children()?.filter { localName(it).equals("itemref", true) }.orEmpty()
        var spineItems = spineRefs.mapNotNull { manifest[it.attr("idref")] }
            .filter { it.mediaType.contains("html") || it.mediaType.isBlank() || it.href.substringAfterLast('.', "").lowercase() in setOf("xhtml", "html", "htm") }
            .filter { hasEntry(it.path) }
        if (spineItems.isEmpty()) {
            spineItems = manifestItems.filter {
                (it.mediaType.contains("html") || it.href.substringAfterLast('.', "").lowercase() in setOf("xhtml", "html", "htm")) &&
                    hasEntry(it.path)
            }
        }
        require(spineItems.isNotEmpty()) { "This EPUB has no readable XHTML chapters." }

        val rawToc = parseToc(manifestItems, manifest, spineEl)
        val tocTitleByPath = rawToc.groupBy { it.path }.mapValues { (_, values) -> values.first().title }
        val chapters = spineItems.mapIndexed { index, item ->
            val xhtml = readEntryText(item.path)
            val (blocks, headingTitle) = if (xhtml != null) parseChapter(xhtml, item.path) else emptyList<EpubBlock>() to ""
            val chapterTitle = tocTitleByPath[item.path]?.takeIf { it.isNotBlank() }
                ?: headingTitle.takeIf { it.isNotBlank() }
                ?: "Chapter ${index + 1}"
            EpubChapter(index, item.id, chapterTitle, item.path, blocks)
        }
        val pathToIndex = chapters.associate { it.path to it.index }
        val toc = rawToc.mapNotNull { entry ->
            pathToIndex[entry.path]?.let { EpubTocEntry(entry.title, it, entry.level) }
        }.ifEmpty {
            chapters.map { EpubTocEntry(it.title, it.index, 0) }
        }
        return EpubBook(title, author, language, chapters, toc)
    }

    private fun parseToc(
        manifestItems: List<EpubManifestItem>,
        manifest: Map<String, EpubManifestItem>,
        spineEl: Element?,
    ): List<RawTocEntry> {
        val navItem = manifestItems.firstOrNull { "nav" in it.properties.split(WHITESPACE_REGEX) }
        if (navItem != null) {
            val raw = readEntryText(navItem.path)
            if (raw != null) {
                val navDoc = Jsoup.parse(raw, "")
                val nav = navDoc.select("nav").maxByOrNull { it.select("a[href]").size }
                val links = nav?.select("a[href]").orEmpty()
                if (links.isNotEmpty()) {
                    val baseDir = navItem.path.substringBeforeLast('/', "")
                    return links.map { link ->
                        val level = generateSequence(link.parent()) { it.parent() }
                            .takeWhile { it !== nav && it.tagName() != "body" }
                            .count { it.tagName() == "ol" || it.tagName() == "ul" }
                        RawTocEntry(
                            title = link.text().trim().ifBlank { "Untitled section" },
                            path = resolvePath(baseDir, link.attr("href")),
                            level = level.coerceIn(0, 4),
                        )
                    }.filter { it.path.isNotEmpty() }
                }
            }
        }
        val ncxItem = manifest[spineEl?.attr("toc").orEmpty()]
            ?: manifestItems.firstOrNull { it.mediaType == "application/x-dtbncx+xml" || it.href.endsWith(".ncx", true) }
        if (ncxItem != null) {
            val raw = readEntryText(ncxItem.path) ?: return emptyList()
            val xmlDoc = runCatching { Jsoup.parse(raw, "", Parser.xmlParser()) }.getOrNull()
            val htmlDoc = runCatching { Jsoup.parse(raw, "") }.getOrNull()
            for (doc in listOfNotNull(xmlDoc, htmlDoc)) {
                val points = doc.allElements.filter { localName(it).equals("navPoint", true) }
                if (points.isEmpty()) continue
                val baseDir = ncxItem.path.substringBeforeLast('/', "")
                val entries = points.mapNotNull { point ->
                    val label = point.children().firstOrNull { localName(it).equals("navLabel", true) }?.text()?.trim().orEmpty()
                    val content = point.children().firstOrNull { localName(it).equals("content", true) }
                    val src = content?.attr("src")?.trim().orEmpty()
                    if (src.isEmpty()) return@mapNotNull null
                    val level = point.parents().count { localName(it).equals("navPoint", true) }
                    RawTocEntry(label.ifBlank { "Untitled section" }, resolvePath(baseDir, src), level.coerceIn(0, 4))
                }
                if (entries.isNotEmpty()) return entries
            }
        }
        return emptyList()
    }

    private fun parseChapter(xhtml: String, chapterPath: String): Pair<List<EpubBlock>, String> {
        val doc = Jsoup.parse(xhtml, "")
        val body = doc.body() ?: doc
        val target = mutableListOf<EpubBlock>()
        val chapterDir = chapterPath.substringBeforeLast('/', "")

        fun addImage(element: Element) {
            val src = element.attr("src").trim()
            if (src.isBlank() || src.startsWith("data:", true) || src.startsWith("http:", true) || src.startsWith("https:", true)) return
            val path = resolvePath(chapterDir, src)
            if (hasEntry(path)) target += EpubBlock(EpubBlockKind.IMAGE, imagePath = path)
        }

        fun inlineText(element: Element): String = element.text().replace(WHITESPACE_REGEX, " ").trim()

        fun handle(element: Element) {
            val tag = element.tagName().lowercase()
            when (tag) {
                "h1" -> inlineText(element).takeIf { it.isNotEmpty() }?.let { text ->
                    target += EpubBlock(if (target.isEmpty()) EpubBlockKind.TITLE else EpubBlockKind.HEADING, text)
                }
                "h2", "h3", "h4", "h5", "h6" -> inlineText(element).takeIf { it.isNotEmpty() }?.let {
                    target += EpubBlock(EpubBlockKind.HEADING, it)
                }
                "p" -> {
                    val text = inlineText(element)
                    if (text.isNotEmpty()) target += EpubBlock(EpubBlockKind.BODY, text)
                    element.select("img").forEach { addImage(it) }
                }
                "blockquote" -> inlineText(element).takeIf { it.isNotEmpty() }?.let {
                    target += EpubBlock(EpubBlockKind.QUOTE, it)
                }
                "li" -> inlineText(element).takeIf { it.isNotEmpty() }?.let {
                    target += EpubBlock(EpubBlockKind.LIST, it)
                }
                "pre" -> element.wholeText().trim().takeIf { it.isNotEmpty() }?.let {
                    target += EpubBlock(EpubBlockKind.CODE, it)
                }
                "img" -> addImage(element)
                "table" -> inlineText(element).takeIf { it.isNotEmpty() }?.let {
                    target += EpubBlock(EpubBlockKind.BODY, it)
                }
                "ul", "ol" -> element.children().forEach { child ->
                    if (child.tagName().equals("li", true)) handle(child) else if (localName(child).equals("li", true)) handle(child)
                }
                else -> {
                    val children = element.children()
                    val blockTags = setOf(
                        "h1", "h2", "h3", "h4", "h5", "h6", "p", "blockquote", "li", "pre", "img",
                        "ul", "ol", "div", "section", "article", "main", "header", "footer", "aside",
                        "figure", "figcaption", "table",
                    )
                    val hasBlockChild = children.any { it.tagName().lowercase() in blockTags }
                    if (hasBlockChild) {
                        children.forEach { child ->
                            if (child.tagName().lowercase() in blockTags) {
                                handle(child)
                            } else {
                                val text = inlineText(child)
                                if (text.isNotEmpty()) target += EpubBlock(EpubBlockKind.BODY, text)
                                child.select("img").forEach { addImage(it) }
                            }
                        }
                    } else {
                        val text = inlineText(element)
                        if (text.isNotEmpty()) target += EpubBlock(EpubBlockKind.BODY, text)
                        element.select("img").forEach { addImage(it) }
                    }
                }
            }
        }

        body.children().forEach { handle(it) }
        if (target.isEmpty()) {
            val text = inlineText(body)
            if (text.isNotEmpty()) target += EpubBlock(EpubBlockKind.BODY, text)
        }
        val heading = target.firstOrNull { it.kind == EpubBlockKind.TITLE || it.kind == EpubBlockKind.HEADING }?.text.orEmpty()
        return target.toList() to heading
    }

    private fun serializeXhtml(doc: Document): String {
        doc.outputSettings()
            .prettyPrint(false)
            .syntax(Document.OutputSettings.Syntax.xml)
            .escapeMode(Entities.EscapeMode.xhtml)
            .charset(Charsets.UTF_8)
        return doc.outerHtml()
    }

    private fun serializeXml(doc: Document): String {
        doc.outputSettings()
            .prettyPrint(false)
            .syntax(Document.OutputSettings.Syntax.xml)
            .escapeMode(Entities.EscapeMode.xhtml)
            .charset(Charsets.UTF_8)
        val xml = doc.outerHtml()
        return if (xml.trimStart().startsWith("<?xml")) xml else "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n$xml"
    }

    private fun resolvePath(baseDir: String, href: String): String {
        val raw = href.substringBefore('#').substringBefore('?').trim()
        if (raw.isEmpty() || raw.startsWith("http:", true) || raw.startsWith("https:", true)) return ""
        val decoded = percentDecode(raw)
        val combined = when {
            decoded.startsWith("/") -> decoded.drop(1)
            baseDir.isEmpty() -> decoded
            else -> "$baseDir/$decoded"
        }
        val parts = ArrayDeque<String>()
        for (part in combined.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(part)
            }
        }
        return parts.joinToString("/")
    }

    private fun percentDecode(value: String): String {
        if ('%' !in value) return value
        val out = java.io.ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3)
                val code = hex.toIntOrNull(16)
                if (code != null) {
                    out.write(code)
                    i += 3
                    continue
                }
            }
            val utf8 = c.toString().toByteArray(Charsets.UTF_8)
            out.write(utf8)
            i++
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun countOccurrences(text: String, term: String): Int {
        if (term.isEmpty()) return 0
        var count = 0
        var from = 0
        while (true) {
            val at = text.indexOf(term, from)
            if (at < 0) break
            count++
            from = at + term.length
        }
        return count
    }

    private companion object {
        const val MAX_EPUB_BYTES = 120L * 1024L * 1024L
        val WHITESPACE_REGEX = Regex("\\s+")

        fun localName(element: Element): String = element.tagName().substringAfter(':')
    }
}

class EpubViewModelFactory(
    private val app: Application,
    private val file: File,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = EpubViewModel(app, file) as T
}

class EpubViewModel(app: Application, private val file: File) : AndroidViewModel(app) {
    private var session: EpubSession? = null
    private val imageCache = object : LruCache<String, ImageBitmap>(
        ((Runtime.getRuntime().maxMemory() / 16L).coerceIn(8L * 1024L * 1024L, 24L * 1024L * 1024L)).toInt(),
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var book by mutableStateOf<EpubBook?>(null)
        private set
    var dirty by mutableStateOf(false)
        private set

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { EpubSession(file) }
            }
            result.onSuccess { loaded ->
                session = loaded
                book = loaded.book
                loading = false
            }.onFailure { throwable ->
                loading = false
                error = throwable.message ?: "This EPUB could not be opened."
            }
        }
    }

    override fun onCleared() {
        session?.close()
        session = null
        imageCache.evictAll()
        super.onCleared()
    }

    suspend fun exportBytes(): ByteArray {
        val loaded = session ?: error("The EPUB is not loaded.")
        return withContext(Dispatchers.IO) { loaded.bytes() }
    }

    fun markSaved() {
        dirty = false
    }

    fun updateMetadata(title: String, author: String, language: String, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    loaded.updateMetadata(title.trim(), author.trim(), language.trim())
                    loaded.book
                }
            }
            result.onSuccess {
                book = it
                dirty = true
                onMessage("Publication details updated in your working copy.")
            }.onFailure { onMessage("Could not update details: ${it.message ?: "unknown error"}") }
        }
    }

    fun replaceText(query: String, replacement: String, onlyChapter: Int?, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        if (query.isEmpty()) {
            onMessage("Enter the text to find first.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val count = loaded.replaceText(query, replacement, onlyChapter)
                    count to loaded.book
                }
            }
            result.onSuccess { (count, updated) ->
                if (count > 0) {
                    book = updated
                    dirty = true
                    onMessage("Replaced $count ${if (count == 1) "occurrence" else "occurrences"}. Save to keep the edit.")
                } else {
                    onMessage("No matches found in the selected chapters.")
                }
            }.onFailure { onMessage("Could not replace text: ${it.message ?: "unknown error"}") }
        }
    }

    fun cachedImage(path: String): ImageBitmap? = imageCache.get(path)

    suspend fun loadImage(path: String): ImageBitmap? {
        imageCache.get(path)?.let { return it }
        val decoded = withContext(Dispatchers.IO) {
            runCatching { session?.loadImage(path)?.also { it.prepareToDraw() }?.asImageBitmap() }.getOrNull()
        }
        if (decoded != null) imageCache.put(path, decoded)
        return decoded
    }

    suspend fun editableChapter(chapterIndex: Int): List<EpubEditBlock> =
        withContext(Dispatchers.IO) { runCatching { session?.editableChapter(chapterIndex) }.getOrNull().orEmpty() }

    fun saveChapter(chapterIndex: Int, blocks: List<EpubEditBlock>, onMessage: (String) -> Unit) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    loaded.saveChapter(chapterIndex, blocks)
                    loaded.book
                }
            }
            result.onSuccess { updated ->
                book = updated
                dirty = true
                onMessage("Chapter saved in your working copy.")
            }.onFailure { onMessage("Could not save this chapter: ${it.message ?: "unknown error"}") }
        }
    }

    suspend fun search(query: String): List<EpubSearchHit> =
        withContext(Dispatchers.Default) { runCatching { session?.search(query) }.getOrNull().orEmpty() }
}
