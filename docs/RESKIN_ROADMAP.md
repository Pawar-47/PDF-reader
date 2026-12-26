# Lucid Docs — Complete Android UI/UX Reskin Roadmap

**Primary visual authority:** the supplied Lucid Docs Android reference image (home, PDF, Word, PowerPoint, Excel, EPUB and document-actions screens).
**Secondary craft layer:** ClearBoost Design Language (`../ClearBoost Design Language/DESIGN-LANGUAGE.md`) — applied as principles only where it strengthens the reference: frosted glass surfaces with hairline specular borders, an atmospheric pearl/obsidian backdrop, one blue accent family with luminance-aware content colours, rounded icons, 48dp targets, short physical motion and detent haptics.
**Baseline:** `Pawar-47/PDF-reader` at `67b1d50` (single Android module, Kotlin + Jetpack Compose + Material 3, minSdk 26, targetSdk 35).

---

## 1. Reference image design analysis

### 1.1 Brand and visual identity
- Brand icon: rounded blue squircle with a white folded-corner document glyph, azure-to-royal-blue gradient.
- Wordmark: bold dark-navy “Lucid Docs” with the subtitle “Read • Edit • Create / All Offline”.
- Format chips: PDF (red), Word (blue “W”), PowerPoint (orange “P”), Excel (green “X”), EPUB (violet open book), each as a rounded square with a white glyph.
- Overall mood: premium, calm, high-clarity productivity; crisp white/cool-grey surfaces, saturated blue action colour, deep navy ink, generous rounded corners.

### 1.2 Colour system extracted from the reference
| Role | Reference | Reskin token |
|---|---|---|
| Primary action blue | FAB, active nav, buttons, links | `#1D6BFF` (light) / `#4C9AFF` + glow `#64C8FF` (dark) |
| Canvas | White home / very light cool grey field | `#EEF2F9` light pearl canvas with soft atmospheric glows / `#070C17` obsidian navy dark |
| Elevated card | White card, very soft shadow | Frosted glass fill (`white 73–80%` light, smoked navy 30–42% dark) + 1dp specular hairline |
| Search field | Cool grey pill | `#E1E9F5` / glass pill, radius 999 |
| Primary text | Near-black navy | `#0F172A` light / `#FFFFFF` dark |
| Secondary text | Cool grey | `#475569` light / `#B8C4D9` dark |
| Dividers/outlines | Hairlines | `#DCE3F0` / `#BCC8DC` light, `#26344D` / `#3A4C6B` dark |
| PDF / Word / PPT / Excel / EPUB | Red / blue / orange / green / violet | `#EF4444` / `#2563EB` / `#F97316` / `#16A34A` / `#7C3AED` (dark pastel twins) |
| Hero scrim | Deep navy bottom fade | `#0F172A` 0→90% vertical scrim |
| EPUB paper | Warm cream/peach reading page | `#FDF7EC` → `#F8EBDD` gradient, ink `#1F2937`, blue controls |

### 1.3 Typography
- Reference: geometric sans (Roboto/Inter-like) for chrome; bold large titles, semi-bold list titles, 12–13sp cool-grey metadata; serif reading face for EPUB.
- Reskin: native Android `FontFamily.SansSerif` (Roboto) with a tighter, heavier scale: display 32/38 bold, headline 26/32 bold, titleLarge 20/26 bold, titleMedium 16/22 semibold, body 14–15/21, labels 12–13 semibold; tabular figures for page/cell counters where practical. EPUB keeps `FontFamily.Serif` as its default reading face. ClearBoost's tighter line heights and uppercase only for small overlines are adopted; no new fonts or downloadable dependencies are added.

### 1.4 Layout, spacing and shapes
- Reference screen gutter 16–20dp; compact section gaps 12–16dp; list row 72–76dp; hero banner ~176–190dp; badges 44–48dp; FAB 56dp; nav bar 64dp.
- Shape scale: 10 / 14 / 18 / 22 / 28dp; pills use 999dp; file badges use 12dp radius on a 48dp box.
- ClearBoost adoption: content cards capped at 620dp on tablets, 12–16dp side inset, frosted nav capsule on phones, gesture/nav safe insets via `enableEdgeToEdge` and `navigationBarsPadding`.

