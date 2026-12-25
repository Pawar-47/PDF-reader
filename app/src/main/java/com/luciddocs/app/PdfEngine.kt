package com.luciddocs.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer as AndroidPdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.AnnotationFilter
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationUnknown
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDPushButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.rendering.ImageType
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

sealed interface PdfRenderOutcome {
    data class Ready(val bitmap: Bitmap) : PdfRenderOutcome
    data object Skipped : PdfRenderOutcome
    data object Failed : PdfRenderOutcome
}

enum class PdfMarkType { INK, HIGHLIGHT, UNDERLINE, STRIKEOUT, TEXT, SIGNATURE, NOTE }

/** A mark uses normalised coordinates on the *displayed* page, with (0,0) at top-left. */
data class PdfMark(
    val id: Long,
    val page: Int,
    val type: PdfMarkType,
    val points: List<Offset>,
    val color: Int,
    val text: String = "",
    val fontSize: Float = 16f,
)

data class PdfImageStamp(
    val id: Long,
    val page: Int,
    val bitmap: Bitmap,
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
)

enum class PdfFormFieldType { TEXT, CHECKBOX, COMBO, UNSUPPORTED }

data class PdfFormField(
    val name: String,
    val label: String,
    val type: PdfFormFieldType,
    val value: String,
    val options: List<String>,
    val readOnly: Boolean,
)

data class PdfSearchHit(val page: Int, val snippet: String)

/**
 * In-memory PDF engine. Page operations and form edits mutate a PDFBox document; pending marks and
 * image stamps are attached to a fresh copy only when exporting, so repeated saves never duplicate
 * ink or annotations. Highlights, underlines, strikeouts, ink strokes and sticky notes become real
 * PDF annotation objects; text stamps and signatures are painted into the page content instead.
 * Original page content is never re-encoded.
 */
