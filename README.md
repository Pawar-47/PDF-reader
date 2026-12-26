# Lucid Docs

A premium, fully offline Android document reader and editor for PDF, EPUB, Word, PowerPoint and Excel files. Built with Kotlin, Jetpack Compose and Apache POI, with a clean blue-on-pearl visual identity, frosted glass surfaces, ClearBoost-inspired atmospheric depth and original vector document artwork.

The app requests **no internet permission**. Every document is parsed, rendered, edited and saved on the device. Originals are never silently overwritten.

## Download

Every push to `main` builds the app in GitHub Actions:

1. Open the [Actions tab](https://github.com/Pawar-47/Lucid-Docs/actions/workflows/android.yml).
2. Pick the latest successful `Android CI` run.
3. Download `lucid-docs-release-apk` for the optimised, R8-minified build — this is the one to install for everyday use, since it scrolls and opens documents noticeably faster than a debug build — or `lucid-docs-debug-apk` for a debuggable build. Both install on Android 8.0+ (API 26+) and are signed with the CI debug key, so uninstall the old copy before switching between them.

## What is implemented

| Format | Reading | Editing |
| --- | --- | --- |
| PDF | Page-fit rendering with lazy bitmaps, page navigation, pinch-to-zoom (1×–4×) with panning and a 200% toggle, text extraction and selectable/copyable page text, offline search | Ink, highlighter, underline, strikethrough, signature, sticky notes and text stamps with an embedded Unicode font, image insertion; annotation list to jump to, edit or delete marks; fill text/checkbox/list form fields; rotate, reorder, delete, insert blank pages, merge another PDF, extract a page |
| EPUB | EPUB 2/3 package parsing, spine chapters, EPUB3 nav and EPUB2 NCX contents, images, inline chapter typography, progress, bookmarks, offline search | Publication title/author/language, find-and-replace in chapter text nodes, and a chapter editor for paragraphs, headings (H1–H3), bulleted/numbered lists, bold, italic and underline written back as clean XHTML; untouched entries are copied byte-for-byte into the rebuilt container |
| DOCX | Paragraphs, run formatting, headings, lists, tables, inline images | Edit paragraph text and formatting (bold, italic, underline, strikethrough, size, colour, alignment, headings), real Word bulleted and numbered lists with numbering definitions, insert tables after the selected paragraph and add/remove rows and columns, table cells, add/delete paragraphs, insert images, find-and-replace, save as DOCX |
| DOC | Paragraph text, run formatting, headings/lists where present, images preserved | Edit existing paragraph text/formatting/alignment/lists as typed prefixes, delete paragraphs, find-and-replace, save as DOC |
| PPTX | Slides, text boxes and shapes, fill/line colours, pictures, background, 16:9/4:3 aspect, live bottom thumbnail strip, speaker notes | Edit text and run formatting, backgrounds, add text boxes/rectangles/ellipses/pictures, add/delete/reorder slides (buttons or long-press drag in the strip), edit speaker notes, full-screen presenter preview with optional notes overlay, save as PPTX |
| PPT | Slide text, run formatting, pictures (flow layout), backgrounds, slide organisation, thumbnail strip, existing speaker notes | Edit existing text boxes and formatting, change background, add blank slides, delete/reorder slides, edit notes that already exist on a slide, save as PPT, full-screen preview |
| XLSX / XLS | Virtualised spreadsheet grid with pan, frozen headers, multiple worksheets, formatted values, formulas evaluated offline | Cell values/formulas with recalculation, bold/italic/underline/strikethrough, font size, portable indexed text/fill colours, alignment, wrap, borders, row height, column width, drag to select a rectangular range with copy/cut/paste/clear and range-wide formatting, sorting, view-only filtering, add worksheet, search/replace across sheet or workbook, save |

### Export as PDF

Word, PowerPoint, Excel and EPUB documents can be exported to PDF on-device from each editor's ⋮ menu, then saved through the system picker or shared. The output is laid out with PDFBox and the embedded Unicode font, so its text is searchable. Complex layouts, columns, images, charts, shapes and exact page breaks are approximated: Word tables become text rows, slides become one text-only page each (with speaker notes), spreadsheets become readable rows per worksheet and EPUB images become placeholders.

### Library and file management

- Storage Access Framework picker, open from other apps (`VIEW`/`SEND`), folder browsing via a user-selected SAF tree with search and per-format filters, recent files, favourites, rename, delete working copy, share and **Save a copy…**.
- Each imported file is copied into app-private storage; edits are saved to that working copy first. The original file is never modified. **Save a copy…** uses Android's document picker and never overwrites silently.
- Blank PDF, DOCX, PPTX and XLSX creation under **Tools**.
- Encrypted PDFs and DRM-protected EPUBs are reported clearly when they cannot be opened.

### Interface

- Cool pearl canvas with subtle atmospheric light folds, frosted white glass cards with hairline specular borders, deep-navy ink and one confident blue accent; colour-coded vector badges for each format; a separate obsidian-navy dark theme, all driven by shared colour, spacing, shape and typography tokens.
- Home mirrors the reference layout: brand row with theme toggle and settings gear, pill search, mountain-lake hero banner (“Your Documents. Your Control.”), Recent Files rows with format-coloured accent stripes, Quick Access format chips for the five formats, favourites rail, blue floating action button and a floating glass bottom navigation capsule.
- Fixed toolbars per editor: PDF uses Annotate / Highlight / Draw / Text / More with a contextual ink-colour strip and a Page Management action sheet; Word gains a floating glass bold/italic/underline/strikethrough/alignment/list bar for the selected paragraph on a page-like document surface; Sheets has an fx formula bar, Excel-green selection and save/edit top actions; Slides uses a left numbered thumbnail rail with reorder and a visible Speaker Notes card; EPUB shows a glass chapter-progress slider with a quick night/paper toggle.

## Honest compatibility notes

This is a practical offline editor, not a replacement for the full Microsoft Office or Adobe engines:

- Office files are edited through Apache POI. Unknown parts (charts, macros, SmartArt, animations, embedded objects, custom themes) are preserved when untouched but are not editable in Lucid Docs.
- Fonts not installed on the phone may reflow visually compared with desktop Word or PowerPoint. Slide layout is rendered by Lucid Docs' own Compose canvas, not PowerPoint's layout engine.
- Legacy `.doc` editing keeps the existing paragraph structure; tables, images and real numbering definitions are `.docx`-only (legacy lists are written as typed prefixes). Legacy `.ppt` renders text and pictures in a readable flow and cannot add new positioned shapes; its speaker notes can be edited where the slide already has a notes slide, while `.pptx` can create and edit notes for every slide.
- PDF highlights, underlines, strikethroughs, ink strokes and sticky notes are stored as real PDF annotation objects, so other PDF readers list and show them; text stamps, signatures and images are painted into the page content so they survive saving without duplicating. Digital-signature fields and XFA-only forms are not signed/rewritten. Encrypted PDFs require the password to be removed first. Pages render in document order (images stay behind or above text exactly as the PDF defines) and annotations flagged hidden, invisible or NoView are skipped while previewing, the way screen viewers behave; "Copy structure report" in the PDF menu copies a short summary of layers, image masks, blend modes and annotations for diagnosing difficult scans.
- Excel support covers the common cell-editing workflow; advanced conditional formatting, data validation, pivot tables, sparklines and chart editing are preserved but not editable. Range operations format up to 600 cells at once and clipboard paste uses tab-separated text. Sorting moves formulas and styles as written; relative references inside moved formulas are not rewritten. Filtering is a view and does not hide rows in the saved file.
- The XLS/XLSX colour picker uses Excel's portable indexed palette for cross-format compatibility.
- The EPUB chapter editor replaces the chapter body with the edited blocks; inline images keep their original files, while unusual nested markup inside a chapter is flattened to paragraphs, headings, lists and images.
- Export as PDF is an approximation for sharing and printing, not a pixel-accurate layout engine: images, shapes, chart graphics and multi-column layouts are simplified or replaced with text, and pagination is Lucid Docs' own.

## Architecture

Single Android module, intentionally compact:

- `MainActivity.kt` / `AppRoot.kt` – edge-to-edge Compose entry, navigation and incoming intents.
- `Models.kt` / `LibraryStore.kt` – format detection, private working copies, recents, favourites, bookmarks and preferences.
- `Theme.kt` / `CommonUi.kt` / `LucidArtwork.kt` – design tokens, frosted glass components, atmospheric backdrop, hero artwork, editor scaffold and the shared safe save/share workflow.
- `MainScreens.kt` – Home, Recent, Files, Tools and Settings with compact bottom navigation and an expanded navigation rail.
- `PdfEngine.kt` / `PdfScreen.kt` – PDFBox-Android engine and editor.
- `EpubEngine.kt` / `EpubScreen.kt` – offline EPUB parser/editor and reader UI.
- `WordEngine.kt` / `WordScreen.kt` – XWPF/HWPF engine and editor.
- `SlidesEngine.kt` / `SlidesScreen.kt` – XSLF/HSLF engine, canvas renderer, organizer and presenter.
- `SheetsEngine.kt` / `SheetsScreen.kt` – HSSF/XSSF engine and virtualised spreadsheet grid.
- `BlankDocs.kt` – blank document creation using the real engines.
- `ExportPdf.kt` – approximate PDF layout and export for Word, PowerPoint, Excel and EPUB.

All document processing runs off the main thread. PDF pages render lazily one at a time; spreadsheets use a bounded, virtualised viewport; EPUB and Office snapshots are bounded to protect memory on large files.

## Build and test

Requirements: JDK 17, Android SDK 35, Gradle 8.9 (CI uses `gradle/actions/setup-gradle`; no wrapper JAR is checked in).

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
gradle :app:connectedDebugAndroidTest   # requires a device or emulator
```

CI runs the debug and release builds, unit tests and Android lint on every push. The instrumented tests run on an Android 14 emulator on demand only — start the workflow manually from the Actions tab, or add `[emu]` to a commit message (for example `Fix cell colour [emu]`) for a final full verification. That emulator run reports any failing test as an annotation on the commit and publishes light and dark screenshots of the main screens to the `ci/screenshots` branch. The instrumented suite exercises real PDF, EPUB, DOCX, DOC, PPTX, PPT, XLSX and XLS creation/editing/saving round trips, PDF annotation objects, Word tables and numbering, spreadsheet ranges, slide notes, EPUB chapter rewriting, PDF export and a Compose launch smoke test.

Sample DOC/PPTX/PPT/DOCX fixtures in `app/src/androidTest/assets/samples` come from the Apache POI Android port's test resources. XLSX/XLS, PDF and EPUB test files are generated in the tests themselves.

## Third-party components

- Apache POI 5.2.5 Android port (`poishadow-all.jar` from centic9/poi-on-android) – Apache License 2.0.
- PDFBox-Android 2.0.27.0 (`com.tom-roush:pdfbox-android`) – Apache License 2.0.
- jsoup 1.18.3 – MIT License.
- AndroidX / Jetpack Compose / Material 3 – Apache License 2.0.
- Noto Sans Regular (used for embedded PDF text stamps) – SIL Open Font License 1.1, licence included at `app/src/main/assets/fonts/NotoSans-OFL.txt`.

Lucid Docs is an original interface. It does not use Samsung or Apple proprietary icons, fonts, assets or branding. The app icon and brand artwork are original, drawn as vectors in `docs/icon.svg` and `app/src/main/res/drawable/ic_launcher_foreground.xml`. The visual reskin roadmap is kept in `docs/RESKIN_ROADMAP.md`.