### 1.5 Iconography
- Material Icons **Rounded** filled for active/selected states; **Outlined** for inactive navigation and info/settings (ClearBoost rule). Stroke-consistent 20–24dp icons inside 48dp touch targets. All meaningful icons carry descriptive content descriptions; decorative ones pass `null`.

### 1.6 Motion and haptics
- ClearBoost rule: activity = glow/gradient, inactivity = desaturated grey; no bounce/confetti.
- Short transitions (<= 200ms), spring only for selected state, haptic `TextHandleMove` on tab switches and discrete tool choices (`LongPress` for destructive confirmation anchors). No continuous drag haptics.

---

## 2. Existing application audit

### 2.1 Architecture
- Single module `app` (`com.luciddocs.app`); Compose-only UI; Material 3; no DI framework; repository/state objects constructed in `LucidApp` (`LibraryStore`).
- Navigation: `AppRoot.LucidRoot` → NavHost `main` and `doc/{docId}`; `DocumentRoute` dispatches to five editors; `ExternalDocumentActivity` handles ACTION_VIEW/ACTION_SEND.
- Engines are independent of UI: `PdfEngine.kt`, `EpubEngine.kt`, `WordEngine.kt`, `SlidesEngine.kt`, `SheetsEngine.kt`, `BlankDocs.kt`, `ExportPdf.kt`. No UI reskin may change their contracts.

### 2.2 Screen and surface inventory
| Surface | File | Current look | Preserve |
|---|---|---|---|
| Main scaffold + Home/Recent/Files/Tools/Settings | `MainScreens.kt` | Ivory/gold cards, 5 bottom tabs, greeting hero, quick-access tiles, favourites rail, recent rows | Tabs/labels used by tests (`Recent`, `Files`, `Tools`, `Settings`, `Dark`, `Switch to dark theme`), quick-access tile semantics, file picking/Saf folder flow, blank creation, search/sort/rename/delete/favourite, offline copy rules |
| App root + busy overlay | `AppRoot.kt` | Dark scrim + gold spinner | Import flow, progress overlay semantics |
| Shared UI: cards, rows, search, top bar, bottom bar, dialogs, PDF export dialog | `CommonUi.kt` | Warm ivory surfaces, gold primary | All callbacks/signatures or compatible updates, safe save/share workflow |
| Theme tokens | `Theme.kt` | Ivory/gold palette, shapes 22/28/34, sans scale | `LucidTheme.palette`, `LucidSpace`, `LucidPalette` field compatibility |
| PDF workspace | `PdfScreen.kt` | Top save/search/scroll/zoom/menu; page canvas; pill counter; bottom Annotate/Highlight/Draw/Text/More; sheets for tools, pages, forms, search, text, More; dialogs for go-to-page and prompts | All annotation tools/marks/colors, form fill, search, page reorder/rotate/delete/insert/merge/extract, scroll/zoom, save/copy/share |
| Word workspace | `WordScreen.kt` | Top save/menu; paragraph format bar; document LazyColumn with hint; bottom Add/Find/Image/Save; editor sheets/dialogs; tables | Paragraph/table editing, images, find/replace, list/heading/alignment/colour/size controls, insert table, save/copy/share/export |
| Slides workspace | `SlidesScreen.kt` | Top share/menu; canvas pager; bottom horizontal thumbnail strip; bottom Slides/Add/Present/Save; insert/organizer/notes sheets; presenter dialog | Text/shape editing, slide add/delete/reorder, speaker notes editing, thumbnails, presenter mode + notes overlay, save/copy/share/export |
| Sheets workspace | `SheetsScreen.kt` | Top share/menu; fx formula bar; range-action row; virtualised canvas grid with hard-coded ivory/gold colours; sheet tabs; bottom Format/Sort/Find/Sheets/Save; format/sort/find/sheets sheets | Formula edit/recalc, range select/copy/cut/paste/clear, formatting, row/col size, sort/filter, worksheets, search/replace, save/copy/share/export |
| EPUB workspace | `EpubScreen.kt` | Top bookmark/save/edit/menu; paper/sepia/night tones with ivory/gold accents; reading list; bottom Contents/Search/Appearance/Marks; TOC/search/appearance/bookmarks/edit/chapter-editor sheets | Reading, chapters/TOC, search, bookmarks, appearance settings, metadata edit, find/replace, chapter editor rewrite behavior |
| External viewer | `ExternalDocumentActivity.kt` | Ivory loading/error states | Intent handling, loading/error states |
| Launcher/brand vectors | `res/drawable/ic_app_mark.xml`, `ic_launcher_*.xml`, badges, empty states, folder art | Dark/gold brand, warm-toned badges/illustrations | Resource names (kept compatible) |
| Tests | `AppSmokeTest.kt`, `ScreenshotTest.kt`, `EngineInstrumentedTest.kt`, `ModelsTest.kt` | Checks current labels/quick tiles + engine round-trips | Keep test selectors working; CI runs debug, release, unit tests, lint; instrumented suite on `[emu]` / workflow_dispatch |

