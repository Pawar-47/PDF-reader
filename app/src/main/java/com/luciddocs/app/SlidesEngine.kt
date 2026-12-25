package com.luciddocs.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import org.apache.poi.hslf.usermodel.HSLFPictureShape
import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hslf.usermodel.HSLFTextShape
import org.apache.poi.java.awt.Color as PoiColor
import org.apache.poi.sl.usermodel.PictureData
import org.apache.poi.sl.usermodel.TextParagraph
import org.apache.poi.sl.usermodel.TextShape
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFPictureData
import org.apache.poi.xslf.usermodel.XSLFPictureShape
import org.apache.poi.xslf.usermodel.XSLFShape
import org.apache.poi.xslf.usermodel.XSLFSlide
import org.apache.poi.xslf.usermodel.XSLFTextShape
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.lang.reflect.Method
import java.util.IdentityHashMap
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class SlideAlign { LEFT, CENTER, RIGHT, JUSTIFY }

enum class SlideShapeKind { RECT, ELLIPSE, LINE, IMAGE }

data class SlideRun(
    val text: String,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strike: Boolean,
    val fontSize: Float,
    val color: Int?,
)

data class SlideParagraph(
    val runs: List<SlideRun>,
    val alignment: SlideAlign,
    val bullet: Boolean,
)

data class SlideShape(
    val shapeIndex: Int,
    val kind: SlideShapeKind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val fillColor: Int?,
    val lineColor: Int?,
    val paragraphs: List<SlideParagraph>,
    val imageId: String?,
) {
    val text: String get() = paragraphs.joinToString("\n") { p -> p.runs.joinToString("") { it.text } }
    val hasText: Boolean get() = paragraphs.any { p -> p.runs.any { it.text.isNotEmpty() } }
}

data class SlideModel(
    val index: Int,
    val background: Int?,
    val shapes: List<SlideShape>,
    val notes: String = "",
)

data class SlideDeck(
    val slides: List<SlideModel>,
    val widthPt: Float,
    val heightPt: Float,
    val legacy: Boolean,
    val images: Map<String, ByteArray>,
)

data class SlideEditStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val fontSize: Float = 18f,
    val color: Int? = 0xFF171A18.toInt(),
    val alignment: SlideAlign = SlideAlign.LEFT,
)

/**
 * Apache POI-backed presentation engine for PPTX (XSLF) and legacy PPT (HSLF). Shapes are read via
 * POI's shared slide interfaces; positions are read from OOXML without java.awt.Rectangle2D.
 * Legacy PPT favours text and picture fidelity over absolute drawing positions because Android
 * does not ship java.awt.
 */
