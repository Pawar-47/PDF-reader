package com.luciddocs.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Captures the main screens and each document editor as PNG files so CI can publish them for a
 * visual review. The test itself only asserts that every capture produced a real bitmap.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shoot(name: String) {
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(rule.activity.filesDir, "screenshots").apply { mkdirs() }
        val file = File(directory, "$name.png")
        FileOutputStream(file).use { out -> bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue("Screenshot $name was written", file.length() > 1000L)
        exportToDownloads(name, bitmap)
    }

    /** Keeps a copy in shared Downloads so CI can pull it after Gradle uninstalls the test app. */
    private fun exportToDownloads(name: String, bitmap: android.graphics.Bitmap) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return
        runCatching {
            val resolver = rule.activity.contentResolver
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "$name.png")
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(
                    android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS + "/lucid-docs-screenshots",
                )
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        }
    }

    @Test
    fun captureMainScreensInLightAndDark() {
        shoot("01-home-light")

        rule.onNodeWithContentDescription("Switch to dark theme").performClick()
        shoot("02-home-dark")
        rule.onNodeWithContentDescription("Switch to light theme").performClick()

        rule.onNodeWithText("Recent").performClick()
        shoot("03-recent-light")

        rule.onNodeWithText("Files").performClick()
        shoot("04-files-light")

        rule.onNodeWithText("Tools").performClick()
        shoot("05-tools-light")

        rule.onNodeWithText("Settings").performClick()
        shoot("06-settings-light")

        rule.onNodeWithText("Dark").performClick()
        shoot("07-settings-dark")
    }

    @Test
    fun captureDocumentEditors() {
        val repo = (rule.activity.application as LucidApp).library
        repo.setTheme(ThemeMode.LIGHT)
        LucidApp.ensurePdfBoxInitialized(rule.activity)
        rule.waitForIdle()
        captureEditor(
            name = "Sample Word.docx",
            kind = DocumentKind.WORD,
            bytes = createBlankDocument(DocumentKind.WORD),
            repo = repo,
            marker = "Find",
            loadingText = "Opening Word document…",
            shotName = "08-word-light",
        )
        captureEditor(
            name = "Sample Slides.pptx",
            kind = DocumentKind.POWERPOINT,
            bytes = createBlankDocument(DocumentKind.POWERPOINT),
            repo = repo,
            marker = "Insert",
            loadingText = "Opening presentation…",
            shotName = "09-slides-light",
            extraWaitText = "Speaker Notes",
        )
        captureEditor(
            name = "Sample Sheets.xlsx",
            kind = DocumentKind.EXCEL,
            bytes = createBlankDocument(DocumentKind.EXCEL),
            repo = repo,
            marker = "Format",
            loadingText = "Opening spreadsheet…",
            shotName = "10-sheets-light",
            extraWaitText = "Sheet1",
        )
        captureEditor(
            name = "Sample PDF.pdf",
            kind = DocumentKind.PDF,
            bytes = createBlankDocument(DocumentKind.PDF),
            repo = repo,
            marker = "Annotate",
            loadingText = "Opening PDF…",
            shotName = "11-pdf-light",
            settleMs = 1000,
        )
        captureEditor(
            name = "Sample Book.epub",
            kind = DocumentKind.EPUB,
            bytes = sampleEpub(),
            repo = repo,
            marker = "Contents",
            loadingText = "Opening EPUB…",
            shotName = "12-epub-light",
            extraWaitText = "A New Journey",
            settleMs = 400,
        )
    }

    private fun captureEditor(
        name: String,
        kind: DocumentKind,
        bytes: ByteArray,
        repo: LibraryStore,
        marker: String,
        loadingText: String,
        shotName: String,
        extraWaitText: String? = null,
        settleMs: Long = 0L,
    ) {
        val entry = repo.registerBytes(name, kind, bytes, open = true)
        try {
            openEditorAndShoot(name, marker, loadingText, shotName, extraWaitText, settleMs)
        } finally {
            repo.deleteDoc(entry.id)
            rule.waitForIdle()
        }
    }

    private fun openEditorAndShoot(
        name: String,
        marker: String,
        loadingText: String,
        shotName: String,
        extraWaitText: String? = null,
        settleMs: Long = 0L,
    ) {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(name).performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText(marker).fetchSemanticsNodes().isNotEmpty() &&
                rule.onAllNodesWithText(loadingText).fetchSemanticsNodes().isEmpty()
        }
        if (extraWaitText != null) {
            rule.waitUntil(10_000) {
                rule.onAllNodesWithText(extraWaitText).fetchSemanticsNodes().isNotEmpty()
            }
        }
        rule.waitForIdle()
        if (settleMs > 0L) Thread.sleep(settleMs)
        shoot(shotName)
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    private fun sampleEpub(): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("mimetype", "application/epub+zip")
            put(
                "META-INF/container.xml",
                """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
            )
            put(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Sample Book</dc:title><dc:creator>Lucid Docs</dc:creator><dc:language>en</dc:language></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="c1" href="ch1.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="c1"/></spine></package>""",
            )
            put(
                "OEBPS/nav.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol><li><a href="ch1.xhtml">A New Journey</a></li></ol></nav></body></html>""",
            )
            put(
                "OEBPS/ch1.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><body><h1>A New Journey</h1><p>Sometimes the smallest steps lead to the greatest adventures.</p></body></html>""",
            )
        }
        return output.toByteArray()
    }
}