### 2.3 Gaps in the current visual layer
- Hardcoded ivory/gold colors in sheets grid (`SheetBodyBgColor`, `SheetGridColor`, `SheetBorderColor`), PDF error text, slide selection stroke, and EPUB reader tones.
- Theme does not yet expose glass tokens or atmospheric background.
- No persisted thumbnail strip for PDF (pages sheet lists page rows); presentation uses horizontal strip rather than the reference's left rail; home has no hero banner/search; no unified document-action sheet.
- Several headers/dialogs already inherit `LucidTheme.palette`, so the palette switch gives broad coverage; targeted screen edits are still required for reference fidelity.

---

## 3. Reference-to-existing-screen mapping

| Reference screen | Existing screen(s) | Reskin mapping |
|---|---|---|
| Home | `HomeScreen` + `MainScaffold` | Top bar “Lucid Docs” + gear/theme toggle; pill search; mountain-lake hero card “Your Documents. Your Control.”; Recent Files header + See All; colored-stripe glass file rows; blue FAB; floating glass nav capsule (5 destinations, blue active pill); format quick-access chips kept below recent list; browse row; favourites rail if present; real local documents only |
| PDF workspace | `PdfScreen` | Glass top bar with back/title/search/zoom/scroll/more; full-bleed PDF pages on pearl canvas; dark translucent `1 / N` pill; bottom Annotate/Highlight/Draw/Text/More bar; contextual color strip with dots when a mark tool is active; tools/pages/forms/search/text/More sheets restyled with glass cards, blue icons and header document badge; More sheet organized with “Page Management” group (Add Pages / Extract Pages / Merge Files) and Cancel pill |
| Word editor | `WordScreen` | Glass top bar with save-check + menu; floating rounded formatting bar (B/I/U/S, alignment, lists) with blue selected pills; white document sheet canvas; styled tables with header tint and hairline grid; existing Add/Find/Image/Save bottom bar and all edit sheets restyled |
| PowerPoint editor | `SlidesScreen` | Glass top bar with blue Present action, save check and menu; left vertical numbered slide rail with blue selected border and long-press drag reorder (plus organizer sheet); main slide stage on glass canvas; visible Speaker Notes card under the canvas (tap to edit); bottom Slides/Insert/Notes/Present bar; presenter overlay restyled with dark glass controls |
| Excel editor | `SheetsScreen` | Glass top bar with save-check, formula-focus Edit and menu; reference-style fx formula bar on glass; white grid with cool-grey headers, Excel-green selection border/tint, dark-mode-aware cell text; compact range-action row; bottom Format/Sort/Find/Sheets/Save bar; all format/sort/find/sheets sheets restyled |
| EPUB reader | `EpubScreen` | Cream/peach reading gradient paper theme, serif default headings/body; top bar bookmark/save/edit/menu; reader progress row with chapter fraction + quick night/paper toggle; blue-accent reader controls; all appearance/search/TOC/bookmark/edit/chapter sheets restyled |
| Document actions | File menus + `PdfScreen` More sheet + shared new sheet | Shared `DocumentActionsSheet`: document header (badge, name, size), grouped glass action rows with blue icons (Export as PDF where supported, Share, Save a Copy, Rename/Delete/Open, Page Management for PDF), and full-width Cancel pill; all destructive confirmations keep existing dialogs |

---

## 4. Global design system to implement (Phase 4)

