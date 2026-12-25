package com.luciddocs.app

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.ByteArrayOutputStream

/** Creates genuinely valid blank documents with the same engines used by the editors. */
fun createBlankDocument(kind: DocumentKind): ByteArray = when (kind) {
    DocumentKind.PDF -> ByteArrayOutputStream().also { out ->
        PDDocument().use { doc ->
            doc.addPage(PDPage(PDRectangle.A4))
            doc.save(out)
        }
    }.toByteArray()

    DocumentKind.WORD -> ByteArrayOutputStream().also { out ->
        XWPFDocument().use { doc ->
            doc.createParagraph()
            doc.write(out)
        }
    }.toByteArray()

    DocumentKind.EXCEL -> ByteArrayOutputStream().also { out ->
        XSSFWorkbook().use { workbook ->
            workbook.createSheet("Sheet1")
            workbook.write(out)
        }
    }.toByteArray()

    DocumentKind.POWERPOINT -> ByteArrayOutputStream().also { out ->
        XMLSlideShow().use { show ->
            show.createSlide()
            show.write(out)
        }
    }.toByteArray()

    DocumentKind.EPUB -> error("Blank EPUB creation is not supported.")
}

fun blankDocumentName(kind: DocumentKind): String = when (kind) {
    DocumentKind.PDF -> "Untitled.pdf"
    DocumentKind.EPUB -> "Untitled.epub"
    DocumentKind.WORD -> "Untitled.docx"
    DocumentKind.POWERPOINT -> "Untitled.pptx"
    DocumentKind.EXCEL -> "Untitled.xlsx"
}