class PdfSession private constructor(
    private var document: PDDocument,
    private val fontBytes: ByteArray,
) : Closeable {
    constructor(bytes: ByteArray, fontBytes: ByteArray) : this(
        PDDocument.load(bytes),
        fontBytes,
    )

    constructor(file: File, fontBytes: ByteArray, tempDir: File? = null) : this(
        PDDocument.load(
            file,
            MemoryUsageSetting.setupMixed(MAX_IN_MEMORY_BYTES).also { setting ->
                if (tempDir != null) setting.setTempDir(tempDir)
            },
        ),
        fontBytes,
    )

    private var renderer: PDFRenderer = createRenderer(document)
    private var textCache = mutableMapOf<Int, String>()
    var version: Int = 0
        private set

    val pageCount: Int get() = document.numberOfPages

    @Synchronized
    fun displaySize(index: Int): Pair<Float, Float> {
        val page = document.getPage(index)
        val crop = page.cropBox
        val rotation = normalizedRotation(page.rotation)
        return if (rotation == 90 || rotation == 270) crop.height to crop.width else crop.width to crop.height
    }

    @Synchronized
    fun pageGeometry(): Pair<List<Float>, List<Float>> {
        val count = document.numberOfPages
        val aspects = ArrayList<Float>(count)
        val widths = ArrayList<Float>(count)
        for (i in 0 until count) {
            val (w, h) = displaySize(i)
            aspects.add(if (h > 0f) w / h else 0.707f)
            widths.add(if (w > 0f) w else 595f)
        }
        return aspects to widths
    }

    @Synchronized
    fun aspect(index: Int): Float {
        val (w, h) = displaySize(index)
        return if (h > 0f) w / h else 0.707f
    }

    @Synchronized
    fun renderPage(index: Int, targetWidthPx: Int): Bitmap {
        val (displayWidth, _) = displaySize(index)
        val scale = (targetWidthPx / displayWidth).coerceIn(0.2f, 6f)
        return renderer.renderImage(index, scale, ImageType.RGB)
    }

    @Synchronized
    fun rotatePage(index: Int) {
        val page = document.getPage(index)
        page.rotation = normalizedRotation(page.rotation + 90)
        invalidate()
    }

    @Synchronized
    fun deletePage(index: Int) {
        if (document.numberOfPages <= 1) return
        document.pages.remove(index)
        invalidate()
    }

    @Synchronized
    fun movePage(from: Int, to: Int) {
        val count = document.numberOfPages
        if (from !in 0 until count || to !in 0 until count || from == to) return
        val pages = (0 until count).map { document.pages.get(it) }
        pages.forEach { document.pages.remove(it) }
        val ordered = pages.toMutableList().apply { add(to, removeAt(from)) }
        ordered.forEach { document.pages.add(it) }
        invalidate()
    }

    @Synchronized
    fun insertBlank(index: Int) {
        val count = document.numberOfPages
        val target = index.coerceIn(0, count)
        val anchor = if (count > 0) document.getPage(target.coerceAtMost(count - 1)) else null
        val box = anchor?.cropBox?.let { PDRectangle(it.width, it.height) } ?: PDRectangle.A4
        val page = PDPage(box)
        page.rotation = anchor?.rotation ?: 0
        document.addPage(page)
        if (target != count) movePage(count, target) else invalidate()
    }

    @Synchronized
    fun merge(otherBytes: ByteArray): Int {
        PDDocument.load(otherBytes).use { other ->
            val added = other.numberOfPages
            for (i in 0 until added) document.importPage(other.getPage(i))
            invalidate()
            return added
        }
    }

    @Synchronized
    fun extractPage(index: Int): ByteArray {
        val copy = PDDocument.load(saveCurrent())
        copy.use { doc ->
            for (i in doc.numberOfPages - 1 downTo 0) {
                if (i != index) doc.pages.remove(i)
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    @Synchronized
    fun formFields(): List<PdfFormField> {
        val acro = document.documentCatalog.acroForm ?: return emptyList()
        val result = mutableListOf<PdfFormField>()
        for (field in acro.fieldTree) {
            val name = field.fullyQualifiedName ?: continue
            val label = field.alternateFieldName?.takeIf { it.isNotBlank() } ?: name
            val value = field.valueAsString ?: ""
            val readOnly = field.isReadOnly
            when (field) {
                is PDCheckBox -> result += PdfFormField(
                    name, label, PdfFormFieldType.CHECKBOX, if (field.isChecked) "1" else "0", emptyList(), readOnly,
                )
                is PDTextField -> result += PdfFormField(name, label, PdfFormFieldType.TEXT, value, emptyList(), readOnly)
                is PDComboBox -> result += PdfFormField(
                    name, label, PdfFormFieldType.COMBO, value, field.options.orEmpty(), readOnly,
                )
                is PDPushButton, is PDSignatureField -> Unit
                else -> result += PdfFormField(name, label, PdfFormFieldType.UNSUPPORTED, value, emptyList(), true)
            }
        }
        return result
    }

    @Synchronized
    fun applyFormValues(values: Map<String, String>) {
        val acro = document.documentCatalog.acroForm ?: return
        for (field in acro.fieldTree) {
            val name = field.fullyQualifiedName ?: continue
            val value = values[name] ?: continue
            if (field.isReadOnly) continue
            when (field) {
                is PDCheckBox -> if (value == "1") field.check() else field.unCheck()
                is PDTextField -> field.setValue(value)
                is PDComboBox -> if (value.isEmpty() || value in field.options.orEmpty()) field.setValue(value)
                else -> Unit
            }
        }
        runCatching { acro.refreshAppearances() }.onFailure { acro.setNeedAppearances(true) }
        invalidate()
    }

    @Synchronized
    fun pageText(index: Int): String {
        if (index !in 0 until pageCount) return ""
        return textCache.getOrPut(index) {
            PDFTextStripper().apply {
                startPage = index + 1
                endPage = index + 1
            }.getText(document)
        }
    }

    @Synchronized
    fun search(query: String): List<PdfSearchHit> {
        val term = query.trim()
        if (term.length < 2) return emptyList()
        val needle = term.lowercase()
        val hits = mutableListOf<PdfSearchHit>()
        for (page in 0 until pageCount) {
            val raw = pageText(page)
            val lower = raw.lowercase()
            var from = 0
            while (hits.size < 200) {
                val at = lower.indexOf(needle, from)
                if (at < 0) break
                val start = (at - 48).coerceAtLeast(0)
                val end = (at + needle.length + 72).coerceAtMost(raw.length)
                val snippet = raw.substring(start, end).replace(WHITESPACE_REGEX, " ").trim()
                hits += PdfSearchHit(page, snippet)
                from = at + needle.length
            }
        }
        return hits
    }

    @Synchronized
    fun exportWithMarks(marks: List<PdfMark>, stamps: List<PdfImageStamp>): ByteArray {
        if (marks.isEmpty() && stamps.isEmpty()) return saveCurrent()
        val base = saveCurrent()
        PDDocument.load(base).use { copy ->
            applyMarks(copy, marks, stamps)
            return ByteArrayOutputStream().also { copy.save(it) }.toByteArray()
        }
    }

    @Synchronized
    fun reload(bytes: ByteArray) {
        document.close()
        document = PDDocument.load(bytes)
        renderer = createRenderer(document)
        textCache = mutableMapOf()
        version++
    }

    private fun saveCurrent(): ByteArray = ByteArrayOutputStream().also { document.save(it) }.toByteArray()

    private fun invalidate() {
        version++
        textCache = mutableMapOf()
        renderer = createRenderer(document)
    }

    /**
     * Renders the way a screen viewer does: annotations flagged invisible, hidden or NoView are
     * skipped. PDFBox otherwise draws every annotation, so a scanner's hidden watermark or stamp
     * image could be painted on top of the page content.
     */
    private fun createRenderer(target: PDDocument): PDFRenderer {
        val created = PDFRenderer(target)
        created.annotationsFilter = AnnotationFilter { annotation ->
            val flags = runCatching { annotation.annotationFlags }.getOrDefault(0)
            (flags and (FLAG_INVISIBLE or FLAG_HIDDEN or FLAG_NO_VIEW)) == 0
        }
        // Scanned pages are one huge image each; letting PDFBox decode it at the size we draw
        // makes image-heavy PDFs open and page several times faster at screen resolution.
        created.setSubsamplingAllowed(true)
        return created
    }

    /**
     * Compact structural summary used to diagnose layer-order problems without sharing the file:
     * producer, page geometry, XObjects (with soft masks and form groups), graphics-state blend
     * modes, optional-content layers and annotations with their visibility flags.
     */
    @Synchronized
    fun structureReport(): String {
        val builder = StringBuilder()
        builder.appendLine("Lucid Docs PDF structure report")
        builder.appendLine("Pages: ${document.numberOfPages}")
        val info = document.documentInformation
        builder.appendLine("Producer: ${runCatching { info?.producer }.getOrNull() ?: "-"}")
        builder.appendLine("Creator: ${runCatching { info?.creator }.getOrNull() ?: "-"}")
        val limit = minOf(document.numberOfPages, 12)
        for (index in 0 until limit) {
            val page = document.getPage(index)
            val dict = page.cosObject
            builder.appendLine("Page ${index + 1}: rotation=${page.rotation}, box=${page.cropBox.width.toInt()}x${page.cropBox.height.toInt()}")
            val resources = dict.getDictionaryObject(COSName.RESOURCES) as? COSDictionary
            val xObjects = resources?.getDictionaryObject(COSName.XOBJECT) as? COSDictionary
            xObjects?.keySet()?.forEach { key ->
                val xo = xObjects.getDictionaryObject(key) as? COSDictionary
                val subtype = xo?.getNameAsString(COSName.SUBTYPE) ?: "-"
                val detail = when (subtype) {
                    "Image" -> {
                        val filter = xo?.getNameAsString(COSName.FILTER) ?: "-"
                        val smask = xo?.containsKey(COSName.getPDFName("SMask")) == true
                        val mask = xo?.containsKey(COSName.getPDFName("Mask")) == true
                        val bpc = xo?.getInt(COSName.BITS_PER_COMPONENT, -1) ?: -1
                        " filter=$filter smask=$smask mask=$mask bpc=$bpc"
                    }
                    "Form" -> {
                        val group = xo?.getDictionaryObject(COSName.getPDFName("Group")) as? COSDictionary
                        " groupBlend=${group?.getNameAsString(COSName.getPDFName("BM")) ?: "-"}"
                    }
                    else -> ""
                }
                builder.appendLine("  xobject $key: $subtype$detail")
            }
            val states = resources?.getDictionaryObject(COSName.EXT_G_STATE) as? COSDictionary
            states?.keySet()?.forEach { key ->
                val entry = states.getDictionaryObject(key) as? COSDictionary
                val blend = entry?.getNameAsString(COSName.getPDFName("BM")) ?: "-"
                val softMask = entry?.getNameAsString(COSName.getPDFName("SMask")) ?: "-"
                val alpha = entry?.getFloat(COSName.getPDFName("CA"), 1f) ?: 1f
                builder.appendLine("  graphics-state $key: blend=$blend softMask=$softMask alpha=$alpha")
            }
            val properties = resources?.getDictionaryObject(COSName.getPDFName("Properties")) as? COSDictionary
            properties?.let { builder.appendLine("  optional-content layers: ${it.keySet().size}") }
            val annots = dict.getDictionaryObject(COSName.ANNOTS) as? COSArray
            annots?.let { array ->
                for (i in 0 until array.size()) {
                    val annotation = array.getObject(i) as? COSDictionary ?: continue
                    val subtype = annotation.getNameAsString(COSName.SUBTYPE) ?: "-"
                    val flags = annotation.getInt(COSName.F, 0)
                    val appearance = annotation.containsKey(COSName.getPDFName("AP"))
                    builder.appendLine("  annotation: $subtype flags=$flags appearance=$appearance")
                }
            }
        }
        if (document.numberOfPages > limit) builder.appendLine("(${document.numberOfPages - limit} further pages not listed)")
        return builder.toString()
    }

    private fun applyMarks(copy: PDDocument, marks: List<PdfMark>, stamps: List<PdfImageStamp>) {
        val count = copy.numberOfPages
        val marksByPage = marks.filter { it.page in 0 until count && it.points.isNotEmpty() }.groupBy { it.page }
        val stampsByPage = stamps.filter { it.page in 0 until count && !it.bitmap.isRecycled }.groupBy { it.page }
        val pages = (marksByPage.keys + stampsByPage.keys).toSortedSet()
        if (pages.isEmpty()) return
        var font: PDType0Font? = null
        val glyphWidthCache = HashMap<Int, Float>()
        val hasGlyphCache = HashMap<Int, Boolean>()
        for (pageIndex in pages) {
            val page = copy.getPage(pageIndex)
            val crop = page.cropBox
            val rotation = normalizedRotation(page.rotation)
            val (displayWidth, displayHeight) = if (rotation == 90 || rotation == 270) {
                crop.height to crop.width
            } else {
                crop.width to crop.height
            }
            val pageMarks = marksByPage[pageIndex].orEmpty()
            // Highlight, underline, strikeout, ink and notes become real PDF annotations that other readers can list.
            for (mark in pageMarks) {
                if (mark.type.isAnnotation()) addAnnotationMark(page, crop, rotation, mark)
            }
            val painted = pageMarks.filter { !it.type.isAnnotation() }
            val pageStamps = stampsByPage[pageIndex].orEmpty()
            if (painted.isEmpty() && pageStamps.isEmpty()) continue
            PDPageContentStream(copy, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                displayToUserMatrix(rotation, crop)?.let { stream.transform(it) }
                for (mark in painted) {
                    when (mark.type) {
                        PdfMarkType.TEXT -> {
                            if (font == null) font = PDType0Font.load(copy, ByteArrayInputStream(fontBytes))
                            drawTextMark(stream, font!!, mark, displayWidth, displayHeight, glyphWidthCache, hasGlyphCache)
                        }
                        else -> drawPolyline(stream, mark, displayWidth, displayHeight, 2.6f, 1f)
                    }
                }
                for (stamp in pageStamps) {
                    val image = LosslessFactory.createFromImage(copy, stamp.bitmap)
                    val width = stamp.w * displayWidth
                    val height = stamp.h * displayHeight
                    val x = stamp.cx * displayWidth - width / 2f
                    val y = (1f - stamp.cy) * displayHeight - height / 2f
                    stream.drawImage(image, x, y, width, height)
                }
            }
        }
    }

    private fun PdfMarkType.isAnnotation(): Boolean = when (this) {
        PdfMarkType.HIGHLIGHT, PdfMarkType.UNDERLINE, PdfMarkType.STRIKEOUT, PdfMarkType.INK, PdfMarkType.NOTE -> true
        else -> false
    }

    private fun addAnnotationMark(page: PDPage, crop: PDRectangle, rotation: Int, mark: PdfMark) {
        val red = Color.red(mark.color) / 255f
        val green = Color.green(mark.color) / 255f
        val blue = Color.blue(mark.color) / 255f
        val color = PDColor(floatArrayOf(red, green, blue), PDDeviceRGB.INSTANCE)
        val points = mark.points.map { displayToUser(rotation, crop, it.x, it.y) }
        when (mark.type) {
            PdfMarkType.NOTE -> {
                val (ux, uy) = points.first()
                val annotation = PDAnnotationText()
                annotation.contents = mark.text
                annotation.name = "Comment"
                annotation.setOpen(false)
                annotation.rectangle = PDRectangle(ux - 10f, uy - 10f, 20f, 20f)
                annotation.color = color
                page.annotations.add(annotation)
            }
            PdfMarkType.INK -> {
                // PDFBox-Android has no PDAnnotationInk, so the Ink dictionary is written directly.
                val dictionary = COSDictionary()
                dictionary.setItem(COSName.TYPE, COSName.ANNOT)
                dictionary.setName(COSName.SUBTYPE, "Ink")
                val annotation = PDAnnotationUnknown(dictionary)
                val stroke = COSArray()
                val path = if (points.size == 1) listOf(points.first(), Pair(points.first().first + 0.5f, points.first().second)) else points
                for ((x, y) in path) {
                    stroke.add(COSFloat(x))
                    stroke.add(COSFloat(y))
                }
                val inkList = COSArray()
                inkList.add(stroke)
                annotation.cosObject.setItem(COSName.INKLIST, inkList)
                annotation.rectangle = annotationBounds(points, 2f)
                annotation.color = color
                page.annotations.add(annotation)
            }
            PdfMarkType.HIGHLIGHT, PdfMarkType.UNDERLINE, PdfMarkType.STRIKEOUT -> {
                val subtype = when (mark.type) {
                    PdfMarkType.HIGHLIGHT -> PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT
                    PdfMarkType.UNDERLINE -> PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE
                    else -> PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT
                }
                val thickness = if (mark.type == PdfMarkType.HIGHLIGHT) 15f else 2.5f
                val quads = mutableListOf<Float>()
                val path = if (points.size == 1) listOf(points.first(), points.first()) else points
                for (index in 0 until path.size - 1) {
                    val (x1, y1) = path[index]
                    val (x2, y2) = path[index + 1]
                    val dx = x2 - x1
                    val dy = y2 - y1
                    val length = kotlin.math.sqrt(dx * dx + dy * dy)
                    if (length < 0.01f) continue
                    val half = thickness / 2f
                    val nx = -dy / length * half
                    val ny = dx / length * half
                    quads += x1 + nx; quads += y1 + ny
                    quads += x2 + nx; quads += y2 + ny
                    quads += x1 - nx; quads += y1 - ny
                    quads += x2 - nx; quads += y2 - ny
                }
                if (quads.size < 8) {
                    val (ux, uy) = points.first()
                    val half = thickness / 2f
                    quads += ux - 10f; quads += uy + half
                    quads += ux + 10f; quads += uy + half
                    quads += ux - 10f; quads += uy - half
                    quads += ux + 10f; quads += uy - half
                }
                val quadPoints = quads.toFloatArray()
                val annotation = PDAnnotationTextMarkup(subtype)
                annotation.quadPoints = quadPoints
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = -Float.MAX_VALUE
                var maxY = -Float.MAX_VALUE
                var index = 0
                while (index + 1 < quadPoints.size) {
                    minX = minOf(minX, quadPoints[index])
                    maxX = maxOf(maxX, quadPoints[index])
                    minY = minOf(minY, quadPoints[index + 1])
                    maxY = maxOf(maxY, quadPoints[index + 1])
                    index += 2
                }
                annotation.rectangle = PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(1f), (maxY - minY).coerceAtLeast(1f))
                annotation.color = color
                annotation.contents = mark.type.name.lowercase()
                page.annotations.add(annotation)
            }
            else -> Unit
        }
    }

    private fun annotationBounds(points: List<Pair<Float, Float>>, pad: Float): PDRectangle {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for ((x, y) in points) {
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)
        }
        return PDRectangle(minX - pad, minY - pad, (maxX - minX) + pad * 2f, (maxY - minY) + pad * 2f)
    }

    /** Converts a normalised point on the displayed (rotated) page into unrotated PDF user space. */
    private fun displayToUser(rotation: Int, crop: PDRectangle, dx: Float, dy: Float): Pair<Float, Float> {
        val llx = crop.lowerLeftX
        val lly = crop.lowerLeftY
        val displayWidth = if (rotation == 90 || rotation == 270) crop.height else crop.width
        val displayHeight = if (rotation == 90 || rotation == 270) crop.width else crop.height
        val px = dx * displayWidth
        val py = (1f - dy) * displayHeight
        return when (rotation) {
            90 -> (llx + crop.width - py) to (lly + px)
            180 -> (llx + crop.width - px) to (lly + crop.height - py)
            270 -> (llx + px) to (lly + crop.height - py)
            else -> (llx + px) to (lly + py)
        }
    }

    private fun drawPolyline(
        stream: PDPageContentStream,
        mark: PdfMark,
        displayWidth: Float,
        displayHeight: Float,
        widthPt: Float,
        alpha: Float,
    ) {
        val rgb = mark.color
        stream.setStrokingColor(Color.red(rgb) / 255f, Color.green(rgb) / 255f, Color.blue(rgb) / 255f)
        stream.setLineWidth(widthPt)
        stream.setLineCapStyle(1)
        stream.setLineJoinStyle(1)
        val translucent = alpha < 1f
        if (translucent) {
            stream.saveGraphicsState()
            val state = PDExtendedGraphicsState()
            state.setStrokingAlphaConstant(alpha)
            stream.setGraphicsStateParameters(state)
        }
        val first = mark.points.first()
        stream.moveTo(first.x * displayWidth, (1f - first.y) * displayHeight)
        if (mark.points.size == 1) {
            stream.lineTo(first.x * displayWidth + 0.01f, (1f - first.y) * displayHeight)
        } else {
            for (point in mark.points.drop(1)) {
                stream.lineTo(point.x * displayWidth, (1f - point.y) * displayHeight)
            }
        }
        stream.stroke()
        if (translucent) stream.restoreGraphicsState()
    }

    private fun drawTextMark(
        stream: PDPageContentStream,
        font: PDType0Font,
        mark: PdfMark,
        displayWidth: Float,
        displayHeight: Float,
        glyphWidthCache: MutableMap<Int, Float>,
        hasGlyphCache: MutableMap<Int, Boolean>,
    ) {
        val anchor = mark.points.firstOrNull() ?: return
        val color = mark.color
        stream.setNonStrokingColor(Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f)
        val lines = wrapText(font, mark.fontSize, mark.text, displayWidth * 0.84f, glyphWidthCache, hasGlyphCache)
        if (lines.isEmpty()) return
        stream.beginText()
        stream.setFont(font, mark.fontSize)
        stream.newLineAtOffset(anchor.x * displayWidth, (1f - anchor.y) * displayHeight - mark.fontSize)
        lines.forEachIndexed { index, line ->
            if (index > 0) stream.newLineAtOffset(0f, -mark.fontSize * 1.25f)
            stream.showText(line)
        }
        stream.endText()
    }

    private fun wrapText(
        font: PDType0Font,
        fontSize: Float,
        text: String,
        maxWidth: Float,
        glyphWidthCache: MutableMap<Int, Float>,
        hasGlyphCache: MutableMap<Int, Boolean>,
    ): List<String> {
        val result = mutableListOf<String>()
        for (rawLine in text.split('\n')) {
            val clean = sanitizeForFont(rawLine, font, hasGlyphCache)
            if (clean.isBlank()) {
                result += ""
                continue
            }
            var remaining = clean.trimEnd()
            while (remaining.isNotEmpty()) {
                var index = 0
                var width = 0f
                var count = 0
                while (index < remaining.length) {
                    val codePoint = remaining.codePointAt(index)
                    val units = glyphWidthCache.getOrPut(codePoint) {
                        runCatching { font.getStringWidth(String(Character.toChars(codePoint))) }.getOrDefault(500f)
                    }
                    val glyphWidth = units / 1000f * fontSize
                    val advance = Character.charCount(codePoint)
                    if (count > 0 && width + glyphWidth > maxWidth) break
                    width += glyphWidth
                    count += advance
                    index += advance
                }
                if (index >= remaining.length) {
                    result += remaining
                    break
                }
                var cut = index
                val space = remaining.lastIndexOf(' ', startIndex = (cut - 1).coerceAtLeast(0))
                if (space > 0 && space >= cut / 2) cut = space
                val piece = remaining.substring(0, cut).trimEnd()
                if (piece.isNotEmpty()) result += piece
                remaining = remaining.substring(cut).trimStart()
            }
        }
        return result
    }

    private fun sanitizeForFont(text: String, font: PDType0Font, hasGlyphCache: MutableMap<Int, Boolean>): String {
        val builder = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val supported = hasGlyphCache.getOrPut(codePoint) {
                runCatching { font.hasGlyph(codePoint) }.getOrDefault(false)
            }
            if (supported) builder.appendCodePoint(codePoint) else builder.append('?')
            index += Character.charCount(codePoint)
        }
        return builder.toString()
    }

    override fun close() {
        document.close()
    }

    private companion object {
        const val FLAG_INVISIBLE = 1
        const val FLAG_HIDDEN = 2
        const val FLAG_NO_VIEW = 32
        const val MAX_IN_MEMORY_BYTES = 16L * 1024L * 1024L
        val WHITESPACE_REGEX = Regex("\\s+")

        fun normalizedRotation(value: Int): Int {
            val mod = ((value % 360) + 360) % 360
            return when (mod) {
                90, 180, 270 -> mod
                else -> 0
            }
        }

        /** Maps display-PDF coordinates (origin bottom-left of the rotated page) back to user space. */
        fun displayToUserMatrix(rotation: Int, crop: PDRectangle): Matrix? {
            val llx = crop.lowerLeftX
            val lly = crop.lowerLeftY
            val w = crop.width
            val h = crop.height
            return when (rotation) {
                90 -> Matrix(0f, 1f, -1f, 0f, llx + w, lly)
                180 -> Matrix(-1f, 0f, 0f, -1f, llx + w, lly + h)
                270 -> Matrix(0f, -1f, 1f, 0f, llx, lly + h)
                else -> if (llx != 0f || lly != 0f) Matrix(1f, 0f, 0f, 1f, llx, lly) else null
            }
        }
    }
}