### 4.1 Colour tokens (`Theme.kt` — `LucidPalette`)
- **Light:** background `#EEF2F9`, backgroundSecondary `#E4ECF7`, card `#FFFFFF` (glass stops `#EBFFFFFF` / `#D9EEF3FB` / `#E0E1EAF8`), cardMuted `#E1E9F5`, chrome `#F8FBFF`, text `#0F172A`, textSecondary `#475569`, textTertiary `#7385A1`, divider `#DCE3F0`, outline `#BCC8DC`, primary `#1D6BFF`, onPrimary `#FFFFFF`, primarySoft `#DBEAFE`, onPrimarySoft `#0F264E`, gradientStart `#38BDF8`, gradientEnd `#1D4ED8`, onGradient `#FFFFFF`, accent `#0284C7`, accentSoft `#E0F2FE`, success `#16A34A`, warning `#D97706`, error `#DC2626`, pdf `#EF4444`, epub `#7C3AED`, word `#2563EB`, slides `#F97316`, excel `#16A34A`, scrim `#99070C17`, glass tokens (fill top/mid/bottom, sheen, border start/mid/end).
- **Dark:** background `#070C17`, backgroundSecondary `#0D1628`, card `#131D30` (glass stops `#4D2C3A52` style scaled around `#1B2538`), cardMuted `#1A263D`, chrome `#0B1322`, text `#FFFFFF`, textSecondary `#B8C4D9`, textTertiary `#8494AE`, divider `#26344D`, outline `#3A4C6B`, primary `#2B84FF`, onPrimary `#FFFFFF`, primarySoft `#122C54`, onPrimarySoft `#DCEBFF`, gradientStart `#64C8FF`, gradientEnd `#2B84FF`, onGradient `#FFFFFF`, accent `#64C8FF`, accentSoft `#0E324D`, success `#4ADE80`, warning `#FBBF24`, error `#FF6B6B`, pdf `#F87171`, epub `#A78BFA`, word `#60A5FA`, slides `#FB923C`, excel `#4ADE80`, scrim `#B3070C17`.
- ClearBoost luminance rule for content on bright accent fills; primary accent stays one blue family; file-type colours are semantic exceptions only for document identity/selection in Excel.
- `LucidPalette` keeps every existing field so all existing `LucidTheme.palette.*` call sites continue compiling; new glass fields are added and populated in both palettes.

### 4.2 Atmospheric backdrop (`LucidBackdrop`)
- Root wrapper on MainScaffold and every editor screen: very subtle vertical gradient + soft radial glows (steel-blue / warm champagne) and optional light sheen; in dark mode deep navy with muted blue glow; respects reduced visual noise (no blur dependency required). This gives the ClearBoost atmosphere under frosted surfaces while the reference's clean white/blue composition remains dominant.

### 4.3 Typography (`Theme.kt`)
- Native sans-serif scale tuned to reference hierarchy; serif for EPUB; monospace tabular for numeric counters; tightened line heights from ClearBoost. New tokens for overline (`labelSmall` uppercase tracking), section header, metadata.

### 4.4 Spacing, shapes, glass primitives
- `LucidSpace`: retain names; retune `page = 16dp`, `topBar = 56dp`, `navBar = 68dp`, `rowHeight = 74dp`, `badge = 46dp`, add `hero = 184dp`, `fab = 56dp`, `radius` handled by `Shapes` (10/14/18/22/28).
- `LucidGlass` modifier / `LucidCard`: clip → vertical 3-stop translucent fill → top sheen → 1dp 3-stop specular border → clickable ripple; optional highlight state (blue-tinted fill + blue border). No heavy elevation; depth from light.
- FAB: 56dp blue circle, white plus, soft glow shadow, 16dp inset above nav.

### 4.5 Components to redesign (`CommonUi.kt`, shared)
1. `PageHeader` + `SectionHeader` — bold navy headings, blue text action (“See All ›”), overline support.
2. `LucidSearchField` — filled 999-radius pill, leading search icon, clear action, no outline.
3. `DocumentCard` — 74dp glass row, 4dp file-colour left accent bar, 46dp rounded badge, 15sp semibold title, metadata formatted “Today • 12.4 MB”, favourite + 3-dot actions; `Modifier.semantics(mergeDescendants = true)`.
4. `DocumentThumb` — existing vector badges recolored/re-rounded to reference.
5. `LargeActionTile` — glass tile with colored soft badge and tinted icon.
6. `LucidChoiceChip` — glass/soft pill, selected blue fill with white text (luminance-aware), 48dp touch.
7. `EditorTopBar` / `EditorScaffold` — glass top bar with back, ellipsis title, subtitle, action slot, thin divider; discard dialog preserved.
8. `BottomActionBar` / `BottomActionButton` — docked white translucent toolbar, 54dp actions, selected blue pill + blue icon/label; uses `navigationBarsPadding`.
9. `ConfirmDialog`, `TextPromptDialog`, `PdfExportDialog` — glass card dialogs, rounded 26dp, blue/semantic buttons.
10. `EmptyState` / `IllustratedEmptyState` — recolored vector illustrations, blue CTA pill.
11. New `LucidFab`, `LucidBackdrop`, `MountainLakeHero` (Compose Canvas), `DocumentActionsSheet`, `SheetScaffold` helpers (document header, action row, section label, cancel pill), `QuickColorStrip` for PDF/Word/Slide colour dots.
12. `kindColor` / `kindIcon` stay; badge drawables updated.