class SlidesSession private constructor(
    private val xslf: XMLSlideShow?,
    private val hslf: HSLFSlideShow?,
    val legacy: Boolean,
) : Closeable {
    constructor(input: ByteArray) : this(
        isZip(input).let { zip -> if (zip) XMLSlideShow(ByteArrayInputStream(input)) else null },
        isZip(input).let { zip -> if (!zip) HSLFSlideShow(ByteArrayInputStream(input)) else null },
        !isZip(input),
    )

    constructor(file: File) : this(openShows(file))

    private constructor(opened: Triple<XMLSlideShow?, HSLFSlideShow?, Boolean>) : this(
        opened.first, opened.second, opened.third,
    )

    private val stableXslfPictureIds = IdentityHashMap<XSLFPictureData, String>()
    private var nextXslfPictureId = 0

    @Synchronized
    fun snapshot(): SlideDeck {
        val (pageWidth, pageHeight) = pageSize()
        val width = if (pageWidth > 0f && pageHeight > 0f) pageWidth else 720f
        val height = if (pageWidth > 0f && pageHeight > 0f) pageHeight else 540f
        val images = LinkedHashMap<String, ByteArray>()
        val slides = mutableListOf<SlideModel>()

        val modern = xslf
        if (modern != null) {
            fun imageId(data: XSLFPictureData): String {
                val id = stableXslfPictureIds.getOrPut(data) { "slide-img-${nextXslfPictureId++}" }
                if (id !in images) images[id] = data.data
                return id
            }
            for ((slideIndex, slide) in modern.slides.withIndex()) {
                val shapes = mutableListOf<SlideShape>()
                val rawShapes = slide.shapes
                for ((shapeIndex, shape) in rawShapes.withIndex()) {
                    val frame = xslfFrame(shape) ?: fallbackFrame(shapeIndex, rawShapes.size, width, height)
                    if (shape is XSLFPictureShape) {
                        val data = runCatching { shape.pictureData }.getOrNull() ?: continue
                        shapes += SlideShape(
                            shapeIndex = shapeIndex,
                            kind = SlideShapeKind.IMAGE,
                            x = frame[0], y = frame[1], w = frame[2], h = frame[3],
                            fillColor = null,
                            lineColor = null,
                            paragraphs = emptyList(),
                            imageId = imageId(data),
                        )
                    } else {
                        val textShape = shape as? XSLFTextShape
                        val paragraphs = textShape?.let { snapshotText(it) }.orEmpty()
                        val fill = simpleColor(shape, "getFillColor")
                        val line = simpleColor(shape, "getLineColor")
                        val typeName = invokeNoArg(shape, "getShapeType")?.toString()?.uppercase().orEmpty()
                        val kind = when {
                            typeName.contains("ELLIPSE") || typeName.contains("OVAL") -> SlideShapeKind.ELLIPSE
                            typeName.contains("LINE") -> SlideShapeKind.LINE
                            else -> SlideShapeKind.RECT
                        }
                        val hasContent = paragraphs.any { p -> p.runs.any { it.text.isNotEmpty() } }
                        if (fill == null && line == null && !hasContent) continue
                        shapes += SlideShape(
                            shapeIndex = shapeIndex,
                            kind = kind,
                            x = frame[0], y = frame[1], w = frame[2], h = frame[3],
                            fillColor = fill,
                            lineColor = line,
                            paragraphs = paragraphs,
                            imageId = null,
                        )
                    }
                }
                slides += SlideModel(slideIndex, backgroundArgb(slide), shapes, runCatching { notesTextOf(slide) }.getOrDefault(""))
            }
        } else if (hslf != null) {
            var nextId = 0
            for ((slideIndex, slide) in hslf.slides.withIndex()) {
                val shapes = mutableListOf<SlideShape>()
                val rawShapes = slide.shapes
                for ((shapeIndex, shape) in rawShapes.withIndex()) {
                    val frame = fallbackFrame(shapeIndex, rawShapes.size, width, height)
                    when (shape) {
                        is HSLFPictureShape -> {
                            val data = runCatching { shape.pictureData?.data }.getOrNull() ?: continue
                            val id = "legacy-img-${nextId++}"
                            images[id] = data
                            shapes += SlideShape(
                                shapeIndex = shapeIndex,
                                kind = SlideShapeKind.IMAGE,
                                x = frame[0], y = frame[1], w = frame[2], h = frame[3],
                                fillColor = null,
                                lineColor = null,
                                paragraphs = emptyList(),
                                imageId = id,
                            )
                        }
                        is HSLFTextShape -> {
                            val paragraphs = snapshotText(shape)
                            if (paragraphs.any { p -> p.runs.any { it.text.isNotEmpty() } }) {
                                shapes += SlideShape(
                                    shapeIndex = shapeIndex,
                                    kind = SlideShapeKind.RECT,
                                    x = frame[0], y = frame[1], w = frame[2], h = frame[3],
                                    fillColor = null,
                                    lineColor = null,
                                    paragraphs = paragraphs,
                                    imageId = null,
                                )
                            }
                        }
                        else -> Unit
                    }
                }
                slides += SlideModel(slideIndex, backgroundArgb(slide), shapes, runCatching { notesTextOf(slide) }.getOrDefault(""))
            }
        }
        return SlideDeck(slides, width, height, legacy, images)
    }

    @Synchronized
    fun updateText(slideIndex: Int, shapeIndex: Int, text: String, style: SlideEditStyle) {
        val shape = textShapeAt(slideIndex, shapeIndex) ?: error("This text box is no longer available.")
        shape.setText(text)
        for (paragraph in shape.textParagraphs) {
            paragraph.setTextAlign(style.alignment.toPoi())
            for (run in paragraph.textRuns) {
                run.setBold(style.bold)
                run.setItalic(style.italic)
                run.setUnderlined(style.underline)
                run.setStrikethrough(style.strike)
                run.setFontSize(style.fontSize.coerceIn(6f, 144f).toDouble())
                style.color?.let { run.setFontColor(PoiColor(Color.red(it), Color.green(it), Color.blue(it))) }
            }
        }
    }

    @Synchronized
    fun setBackground(slideIndex: Int, argb: Int) {
        val modern = xslf
        if (modern != null) {
            val slide = modern.slides.getOrNull(slideIndex) ?: error("The slide is no longer available.")
            var background = runCatching { slide.javaClass.getMethod("getBackground").invoke(slide) }.getOrNull()
            if (background == null) {
                // A slide without its own <p:bg> inherits from the layout. Create a slide-level background
                // in the OOXML tree, then let POI wrap it as XSLFBackground.
                runCatching {
                    val ctSlide = slide.javaClass.getMethod("getXmlObject").invoke(slide)
                    val commonSlideData = ctSlide.javaClass.getMethod("getCSld").invoke(ctSlide)
                    val cls = commonSlideData.javaClass
                    val hasBackground = runCatching { cls.getMethod("isSetBg").invoke(commonSlideData) as Boolean }.getOrDefault(false)
                    if (!hasBackground) cls.getMethod("addNewBg").invoke(commonSlideData)
                }.getOrElse { throw IllegalStateException("This slide's background could not be created: ${it.message}") }
                background = runCatching { slide.javaClass.getMethod("getBackground").invoke(slide) }.getOrNull()
            }
            val backgroundObject = background ?: error("This slide does not expose an editable background.")
            setFillColorReflect(backgroundObject, argb)
        } else {
            val slide = hslf?.slides?.getOrNull(slideIndex) ?: error("The slide is no longer available.")
            val background = runCatching { slide.javaClass.getMethod("getBackground").invoke(slide) }.getOrNull()
                ?: error("This slide does not expose an editable background.")
            setFillColorReflect(background, argb)
        }
    }

    @Synchronized
    fun addSlide() {
        val modern = xslf
        if (modern != null) {
            createBlankXslfSlide(modern)
        } else {
            hslf?.createSlide() ?: error("The presentation is not loaded.")
        }
    }

    @Synchronized
    fun deleteSlide(index: Int) {
        val modern = xslf
        if (modern != null) {
            if (modern.slides.size <= 1) error("A presentation must keep at least one slide.")
            modern.removeSlide(index)
        } else {
            val show = hslf ?: error("The presentation is not loaded.")
            if (show.slides.size <= 1) error("A presentation must keep at least one slide.")
            show.removeSlide(index)
        }
    }

    /** Adjacent move (to == from +/- 1) works identically for XSLF and HSLF. */
    @Synchronized
    fun moveSlide(from: Int, to: Int) {
        val modern = xslf
        if (modern != null) {
            val slide = modern.slides.getOrNull(from) ?: error("The slide is no longer available.")
            modern.setSlideOrder(slide, to)
        } else {
            val show = hslf ?: error("The presentation is not loaded.")
            show.reorderSlide(from + 1, to + 1)
        }
    }

    @Synchronized
    fun addTextBox(slideIndex: Int, text: String) {
        val show = xslf ?: error("Adding text boxes is available for .pptx presentations. Legacy .ppt keeps its existing drawings; tap existing text to edit it.")
        val slide = show.slides.getOrNull(slideIndex) ?: error("The slide is no longer available.")
        val box = createXslfShape(slide, "org.apache.poi.xslf.usermodel.XSLFTextBox", "addNewSp") as XSLFTextShape
        box.setText(text)
        for (paragraph in box.textParagraphs) {
            for (run in paragraph.textRuns) {
                run.setFontSize(30.0)
                run.setBold(true)
                run.setFontColor(PoiColor(0x17, 0x1A, 0x18))
            }
        }
        val (pw, ph) = pageSize()
        val width = pw * 0.62f
        val height = ph * 0.22f
        setXslfFrame(box, (pw - width) / 2f, (ph - height) / 2f, width, height)
    }

    @Synchronized
    fun addShape(slideIndex: Int, ellipse: Boolean) {
        val show = xslf ?: error("Adding shapes is available for .pptx presentations.")
        val slide = show.slides.getOrNull(slideIndex) ?: error("The slide is no longer available.")
        val shape = createXslfShape(slide, "org.apache.poi.xslf.usermodel.XSLFAutoShape", "addNewSp")
        setAutoShapeType(shape, if (ellipse) "ELLIPSE" else "RECT")
        setFillColorReflect(shape, 0xFFE3A94A.toInt())
        runCatching { setLineColorReflect(shape, null) }
        val (pw, ph) = pageSize()
        val size = minOf(pw, ph) * 0.32f
        setXslfFrame(shape, (pw - size) / 2f, (ph - size) / 2f, size, size)
    }

    @Synchronized
    fun addImage(slideIndex: Int, bytes: ByteArray) {
        val show = xslf ?: error("Adding pictures is available for .pptx presentations.")
        val slide = show.slides.getOrNull(slideIndex) ?: error("The slide is no longer available.")
        val png = bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val jpeg = bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected image could not be decoded." }
        val data: ByteArray
        val type: PictureData.PictureType
        when {
            png -> { data = bytes; type = PictureData.PictureType.PNG }
            jpeg -> { data = bytes; type = PictureData.PictureType.JPEG }
            else -> {
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: error("The selected image could not be decoded.")
                val output = ByteArrayOutputStream()
                try {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                } finally {
                    bitmap.recycle()
                }
                data = output.toByteArray()
                type = PictureData.PictureType.PNG
            }
        }
        val pictureData = show.addPicture(data, type)
        val relationId = addXslfImageRelation(slide, pictureData)
        val picture = createXslfShape(slide, "org.apache.poi.xslf.usermodel.XSLFPictureShape", "addNewPic", relationId)
        val (pw, ph) = pageSize()
        var width = pw * 0.5f
        var height = width * bounds.outHeight / bounds.outWidth
        if (height > ph * 0.62f) {
            height = ph * 0.62f
            width = height * bounds.outWidth / bounds.outHeight
        }
        setXslfFrame(picture, (pw - width) / 2f, (ph - height) / 2f, width, height)
    }

    @Synchronized
    fun setNotes(slideIndex: Int, text: String) {
        val modern = xslf
        if (modern != null) {
            val slide = modern.slides.getOrNull(slideIndex) ?: error("The slide is no longer available.")
            val notes = modern.getNotesSlide(slide)
            val textShapes = notes.shapes.filterIsInstance<XSLFTextShape>()
            val body = textShapes.firstOrNull { placeholderName(it) == "BODY" }
                ?: textShapes.firstOrNull { placeholderName(it) == null }
                ?: textShapes.firstOrNull { it.text.isNotBlank() }
                ?: error("This slide has no notes placeholder.")
            body.setText(text)
        } else {
            val slide = hslf?.slides?.getOrNull(slideIndex) ?: error("The slide is no longer available.")
            val notes = runCatching { slide.javaClass.getMethod("getNotes").invoke(slide) }.getOrNull()
                ?: error("This .ppt slide has no notes slide yet. Notes can be created for .pptx presentations.")
            val textShapes = runCatching { notes.javaClass.getMethod("getShapes").invoke(notes) as? List<*> }
                .getOrNull()
                ?.filterIsInstance<TextShape<*, *>>()
                .orEmpty()
            val body = textShapes.firstOrNull { it.text.isNotBlank() }
                ?: textShapes.firstOrNull { placeholderName(it) == "BODY" }
                ?: textShapes.firstOrNull()
                ?: error("This .ppt slide has no notes placeholder to edit.")
            body.setText(text)
        }
    }

    @Synchronized
    fun bytes(): ByteArray {
        val output = ByteArrayOutputStream()
        if (xslf != null) xslf.write(output) else hslf?.write(output)
        return output.toByteArray()
    }

    private fun textShapeAt(slideIndex: Int, shapeIndex: Int): TextShape<*, *>? {
        val modern = xslf
        if (modern != null) {
            val slide = modern.slides.getOrNull(slideIndex) ?: return null
            return slide.shapes.getOrNull(shapeIndex) as? XSLFTextShape
        }
        val legacyShow = hslf ?: return null
        val slide = legacyShow.slides.getOrNull(slideIndex) ?: return null
        return slide.shapes.getOrNull(shapeIndex) as? HSLFTextShape
    }

    private fun snapshotText(shape: TextShape<*, *>): List<SlideParagraph> {
        val result = mutableListOf<SlideParagraph>()
        for (paragraph in shape.textParagraphs) {
            val alignment = when (runCatching { paragraph.textAlign?.name }.getOrNull()) {
                "CENTER" -> SlideAlign.CENTER
                "RIGHT" -> SlideAlign.RIGHT
                "JUSTIFY", "JUSTIFY_LOW" -> SlideAlign.JUSTIFY
                else -> SlideAlign.LEFT
            }
            val bullet = runCatching { paragraph.bulletStyle != null }.getOrDefault(false)
            val runs = mutableListOf<SlideRun>()
            for (run in paragraph.textRuns) {
                val text = runCatching { run.rawText }.getOrNull().orEmpty()
                if (text.isEmpty()) continue
                val size = runCatching { run.fontSize }.getOrNull()?.toFloat()?.takeIf { it > 0.5f } ?: 18f
                runs += SlideRun(
                    text = text,
                    bold = runCatching { run.isBold }.getOrDefault(false),
                    italic = runCatching { run.isItalic }.getOrDefault(false),
                    underline = runCatching { run.isUnderlined }.getOrDefault(false),
                    strike = runCatching { run.isStrikethrough }.getOrDefault(false),
                    fontSize = size,
                    color = paintColorArgb(runCatching { run.fontColor }.getOrNull()),
                )
            }
            if (runs.isNotEmpty()) result += SlideParagraph(runs, alignment, bullet)
        }
        return result
    }

    private fun pageSize(): Pair<Float, Float> {
        val show: Any = xslf ?: hslf ?: return 720f to 540f
        val dimension = runCatching { show.javaClass.getMethod("getPageSize").invoke(show) }.getOrNull()
        val width = dimensionValue(dimension, "width")
        val height = dimensionValue(dimension, "height")
        return if (width > 0f && height > 0f) width to height else 720f to 540f
    }

    private fun fallbackFrame(index: Int, total: Int, pageWidth: Float, pageHeight: Float): FloatArray {
        val count = total.coerceAtLeast(1)
        val slot = pageHeight * 0.92f / count
        return floatArrayOf(
            pageWidth * 0.06f,
            pageHeight * 0.04f + index * slot,
            pageWidth * 0.88f,
            (slot - pageHeight * 0.015f).coerceAtLeast(28f),
        )
    }

    override fun close() {
        runCatching { xslf?.close() }
        runCatching { hslf?.close() }
    }

    private companion object {
        private val noArgMethodCache = HashMap<String, Method?>()
        private val poiXmlUnitsParseLength: Method? by lazy {
            runCatching {
                val units = Class.forName("org.apache.poi.ooxml.util.POIXMLUnits")
                units.methods.firstOrNull { it.name == "parseLength" && it.parameterCount == 1 }
            }.getOrNull()
        }

        fun isZip(input: ByteArray): Boolean =
            input.size >= 2 && input[0] == 'P'.code.toByte() && input[1] == 'K'.code.toByte()

        fun openShows(file: File): Triple<XMLSlideShow?, HSLFSlideShow?, Boolean> {
            BufferedInputStream(file.inputStream(), 32 * 1024).use { stream ->
                stream.mark(2)
                val b0 = stream.read()
                val b1 = stream.read()
                stream.reset()
                val zip = b0 == 'P'.code && b1 == 'K'.code
                return if (zip) {
                    Triple(XMLSlideShow(stream), null, false)
                } else {
                    Triple(null, HSLFSlideShow(stream), true)
                }
            }
        }

        fun cachedNoArgMethod(clazz: Class<*>, name: String): Method? {
            val key = "${clazz.name}#$name"
            synchronized(noArgMethodCache) {
                if (noArgMethodCache.containsKey(key)) return noArgMethodCache[key]
                val found = runCatching { clazz.getMethod(name) }.getOrNull()
                noArgMethodCache[key] = found
                return found
            }
        }

        fun invokeNoArg(target: Any, name: String): Any? {
            val method = cachedNoArgMethod(target.javaClass, name) ?: return null
            return runCatching { method.invoke(target) }.getOrNull()
        }

        fun placeholderName(shape: Any): String? = invokeNoArg(shape, "getTextType")?.toString()

        /** Reads speaker notes from a slide without creating a notes slide when none exists. */
        fun notesTextOf(slide: Any): String {
            val notes = runCatching { slide.javaClass.getMethod("getNotes").invoke(slide) }.getOrNull() ?: return ""
            val shapes = runCatching { notes.javaClass.getMethod("getShapes").invoke(notes) as? List<*> }.getOrNull() ?: return ""
            val textShapes = shapes.filterIsInstance<TextShape<*, *>>()
            val body = textShapes.firstOrNull { placeholderName(it) == "BODY" }
                ?: textShapes.firstOrNull { placeholderName(it) == null && it.text.isNotBlank() }
                ?: textShapes.firstOrNull { it.text.isNotBlank() }
                ?: return ""
            return body.text.orEmpty().trim()
        }

        fun SlideAlign.toPoi(): TextParagraph.TextAlign = when (this) {
            SlideAlign.LEFT -> TextParagraph.TextAlign.LEFT
            SlideAlign.CENTER -> TextParagraph.TextAlign.CENTER
            SlideAlign.RIGHT -> TextParagraph.TextAlign.RIGHT
            SlideAlign.JUSTIFY -> TextParagraph.TextAlign.JUSTIFY
        }

        fun dimensionValue(dimension: Any?, name: String): Float {
            if (dimension == null) return 0f
            val capitalized = name.replaceFirstChar { it.uppercase() }
            runCatching {
                val value = dimension.javaClass.getMethod("get$capitalized").invoke(dimension)
                if (value is Number) return value.toFloat()
            }
            runCatching {
                val value = dimension.javaClass.getField(name).get(dimension)
                if (value is Number) return value.toFloat()
            }
            return 0f
        }

        fun poiColorToArgb(color: Any?): Int? {
            if (color == null) return null
            val red = (invokeNoArg(color, "getRed") as? Number)?.toInt() ?: return null
            val green = (invokeNoArg(color, "getGreen") as? Number)?.toInt() ?: return null
            val blue = (invokeNoArg(color, "getBlue") as? Number)?.toInt() ?: return null
            return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
        }

        fun paintColorArgb(paint: Any?): Int? {
            if (paint == null) return null
            val solid = invokeNoArg(paint, "getSolidColor")
            if (solid != null) {
                return poiColorToArgb(invokeNoArg(solid, "getColor"))
            }
            return poiColorToArgb(paint)
        }

        fun simpleColor(shape: Any, methodName: String): Int? =
            poiColorToArgb(invokeNoArg(shape, methodName))

        fun backgroundArgb(slide: Any): Int? {
            val background = invokeNoArg(slide, "getBackground") ?: return null
            return simpleColor(background, "getFillColor")
        }

        fun setFillColorReflect(target: Any, argb: Int?) {
            val color = argb?.let { PoiColor(Color.red(it), Color.green(it), Color.blue(it)) }
            val method = target.javaClass.methods.firstOrNull { candidate ->
                if (candidate.name != "setFillColor" || candidate.parameterCount != 1) return@firstOrNull false
                if (color != null) candidate.parameterTypes[0].isInstance(color) else candidate.parameterTypes[0].name.contains("Color")
            } ?: error("This element does not support fill colour.")
            runCatching { method.invoke(target, color) }.getOrElse { throw IllegalStateException("Fill colour could not be changed: ${it.message}") }
        }

        fun setLineColorReflect(target: Any, argb: Int?) {
            val color = argb?.let { PoiColor(Color.red(it), Color.green(it), Color.blue(it)) }
            val method = target.javaClass.methods.firstOrNull { candidate ->
                candidate.name == "setLineColor" && candidate.parameterCount == 1 &&
                    (color == null || candidate.parameterTypes[0].isInstance(color))
            } ?: return
            runCatching { method.invoke(target, color) }
        }

        fun numericSetter(target: Any, name: String, value: Long) {
            val method = target.javaClass.methods.firstOrNull { candidate ->
                if (candidate.name != name || candidate.parameterCount != 1) return@firstOrNull false
                val type = candidate.parameterTypes[0]
                type == java.lang.Long.TYPE || type == java.lang.Long::class.java ||
                    type == Integer.TYPE || type == java.lang.Integer::class.java
            } ?: error("Missing $name on ${target.javaClass.simpleName}")
            val type = method.parameterTypes[0]
            val argument: Any = if (type == Integer.TYPE || type == java.lang.Integer::class.java) value.toInt() else value
            method.invoke(target, argument)
        }

        fun numericGetter(target: Any, suffix: String): Long {
            val value = invokeNoArg(target, "get$suffix")
            if (value is Number) return value.toLong()
            val raw = invokeNoArg(target, "xget$suffix") ?: return 0L
            val parse = poiXmlUnitsParseLength ?: return 0L
            return runCatching { (parse.invoke(null, raw) as Number).toLong() }.getOrDefault(0L)
        }

        /** Reads shape geometry from the OOXML shape XML without touching java.awt.geom.Rectangle2D. */
        fun xslfFrame(shape: Any): FloatArray? {
            val properties = shapeSpPr(shape) ?: return null
            val transform = (if (invokeNoArg(properties, "isSetXfrm") == true) {
                invokeNoArg(properties, "getXfrm")
            } else null) ?: return null
            val offset = (if (invokeNoArg(transform, "isSetOff") == true) {
                invokeNoArg(transform, "getOff")
            } else null) ?: return null
            val extent = (if (invokeNoArg(transform, "isSetExt") == true) {
                invokeNoArg(transform, "getExt")
            } else null) ?: return null
            val x = numericGetter(offset, "X") / 12700f
            val y = numericGetter(offset, "Y") / 12700f
            val width = numericGetter(extent, "Cx") / 12700f
            val height = numericGetter(extent, "Cy") / 12700f
            if (width <= 0.5f || height <= 0.5f) return null
            return floatArrayOf(x, y, width, height)
        }

        fun shapeSpPr(shape: Any): Any? {
            val xml = invokeNoArg(shape, "getXmlObject") ?: return null
            return invokeNoArg(xml, "getSpPr")
        }

        fun setXslfFrame(shape: Any, x: Float, y: Float, width: Float, height: Float) {
            val properties = shapeSpPr(shape) ?: error("This shape has no editable geometry.")
            val cls = properties.javaClass
            val transform = if (runCatching { cls.getMethod("isSetXfrm").invoke(properties) as Boolean }.getOrDefault(false)) {
                cls.getMethod("getXfrm").invoke(properties)
            } else {
                cls.getMethod("addNewXfrm").invoke(properties)
            }
            val tcls = transform.javaClass
            val offset = if (runCatching { tcls.getMethod("isSetOff").invoke(transform) as Boolean }.getOrDefault(false)) {
                tcls.getMethod("getOff").invoke(transform)
            } else {
                tcls.getMethod("addNewOff").invoke(transform)
            }
            val extent = if (runCatching { tcls.getMethod("isSetExt").invoke(transform) as Boolean }.getOrDefault(false)) {
                tcls.getMethod("getExt").invoke(transform)
            } else {
                tcls.getMethod("addNewExt").invoke(transform)
            }
            numericSetter(offset, "setX", (x * 12700f).roundToLong())
            numericSetter(offset, "setY", (y * 12700f).roundToLong())
            numericSetter(extent, "setCx", (width * 12700f).roundToLong())
            numericSetter(extent, "setCy", (height * 12700f).roundToLong())
        }

        fun findMethod(clazz: Class<*>, name: String, parameterCount: Int): java.lang.reflect.Method {
            var current: Class<*>? = clazz
            while (current != null) {
                val method = current.declaredMethods.firstOrNull { it.name == name && it.parameterCount == parameterCount }
                if (method != null) {
                    method.isAccessible = true
                    return method
                }
                current = current.superclass
            }
            error("Method $name with $parameterCount parameters was not found on ${clazz.name}.")
        }

        fun slideSpTree(slide: Any): Any {
            val slideXml = slide.javaClass.getMethod("getXmlObject").invoke(slide)
            val commonData = slideXml.javaClass.getMethod("getCSld").invoke(slideXml)
            return commonData.javaClass.getMethod("getSpTree").invoke(commonData)
        }

        /**
         * Builds an XSLF text box, auto shape or picture directly from its OOXML prototype. POI's
         * XSLFDrawing constructors call setAnchor(new Rectangle2D.Double()), which is unavailable
         * on Android because java.awt.geom is not part of the platform. This path creates the exact
         * same XML and POI wrapper without touching AWT, then positions it through the shape's XML.
         */
        fun createXslfShape(
            slide: XSLFSlide,
            prototypeClassName: String,
            addNewMethod: String,
            vararg prototypeArgs: Any?,
        ): Any {
            val shapes = slide.shapes
            @Suppress("UNCHECKED_CAST")
            val mutableShapes = shapes as MutableList<XSLFShape>
            val shapeId = (findMethod(slide.javaClass, "allocateShapeId", 0).invoke(slide) as Number).toInt()
            val prototypeClass = Class.forName(prototypeClassName)
            val prototype = prototypeClass.declaredMethods.firstOrNull {
                it.name == "prototype" && it.parameterCount == prototypeArgs.size + 1
            } ?: error("No shape prototype was found on $prototypeClassName.")
            prototype.isAccessible = true
            val prototypeObject = prototype.invoke(null, *arrayOf<Any?>(shapeId, *prototypeArgs))
            val tree = slideSpTree(slide)
            val element = tree.javaClass.getMethod(addNewMethod).invoke(tree)
            val setter = element.javaClass.methods.firstOrNull { it.name == "set" && it.parameterCount == 1 }
                ?: error("The shape XML element could not be initialised.")
            setter.invoke(element, prototypeObject)
            val constructor = prototypeClass.declaredConstructors.firstOrNull {
                it.parameterCount == 2 && it.parameterTypes[1].isAssignableFrom(slide.javaClass)
            } ?: error("No Android-compatible constructor was found on $prototypeClassName.")
            constructor.isAccessible = true
            val shape = constructor.newInstance(element, slide) as XSLFShape
            findMethod(shape.javaClass, "setParent", 1).invoke(shape, slide)
            mutableShapes.add(shape)
            return shape
        }

        fun addXslfImageRelation(slide: XSLFSlide, pictureData: XSLFPictureData): String {
            val relationClass = Class.forName("org.apache.poi.xslf.usermodel.XSLFRelation")
            val images = relationClass.enumConstants?.firstOrNull { (it as? Enum<*>)?.name == "IMAGES" }
                ?: runCatching { relationClass.getField("IMAGES").get(null) }.getOrNull()
                ?: error("The image relationship type was not found.")
            var current: Class<*>? = slide.javaClass
            var method: java.lang.reflect.Method? = null
            while (current != null && method == null) {
                method = current.declaredMethods.firstOrNull {
                    it.name == "addRelation" && it.parameterCount == 3 && it.parameterTypes[1].isInstance(images)
                }
                current = current.superclass
            }
            val addRelation = method ?: error("The slide cannot create image relationships.")
            addRelation.isAccessible = true
            val relationPart = addRelation.invoke(slide, null, images, pictureData)
            val relationship = relationPart.javaClass.methods.firstOrNull { it.name == "getRelationship" && it.parameterCount == 0 }
                ?.invoke(relationPart) ?: error("The image relationship was not created.")
            return relationship.javaClass.methods.firstOrNull { it.name == "getId" && it.parameterCount == 0 }
                ?.invoke(relationship) as? String ?: error("The image relationship has no id.")
        }

        fun createBlankXslfSlide(show: XMLSlideShow): XSLFSlide {
            val master = show.slideMasters.firstOrNull() ?: error("This presentation has no slide master.")
            val layouts = master.slideLayouts.toList()
            val layout = layouts.minByOrNull { it.shapes.size } ?: error("This presentation has no slide layouts.")
            if (layout.shapes.isEmpty()) return show.createSlide(layout)
            // Copying a populated layout uses Rectangle2D in POI. Temporarily clear the template,
            // create the blank slide, then restore the layout XML exactly as it was.
            val layoutXml = layout.javaClass.getMethod("getXmlObject").invoke(layout)
            val commonData = layoutXml.javaClass.getMethod("getCSld").invoke(layoutXml)
            val tree = commonData.javaClass.getMethod("getSpTree").invoke(commonData)
            val backup = tree.javaClass.getMethod("copy").invoke(tree)
            layout.clear()
            return try {
                show.createSlide(layout)
            } finally {
                runCatching {
                    tree.javaClass.methods.firstOrNull { it.name == "set" && it.parameterCount == 1 }?.invoke(tree, backup)
                }
            }
        }

        fun setAutoShapeType(shape: Any, name: String) {
            val method = shape.javaClass.methods.firstOrNull { it.name == "setShapeType" && it.parameterCount == 1 } ?: return
            val enumType = method.parameterTypes[0]
            val constant = enumType.enumConstants?.firstOrNull { (it as? Enum<*>)?.name == name } ?: return
            method.invoke(shape, constant)
        }
    }
}

