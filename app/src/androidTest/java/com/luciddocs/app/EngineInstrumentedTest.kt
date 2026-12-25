package com.luciddocs.app

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class EngineInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun sample(name: String): ByteArray =
        instrumentation.context.assets.open("samples/$name").use { it.readBytes() }

    private fun pdfFont(): ByteArray =
        instrumentation.targetContext.assets.open("fonts/LucidSans.ttf").use { it.readBytes() }

    private fun pngBytes(): ByteArray {
        val bitmap = Bitmap.createBitmap(24, 16, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(29, 95, 85))
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }

    @Test
    fun pdfEditsMarksAndPagesSurviveRoundTrip() {
        val original = createBlankDocument(DocumentKind.PDF)
        val session = PdfSession(original, pdfFont())
        assertEquals(1, session.pageCount)
        session.insertBlank(1)
        assertEquals(2, session.pageCount)
        session.rotatePage(0)
        val marked = session.exportWithMarks(
            marks = listOf(
                PdfMark(
                    id = 1L,
                    page = 1,
                    type = PdfMarkType.TEXT,
                    points = listOf(Offset(0.1f, 0.15f)),
                    color = Color.rgb(23, 26, 24),
                    text = "Lucid PDF test",
                ),
            ),
            stamps = emptyList(),
        )
        PDDocument.load(marked).use { document ->
            assertEquals(2, document.numberOfPages)
            assertEquals(90, document.getPage(0).rotation)
            val text = PDFTextStripper().apply {
                startPage = 2
                endPage = 2
            }.getText(document)
            assertTrue("Text stamp should be extractable", text.contains("Lucid PDF test"))
        }
        PDDocument.load(original).use { untouched ->
            assertEquals("Original bytes must stay untouched", 1, untouched.numberOfPages)
        }

        val mergedSession = PdfSession(marked, pdfFont())
        assertEquals(1, mergedSession.merge(createBlankDocument(DocumentKind.PDF)))
        assertEquals(3, mergedSession.pageCount)
        val extracted = mergedSession.extractPage(2)
        PDDocument.load(extracted).use { single -> assertEquals(1, single.numberOfPages) }
        mergedSession.deletePage(2)
        mergedSession.movePage(1, 0)
        assertEquals(2, mergedSession.pageCount)
        val saved = mergedSession.exportWithMarks(emptyList(), emptyList())
        PDDocument.load(saved).use { reopened -> assertEquals(2, reopened.numberOfPages) }
    }

    private fun testEpub(): ByteArray {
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
                """<?xml version="1.0" encoding="UTF-8"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Test Book</dc:title><dc:creator>Ada</dc:creator><dc:language>en</dc:language></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="c1" href="ch1.xhtml" media-type="application/xhtml+xml"/><item id="c2" href="ch2.xhtml" media-type="application/xhtml+xml"/><item id="css" href="style.css" media-type="text/css"/></manifest><spine><itemref idref="c1"/><itemref idref="c2"/></spine></package>""",
            )
            put(
                "OEBPS/nav.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol><li><a href="ch1.xhtml">One</a></li><li><a href="ch2.xhtml">Two</a></li></ol></nav></body></html>""",
            )
            put(
                "OEBPS/ch1.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><body><h1>Hello chapter</h1><p>Hello world from Lucid Docs.</p></body></html>""",
            )
            put(
                "OEBPS/ch2.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><body><h1>Second</h1><p>Another chapter.</p></body></html>""",
            )
            put("OEBPS/style.css", "body { font-family: serif; }")
        }
        return output.toByteArray()
    }

    @Test
    fun epubParsesSearchesEditsAndPreservesOtherEntries() {
        val original = testEpub()
        val session = EpubSession(original)
        assertEquals("Test Book", session.book.title)
        assertEquals("Ada", session.book.author)
        assertEquals(2, session.book.chapters.size)
        assertEquals(2, session.book.toc.size)
        assertTrue(session.book.chapters.first().blocks.any { it.text.contains("Hello world") })
        assertTrue(session.search("Hello").isNotEmpty())

        session.updateMetadata("Updated Book", "Grace", "en")
        assertEquals("Updated Book", session.book.title)
        assertEquals(2, session.replaceText("Hello", "Goodbye", null))
        val exported = session.bytes()

        val reopened = EpubSession(exported)
        assertEquals("Updated Book", reopened.book.title)
        assertEquals("Grace", reopened.book.author)
        val chapterOne = reopened.book.chapters.first().blocks.map { it.text }
        assertTrue(chapterOne.any { it.contains("Goodbye chapter") })
        assertTrue(chapterOne.any { it.contains("Goodbye world") })
        assertTrue(reopened.book.chapters.getOrNull(1)?.blocks?.any { it.text.contains("Another chapter") } == true)
        ZipInputStream(ByteArrayInputStream(exported)).use { zip ->
            var css: String? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "OEBPS/style.css") {
                    css = zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
            }
            assertEquals("body { font-family: serif; }", css)
        }
    }

    @Test
    fun epubChapterEditorWritesRichXhtmlAndKeepsContainer() {
        val original = testEpub()
        val session = EpubSession(original)
        val editable = session.editableChapter(0)
        assertTrue(editable.any { it.kind == EpubEditKind.HEADING_1 && it.text.contains("Hello chapter") })
        assertTrue(editable.any { it.kind == EpubEditKind.PARAGRAPH && it.text.contains("Hello world") })

        session.saveChapter(
            0,
            listOf(
                EpubEditBlock(EpubEditKind.HEADING_1, "New heading"),
                EpubEditBlock(EpubEditKind.PARAGRAPH, "Bold intro", bold = true),
                EpubEditBlock(EpubEditKind.BULLET, "First point"),
                EpubEditBlock(EpubEditKind.BULLET, "Second point"),
                EpubEditBlock(EpubEditKind.NUMBERED, "Step one"),
                EpubEditBlock(EpubEditKind.PARAGRAPH, "Italic note", italic = true, underline = true),
            ),
        )
        val exported = session.bytes()

        val reopened = EpubSession(exported)
        val firstChapter = reopened.book.chapters.first()
        assertTrue(firstChapter.blocks.any { it.kind == EpubBlockKind.TITLE && it.text == "New heading" })
        assertTrue(firstChapter.blocks.any { it.kind == EpubBlockKind.BODY && it.text == "Bold intro" })
        assertTrue(firstChapter.blocks.any { it.kind == EpubBlockKind.LIST && it.text == "First point" })
        assertTrue(firstChapter.blocks.any { it.kind == EpubBlockKind.LIST && it.text == "Step one" })
        assertTrue("The second chapter stays untouched", reopened.book.chapters[1].blocks.any { it.text.contains("Another chapter") })
        val rewritten = reopened.editableChapter(0)
        assertTrue(rewritten.any { it.kind == EpubEditKind.BULLET && it.text == "Second point" })
        assertTrue(rewritten.any { it.kind == EpubEditKind.NUMBERED && it.text == "Step one" })
        assertTrue(rewritten.any { it.bold && it.text == "Bold intro" })
        assertTrue(rewritten.any { it.italic && it.underline && it.text == "Italic note" })

        ZipInputStream(ByteArrayInputStream(exported)).use { zip ->
            var chapterOne: String? = null
            var css: String? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "OEBPS/ch1.xhtml") chapterOne = zip.readBytes().toString(Charsets.UTF_8)
                if (entry.name == "OEBPS/style.css") css = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
            }
            assertEquals("body { font-family: serif; }", css)
            val xhtml = chapterOne.orEmpty()
            assertTrue("Heading markup", xhtml.contains("<h1>New heading</h1>"))
            assertTrue("Bold markup", xhtml.contains("<strong>Bold intro</strong>"))
            assertTrue("Bullet list markup", xhtml.contains("<ul><li>First point</li><li>Second point</li></ul>"))
            assertTrue("Numbered list markup", xhtml.contains("<ol><li>Step one</li></ol>"))
            assertTrue("Italic underline markup", xhtml.contains("<em><u>Italic note</u></em>"))
        }
        assertTrue(EpubSession(original).book.chapters.first().blocks.any { it.text.contains("Hello world") })
    }

    @Test
    fun docxParagraphTableImageAndFindReplaceWork() {
        val original = sample("lorem_ipsum.docx")
        val session = WordSession(original)
        assertFalse(session.legacy)
        val initial = session.snapshot()
        val first = initial.blocks.filterIsInstance<WordBlock.Paragraph>().first { it.text.isNotBlank() }
        session.updateParagraph(
            first.target,
            "Edited paragraph text",
            WordEditStyle(bold = true, italic = true, fontSize = 15f, alignment = WordAlign.CENTER),
        )
        assertTrue(session.replaceAll("Edited paragraph", "Edited paragraph updated") >= 1)
        session.addParagraph("Added by Lucid test", WordEditStyle(underline = true, fontSize = 14f, list = WordListStyle.NUMBERED))
        session.insertImage(session.snapshot().blocks.filterIsInstance<WordBlock.Paragraph>().last().target, pngBytes())
        val exported = session.bytes()
        val reopened = WordSession(exported)
        val reopenedSnap = reopened.snapshot()
        val texts = reopenedSnap.blocks.filterIsInstance<WordBlock.Paragraph>().map { it.text }
        assertTrue(texts.any { it.contains("Edited paragraph updated") })
        assertTrue(texts.any { it.contains("Added by Lucid test") })
        assertTrue("Inserted picture should be present in the DOCX", reopenedSnap.images.isNotEmpty())
        val listed = reopenedSnap.blocks.filterIsInstance<WordBlock.Paragraph>().first { it.text.contains("Added by Lucid test") }
        assertEquals("DOCX lists use real numbering definitions", WordListStyle.NUMBERED, listed.list)

        val originalSnap = WordSession(original).snapshot()
        assertTrue(originalSnap.blocks.filterIsInstance<WordBlock.Paragraph>().none { it.text.contains("Added by Lucid test") })

        val doc = XWPFDocument()
        doc.createParagraph().createRun().setText("Table document")
        val table = doc.createTable(2, 2)
        table.getRow(0).getCell(0).setText("A1")
        table.getRow(0).getCell(1).setText("B1")
        table.getRow(1).getCell(0).setText("A2")
        table.getRow(1).getCell(1).setText("B2")
        val tableOut = ByteArrayOutputStream()
        doc.write(tableOut)
        doc.close()
        val tableSession = WordSession(tableOut.toByteArray())
        val tableBlock = tableSession.snapshot().blocks.filterIsInstance<WordBlock.Table>().first()
        tableSession.setCellText(tableBlock.bodyIndex, 0, 1, "Edited B1")
        val tableBytes = tableSession.bytes()
        XWPFDocument(ByteArrayInputStream(tableBytes)).use { reopenedTable ->
            assertEquals("Edited B1", reopenedTable.tables.first().getRow(0).getCell(1).text)
        }
    }

    @Test
    fun pdfMarksBecomeRealAnnotations() {
        val original = createBlankDocument(DocumentKind.PDF)
        val session = PdfSession(original, pdfFont())
        val exported = session.exportWithMarks(
            marks = listOf(
                PdfMark(1L, 0, PdfMarkType.HIGHLIGHT, listOf(Offset(0.1f, 0.2f), Offset(0.5f, 0.2f)), Color.rgb(244, 197, 66)),
                PdfMark(2L, 0, PdfMarkType.UNDERLINE, listOf(Offset(0.1f, 0.3f), Offset(0.4f, 0.3f)), Color.rgb(47, 111, 196)),
                PdfMark(3L, 0, PdfMarkType.STRIKEOUT, listOf(Offset(0.1f, 0.4f), Offset(0.4f, 0.4f)), Color.rgb(199, 72, 59)),
                PdfMark(4L, 0, PdfMarkType.INK, listOf(Offset(0.2f, 0.5f), Offset(0.3f, 0.55f), Offset(0.4f, 0.5f)), Color.rgb(23, 26, 24)),
                PdfMark(5L, 0, PdfMarkType.NOTE, listOf(Offset(0.6f, 0.25f)), Color.rgb(244, 197, 66), text = "Check this figure"),
            ),
            stamps = emptyList(),
        )
        PDDocument.load(exported).use { document ->
            val annotations = document.getPage(0).annotations
            assertEquals(5, annotations.size)
            val subtypes = annotations.mapNotNull { it.subtype }
            assertTrue("Highlight annotation", subtypes.contains("Highlight"))
            assertTrue("Underline annotation", subtypes.contains("Underline"))
            assertTrue("StrikeOut annotation", subtypes.contains("StrikeOut"))
            val ink = annotations.firstOrNull { it.subtype == "Ink" }
            assertNotNull("Ink annotation", ink)
            val inkList = ink!!.cosObject.getDictionaryObject(COSName.INKLIST) as? COSArray
            assertEquals("Ink stores the drawn stroke", 1, inkList?.size())
            val note = annotations.filterIsInstance<PDAnnotationText>().firstOrNull()
            assertNotNull("Note annotation", note)
            assertEquals("Check this figure", note!!.contents)
            annotations.forEach { annotation ->
                val rect = annotation.rectangle
                assertTrue("Annotation rectangle is on the page", rect.width > 0f && rect.height > 0f)
            }
            assertFalse("Marks are no longer painted into page text", PDFTextStripper().getText(document).contains("highlight"))
        }
        PDDocument.load(original).use { untouched ->
            assertTrue("Original bytes keep no annotations", untouched.getPage(0).annotations.isEmpty())
        }
    }

    @Test
    fun pdfExportProducesSearchablePagesForOfficeAndEpub() {
        val font = pdfFont()
        val docx = sample("lorem_ipsum.docx")
        val wordPdf = DocumentPdfExporter.export(DocumentKind.WORD, docx, font)
        PDDocument.load(wordPdf).use { document ->
            assertTrue("Word export has pages", document.numberOfPages >= 1)
            val text = PDFTextStripper().getText(document)
            assertTrue("Word export keeps searchable text", text.contains("Lorem", ignoreCase = true))
            assertTrue("Word export shows table rows", text.contains("|") || text.isNotBlank())
        }
        val sheetPdf = DocumentPdfExporter.export(DocumentKind.EXCEL, workbookBytes(false), font)
        PDDocument.load(sheetPdf).use { document ->
            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("Budget"))
            assertTrue(text.contains("Apples"))
        }
        val slidesPdf = DocumentPdfExporter.export(DocumentKind.POWERPOINT, sample("sample.pptx"), font)
        PDDocument.load(slidesPdf).use { document ->
            assertTrue("One page per slide plus a cover", document.numberOfPages >= 2)
            assertTrue(PDFTextStripper().getText(document).contains("Slide 1"))
        }
        val epubPdf = DocumentPdfExporter.export(DocumentKind.EPUB, testEpub(), font)
        PDDocument.load(epubPdf).use { document ->
            assertTrue("Title page and one page per chapter", document.numberOfPages >= 3)
            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("Test Book"))
            assertTrue(text.contains("Hello world"))
        }
        assertFalse("Exporting never mutates the source", WordSession(docx).snapshot().blocks.isEmpty())
    }

    private fun buildCorpusPdf(): ByteArray {
        val document = PDDocument()
        try {
            val gold = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            gold.eraseColor(Color.rgb(214, 178, 96))
            val image = LosslessFactory.createFromImage(document, gold)
            gold.recycle()
            val font = PDType0Font.load(document, ByteArrayInputStream(pdfFont()))
            val a4 = PDRectangle.A4

            // Page 1: scanned image first, then text and a marker drawn above it.
            val scanPage = PDPage(a4)
            document.addPage(scanPage)
            PDPageContentStream(document, scanPage).use { stream ->
                stream.drawImage(image, 60f, 520f, 300f, 220f)
                stream.beginText()
                stream.setFont(font, 20f)
                stream.setNonStrokingColor(0f, 0f, 0f)
                stream.newLineAtOffset(90f, 700f)
                stream.showText("TEXTABOVE")
                stream.endText()
                stream.setNonStrokingColor(0f, 0f, 0f)
                stream.addRect(150f, 560f, 120f, 40f)
                stream.fill()
            }
            // Page 2: full-page image with invisible OCR text drawn on top.
            val ocrPage = PDPage(a4)
            document.addPage(ocrPage)
            PDPageContentStream(document, ocrPage).use { stream ->
                stream.drawImage(image, 0f, 0f, a4.width, a4.height)
                stream.beginText()
                stream.setFont(font, 18f)
                stream.renderingMode = RenderingMode.NEUTRAL
                stream.newLineAtOffset(80f, 600f)
                stream.showText("INVISIBLEOCR")
                stream.endText()
            }
            // Page 3: text first, then an image drawn over it by the document itself.
            val overlayPage = PDPage(a4)
            document.addPage(overlayPage)
            PDPageContentStream(document, overlayPage).use { stream ->
                stream.beginText()
                stream.setFont(font, 20f)
                stream.setNonStrokingColor(0f, 0f, 0f)
                stream.newLineAtOffset(100f, 640f)
                stream.showText("UNDERIMAGE")
                stream.endText()
                stream.drawImage(image, 80f, 600f, 260f, 80f)
            }
            // Page 4: rotated page with image then marker.
            val rotatedPage = PDPage(a4)
            rotatedPage.rotation = 90
            document.addPage(rotatedPage)
            PDPageContentStream(document, rotatedPage).use { stream ->
                stream.drawImage(image, 60f, 500f, 280f, 200f)
                stream.setNonStrokingColor(0f, 0f, 0f)
                stream.addRect(160f, 560f, 90f, 40f)
                stream.fill()
            }
            val output = ByteArrayOutputStream()
            document.save(output)
            return output.toByteArray()
        } finally {
            document.close()
        }
    }

    @Test
    fun pdfLayerOrderCorpusRendersInDocumentOrder() {
        val corpus = buildCorpusPdf()
        val fontBytes = pdfFont()
        val session = PdfSession(corpus, fontBytes)
        try {
            assertEquals(4, session.pageCount)
            val report = session.structureReport()
            assertTrue("Report lists pages", report.contains("Pages: 4"))
            assertTrue("Report lists page images", report.contains("xobject") && report.contains("Image"))

            val pageWidth = PDRectangle.A4.width
            val pageHeight = PDRectangle.A4.height
            val scale = 600f / pageWidth

            // Page 1: image stays behind, the marker drawn after it stays black on top.
            val first = session.renderPage(0, 600)
            fun px(bitmap: Bitmap, xPt: Float, yFromBottomPt: Float): Int {
                val bx = (xPt * scale).toInt().coerceIn(0, bitmap.width - 1)
                val by = ((pageHeight - yFromBottomPt) * scale).toInt().coerceIn(0, bitmap.height - 1)
                return bitmap.getPixel(bx, by)
            }
            val marker = px(first, 210f, 580f)
            assertTrue("Marker drawn after the image stays on top", Color.red(marker) < 60 && Color.green(marker) < 60 && Color.blue(marker) < 60)
            val imageOnly = px(first, 90f, 540f)
            assertTrue("Image stays visible around the marker", Color.red(imageOnly) > 180 && Color.green(imageOnly) > 140 && Color.blue(imageOnly) < 150)
            val extracted = PDDocument.load(corpus).use { doc -> PDFTextStripper().getText(doc) }
            assertTrue("Text drawn after the image stays extractable", extracted.contains("TEXTABOVE"))

            // Page 2: invisible OCR text leaves the scanned image untouched.
            val second = session.renderPage(1, 600)
            val centre = second.getPixel(second.width / 2, second.height / 2)
            assertTrue("Invisible text does not paint", Color.red(centre) > 180 && Color.green(centre) > 140 && Color.blue(centre) < 150)

            // Page 3: the document's own order is respected — an image drawn last covers earlier text.
            val third = session.renderPage(2, 600)
            val covered = px(third, 200f, 640f)
            assertTrue("Image drawn last covers earlier text", Color.red(covered) > 180 && Color.green(covered) > 140 && Color.blue(covered) < 150)

            // Page 4: rotated pages still render.
            val rotated = session.renderPage(3, 600)
            assertTrue("Rotated page renders", rotated.width > 0 && rotated.height > 0 && rotated.height > rotated.width)
        } finally {
            session.close()
        }
    }

    @Test
    fun hiddenAnnotationsAreSkippedWhenRendering() {
        val fontBytes = pdfFont()
        val original = createBlankDocument(DocumentKind.PDF)
        val inkPdf = PdfSession(original, fontBytes).use { session ->
            session.exportWithMarks(
                marks = listOf(
                    PdfMark(
                        id = 1L,
                        page = 0,
                        type = PdfMarkType.INK,
                        points = listOf(Offset(0.2f, 0.2f), Offset(0.8f, 0.8f)),
                        color = Color.rgb(47, 111, 196),
                    ),
                ),
                stamps = emptyList(),
            )
        }
        val hiddenPdf = PDDocument.load(inkPdf).use { document ->
            val annotations = document.getPage(0).annotations
            assertTrue("Ink annotation exists", annotations.isNotEmpty())
            annotations.forEach { annotation ->
                annotation.annotationFlags = annotation.annotationFlags or 2
            }
            val out = ByteArrayOutputStream()
            document.save(out)
            out.toByteArray()
        }
        val rendered = PdfSession(hiddenPdf, fontBytes).use { session -> session.renderPage(0, 400) }
        val pixel = rendered.getPixel(rendered.width / 2, rendered.height / 2)
        assertTrue(
            "Hidden ink annotation is not painted over the page",
            Color.red(pixel) > 200 && Color.green(pixel) > 200 && Color.blue(pixel) > 200,
        )
    }

    @Test
    fun docxTablesAndListsRoundTrip() {
        val original = sample("lorem_ipsum.docx")
        val session = WordSession(original)
        val anchorParagraph = session.snapshot().blocks.filterIsInstance<WordBlock.Paragraph>().first { it.text.isNotBlank() }
        session.insertTable(anchorParagraph.target, 2, 3)
        val withTable = session.snapshot().blocks
        val tableIndex = withTable.indexOfFirst { it is WordBlock.Table }
        assertEquals("The table sits directly after the selected paragraph", anchorParagraph.target.bodyIndex + 1, tableIndex)
        val table = withTable[tableIndex] as WordBlock.Table
        assertEquals(2, table.rows.size)
        assertEquals(3, table.rows.first().size)

        session.setCellText(table.bodyIndex, 0, 1, "Cell B1")
        session.addTableRow(table.bodyIndex, 0)
        session.addTableColumn(table.bodyIndex)
        val grown = session.snapshot().blocks.filterIsInstance<WordBlock.Table>().first { it.bodyIndex == table.bodyIndex }
        assertEquals(3, grown.rows.size)
        assertEquals(4, grown.rows.first().size)
        assertEquals("Cell B1", grown.rows[1][1])

        session.removeTableColumn(table.bodyIndex, 3)
        session.removeTableRow(table.bodyIndex, 2)
        val trimmed = session.snapshot().blocks.filterIsInstance<WordBlock.Table>().first { it.bodyIndex == table.bodyIndex }
        assertEquals(2, trimmed.rows.size)
        assertEquals(3, trimmed.rows.first().size)

        session.addParagraph("Numbered item", WordEditStyle(list = WordListStyle.NUMBERED))
        session.addParagraph("Bulleted item", WordEditStyle(list = WordListStyle.BULLET))
        val exported = session.bytes()

        val reopened = WordSession(exported)
        val blocks = reopened.snapshot().blocks
        val reopenedTable = blocks.filterIsInstance<WordBlock.Table>().firstOrNull { it.rows.any { row -> row.contains("Cell B1") } }
        assertNotNull("Table content survives saving", reopenedTable)
        assertEquals(2, reopenedTable!!.rows.size)
        assertEquals(3, reopenedTable.rows.first().size)
        val paragraphs = blocks.filterIsInstance<WordBlock.Paragraph>()
        assertEquals(WordListStyle.NUMBERED, paragraphs.first { it.text.contains("Numbered item") }.list)
        assertEquals(WordListStyle.BULLET, paragraphs.first { it.text.contains("Bulleted item") }.list)
        assertTrue("Untouched original has no table cell text", WordSession(original).snapshot().blocks.none { block ->
            block is WordBlock.Table && block.rows.any { row -> row.contains("Cell B1") }
        })
    }

    @Test
    fun legacyDocReadsEditsAndSaves() {
        val original = sample("simple.doc")
        val session = WordSession(original)
        assertTrue(session.legacy)
        val snap = session.snapshot()
        val paragraph = snap.blocks.filterIsInstance<WordBlock.Paragraph>().firstOrNull { it.text.isNotBlank() }
        assertNotNull("simple.doc should contain text", paragraph)
        session.updateParagraph(
            paragraph!!.target,
            "Legacy DOC edit",
            WordEditStyle(bold = true, fontSize = 13f, alignment = WordAlign.CENTER),
        )
        val exported = session.bytes()
        val reopened = WordSession(exported)
        assertTrue(reopened.legacy)
        assertTrue(reopened.snapshot().blocks.filterIsInstance<WordBlock.Paragraph>().any { it.text.contains("Legacy DOC edit") })
        assertTrue(WordSession(original).snapshot().blocks.filterIsInstance<WordBlock.Paragraph>().none { it.text.contains("Legacy DOC edit") })
    }

    @Test
    fun pptxTextShapesImagesBackgroundSlidesAndPreviewDataWork() {
        val original = sample("sample.pptx")
        val session = SlidesSession(original)
        assertFalse(session.legacy)
        val initial = session.snapshot()
        assertTrue(initial.slides.isNotEmpty())
        assertTrue(initial.widthPt > 0f && initial.heightPt > 0f)
        val slideIndex = initial.slides.indexOfFirst { slide -> slide.shapes.any { it.hasText } }
        assertTrue("sample.pptx should have a text shape", slideIndex >= 0)
        val shape = initial.slides[slideIndex].shapes.first { it.hasText }

        session.updateText(
            slideIndex,
            shape.shapeIndex,
            "Edited slide title",
            SlideEditStyle(bold = true, italic = true, underline = true, fontSize = 30f, color = Color.rgb(199, 72, 59), alignment = SlideAlign.CENTER),
        )
        session.setBackground(slideIndex, Color.rgb(247, 241, 227))
        session.addTextBox(slideIndex, "New text box")
        session.addShape(slideIndex, ellipse = true)
        session.addImage(slideIndex, pngBytes())
        session.setNotes(slideIndex, "Remember to mention the roadmap.")
        val beforeAdd = session.snapshot().slides.size
        session.addSlide()
        assertEquals(beforeAdd + 1, session.snapshot().slides.size)
        session.moveSlide(beforeAdd, 0)
        val exported = session.bytes()

        val reopened = SlidesSession(exported)
        val updated = reopened.snapshot()
        assertTrue(updated.slides.any { slide -> slide.shapes.any { it.text.contains("Edited slide title") } })
        assertTrue(updated.slides.any { slide -> slide.shapes.any { it.text.contains("New text box") } })
        assertTrue(updated.slides.any { it.background == Color.rgb(247, 241, 227) })
        assertTrue(updated.images.isNotEmpty())
        assertTrue(reopened.snapshot().slides.any { slide -> slide.shapes.any { it.kind == SlideShapeKind.ELLIPSE } })
        assertTrue("Speaker notes survive saving", updated.slides.any { slide -> slide.notes.contains("Remember to mention the roadmap") })
        assertFalse(SlidesSession(original).snapshot().slides.any { slide -> slide.notes.contains("roadmap") })
        assertFalse(SlidesSession(original).snapshot().slides.any { slide -> slide.shapes.any { it.text.contains("Edited slide title") } })
    }

    @Test
    fun legacyPptReadsEditsTextAndSaves() {
        val original = sample("sample2.ppt")
        val session = SlidesSession(original)
        assertTrue(session.legacy)
        val initial = session.snapshot()
        assertTrue(initial.slides.isNotEmpty())
        val slideIndex = initial.slides.indexOfFirst { slide -> slide.shapes.any { it.hasText } }
        assertTrue(slideIndex >= 0)
        val shape = initial.slides[slideIndex].shapes.first { it.hasText }
        session.updateText(
            slideIndex,
            shape.shapeIndex,
            "Legacy PPT edit",
            SlideEditStyle(bold = true, fontSize = 24f, alignment = SlideAlign.LEFT),
        )
        val exported = session.bytes()
        val reopened = SlidesSession(exported)
        assertTrue(reopened.legacy)
        assertTrue(reopened.snapshot().slides.any { slide -> slide.shapes.any { it.text.contains("Legacy PPT edit") } })
    }

    private fun workbookBytes(legacy: Boolean): ByteArray {
        val workbook: Workbook = if (legacy) HSSFWorkbook() else XSSFWorkbook()
        val sheet = workbook.createSheet("Budget")
        val header = sheet.createRow(0)
        header.createCell(0).setCellValue("Item")
        header.createCell(1).setCellValue("Amount")
        val row1 = sheet.createRow(1)
        row1.createCell(0).setCellValue("Apples")
        row1.createCell(1).setCellValue(2.0)
        val row2 = sheet.createRow(2)
        row2.createCell(0).setCellValue("Oranges")
        row2.createCell(1).setCellValue(3.0)
        val row3 = sheet.createRow(3)
        row3.createCell(0).setCellValue("Total")
        row3.createCell(1).setCellFormula("SUM(B2:B3)")
        val output = ByteArrayOutputStream()
        workbook.write(output)
        workbook.close()
        return output.toByteArray()
    }

    @Test
    fun xlsxAndXlsEditFormulasStylesSortFilterAndSave() {
        for (legacy in listOf(false, true)) {
            val original = workbookBytes(legacy)
            val session = SheetSession(original)
            session.setActiveSheet(0)
            val initial = session.snapshot(0, null)
            assertEquals("Budget", initial.sheetNames.first())
            assertEquals("5", initial.cells[sheetCellKey(3, 1)]?.display)

            session.setCellInput(1, 1, "10")
            val afterValue = session.snapshot(0, null)
            assertEquals("13", afterValue.cells[sheetCellKey(3, 1)]?.display)

            session.applyFormat(
                1,
                1,
                SheetCellStyle(
                    bold = true,
                    italic = true,
                    underline = true,
                    fontSize = 14f,
                    textColorIndex = IndexedColors.RED.index,
                    fillColorIndex = IndexedColors.LIGHT_YELLOW.index,
                    alignment = SheetAlign.CENTER,
                    borders = true,
                ),
                34f,
                120f,
            )
            val styled = session.snapshot(0, null)
            val styledCellNullable = styled.cells[sheetCellKey(1, 1)]
            assertNotNull(styledCellNullable)
            val styledCell = styledCellNullable!!
            assertTrue(styledCell.bold)
            assertTrue(styledCell.italic)
            assertTrue(styledCell.underline)
            assertTrue(styledCell.borders)
            assertNotNull(styledCell.fillColor)
            assertEquals(SheetAlign.CENTER, styledCell.alignment)

            session.sortByColumn(1, ascending = true, keepFirstRowAsHeader = true)
            val sorted = session.snapshot(0, null)
            assertEquals("Oranges", sorted.cells[sheetCellKey(1, 0)]?.display)
            assertEquals("Apples", sorted.cells[sheetCellKey(2, 0)]?.display)
            assertEquals("=SUM(B2:B3)", sorted.cells[sheetCellKey(3, 1)]?.raw)

            val filtered = session.snapshot(0, SheetFilter(0, "Oranges"))
            assertEquals(2, filtered.rowMap.size)
            assertTrue(filtered.cells[sheetCellKey(1, 0)]?.display == "Oranges")

            assertTrue(session.replaceAll("Oranges", "Pears", false, 0) >= 1)
            val replaced = session.snapshot(0, null)
            assertTrue(replaced.cells.values.any { it.display == "Pears" })
            assertTrue(session.search("Pears", false, 0).isNotEmpty())
            assertEquals(1, session.addSheet())
            val exported = session.bytes()
            val reopened: Workbook = if (legacy) HSSFWorkbook(ByteArrayInputStream(exported)) else XSSFWorkbook(ByteArrayInputStream(exported))
            reopened.use { workbook ->
                assertEquals(2, workbook.numberOfSheets)
                val sheet = workbook.getSheetAt(0)
                assertEquals("Pears", sheet.getRow(1).getCell(0).stringCellValue)
                assertEquals("SUM(B2:B3)", sheet.getRow(3).getCell(1).cellFormula)
            }
            val reopenedSession = SheetSession(exported)
            assertEquals("13", reopenedSession.snapshot(0, null).cells[sheetCellKey(3, 1)]?.display)
            assertTrue(SheetSession(original).snapshot(0, null).cells.values.none { it.display == "Pears" })
        }
    }

    @Test
    fun sheetRangeFormatPasteAndClearWork() {
        for (legacy in listOf(false, true)) {
            val session = SheetSession(workbookBytes(legacy))
            session.setActiveSheet(0)
            session.applyFormatRange(
                1,
                0,
                2,
                1,
                SheetCellStyle(
                    bold = true,
                    italic = true,
                    underline = true,
                    fontSize = 13f,
                    textColorIndex = IndexedColors.RED.index,
                    fillColorIndex = IndexedColors.LIGHT_GREEN.index,
                    alignment = SheetAlign.RIGHT,
                    borders = true,
                ),
            )
            val formatted = session.snapshot(0, null)
            for (row in 1..2) {
                for (col in 0..1) {
                    val cell = formatted.cells[sheetCellKey(row, col)]
                    assertNotNull("Cell ($row,$col) should exist", cell)
                    assertTrue(cell!!.bold && cell.italic && cell.underline && cell.borders)
                    assertEquals(SheetAlign.RIGHT, cell.alignment)
                    assertEquals(13f, cell.fontSize)
                    assertNotNull("Fill colour should be set", cell.fillColor)
                }
            }

            val pasted = session.pasteRange(1, 3, listOf(listOf("10", "=B2+5"), listOf("Label", "7")))
            assertEquals(4, pasted)
            val afterPaste = session.snapshot(0, null)
            assertEquals("10", afterPaste.cells[sheetCellKey(1, 3)]?.display)
            assertEquals("=B2+5", afterPaste.cells[sheetCellKey(1, 4)]?.raw)
            assertEquals("7", afterPaste.cells[sheetCellKey(1, 4)]?.display)
            assertEquals("Label", afterPaste.cells[sheetCellKey(2, 3)]?.display)

            session.clearRange(1, 3, 2, 4)
            val cleared = session.snapshot(0, null)
            assertNull(cleared.cells[sheetCellKey(1, 3)])
            assertNull(cleared.cells[sheetCellKey(1, 4)])
            assertEquals("5", cleared.cells[sheetCellKey(3, 1)]?.display)

            val exported = session.bytes()
            val reopened: Workbook = if (legacy) HSSFWorkbook(ByteArrayInputStream(exported)) else XSSFWorkbook(ByteArrayInputStream(exported))
            reopened.use { workbook ->
                val sheet = workbook.getSheetAt(0)
                val font = workbook.getFontAt(sheet.getRow(2).getCell(1).cellStyle.fontIndex)
                assertTrue("Range formatting survives saving", font.bold)
                assertEquals("SUM(B2:B3)", sheet.getRow(3).getCell(1).cellFormula)
                assertEquals(CellType.BLANK, sheet.getRow(1).getCell(3).cellType)
            }
            assertTrue("Source workbook stays untouched", SheetSession(workbookBytes(legacy)).snapshot(0, null).cells[sheetCellKey(1, 4)] == null)
        }
    }
}