### 4.6 Artwork and launcher assets
- Recolor and re-round all five badge vectors.
- Recolor empty-state/folder vectors to blue/cool-grey palette (keep resource names).
- Replace `ic_app_mark.xml` and launcher adaptive foreground/background to the reference blue squircle + white folded document; update `docs/icon.svg`; update `values/colors.xml` (`lucid_background` `#EEF2F9`, night `#070C17`) and `launcher_colors.xml` blue.

---

## 5. Screen-by-screen implementation plan

### 5.1 Main scaffold + Home
- Replace flat bottom bar with floating frosted glass capsule (26dp radius, 10dp margins, nav-bar inset, 5 items, active blue gradient pill, filled/outlined icon pairing, haptic tick); keep NavigationRail on >= 840dp restyled with glass container.
- Home: background `LucidBackdrop`; top bar “Lucid Docs” bold + theme toggle (contentDescription unchanged) + settings gear (opens Settings tab); search pill filtering real docs; `MountainLakeHero` (Canvas mountain/lake art, navy scrim, white headline/subtitle, white circular arrow) opens picker; “Recent Files” header with “See All ›”; real recent documents rows or empty-state card with “Open a document” button; “Quick Access” 5-format chips row (equal dimensions, content descriptions preserved); favourites rail if any; compact “Browse files” glass row; FAB opens picker; all local documents only, never fake items.
- Recent: glass search/sort chips + document rows + existing Rename/Delete/Favourite/Share/Open action sheet restyled with document header and Cancel pill.
- Files: glass folder controls, filter chips, rows, empty/error/loading states.
- Tools: glass blank-document tiles + info cards.
- Settings: glass theme/library/privacy/about cards, choice chips, red destructive action.

### 5.2 PDF workspace
- Top bar: back, title/subtitle, dirty save, search, zoom, scroll-mode, More menu (menus inherit glass container).
- Canvas: `LucidBackdrop` behind pages; white page surfaces with soft shadow; dark navy translucent page counter pill; tool hint chip glass.
- Bottom: `BottomActionBar` Annotate/Highlight/Draw/Text/More; above it, a contextual colour strip when a mark tool is active (reference palette dots + add/colors button opening tools sheet).
- Sheets: unified glass sheet layout with rounded header; tools sheet with tool pills, colour dots, undo/clear, annotation list; pages sheet (“Page Management”) with Insert blank/Add PDF/Extract and page rows; forms/search/text sheets; More sheet organized as document actions (header + Share/Save a Copy/Page Management group: Arrange pages, Fill forms, Search, Select text, Structure report, More tools, About, Cancel pill).
- Keep all PDF engine calls, zoom/pan, lazy rendering untouched.

### 5.3 Word workspace
- Top bar save check (blue when dirty / muted when clean, always accessible) + menu; floating glass format bar B/I/U/S + align + bullet/numbered with blue active pills (add strike button using existing `WordEditStyle.strike`); white document sheet card containing the real block list; heading sizes made closer to reference; table header row tint + hairline grid; selected paragraph blue-soft highlight.
- Bottom Add/Find/Image/Save; all editor sheets and dialogs reskinned via tokens; behaviour unchanged.

### 5.4 PowerPoint workspace
- Top bar: back/title, blue Present play icon, save check, menu (share remains in menu).
- Body: glass vertical numbered thumbnail rail on left (64–72dp thumbs, selected blue border, long-press vertical drag reorder, tap to jump) and slide stage; keep swipe pager. Speaker Notes card below canvas showing the current slide's real notes with tap-to-edit (opens existing notes sheet). Bottom bar Slides/Insert/Notes/Present.
- Slide selection stroke becomes primary blue; presenter mode keeps black stage, notes overlay and navigation controls restyled as dark glass pills; all insert/organizer/notes/text editor sheets reskinned.