class PdfViewModelFactory(
    private val app: Application,
    private val file: File,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = PdfViewModel(app, file) as T
}

class PdfViewModel(app: Application, private val file: File) : AndroidViewModel(app) {
    private var session: PdfSession? = null
    private val sessionMutex = Mutex()

    private val nativeLock = Any()
    private var nativeFd: ParcelFileDescriptor? = null
    private var nativeRenderer: AndroidPdfRenderer? = null
    private var nativeVersion = 0

    private var fontBytes: ByteArray = ByteArray(0)
    private var structuralDirty = false
    private var formDirty = false
    private var nextId = 1L
    private var searchJob: Job? = null

    /** Byte-budgeted LRU of rendered pages so swiping/scrolling stays instant without GC churn. */
    private val renderCache = object : LruCache<String, Bitmap>(computeRenderCacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }
    private val renderMutex = Mutex()
    private var renderEpoch = 0

    /** Page currently on screen; stale foreground renders are dropped cleanly. */
    @Volatile
    private var foregroundPage = -1

    @Volatile
    private var cleared = false

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var pageCount by mutableIntStateOf(0)
        private set
    var pageAspects by mutableStateOf<List<Float>>(emptyList())
        private set
    var pageDisplayWidths by mutableStateOf<List<Float>>(emptyList())
        private set
    var revision by mutableIntStateOf(0)
        private set
    var dirty by mutableStateOf(false)
        private set
    var marks by mutableStateOf<List<PdfMark>>(emptyList())
        private set
    var stamps by mutableStateOf<List<PdfImageStamp>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var forms by mutableStateOf<List<PdfFormField>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchResults by mutableStateOf<List<PdfSearchHit>>(emptyList())
        private set
    var searchQuery by mutableStateOf("")
        private set

