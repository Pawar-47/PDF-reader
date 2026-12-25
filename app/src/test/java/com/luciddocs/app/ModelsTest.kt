package com.luciddocs.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelsTest {
    @Test
    fun documentKindsAreDetectedByExtensionAndMime() {
        assertEquals(DocumentKind.PDF, DocumentKind.from("report.pdf", "application/pdf"))
        assertEquals(DocumentKind.EPUB, DocumentKind.from("book.epub", null))
        assertEquals(DocumentKind.WORD, DocumentKind.from("letter.docx", null))
        assertEquals(DocumentKind.WORD, DocumentKind.from("old.doc", null))
        assertEquals(DocumentKind.POWERPOINT, DocumentKind.from("deck.pptx", null))
        assertEquals(DocumentKind.POWERPOINT, DocumentKind.from("old.ppt", null))
        assertEquals(DocumentKind.EXCEL, DocumentKind.from("budget.xlsx", null))
        assertEquals(DocumentKind.EXCEL, DocumentKind.from("budget.xls", null))
        assertEquals(DocumentKind.WORD, DocumentKind.from("no-extension", "application/msword"))
        assertNull(DocumentKind.from("notes.txt", "text/plain"))
    }

    @Test
    fun sheetColumnLabelsMatchSpreadsheetNames() {
        assertEquals("A", sheetColumnLabel(0))
        assertEquals("Z", sheetColumnLabel(25))
        assertEquals("AA", sheetColumnLabel(26))
        assertEquals("AB", sheetColumnLabel(27))
        assertEquals("AZ", sheetColumnLabel(51))
        assertEquals("BA", sheetColumnLabel(52))
    }

    @Test
    fun cellNamesUseExcelNotation() {
        assertEquals("A1", sheetCellName(0, 0))
        assertEquals("B3", sheetCellName(2, 1))
        assertEquals("AA10", sheetCellName(9, 26))
    }
}