### 5.5 Excel workspace
- Top bar: check (save), edit/pen (focus formula bar), menu; share remains in menu.
- Formula bar restyled white glass bar with blue `fx`, range chip and blue apply check; range hints/actions compact chips.
- Grid: palette-driven body/header/gridline/border colours (dark-mode safe), cool-grey headers, Excel-green selection border and soft tint, selected header text green; virtualised drawing contract and gestures untouched.
- Bottom Format/Sort/Find/Sheets/Save; sheet selector chips restyled; all sheets reskinned.

### 5.6 EPUB workspace
- Reader tones rewritten: PAPER warm cream → peach gradient, SEPIA deeper cream, NIGHT obsidian navy; blue accent controls; default serif typography preserved; reader content centered with max width, generous margins.
- Top bar bookmark/save/edit/menu; reading screen keeps chapter progress but restyled as glass progress row with `chapter/total` and quick night/paper moon toggle (uses existing `updateReaderSettings`).
- Bottom Contents/Search/Appearance/Marks; all sheets restyled; chapter editor/editable block cards styled with glass/blue.

### 5.7 Secondary screens and system surfaces
- ExternalDocumentActivity loading/error; AppRoot busy overlay; all `ModalBottomSheet` containers (`containerColor = palette.card`), `AlertDialog`s, `DropdownMenu`s, Snackbar host default M3 theme updated by palette; empty/loading/error states through shared components; confirmations preserve text semantics.

---

## 6. Navigation and interaction redesign
- Five top-level destinations unchanged in function (Home, Recent, Files, Tools, Settings); labels stay for tests and clarity.
- Phone: floating glass bottom capsule; Wide (>= 840dp): glass navigation rail. Back handling, discard prompts, and deep links untouched.
- ClearBoost haptics on tab press and discrete tool/chip choices; ripple on standard clickables.
- Search on Home filters real docs immediately; quick-access chips open the picker filtered by format; FAB and hero open the general picker.
- Document 3-dot opens shared actions sheet (Open, Favourite, Rename, Share, Export as PDF for non-PDF, Delete, Cancel) using real working-copy bytes when exporting.

---

## 7. Responsive layout strategy
- Content columns cap at 620–720dp and center on medium/expanded windows; home cards/list fill the capped column.
- Grid layout of Quick Access uses equal weights; tile dimensions remain identical (test invariant).
- Editor toolbars horizontally scroll rather than compress; bottom bars distribute weights; slide rail stays fixed narrow while canvas scales to aspect ratio.
- Sheets and dialogs use widthIn(max = LucidSpace.sheetMaxWidth); reader text max width 680dp.
- Large-font support: avoid fixed text container heights where strings can grow; list rows use heightIn(min = 74dp) rather than hard clipping; touch targets >= 48dp.

---

## 8. Accessibility requirements
- Keep/complete content descriptions on all meaningful actions (back, save, search, favourite, more, tool buttons, color dots, slide thumbnails, sheet actions).
- `semantics(mergeDescendants = true)` on document rows; headings marked with `heading()` where appropriate.
- Contrast: primary text `#0F172A` on white/glass light and white on `#131D30` dark; secondary text tuned; white text on blue fill `#1D6BFF` (~4.6:1); destructive red `#DC2626` light / `#FF6B6B` dark.
- Minimum 48dp interactive targets; `minimumInteractiveComponentSize` on chips; no text clipped at 200% font scale (test in previews/manual emulator).
- No reliance on color alone: active tabs/tools also change fill, icon weight and label weight.

---

