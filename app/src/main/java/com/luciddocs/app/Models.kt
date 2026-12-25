package com.luciddocs.app

import android.net.Uri

enum class DocumentKind(
    val title: String,
    val shortTitle: String,
    val extensions: List<String>,
    val mimeTypes: List<String>,
) {
    PDF(
        title = "PDF",
        shortTitle = "PDF",
        extensions = listOf("pdf"),
        mimeTypes = listOf("application/pdf"),
    ),
    EPUB(
        title = "EPUB",
        shortTitle = "EPUB",
        extensions = listOf("epub"),
        mimeTypes = listOf("application/epub+zip"),
    ),
    WORD(
        title = "Word",
        shortTitle = "Word",
        extensions = listOf("docx", "doc"),
        mimeTypes = listOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
        ),
    ),
    POWERPOINT(
        title = "PowerPoint",
        shortTitle = "Slides",
        extensions = listOf("pptx", "ppt"),
        mimeTypes = listOf(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.ms-powerpoint",
        ),
    ),
    EXCEL(
        title = "Excel",
        shortTitle = "Sheets",
        extensions = listOf("xlsx", "xls"),
        mimeTypes = listOf(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel",
        ),
    );

    val defaultExtension: String get() = extensions.first()

    fun defaultMime(name: String = ""): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (this) {
            PDF -> "application/pdf"
            EPUB -> "application/epub+zip"
            WORD -> if (ext == "doc") "application/msword" else "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            POWERPOINT -> if (ext == "ppt") "application/vnd.ms-powerpoint" else "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            EXCEL -> if (ext == "xls") "application/vnd.ms-excel" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        }
    }

    companion object {
        fun from(name: String?, mime: String? = null): DocumentKind? {
            val ext = name?.substringAfterLast('.', "")?.lowercase()
            if (!ext.isNullOrBlank()) {
                entries.firstOrNull { ext in it.extensions }?.let { return it }
            }
            val normalized = mime?.lowercase()
            if (!normalized.isNullOrBlank()) {
                entries.firstOrNull { normalized in it.mimeTypes }?.let { return it }
                if ("word" in normalized) return WORD
                if ("presentation" in normalized || "powerpoint" in normalized) return POWERPOINT
                if ("spreadsheet" in normalized || "excel" in normalized) return EXCEL
                if ("epub" in normalized) return EPUB
                if ("pdf" in normalized) return PDF
            }
            return null
        }

        fun pickerMimes(kind: DocumentKind? = null): Array<String> =
            kind?.mimeTypes?.toTypedArray() ?: arrayOf("*/*")
    }
}

data class DocEntry(
    val id: String,
    val name: String,
    val kind: DocumentKind,
    val mime: String,
    val size: Long,
    val localName: String,
    val addedAt: Long,
    val lastOpened: Long,
    val favourite: Boolean = false,
    val position: Int = 0,
    val progress: Float = 0f,
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val folderTreeUri: String? = null,
    val pdfContinuousScroll: Boolean = true,
)

/**
 * EPUB reader preferences. Kept deliberately simple so the reader stays distraction-free.
 */
data class ReaderSettings(
    val fontSize: Float = 18f,
    val fontFamily: Int = 0,
    val lineHeight: Float = 1.5f,
    val theme: Int = 0,
) {
    enum class Font(val label: String) {
        SERIF("Serif"),
        SANS("Sans"),
    }

    enum class ReaderTheme(val label: String) {
        PAPER("Paper"),
        SEPIA("Sepia"),
        NIGHT("Night"),
    }

    val font: Font get() = Font.entries.getOrElse(fontFamily) { Font.SERIF }
    val readingTheme: ReaderTheme get() = ReaderTheme.entries.getOrElse(theme) { ReaderTheme.PAPER }
}

data class ReaderBookmark(
    val docId: String,
    val chapter: Int,
    val paragraph: Int,
    val label: String,
    val createdAt: Long,
)

enum class SortMode(val label: String) {
    RECENT("Recent"),
    NAME("Name"),
    SIZE("Size"),
}

data class FolderDocument(
    val name: String,
    val uri: Uri,
    val size: Long,
    val lastModified: Long,
    val kind: DocumentKind,
)
