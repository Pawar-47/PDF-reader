package com.luciddocs.app

import androidx.compose.runtime.Composable

@Composable
fun DocumentRoute(
    doc: DocEntry,
    repo: LibraryStore,
    onBack: () -> Unit,
) {
    when (doc.kind) {
        DocumentKind.PDF -> PdfScreen(doc, repo, onBack)
        DocumentKind.EPUB -> EpubScreen(doc, repo, onBack)
        DocumentKind.WORD -> WordScreen(doc, repo, onBack)
        DocumentKind.POWERPOINT -> SlidesScreen(doc, repo, onBack)
        DocumentKind.EXCEL -> SheetsScreen(doc, repo, onBack)
    }
}