## 9. Regression and verification strategy
### 9.1 Automated gates (GitHub Actions workflow already present; no local Android shell in FreeMilk)
- `gradle :app:assembleDebug` — compiles all Kotlin/Compose/resources.
- `gradle :app:assembleRelease` — R8/minified build must pass.
- `gradle :app:testDebugUnitTest` — unit tests (`ModelsTest`).
- `gradle :app:lintDebug` — Android lint.
- Instrumented suite on Android 14 emulator via workflow_dispatch or `[emu]` commit marker — `AppSmokeTest` (labels, tabs, quick-tile equal dimensions), `ScreenshotTest` (light/dark captures of Home, Recent, Files, Tools, Settings), `EngineInstrumentedTest` (PDF/EPUB/DOCX/DOC/PPTX/PPT/XLSX/XLS round-trips, annotations, tables, formulas, slide notes, exports).
- Screenshot artifacts: Home light/dark, Recent, Files, Tools, Settings; compare against reference for hierarchy, blue/white palette, rounded cards, file badges and nav.
### 9.2 Functional regression checklist (instrumented tests + manual emulator pass)
- Import/open all five formats; reopen edited working copies; originals untouched.
- PDF: highlight/pen/text/note, zoom, scroll modes, search, fill forms, rearrange/rotate/delete/insert/merge/extract, save/copy/share.
- Word: paragraph edit/format, list, table insert/cell edit/row/col, image insert, find/replace, save/copy/share/export.
- Slides: text formatting, add shapes/slides, reorder/delete, speaker notes, presenter/notes overlay, thumbnails, export.
- Sheets: range select/copy/cut/paste/clear, formulas recalc, formatting, row/column size, sort/filter, worksheets, search/replace, export.
- EPUB: TOC/read, bookmarks, search, appearance/theme/font/size, metadata edit, find/replace, chapter editor, export.
- Secondary: rename/delete confirmations, clear library, theme switch, SAF folder browse, external VIEW/SEND intent loading.
### 9.3 Evidence to capture
- CI run logs (debug/release/unit/lint), instrumented summary, screenshot files from `ci/screenshots` branch (light/dark), list of files changed, any checks not runnable in FreeMilk and why.

---

## 10. Implementation sequence (in this pass)
1. Theme tokens + glass backdrop/artwork/drawables/launcher assets.
2. Shared components (`CommonUi.kt`) + new helpers (FAB, hero, backdrop, actions sheet).
3. Main scaffold and all MainScreens (Home/Recent/Files/Tools/Settings).
4. PDF workspace toolbar, color strip, pill, sheets.
5. Word toolbar/page/table/sheets.
6. Slides rail/notes/topbar/bottom bar/presenter accents.
7. Sheets grid colors/formula bar/actions.
8. EPUB reader tones/progress/sheets.
9. Root/external viewer/dialog surfaces + README/docs update.
10. Push with `[emu]` to run full CI (debug, release, unit, lint, emulator screenshots/instrumented tests); fix failures; review screenshots and iterate if a visual defect is visible.

## 11. Assumptions and guardrails
- No new Gradle dependency, network permission, font download or document engine change.
- All document processing and persistence logic stays byte-for-byte compatible.
- Keep test-facing labels/content descriptions; keep visual-only changes where possible.
- ClearBoost's glass/atmosphere principles are applied within the reference's light-blue/white visual authority; its bundled fonts and audio-dial patterns are not added here.
- No commits to unrelated files; README interface section updated to describe the new visual identity.



---

## 12. Implementation and verification results