    /** Bumped whenever a rendered page lands in the cache, so composed pages can pick it up. */
    var cacheVersion by mutableIntStateOf(0)
        private set

    init {
        load()
    }

    private fun scratchDirectory(): File =
        File(getApplication<Application>().cacheDir, "pdfbox_scratch").apply { mkdirs() }

    private fun openNativeRendererLocked(): Triple<Int, List<Float>, List<Float>> {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            AndroidPdfRenderer(fd)
        } catch (t: Throwable) {
            runCatching { fd.close() }
            throw t
        }
        val count = renderer.pageCount
        val aspects = ArrayList<Float>(count)
        val widths = ArrayList<Float>(count)
        for (i in 0 until count) {
            val page = renderer.openPage(i)
            try {
                val w = page.width.coerceAtLeast(1).toFloat()
                val h = page.height.coerceAtLeast(1).toFloat()
                aspects.add((w / h).coerceIn(0.2f, 5f))
                widths.add(w)
            } finally {
                page.close()
            }
        }
        closeNativeRendererLocked()
        nativeFd = fd
        nativeRenderer = renderer
        nativeVersion++
        return Triple(count, aspects, widths)
    }

    private fun closeNativeRendererLocked() {
        runCatching { nativeRenderer?.close() }
        nativeRenderer = null
        runCatching { nativeFd?.close() }
        nativeFd = null
    }

    private fun load() {
        viewModelScope.launch {
            val fastResult = withContext(Dispatchers.IO) {
                runCatching {
                    synchronized(nativeLock) {
                        if (cleared) error("Viewer closed.")
                        openNativeRendererLocked()
                    }
                }
            }
            if (cleared) return@launch
            fastResult.onSuccess { (count, aspects, widths) ->
                clearRenderCache()
                renderEpoch++
                pageCount = count
                pageAspects = aspects.ifEmpty { List(count) { 0.707f } }
                pageDisplayWidths = widths.ifEmpty { List(count) { 595f } }
                revision++
                loading = false
            }.onFailure { nativeFailure ->
                // Fall back to PDFBox (also provides exact password-protected error messages).
                val pdfBoxResult = withContext(Dispatchers.IO) {
                    runCatching { openPdfBoxSessionInternal() }
                }
                if (cleared) return@launch
                pdfBoxResult.onSuccess { loaded ->
                    clearRenderCache()
                    loading = false
                    refreshState(loaded)
                }.onFailure { throwable ->
                    loading = false
                    error = when {
                        throwable is InvalidPasswordException || nativeFailure is SecurityException ->
                            "This PDF is password-protected. Remove the password before opening it in Lucid Docs."
                        else -> throwable.message ?: nativeFailure.message ?: "The PDF could not be opened."
                    }
                }
            }
        }
    }

    private fun openPdfBoxSessionInternal(): PdfSession {
        val app = getApplication<Application>()
        LucidApp.ensurePdfBoxInitialized(app)
        val font = if (fontBytes.isNotEmpty()) fontBytes else LucidApp.lucidFontBytes(app).also { fontBytes = it }
        return PdfSession(file, font, scratchDirectory())
    }

    private suspend fun ensurePdfBoxSession(showBusyIfNeeded: Boolean = false): PdfSession? {
        session?.let { return it }
        return sessionMutex.withLock {
            session?.let { return@withLock it }
            if (cleared) return@withLock null
            if (showBusyIfNeeded) busy = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching { openPdfBoxSessionInternal() }
                }
                loaded.onSuccess { session = it }
                loaded.getOrNull()
            } finally {
                if (showBusyIfNeeded) busy = false
            }
        }
    }

    private suspend fun refreshState(loaded: PdfSession) {
        clearRenderCache()
        renderEpoch++
        val (aspects, widths) = withContext(Dispatchers.IO) {
            runCatching { loaded.pageGeometry() }.getOrDefault(emptyList<Float>() to emptyList())
        }
        val count = loaded.pageCount
        pageCount = count
        pageAspects = aspects.ifEmpty { List(count) { 0.707f } }
        pageDisplayWidths = widths.ifEmpty { List(count) { 595f } }
        revision++
    }

    fun setForegroundPage(index: Int) {
        foregroundPage = index
    }

    private fun recomputeDirty() {
        dirty = structuralDirty || formDirty || marks.isNotEmpty() || stamps.isNotEmpty()
    }

    private fun useNativeRenderer(): Boolean =
        !structuralDirty && !formDirty && synchronized(nativeLock) { nativeRenderer != null }

    private fun renderKey(index: Int, targetWidthPx: Int): String {
        val sourceVersion = if (useNativeRenderer()) "n$nativeVersion" else "p${session?.version ?: 0}"
        return "$sourceVersion:$renderEpoch:$index:$targetWidthPx"
    }

    private fun clearRenderCache() {
        renderCache.evictAll()
    }

    /** Returns an already rendered page immediately, if one is still cached. */
    fun cachedPage(index: Int, targetWidthPx: Int): Bitmap? =
        renderCache.get(renderKey(index, targetWidthPx))?.takeIf { !it.isRecycled }

    private fun renderWithNativeLocked(index: Int, targetWidthPx: Int): Bitmap? {
        val renderer = nativeRenderer ?: return null
        if (cleared || index !in 0 until renderer.pageCount) return null
        val page = renderer.openPage(index)
        return try {
            val safeW = page.width.coerceAtLeast(1)
            val safeH = page.height.coerceAtLeast(1)
            var outW = targetWidthPx.coerceIn(120, 2048)
            var outH = ((safeH.toFloat() / safeW.toFloat()) * outW).roundToInt().coerceAtLeast(1)
            if (outH > 3200) {
                val factor = 3200f / outH.toFloat()
                outH = 3200
                outW = (outW * factor).roundToInt().coerceAtLeast(1)
            }
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, AndroidPdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } finally {
            page.close()
        }
    }

    /**
     * Renders a page into the cache, distinguishing skipped/cancelled renders from genuine failures.
     */
    suspend fun renderPageOutcome(
        index: Int,
        targetWidthPx: Int,
        foregroundOnly: Boolean = false,
    ): PdfRenderOutcome = withContext(Dispatchers.IO) {
        if (cleared || index !in 0 until pageCount) return@withContext PdfRenderOutcome.Skipped
        val key = renderKey(index, targetWidthPx)
        renderCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext PdfRenderOutcome.Ready(it) }
        renderMutex.withLock {
            try {
                currentCoroutineContext().ensureActive()
                if (cleared || (foregroundOnly && foregroundPage != index)) return@withLock PdfRenderOutcome.Skipped
                renderCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withLock PdfRenderOutcome.Ready(it) }
                currentCoroutineContext().ensureActive()
                if (cleared || (foregroundOnly && foregroundPage != index)) return@withLock PdfRenderOutcome.Skipped

                val rendered: Bitmap? = if (useNativeRenderer()) {
                    runCatching {
                        synchronized(nativeLock) { renderWithNativeLocked(index, targetWidthPx) }
                    }.getOrNull() ?: session?.let { loaded ->
                        runCatching { loaded.renderPage(index, targetWidthPx) }.getOrNull()
                    }
                } else {
                    val loaded = session ?: ensurePdfBoxSession(showBusyIfNeeded = false)
                    loaded?.let { runCatching { it.renderPage(index, targetWidthPx) }.getOrNull() }
                }

                if (rendered == null) return@withLock PdfRenderOutcome.Failed
                rendered.prepareToDraw()
                renderCache.put(key, rendered)
                withContext(Dispatchers.Main) { cacheVersion++ }
                PdfRenderOutcome.Ready(rendered)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                PdfRenderOutcome.Failed
            }
        }
    }

    /** Renders a page into the cache, returning null when skipped or failed. */
    suspend fun renderPage(index: Int, targetWidthPx: Int, foregroundOnly: Boolean = false): Bitmap? =
        when (val outcome = renderPageOutcome(index, targetWidthPx, foregroundOnly)) {
            is PdfRenderOutcome.Ready -> outcome.bitmap
            PdfRenderOutcome.Skipped, PdfRenderOutcome.Failed -> null
        }

    /** Renders neighbouring pages ahead of time so scrolling/swiping reveals them instantly. */
    suspend fun prefetchPages(indices: List<Int>, targetWidthPx: Int) {
        withContext(Dispatchers.IO) {
            for (index in indices) {
                currentCoroutineContext().ensureActive()
                if (index !in 0 until pageCount) continue
                renderPageOutcome(index, targetWidthPx, foregroundOnly = false)
            }
        }
    }

    fun displayWidth(index: Int): Float = pageDisplayWidths.getOrElse(index) { 595f }

    fun displayHeight(index: Int): Float {
        val w = displayWidth(index)
        val aspect = pageAspects.getOrElse(index) { 0.707f }.coerceAtLeast(0.1f)
        return w / aspect
    }

    fun addMark(page: Int, type: PdfMarkType, points: List<Offset>, color: Int) {
        if (points.isEmpty()) return
        marks = marks + PdfMark(nextId++, page, type, points, color)
        recomputeDirty()
    }

    fun addText(page: Int, x: Float, y: Float, text: String) {
        if (text.isBlank()) return
        marks = marks + PdfMark(
            id = nextId++,
            page = page,
            type = PdfMarkType.TEXT,
            points = listOf(Offset(x.coerceIn(0.02f, 0.86f), y.coerceIn(0.03f, 0.92f))),
            color = 0xFF171A18.toInt(),
            text = text.trim(),
        )
        recomputeDirty()
    }

    fun addNote(page: Int, x: Float, y: Float, text: String) {
        if (text.isBlank()) return
        marks = marks + PdfMark(
            id = nextId++,
            page = page,
            type = PdfMarkType.NOTE,
            points = listOf(Offset(x.coerceIn(0.02f, 0.96f), y.coerceIn(0.03f, 0.96f))),
            color = 0xFFF4C542.toInt(),
            text = text.trim(),
        )
        recomputeDirty()
    }

    fun updateNoteText(id: Long, text: String) {
        if (text.isBlank()) return
        marks = marks.map { mark -> if (mark.id == id && mark.type == PdfMarkType.NOTE) mark.copy(text = text.trim()) else mark }
        recomputeDirty()
    }

    fun removeMark(id: Long) {
        marks = marks.filterNot { it.id == id }
        recomputeDirty()
    }

    fun undoLastMark(page: Int) {
        val target = marks.lastOrNull { it.page == page } ?: return
        marks = marks - target
        recomputeDirty()
    }

    fun clearAnnotations(page: Int) {
        marks = marks.filterNot { it.page == page }
        stamps = stamps.filterNot { it.page == page }
        recomputeDirty()
    }

    fun addImage(bytes: ByteArray, page: Int, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The image could not be decoded." }
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                        ?: error("The image could not be decoded.")
                    bitmap.prepareToDraw()
                    val dw = displayWidth(page)
                    val dh = displayHeight(page).coerceAtLeast(1f)
                    val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                    var widthFraction = 0.56f
                    var heightFraction = widthFraction * dw / aspect / dh
                    if (heightFraction > 0.52f) {
                        heightFraction = 0.52f
                        widthFraction = heightFraction * dh * aspect / dw
                    }
                    Triple(bitmap, widthFraction.coerceIn(0.08f, 0.9f), heightFraction.coerceIn(0.08f, 0.9f))
                }
            }
            result.onSuccess { (bitmap, w, h) ->
                stamps = stamps + PdfImageStamp(nextId++, page, bitmap, 0.5f, 0.5f, w, h)
                recomputeDirty()
            }.onFailure { onMessage("Image could not be added: ${it.message ?: "unknown error"}") }
        }
    }

    fun rotatePage(index: Int, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: run {
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) { runCatching { loaded.rotatePage(index) } }
            result.onSuccess {
                marks = marks.map { mark ->
                    if (mark.page == index) mark.copy(points = mark.points.map { Offset(1f - it.y, it.x) }) else mark
                }
                stamps = stamps.map { stamp ->
                    if (stamp.page == index) stamp.copy(cx = 1f - stamp.cy, cy = stamp.cx, w = stamp.h, h = stamp.w) else stamp
                }
                structuralDirty = true
                recomputeDirty()
                refreshState(loaded)
            }.onFailure { onMessage("Could not rotate page: ${it.message ?: "unknown error"}") }
        }
    }

    fun deletePage(index: Int, onMessage: (String) -> Unit = {}) {
        if (pageCount <= 1) return
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: run {
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            if (loaded.pageCount <= 1) return@launch
            val result = withContext(Dispatchers.IO) { runCatching { loaded.deletePage(index) } }
            result.onSuccess {
                marks = marks.filterNot { it.page == index }.map { if (it.page > index) it.copy(page = it.page - 1) else it }
                stamps = stamps.filterNot { it.page == index }.map { if (it.page > index) it.copy(page = it.page - 1) else it }
                structuralDirty = true
                formDirty = false
                forms = emptyList()
                recomputeDirty()
                refreshState(loaded)
            }.onFailure { onMessage("Could not delete page: ${it.message ?: "unknown error"}") }
        }
    }

    fun movePage(from: Int, to: Int, onMessage: (String) -> Unit = {}) {
        if (from == to || from !in 0 until pageCount || to !in 0 until pageCount) return
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: run {
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) { runCatching { loaded.movePage(from, to) } }
            result.onSuccess {
                fun moved(page: Int): Int = when {
                    page == from -> to
                    from < to && page in (from + 1)..to -> page - 1
                    to < from && page in to until from -> page + 1
                    else -> page
                }
                marks = marks.map { it.copy(page = moved(it.page)) }
                stamps = stamps.map { it.copy(page = moved(it.page)) }
                structuralDirty = true
                recomputeDirty()
                refreshState(loaded)
            }.onFailure { onMessage("Could not move page: ${it.message ?: "unknown error"}") }
        }
    }

    fun insertBlankAt(index: Int, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: run {
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            val target = index.coerceIn(0, loaded.pageCount)
            val result = withContext(Dispatchers.IO) { runCatching { loaded.insertBlank(target) } }
            result.onSuccess {
                marks = marks.map { if (it.page >= target) it.copy(page = it.page + 1) else it }
                stamps = stamps.map { if (it.page >= target) it.copy(page = it.page + 1) else it }
                structuralDirty = true
                recomputeDirty()
                refreshState(loaded)
                onMessage("Blank page inserted.")
            }.onFailure { onMessage("Could not insert a page: ${it.message ?: "unknown error"}") }
        }
    }

    fun mergePdf(bytes: ByteArray, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            busy = true
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = false)
            if (loaded == null) {
                busy = false
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) { runCatching { loaded.merge(bytes) } }
            busy = false
            result.onSuccess { added ->
                structuralDirty = true
                recomputeDirty()
                refreshState(loaded)
                onMessage("Added $added ${if (added == 1) "page" else "pages"} from the PDF.")
            }.onFailure { onMessage("Could not merge PDF: ${it.message ?: "unknown error"}") }
        }
    }

    fun extractPage(index: Int, sourceName: String, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            busy = true
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = false)
            if (loaded == null) {
                busy = false
                onMessage("Could not prepare PDF editor.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = loaded.extractPage(index)
                    val base = sourceName.substringBeforeLast('.').ifBlank { "Document" }
                    val name = "$base - page ${index + 1}.pdf"
                    getApplication<LucidApp>().library.registerBytes(name, DocumentKind.PDF, bytes, open = true)
                    name
                }
            }
            busy = false
            result.onSuccess { onMessage("Saved as \u201C$it\u201D in your library.") }
                .onFailure { onMessage("Could not extract page: ${it.message ?: "unknown error"}") }
        }
    }

    fun loadForms() {
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = false) ?: return@launch
            val result = withContext(Dispatchers.IO) { runCatching { loaded.formFields() } }
            result.onSuccess { forms = it }
                .onFailure { forms = emptyList() }
        }
    }

    fun applyForms(values: Map<String, String>, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: run {
                onMessage("Could not prepare PDF form editor.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) { runCatching { loaded.applyFormValues(values) } }
            result.onSuccess {
                formDirty = true
                recomputeDirty()
                forms = withContext(Dispatchers.IO) { runCatching { loaded.formFields() }.getOrDefault(forms) }
                refreshState(loaded)
                onMessage("Form values applied. Save to keep them.")
            }.onFailure { onMessage("Could not update form: ${it.message ?: "unknown error"}") }
        }
    }

    fun search(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        searchQuery = trimmed
        if (trimmed.length < 2) {
            searchResults = emptyList()
            searching = false
            return
        }
        searchJob = viewModelScope.launch {
            searching = true
            val loaded = ensurePdfBoxSession(showBusyIfNeeded = false)
            if (loaded == null) {
                searching = false
                searchResults = emptyList()
                return@launch
            }
            val result = withContext(Dispatchers.Default) { runCatching { loaded.search(trimmed) } }
            currentCoroutineContext().ensureActive()
            searching = false
            result.onSuccess { searchResults = it }.onFailure { searchResults = emptyList() }
        }
    }

    suspend fun pageText(index: Int): String {
        val loaded = ensurePdfBoxSession(showBusyIfNeeded = false) ?: return ""
        return withContext(Dispatchers.IO) { runCatching { loaded.pageText(index) }.getOrNull().orEmpty() }
    }

    suspend fun structureReport(): String {
        val loaded = ensurePdfBoxSession(showBusyIfNeeded = false) ?: return "The PDF could not be inspected."
        return withContext(Dispatchers.IO) {
            runCatching { loaded.structureReport() }.getOrNull() ?: "The PDF is not loaded."
        }
    }

    suspend fun exportBytes(): ByteArray {
        val loaded = ensurePdfBoxSession(showBusyIfNeeded = true) ?: error("The PDF is not loaded.")
        val currentMarks = marks
        val currentStamps = stamps
        return withContext(Dispatchers.IO) { loaded.exportWithMarks(currentMarks, currentStamps) }
    }

    fun markSaved() {
        viewModelScope.launch {
            val scratch = scratchDirectory()
            val nativeOk = withContext(Dispatchers.IO) {
                runCatching {
                    synchronized(nativeLock) {
                        if (cleared) error("Viewer closed.")
                        openNativeRendererLocked()
                    }
                }
            }
            if (cleared) return@launch
            session?.close()
            session = null
            marks = emptyList()
            stamps = emptyList()
            structuralDirty = false
            formDirty = false
            forms = emptyList()
            recomputeDirty()
            nativeOk.onSuccess { (count, aspects, widths) ->
                clearRenderCache()
                renderEpoch++
                pageCount = count
                pageAspects = aspects.ifEmpty { List(count) { 0.707f } }
                pageDisplayWidths = widths.ifEmpty { List(count) { 595f } }
                revision++
            }.onFailure {
                val fresh = withContext(Dispatchers.IO) {
                    runCatching {
                        val app = getApplication<Application>()
                        LucidApp.ensurePdfBoxInitialized(app)
                        val font = if (fontBytes.isNotEmpty()) fontBytes else LucidApp.lucidFontBytes(app).also { fontBytes = it }
                        PdfSession(file, font, scratch)
                    }
                }
                fresh.onSuccess {
                    session = it
                    refreshState(it)
                }
            }
        }
    }

    private companion object {
        fun computeRenderCacheBytes(): Int {
            val budget = Runtime.getRuntime().maxMemory() / 8L
            return budget.coerceIn(16L * 1024L * 1024L, 64L * 1024L * 1024L).toInt()
        }
    }

    override fun onCleared() {
        cleared = true
        searchJob?.cancel()
        clearRenderCache()
        synchronized(nativeLock) {
            closeNativeRendererLocked()
        }
        session?.close()
        session = null
        super.onCleared()
    }
}