class SlidesViewModelFactory(
    private val app: Application,
    private val file: File,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = SlidesViewModel(app, file) as T
}

class SlidesViewModel(app: Application, private val file: File) : AndroidViewModel(app) {
    private var session: SlidesSession? = null

    /** Shared bounded cache for decoded slide images (stage + downsampled thumbnails). */
    private val imageCache = object : LruCache<String, ImageBitmap>(computeImageCacheBytes()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4).coerceAtLeast(1)
    }

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var deck by mutableStateOf<SlideDeck?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set
    var dirty by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun decodeImage(id: String, bytes: ByteArray, maxDimPx: Int): ImageBitmap? {
        val key = "$id@$maxDimPx"
        imageCache.get(key)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimPx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull() ?: return null
        decoded.prepareToDraw()
        val image = decoded.asImageBitmap()
        imageCache.put(key, image)
        return image
    }

    private fun load() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val loaded = SlidesSession(file)
                    loaded to loaded.snapshot()
                }
            }
            result.onSuccess { (loaded, snap) ->
                session = loaded
                deck = snap
                loading = false
            }.onFailure { throwable ->
                loading = false
                error = throwable.message ?: "The presentation could not be opened."
            }
        }
    }

    suspend fun exportBytes(): ByteArray {
        val loaded = session ?: error("The presentation is not loaded.")
        return withContext(Dispatchers.IO) { loaded.bytes() }
    }

    fun markSaved() {
        dirty = false
    }

    private fun mutate(
        success: String,
        onMessage: (String) -> Unit,
        block: (SlidesSession) -> Unit,
    ) {
        val loaded = session ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    block(loaded)
                    loaded.snapshot()
                }
            }
            result.onSuccess { updated ->
                deck = updated
                revision += 1
                dirty = true
                if (success.isNotBlank()) onMessage(success)
            }.onFailure { onMessage("Could not edit presentation: ${it.message ?: "unknown error"}") }
        }
    }

    fun updateText(slideIndex: Int, shapeIndex: Int, text: String, style: SlideEditStyle, onMessage: (String) -> Unit) =
        mutate("Slide text updated.", onMessage) { it.updateText(slideIndex, shapeIndex, text, style) }

    fun setBackground(slideIndex: Int, argb: Int, onMessage: (String) -> Unit) =
        mutate("Slide background updated.", onMessage) { it.setBackground(slideIndex, argb) }

    fun addSlide(onMessage: (String) -> Unit) =
        mutate("Slide added at the end.", onMessage) { it.addSlide() }

    fun deleteSlide(index: Int, onMessage: (String) -> Unit) =
        mutate("Slide deleted.", onMessage) { it.deleteSlide(index) }

    fun moveSlide(from: Int, to: Int, onMessage: (String) -> Unit) =
        mutate("Slide moved.", onMessage) { it.moveSlide(from, to) }

    fun addTextBox(slideIndex: Int, text: String, onMessage: (String) -> Unit) =
        mutate("Text box added. Tap it to edit.", onMessage) { it.addTextBox(slideIndex, text) }

    fun addShape(slideIndex: Int, ellipse: Boolean, onMessage: (String) -> Unit) =
        mutate("${if (ellipse) "Ellipse" else "Rectangle"} added.", onMessage) { it.addShape(slideIndex, ellipse) }

    fun addImage(slideIndex: Int, bytes: ByteArray, onMessage: (String) -> Unit) =
        mutate("Image added.", onMessage) { it.addImage(slideIndex, bytes) }

    fun setNotes(slideIndex: Int, text: String, onMessage: (String) -> Unit) =
        mutate("Speaker notes saved.", onMessage) { it.setNotes(slideIndex, text) }

    override fun onCleared() {
        imageCache.evictAll()
        session?.close()
        session = null
        super.onCleared()
    }

    private companion object {
        fun computeImageCacheBytes(): Int {
            val budget = Runtime.getRuntime().maxMemory() / 8L
            return budget.coerceIn(12L * 1024L * 1024L, 36L * 1024L * 1024L).toInt()
        }
    }
}