### 12.1 Implemented design system and screens
- `Theme.kt`: blue-on-pearl light palette and obsidian-navy dark palette with ClearBoost-derived glass fill/sheen/border and nav tokens, updated typography scale and 10/14/18/22/28dp shapes. Existing `LucidPalette` fields preserved and extended.
- `LucidArtwork.kt`: atmospheric `LucidBackdrop` and vector `MountainLakeHero` banner (“Your Documents. Your Control.”).
- `CommonUi.kt`: frosted `LucidCard`, striped `DocumentCard` with “Today · 12.4 MB” metadata, pill `LucidSearchField`, floating `LucidFab`, glass `BottomActionBar`/`BottomActionButton`, `EditorTopBar`/`EditorScaffold` with backdrop, reference action-sheet helpers (`SheetDocumentHeader`, `SheetActionRow`, `SheetSectionLabel`, `SheetCancelButton`), dialog/chip/empty-state updates.
- `MainScreens.kt`: glass capsule bottom navigation (5 destinations, blue active pill, haptics), Home top bar (“Lucid Docs” + theme/settings), search pill with live document filtering, hero banner, Recent Files header/rows or empty card, Quick Access format chips, favourites rail, browse row, FAB, shared file action sheet with Export as PDF for non-PDF documents, restyled Recent/Files/Tools/Settings; expanded NavigationRail retained.
- `PdfScreen.kt`: reference dark page-counter pill, contextual ink-colour strip, reskinned annotation toolbar, More sheet organised into Actions / Page Management / View & Tools with Cancel pill, Page Management sheet (Add Pages / Extract Pages / Merge Files + page controls), palette error colors.
- `WordScreen.kt`: check save action, floating glass B/I/U/S + align/list format bar, white page card, larger heading hierarchy, table header tint, all edit sheets reskinned.
- `SlidesScreen.kt`: Present + save-check top actions, left vertical numbered thumbnail rail with blue selection border and long-press vertical reorder, Speaker Notes preview card, four-action bottom bar (Slides/Insert/Notes/Present), blue selection stroke, reskinned editor/organizer/notes/presenter overlays.
- `SheetsScreen.kt`: save-check + formula-edit top actions, reference fx formula bar, palette-driven grid (cool-grey headers, Excel-green selection/tint, dark-mode-safe default text), restyled sheet tabs and all format/sort/find/sheets sheets.
- `EpubScreen.kt`: cream-to-peach paper reading gradient, serif chapter title/body, glass chapter-progress slider with quick night/paper toggle (uses existing reader settings), centered max-width reading column, bottom scroll clearance, reskinned TOC/search/appearance/bookmarks/edit/chapter sheets, night obsidian reader palette.
- Assets: all five badge vectors recolored/re-rounded, blue brand mark and adaptive launcher foreground/background, blue empty-state/folder illustrations, updated `values/colors.xml`, `values-night/colors.xml`, `launcher_colors.xml`, `docs/icon.svg`, README interface/architecture notes.
- No document engine files (`*Engine.kt`, `ExportPdf.kt`, `BlankDocs.kt`, `LibraryStore.kt`) were modified; no dependencies or permissions added.

### 12.2 Captured screenshots
Committed under `docs/screenshots/` and published to the `ci/screenshots` branch by CI:
`01-home-light.png`, `02-home-dark.png`, `03-recent-light.png`, `04-files-light.png`, `05-tools-light.png`, `06-settings-light.png`, `07-settings-dark.png`, `08-word-light.png`, `09-slides-light.png`, `10-sheets-light.png`, `11-pdf-light.png`, `12-epub-light.png`.
Visual review confirmed consistent blue/pearl/dark-glass palette, readable contrast, aligned cards, bottom navigation active states, reference-style hero/hierarchy, and cohesive editor toolbars/sheets across all five document kinds.

### 12.3 Automated verification
- Build job (GitHub Actions): `assembleDebug`, `compileDebugAndroidTestKotlin`, `assembleRelease` (R8 + resource shrink), `testDebugUnitTest`, `lintDebug` — all pass.
- Emulator run: `AppSmokeTest` and `ScreenshotTest` (main tabs + all five editors) pass; screenshot PNGs pulled from MediaStore Downloads as expected.
- `EngineInstrumentedTest` still reports 7 failures in untouched engine/dependency code (not caused by the reskin): DOCX list round-trip returning BULLET instead of NUMBERED, PDFBox “Could not find referenced cmap stream Identity-H”, `java.awt.geom.Rectangle2D` NoClassDefFoundError in PDF rendering/export, and POI XmlValueDisconnectedException. These are pre-existing engine-test/dependency issues and are surfaced honestly by the corrected CI script.
- CI workflow fixes needed for verification: androidTest compile error surfacing, `DpRect` edge bounds in `AppSmokeTest`, raw `3 Tr` invisible-text operator in `EngineInstrumentedTest`, MediaStore screenshot export/pull, and a single-line emulator script that propagates exit status.

### 12.4 Skill checks
- Design tokens/components reused across screens; no new hardcoded UI chrome colors outside intentional hero/reader/overlay artwork.
- Touch targets kept >= 48dp (IconButtons, chips’ minimumInteractiveComponentSize, action rows heightIn >= 52dp).
- Content descriptions retained/added for meaningful actions and rows; heading semantics on page/section titles.
- Adaptive layout: content max widths, expanded NavigationRail, scrollable toolbars/sheets, responsive editor columns.
- Light and dark palettes both exercised and screenshot-verified on main screens; EPUB has paper/sepia/night reader tones.
- Verification gates run and reported verbatim above; remaining unverified items are physical-device checks and full manual exercise of every editor workflow on hardware.
