package app.pocketpdf.engine.pdf

import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLine
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationSquareCircle
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import java.io.File
import java.util.Calendar
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class MarkupKind(val subType: String, val label: String) {
    Highlight(PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT, "Highlight"),
    Underline(PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE, "Underline"),
    Strikeout(PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT, "Strikethrough"),
    Squiggly(PDAnnotationTextMarkup.SUB_TYPE_SQUIGGLY, "Squiggly"),
}

enum class InkToolKind(val label: String) {
    Pen("Pen"),
    Pencil("Pencil"),
    CoverPen("Coverpen"),
}

enum class ShapeKind(val label: String) {
    Line("Line"),
    Arrow("Arrow"),
    DoubleArrow("Double Arrow"),
    Rectangle("Rectangle"),
    Circle("Circle / Oval"),
}

enum class FormFieldKind(val label: String) {
    Text("Text"),
    Checkbox("Checkbox"),
    Radio("Radio"),
    Dropdown("Dropdown"),
    Date("Date"),
}

data class AnnotationSummary(
    val pageIndex: Int,
    val annotIndex: Int,
    val subType: String,
    val label: String,
    val contents: String,
    val author: String,
    val bounds: NormRect,
    val colorArgb: Int,
    val isReply: Boolean = false,
)

data class FormFieldItem(
    val fqName: String,
    val label: String,
    val kind: FormFieldKind,
    val pageIndex: Int,
    val bounds: NormRect,
    val value: String,
    val checked: Boolean,
    val options: List<String>,
    val readOnly: Boolean,
)

data class PdfLinkItem(
    val pageIndex: Int,
    val annotIndex: Int,
    val bounds: NormRect,
    val url: String?,
    val targetPage: Int?,
)

/**
 * Handles reading, creating, deleting, flattening, and exporting standard PDF annotations
 * (Module 2), links (Module 3.3), and AcroForm fill/creation (Module 5).
 */
object PdfAnnotationEngine {

    private val COS_IRT = COSName.getPDFName("IRT")

    // ---- Coordinate Helpers ----------------------------------------------------------------

    fun displayNormToPdf(page: PDPage, nx: Float, ny: Float): Pair<Float, Float> {
        val box = page.cropBox ?: page.mediaBox
        val pw = box.width
        val ph = box.height
        val rot = ((page.rotation % 360) + 360) % 360
        val dispW = if (rot == 90 || rot == 270) ph else pw
        val dispH = if (rot == 90 || rot == 270) pw else ph
        val dx = nx * dispW
        val dy = ny * dispH
        val (rx, ry) = when (rot) {
            90 -> dy to dx
            180 -> (pw - dx) to dy
            270 -> (pw - dy) to (ph - dx)
            else -> dx to (ph - dy)
        }
        return (box.lowerLeftX + rx) to (box.lowerLeftY + ry)
    }

    fun pdfToDisplayNorm(page: PDPage, px: Float, py: Float): Pair<Float, Float> {
        val box = page.cropBox ?: page.mediaBox
        val pw = box.width
        val ph = box.height
        val rot = ((page.rotation % 360) + 360) % 360
        val dispW = if (rot == 90 || rot == 270) ph else pw
        val dispH = if (rot == 90 || rot == 270) pw else ph
        val rx = px - box.lowerLeftX
        val ry = py - box.lowerLeftY
        val (dx, dy) = when (rot) {
            90 -> ry to rx
            180 -> (pw - rx) to ry
            270 -> (ph - ry) to (pw - rx)
            else -> rx to (ph - ry)
        }
        return (dx / dispW).coerceIn(0f, 1f) to (dy / dispH).coerceIn(0f, 1f)
    }

    fun normRectToPdfRect(page: PDPage, r: NormRect): PDRectangle {
        val (x1, y1) = displayNormToPdf(page, r.left, r.bottom)
        val (x2, y2) = displayNormToPdf(page, r.right, r.top)
        val minX = minOf(x1, x2)
        val minY = minOf(y1, y2)
        val maxX = maxOf(x1, x2)
        val maxY = maxOf(y1, y2)
        return PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(2f), (maxY - minY).coerceAtLeast(2f))
    }

    fun pdfRectToNormRect(page: PDPage, r: PDRectangle): NormRect {
        val (nx1, ny1) = pdfToDisplayNorm(page, r.lowerLeftX, r.upperRightY)
        val (nx2, ny2) = pdfToDisplayNorm(page, r.upperRightX, r.lowerLeftY)
        return NormRect(
            left = minOf(nx1, nx2),
            top = minOf(ny1, ny2),
            right = maxOf(nx1, nx2),
            bottom = maxOf(ny1, ny2),
        )
    }

    private fun pdColor(argb: Int): PDColor {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return PDColor(floatArrayOf(r, g, b), PDDeviceRGB.INSTANCE)
    }

    private fun toArgb(color: PDColor?): Int {
        val comps = color?.components ?: return 0xFFF5A524.toInt()
        if (comps.size < 3) return 0xFFF5A524.toInt()
        val r = (comps[0].coerceIn(0f, 1f) * 255).toInt()
        val g = (comps[1].coerceIn(0f, 1f) * 255).toInt()
        val b = (comps[2].coerceIn(0f, 1f) * 255).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    // ---- Reading & Panel Listing -----------------------------------------------------------

    fun listAnnotations(pdfFile: File, password: String? = null): List<AnnotationSummary> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val out = ArrayList<AnnotationSummary>()
            for (p in 0 until d.numberOfPages) {
                val page = d.getPage(p)
                val annots = page.annotations
                annots.forEachIndexed { idx, a ->
                    val sub = a.subtype ?: "Annot"
                    if (sub == PDAnnotationWidget.SUB_TYPE) return@forEachIndexed
                    val rect = a.rectangle?.let { pdfRectToNormRect(page, it) } ?: NormRect(0f, 0f, 0f, 0f)
                    val author = (a as? PDAnnotationMarkup)?.titlePopup ?: ""
                    val isReply = a.cosObject.containsKey(COS_IRT)
                    val label = when {
                        isReply -> "Reply"
                        sub == PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT -> "Highlight"
                        sub == PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE -> "Underline"
                        sub == PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT -> "Strikethrough"
                        sub == PDAnnotationTextMarkup.SUB_TYPE_SQUIGGLY -> "Squiggly"
                        sub == PDAnnotationMarkup.SUB_TYPE_INK -> "Drawing"
                        sub == PDAnnotationLine.SUB_TYPE -> "Line / Arrow"
                        sub == PDAnnotationSquareCircle.SUB_TYPE_SQUARE -> "Rectangle"
                        sub == PDAnnotationSquareCircle.SUB_TYPE_CIRCLE -> "Circle"
                        sub == PDAnnotationMarkup.SUB_TYPE_FREETEXT -> "Text / Callout"
                        sub == PDAnnotationText.SUB_TYPE -> "Comment"
                        sub == PDAnnotationRubberStamp.SUB_TYPE -> "Stamp"
                        sub == PDAnnotationLink.SUB_TYPE -> "Link"
                        sub == "Redact" -> "Redaction Mark"
                        else -> sub
                    }
                    out.add(
                        AnnotationSummary(
                            pageIndex = p,
                            annotIndex = idx,
                            subType = sub,
                            label = label,
                            contents = a.contents.orEmpty(),
                            author = author,
                            bounds = rect,
                            colorArgb = toArgb(a.color),
                            isReply = isReply,
                        ),
                    )
                }
            }
            out
        }
    }

    fun deleteAnnotation(src: File, out: File, pageIndex: Int, annotIndex: Int) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val list = page.annotations
            if (annotIndex in list.indices) {
                val target = list[annotIndex]
                // Also remove direct reply annotations pointing to this item
                val toRemove = list.filter { it === target || it.cosObject.getItem(COS_IRT) === target.cosObject }
                list.removeAll(toRemove.toSet())
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    fun exportAnnotationsMarkdown(pdfFile: File, title: String): String {
        val items = listAnnotations(pdfFile)
        if (items.isEmpty()) return "# $title — Annotations\n\nNo annotations found."
        val sb = StringBuilder("# $title — Annotations\n\n")
        items.groupBy { it.pageIndex }.toSortedMap().forEach { (pageIdx, list) ->
            sb.append("## Page ${pageIdx + 1}\n")
            for (item in list) {
                val prefix = if (item.isReply) "  ↳ Reply" else "- **${item.label}**"
                val author = if (item.author.isNotBlank()) " (${item.author})" else ""
                val text = if (item.contents.isNotBlank()) ": ${item.contents}" else ""
                sb.append("$prefix$author$text\n")
            }
            sb.append("\n")
        }
        return sb.toString()
    }

    fun exportAnnotationsXfdf(pdfFile: File): String {
        val items = listAnnotations(pdfFile)
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val sb = StringBuilder(
            """<?xml version="1.0" encoding="UTF-8"?>
<xfdf xmlns="http://ns.adobe.com/xfdf/" xml:space="preserve">
  <annots>
""",
        )
        for (item in items) {
            val tag = item.subType.lowercase()
            val hex = String.format("#%06X", 0xFFFFFF and item.colorArgb)
            sb.append(
                """    <$tag page="${item.pageIndex}" color="$hex" title="${esc(item.author)}" rect="${item.bounds.left},${item.bounds.top},${item.bounds.right},${item.bounds.bottom}">
      <contents>${esc(item.contents)}</contents>
    </$tag>
""",
            )
        }
        sb.append("  </annots>\n</xfdf>\n")
        return sb.toString()
    }

    // ---- Module 2.1: Text Markup -----------------------------------------------------------

    fun addTextMarkup(
        src: File,
        out: File,
        pageIndex: Int,
        kind: MarkupKind,
        rects: List<NormRect>,
        colorArgb: Int,
        opacity: Float = 0.45f,
        note: String = "",
    ) {
        require(rects.isNotEmpty()) { "Select text or an area first." }
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val annot = PDAnnotationTextMarkup(kind.subType).apply {
                color = pdColor(colorArgb)
                constantOpacity = if (kind == MarkupKind.Highlight) opacity.coerceIn(0.15f, 0.9f) else 1f
                contents = note
                setModifiedDate(Calendar.getInstance())
            }
            val quads = FloatArray(rects.size * 8)
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            rects.forEachIndexed { idx, nr ->
                val pr = normRectToPdfRect(page, nr)
                val x1 = pr.lowerLeftX
                val y1 = pr.lowerLeftY
                val x2 = pr.upperRightX
                val y2 = pr.upperRightY
                minX = minOf(minX, x1)
                minY = minOf(minY, y1)
                maxX = maxOf(maxX, x2)
                maxY = maxOf(maxY, y2)
                val base = idx * 8
                // Top-left, top-right, bottom-left, bottom-right
                quads[base] = x1; quads[base + 1] = y2
                quads[base + 2] = x2; quads[base + 3] = y2
                quads[base + 4] = x1; quads[base + 5] = y1
                quads[base + 6] = x2; quads[base + 7] = y1
            }
            val union = PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(2f), (maxY - minY).coerceAtLeast(2f))
            annot.rectangle = union
            annot.quadPoints = quads

            // Build normal appearance stream so all viewers render Highlight/Underline/Strikeout/Squiggly
            val ap = PDAppearanceStream(doc).apply {
                bBox = union
                resources = PDResources()
            }
            PDPageContentStream(doc, ap).use { cs ->
                val gs = PDExtendedGraphicsState().apply {
                    setNonStrokingAlphaConstant(annot.constantOpacity)
                    setStrokingAlphaConstant(annot.constantOpacity)
                }
                cs.setGraphicsStateParameters(gs)
                cs.setNonStrokingColor(pdColor(colorArgb))
                cs.setStrokingColor(pdColor(colorArgb))
                for (i in rects.indices) {
                    val b = i * 8
                    val x1 = quads[b]; val yTop = quads[b + 1]; val x2 = quads[b + 2]; val yBot = quads[b + 5]
                    val h = (yTop - yBot).coerceAtLeast(2f)
                    when (kind) {
                        MarkupKind.Highlight -> {
                            cs.addRect(x1, yBot, x2 - x1, h)
                            cs.fill()
                        }
                        MarkupKind.Underline -> {
                            cs.setLineWidth((h * 0.08f).coerceIn(1f, 2.5f))
                            cs.moveTo(x1, yBot + h * 0.1f)
                            cs.lineTo(x2, yBot + h * 0.1f)
                            cs.stroke()
                        }
                        MarkupKind.Strikeout -> {
                            cs.setLineWidth((h * 0.08f).coerceIn(1f, 2.5f))
                            cs.moveTo(x1, yBot + h * 0.48f)
                            cs.lineTo(x2, yBot + h * 0.48f)
                            cs.stroke()
                        }
                        MarkupKind.Squiggly -> {
                            cs.setLineWidth((h * 0.07f).coerceIn(0.8f, 2f))
                            val step = 4f
                            val amp = (h * 0.08f).coerceIn(1.2f, 2.5f)
                            val yBase = yBot + amp + 0.5f
                            var x = x1
                            var up = true
                            cs.moveTo(x, yBase)
                            while (x < x2) {
                                x = minOf(x + step, x2)
                                cs.lineTo(x, if (up) yBase + amp else yBase - amp)
                                up = !up
                            }
                            cs.stroke()
                        }
                    }
                }
            }
            annot.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            page.annotations.add(annot)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 2.2 & 2.3: Freehand Ink (Pen, Pencil, Coverpen) ----------------------------

    data class InkStrokeInput(
        val points: List<Pair<Float, Float>>, // normalized 0..1 display coords
        val colorArgb: Int,
        val widthDp: Float,
        val opacity: Float,
    )

    fun addInkStrokes(
        src: File,
        out: File,
        pageIndex: Int,
        strokes: List<InkStrokeInput>,
        kind: InkToolKind,
    ) {
        val valid = strokes.filter { it.points.size >= 2 }
        require(valid.isNotEmpty()) { "Draw at least one stroke first." }
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            for (s in valid) {
                val pdfCoords = FloatArray(s.points.size * 2)
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = -Float.MAX_VALUE
                var maxY = -Float.MAX_VALUE
                s.points.forEachIndexed { idx, (nx, ny) ->
                    val (px, py) = displayNormToPdf(page, nx, ny)
                    pdfCoords[idx * 2] = px
                    pdfCoords[idx * 2 + 1] = py
                    if (px < minX) minX = px
                    if (px > maxX) maxX = px
                    if (py < minY) minY = py
                    if (py > maxY) maxY = py
                }
                val pad = s.widthDp.coerceAtLeast(2f)
                val rect = PDRectangle(
                    minX - pad,
                    minY - pad,
                    (maxX - minX + pad * 2).coerceAtLeast(4f),
                    (maxY - minY + pad * 2).coerceAtLeast(4f),
                )
                val effectiveOpacity = when (kind) {
                    InkToolKind.CoverPen -> 1f
                    InkToolKind.Pencil -> (s.opacity * 0.75f).coerceIn(0.15f, 1f)
                    InkToolKind.Pen -> s.opacity.coerceIn(0.15f, 1f)
                }
                val annot = PDAnnotationMarkup().apply {
                    cosObject.setName(COSName.SUBTYPE, PDAnnotationMarkup.SUB_TYPE_INK)
                    rectangle = rect
                    inkList = arrayOf(pdfCoords)
                    color = pdColor(s.colorArgb)
                    constantOpacity = effectiveOpacity
                    borderStyle = PDBorderStyleDictionary().apply { width = s.widthDp }
                    contents = kind.label
                    setModifiedDate(Calendar.getInstance())
                }
                val ap = PDAppearanceStream(doc).apply {
                    bBox = rect
                    resources = PDResources()
                }
                PDPageContentStream(doc, ap).use { cs ->
                    val gs = PDExtendedGraphicsState().apply { setStrokingAlphaConstant(effectiveOpacity) }
                    cs.setGraphicsStateParameters(gs)
                    cs.setStrokingColor(pdColor(s.colorArgb))
                    cs.setLineWidth(s.widthDp)
                    cs.setLineCapStyle(1)
                    cs.setLineJoinStyle(1)
                    cs.moveTo(pdfCoords[0], pdfCoords[1])
                    for (i in 2 until pdfCoords.size step 2) {
                        cs.lineTo(pdfCoords[i], pdfCoords[i + 1])
                    }
                    cs.stroke()
                }
                annot.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
                page.annotations.add(annot)
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 2.4: Vector Shapes & Callouts ----------------------------------------------

    fun addShape(
        src: File,
        out: File,
        pageIndex: Int,
        kind: ShapeKind,
        startNorm: Pair<Float, Float>,
        endNorm: Pair<Float, Float>,
        strokeColorArgb: Int,
        fillColorArgb: Int? = null,
        strokeWidthPt: Float = 2.5f,
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val (x1, y1) = displayNormToPdf(page, startNorm.first, startNorm.second)
            val (x2, y2) = displayNormToPdf(page, endNorm.first, endNorm.second)
            val pad = strokeWidthPt + 10f
            val minX = minOf(x1, x2)
            val minY = minOf(y1, y2)
            val maxX = maxOf(x1, x2)
            val maxY = maxOf(y1, y2)
            val rect = PDRectangle(minX - pad, minY - pad, (maxX - minX + pad * 2).coerceAtLeast(16f), (maxY - minY + pad * 2).coerceAtLeast(16f))

            val annot: PDAnnotation = when (kind) {
                ShapeKind.Line, ShapeKind.Arrow, ShapeKind.DoubleArrow -> {
                    PDAnnotationLine().apply {
                        rectangle = rect
                        line = floatArrayOf(x1, y1, x2, y2)
                        color = pdColor(strokeColorArgb)
                        borderStyle = PDBorderStyleDictionary().apply { width = strokeWidthPt }
                        startPointEndingStyle = if (kind == ShapeKind.DoubleArrow) PDAnnotationLine.LE_OPEN_ARROW else PDAnnotationLine.LE_NONE
                        endPointEndingStyle = if (kind != ShapeKind.Line) PDAnnotationLine.LE_OPEN_ARROW else PDAnnotationLine.LE_NONE
                        val ap = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
                        PDPageContentStream(doc, ap).use { cs ->
                            cs.setStrokingColor(pdColor(strokeColorArgb))
                            cs.setLineWidth(strokeWidthPt)
                            cs.setLineCapStyle(1)
                            cs.moveTo(x1, y1)
                            cs.lineTo(x2, y2)
                            cs.stroke()
                            if (kind != ShapeKind.Line) {
                                drawArrowHead(cs, x1, y1, x2, y2, strokeWidthPt)
                            }
                            if (kind == ShapeKind.DoubleArrow) {
                                drawArrowHead(cs, x2, y2, x1, y1, strokeWidthPt)
                            }
                        }
                        appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
                    }
                }
                ShapeKind.Rectangle, ShapeKind.Circle -> {
                    val sub = if (kind == ShapeKind.Rectangle) PDAnnotationSquareCircle.SUB_TYPE_SQUARE else PDAnnotationSquareCircle.SUB_TYPE_CIRCLE
                    val tight = PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(12f), (maxY - minY).coerceAtLeast(12f))
                    val apBox = PDRectangle(minX - strokeWidthPt, minY - strokeWidthPt, tight.width + strokeWidthPt * 2, tight.height + strokeWidthPt * 2)
                    PDAnnotationSquareCircle(sub).apply {
                        rectangle = apBox
                        color = pdColor(strokeColorArgb)
                        if (fillColorArgb != null) interiorColor = pdColor(fillColorArgb)
                        borderStyle = PDBorderStyleDictionary().apply { width = strokeWidthPt }
                        val ap = PDAppearanceStream(doc).apply { bBox = apBox; resources = PDResources() }
                        PDPageContentStream(doc, ap).use { cs ->
                            cs.setStrokingColor(pdColor(strokeColorArgb))
                            cs.setLineWidth(strokeWidthPt)
                            if (fillColorArgb != null) cs.setNonStrokingColor(pdColor(fillColorArgb))
                            if (kind == ShapeKind.Rectangle) {
                                cs.addRect(tight.lowerLeftX, tight.lowerLeftY, tight.width, tight.height)
                            } else {
                                drawOvalPath(cs, tight.lowerLeftX, tight.lowerLeftY, tight.width, tight.height)
                            }
                            if (fillColorArgb != null) cs.fillAndStroke() else cs.stroke()
                        }
                        appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
                    }
                }
            }
            page.annotations.add(annot)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    private fun drawArrowHead(cs: PDPageContentStream, fx: Float, fy: Float, tx: Float, ty: Float, strokeW: Float) {
        val angle = atan2((ty - fy).toDouble(), (tx - fx).toDouble())
        val headLen = (strokeW * 4.5f).coerceIn(8f, 22f)
        val spread = Math.toRadians(28.0)
        val ax1 = tx - (headLen * cos(angle - spread)).toFloat()
        val ay1 = ty - (headLen * sin(angle - spread)).toFloat()
        val ax2 = tx - (headLen * cos(angle + spread)).toFloat()
        val ay2 = ty - (headLen * sin(angle + spread)).toFloat()
        cs.moveTo(ax1, ay1)
        cs.lineTo(tx, ty)
        cs.lineTo(ax2, ay2)
        cs.stroke()
    }

    private fun drawOvalPath(cs: PDPageContentStream, x: Float, y: Float, w: Float, h: Float) {
        val k = 0.55228475f
        val rx = w / 2f
        val ry = h / 2f
        val cx = x + rx
        val cy = y + ry
        val ox = rx * k
        val oy = ry * k
        cs.moveTo(cx - rx, cy)
        cs.curveTo(cx - rx, cy + oy, cx - ox, cy + ry, cx, cy + ry)
        cs.curveTo(cx + ox, cy + ry, cx + rx, cy + oy, cx + rx, cy)
        cs.curveTo(cx + rx, cy - oy, cx + ox, cy - ry, cx, cy - ry)
        cs.curveTo(cx - ox, cy - ry, cx - rx, cy - oy, cx - rx, cy)
        cs.closePath()
    }

    fun addCalloutOrTextBox(
        src: File,
        out: File,
        pageIndex: Int,
        boxNorm: NormRect,
        text: String,
        colorArgb: Int,
        isCallout: Boolean,
        anchorNorm: Pair<Float, Float>? = null,
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val boxRect = normRectToPdfRect(page, boxNorm)
            val anchorPdf = anchorNorm?.let { displayNormToPdf(page, it.first, it.second) }
            val fullRect = if (anchorPdf != null) {
                val minX = minOf(boxRect.lowerLeftX, anchorPdf.first) - 4f
                val minY = minOf(boxRect.lowerLeftY, anchorPdf.second) - 4f
                val maxX = maxOf(boxRect.upperRightX, anchorPdf.first) + 4f
                val maxY = maxOf(boxRect.upperRightY, anchorPdf.second) + 4f
                PDRectangle(minX, minY, maxX - minX, maxY - minY)
            } else {
                boxRect
            }

            val annot = PDAnnotationMarkup().apply {
                cosObject.setName(COSName.SUBTYPE, PDAnnotationMarkup.SUB_TYPE_FREETEXT)
                rectangle = fullRect
                contents = text
                color = pdColor(colorArgb)
                defaultAppearance = "/Helv 11 Tf 0 0 0 rg"
                if (isCallout && anchorPdf != null) {
                    intent = "FreeTextCallout"
                    val kneeX = (anchorPdf.first + boxRect.lowerLeftX) * 0.5f
                    val kneeY = boxRect.lowerLeftY + boxRect.height * 0.5f
                    callout = floatArrayOf(anchorPdf.first, anchorPdf.second, kneeX, kneeY, boxRect.lowerLeftX, kneeY)
                }
            }

            val ap = PDAppearanceStream(doc).apply {
                bBox = fullRect
                resources = PDResources().apply { put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA) }
            }
            PDPageContentStream(doc, ap).use { cs ->
                cs.setNonStrokingColor(0.99f, 0.98f, 0.92f)
                cs.setStrokingColor(pdColor(colorArgb))
                cs.setLineWidth(1.5f)
                cs.addRect(boxRect.lowerLeftX, boxRect.lowerLeftY, boxRect.width, boxRect.height)
                cs.fillAndStroke()
                if (isCallout && anchorPdf != null) {
                    val midY = boxRect.lowerLeftY + boxRect.height * 0.5f
                    cs.moveTo(boxRect.lowerLeftX, midY)
                    cs.lineTo(anchorPdf.first, anchorPdf.second)
                    cs.stroke()
                    drawArrowHead(cs, boxRect.lowerLeftX, midY, anchorPdf.first, anchorPdf.second, 1.8f)
                }
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA, 11f)
                cs.setNonStrokingColor(0.08f, 0.08f, 0.09f)
                cs.newLineAtOffset(boxRect.lowerLeftX + 6f, boxRect.upperRightY - 15f)
                val safe = text.replace(Regex("[^\\u0020-\\u007E\\n]"), " ")
                for (line in safe.split('\n').take(6)) {
                    cs.showText(line)
                    cs.newLineAtOffset(0f, -14f)
                }
                cs.endText()
            }
            annot.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            page.annotations.add(annot)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 2.5: Sticky Notes & Reply Threads ------------------------------------------

    fun addStickyComment(
        src: File,
        out: File,
        pageIndex: Int,
        nx: Float,
        ny: Float,
        text: String,
        author: String = "PocketPDF User",
        colorArgb: Int = 0xFFEBE0A6.toInt(),
        replyToAnnotIndex: Int? = null,
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val (px, py) = displayNormToPdf(page, nx, ny)
            val rect = PDRectangle(px, (py - 24f).coerceAtLeast(0f), 24f, 24f)
            val note = PDAnnotationText().apply {
                name = PDAnnotationText.NAME_COMMENT
                rectangle = rect
                contents = text
                titlePopup = author
                color = pdColor(colorArgb)
                setModifiedDate(Calendar.getInstance())
            }
            if (replyToAnnotIndex != null && replyToAnnotIndex in page.annotations.indices) {
                val parent = page.annotations[replyToAnnotIndex]
                note.cosObject.setItem(COS_IRT, parent.cosObject)
                note.cosObject.setName("RT", "R")
            } else {
                val ap = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
                PDPageContentStream(doc, ap).use { cs ->
                    cs.setNonStrokingColor(pdColor(colorArgb))
                    cs.setStrokingColor(0.1f, 0.1f, 0.1f)
                    cs.setLineWidth(1.2f)
                    cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                    cs.fillAndStroke()
                }
                note.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            }
            page.annotations.add(note)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 2.6: Stamps ----------------------------------------------------------------

    fun addRubberStamp(
        src: File,
        out: File,
        pageIndex: Int,
        label: String,
        boxNorm: NormRect,
        colorArgb: Int,
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val rect = normRectToPdfRect(page, boxNorm)
            val stamp = PDAnnotationRubberStamp().apply {
                name = label
                contents = label
                rectangle = rect
                color = pdColor(colorArgb)
                setModifiedDate(Calendar.getInstance())
            }
            val ap = PDAppearanceStream(doc).apply {
                bBox = rect
                resources = PDResources().apply { put(COSName.getPDFName("HelvB"), PDType1Font.HELVETICA_BOLD) }
            }
            PDPageContentStream(doc, ap).use { cs ->
                val pdc = pdColor(colorArgb)
                cs.setStrokingColor(pdc)
                cs.setLineWidth(2.2f)
                cs.addRect(rect.lowerLeftX + 1.5f, rect.lowerLeftY + 1.5f, (rect.width - 3f).coerceAtLeast(4f), (rect.height - 3f).coerceAtLeast(4f))
                cs.stroke()
                val font = PDType1Font.HELVETICA_BOLD
                val safe = label.uppercase().replace(Regex("[^\\u0020-\\u007E]"), "")
                val fontSize = (rect.height * 0.48f).coerceIn(8f, 22f)
                val tw = runCatching { font.getStringWidth(safe) / 1000f * fontSize }.getOrDefault(rect.width * 0.7f)
                val tx = rect.lowerLeftX + ((rect.width - tw) / 2f).coerceAtLeast(4f)
                val ty = rect.lowerLeftY + (rect.height - fontSize) / 2f + fontSize * 0.18f
                cs.beginText()
                cs.setFont(font, fontSize)
                cs.setNonStrokingColor(pdc)
                cs.newLineAtOffset(tx, ty)
                cs.showText(safe)
                cs.endText()
            }
            stamp.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            page.annotations.add(stamp)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 3.3: Links -----------------------------------------------------------------

    fun listLinks(pdfFile: File, password: String? = null): List<PdfLinkItem> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val out = ArrayList<PdfLinkItem>()
            for (p in 0 until d.numberOfPages) {
                val page = d.getPage(p)
                page.annotations.forEachIndexed { idx, a ->
                    if (a !is PDAnnotationLink) return@forEachIndexed
                    val rect = a.rectangle?.let { pdfRectToNormRect(page, it) } ?: return@forEachIndexed
                    val act = a.action
                    val url = (act as? PDActionURI)?.uri
                    val destPage = when {
                        act is PDActionGoTo -> (act.destination as? PDPageDestination)?.retrievePageNumber()
                        a.destination is PDPageDestination -> (a.destination as PDPageDestination).retrievePageNumber()
                        else -> null
                    }
                    out.add(PdfLinkItem(p, idx, rect, url, destPage))
                }
            }
            out
        }
    }

    fun addLink(
        src: File,
        out: File,
        pageIndex: Int,
        rectNorm: NormRect,
        url: String? = null,
        targetPageIndex: Int? = null,
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val rect = normRectToPdfRect(page, rectNorm)
            val link = PDAnnotationLink().apply {
                rectangle = rect
                color = pdColor(0xFF3E5E96.toInt())
                borderStyle = PDBorderStyleDictionary().apply { width = 1f }
                if (!url.isNullOrBlank()) {
                    val trimmed = url.trim()
                    require(trimmed.startsWith("https://") || trimmed.startsWith("http://") || trimmed.startsWith("mailto:") || trimmed.startsWith("tel:")) {
                        "Only http, https, mailto, or tel links are allowed."
                    }
                    action = PDActionURI().apply { uri = trimmed }
                } else if (targetPageIndex != null && targetPageIndex in 0 until doc.numberOfPages) {
                    val dest = PDPageXYZDestination().apply {
                        this.page = doc.getPage(targetPageIndex)
                    }
                    action = PDActionGoTo().apply { destination = dest }
                }
            }
            page.annotations.add(link)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 5.1 & 5.2: AcroForm Fill & Creation ----------------------------------------

    fun listFormFields(pdfFile: File, password: String? = null): List<FormFieldItem> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val form = d.documentCatalog.acroForm ?: return@use emptyList()
            val out = ArrayList<FormFieldItem>()
            for (field in form.fieldTree) {
                val widget = field.widgets.firstOrNull() ?: continue
                val page = widget.page
                val pageIdx = if (page != null) d.pages.indexOf(page) else 0
                if (pageIdx < 0) continue
                val actualPage = d.getPage(pageIdx)
                val rect = widget.rectangle?.let { pdfRectToNormRect(actualPage, it) } ?: continue
                val kind = when {
                    field is PDCheckBox -> FormFieldKind.Checkbox
                    field is PDRadioButton -> FormFieldKind.Radio
                    field is PDChoice -> FormFieldKind.Dropdown
                    field.cosObject.getNameAsString("PocketPDF_FieldType") == "Date" -> FormFieldKind.Date
                    field is PDTextField -> FormFieldKind.Text
                    else -> continue
                }
                val checked = (field as? PDCheckBox)?.isChecked ?: false
                val opts = when (field) {
                    is PDChoice -> field.options.orEmpty()
                    is PDRadioButton -> field.onValues.toList()
                    else -> emptyList()
                }
                out.add(
                    FormFieldItem(
                        fqName = field.fullyQualifiedName,
                        label = field.alternateFieldName ?: field.partialName ?: field.fullyQualifiedName,
                        kind = kind,
                        pageIndex = pageIdx,
                        bounds = rect,
                        value = field.valueAsString.orEmpty(),
                        checked = checked,
                        options = opts,
                        readOnly = field.isReadOnly,
                    ),
                )
            }
            out
        }
    }

    fun fillFormFields(
        src: File,
        out: File,
        updates: Map<String, String>,
        checkboxUpdates: Map<String, Boolean>,
        flatten: Boolean = false,
    ) {
        PDDocument.load(src).use { doc ->
            val form = doc.documentCatalog.acroForm ?: throw IllegalStateException("This PDF has no fillable form.")
            for ((fqName, value) in updates) {
                val f = form.getField(fqName) ?: continue
                if (!f.isReadOnly) runCatching { f.setValue(value) }
            }
            for ((fqName, checked) in checkboxUpdates) {
                val f = form.getField(fqName) as? PDCheckBox ?: continue
                if (!f.isReadOnly) {
                    if (checked) f.check() else f.unCheck()
                }
            }
            if (flatten) {
                form.flatten()
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    fun addFormField(
        src: File,
        out: File,
        pageIndex: Int,
        kind: FormFieldKind,
        rectNorm: NormRect,
        fieldName: String,
    ) {
        PDDocument.load(src).use { doc ->
            val catalog = doc.documentCatalog
            val form = catalog.acroForm ?: PDAcroForm(doc).also {
                it.defaultResources = PDResources().apply {
                    put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA)
                    put(COSName.getPDFName("ZaDb"), PDType1Font.ZAPF_DINGBATS)
                }
                catalog.acroForm = it
            }
            if (form.defaultResources == null) {
                form.defaultResources = PDResources().apply {
                    put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA)
                }
            }

            val page = doc.getPage(pageIndex)
            val rect = normRectToPdfRect(page, rectNorm)
            val uniqueBase = fieldName.trim().ifEmpty { kind.name.lowercase() }
            var candidate = uniqueBase
            var suffix = 1
            while (form.getField(candidate) != null) {
                candidate = "${uniqueBase}_${suffix++}"
            }

            when (kind) {
                FormFieldKind.Checkbox -> {
                    val cb = PDCheckBox(form).apply {
                        partialName = candidate
                    }
                    val widget = cb.widgets.first()
                    widget.rectangle = rect
                    widget.page = page
                    val onAp = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
                    PDPageContentStream(doc, onAp).use { cs ->
                        cs.setNonStrokingColor(0.98f, 0.98f, 0.98f)
                        cs.setStrokingColor(0.1f, 0.1f, 0.1f)
                        cs.setLineWidth(1.5f)
                        cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                        cs.fillAndStroke()
                        cs.moveTo(rect.lowerLeftX + rect.width * 0.2f, rect.lowerLeftY + rect.height * 0.5f)
                        cs.lineTo(rect.lowerLeftX + rect.width * 0.42f, rect.lowerLeftY + rect.height * 0.25f)
                        cs.lineTo(rect.lowerLeftX + rect.width * 0.8f, rect.lowerLeftY + rect.height * 0.75f)
                        cs.stroke()
                    }
                    val offAp = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
                    PDPageContentStream(doc, offAp).use { cs ->
                        cs.setNonStrokingColor(0.98f, 0.98f, 0.98f)
                        cs.setStrokingColor(0.1f, 0.1f, 0.1f)
                        cs.setLineWidth(1.5f)
                        cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                        cs.fillAndStroke()
                    }
                    val subDict = COSDictionary().apply {
                        setItem(COSName.getPDFName("Yes"), onAp)
                        setItem(COSName.OFF, offAp)
                    }
                    widget.appearance = PDAppearanceDictionary().apply {
                        cosObject.setItem(COSName.N, subDict)
                    }
                    page.annotations.add(widget)
                    form.fields.add(cb)
                }
                FormFieldKind.Text, FormFieldKind.Date, FormFieldKind.Radio, FormFieldKind.Dropdown -> {
                    val tf = PDTextField(form).apply {
                        partialName = candidate
                        defaultAppearance = "/Helv 11 Tf 0 0 0 rg"
                        if (kind == FormFieldKind.Date) {
                            cosObject.setName("PocketPDF_FieldType", "Date")
                            alternateFieldName = "YYYY-MM-DD"
                        }
                    }
                    val widget = tf.widgets.first()
                    widget.rectangle = rect
                    widget.page = page
                    val ap = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
                    PDPageContentStream(doc, ap).use { cs ->
                        cs.setNonStrokingColor(0.95f, 0.97f, 1f)
                        cs.setStrokingColor(0.24f, 0.37f, 0.59f)
                        cs.setLineWidth(1.2f)
                        cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                        cs.fillAndStroke()
                    }
                    widget.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
                    page.annotations.add(widget)
                    form.fields.add(tf)
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 8.2 Stage 1: Mark Redactions -----------------------------------------------

    fun addRedactionMark(
        src: File,
        out: File,
        pageIndex: Int,
        rectNorm: NormRect,
        overlayText: String = "REDACTED",
    ) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val rect = normRectToPdfRect(page, rectNorm)
            val mark = PDAnnotationMarkup().apply {
                cosObject.setName(COSName.SUBTYPE, "Redact")
                rectangle = rect
                contents = overlayText
                color = pdColor(0xFFCC3333.toInt())
                setModifiedDate(Calendar.getInstance())
            }
            val ap = PDAppearanceStream(doc).apply { bBox = rect; resources = PDResources() }
            PDPageContentStream(doc, ap).use { cs ->
                val gs = PDExtendedGraphicsState().apply { setNonStrokingAlphaConstant(0.25f) }
                cs.setGraphicsStateParameters(gs)
                cs.setNonStrokingColor(0.85f, 0.18f, 0.18f)
                cs.setStrokingColor(0.85f, 0.18f, 0.18f)
                cs.setLineWidth(1.5f)
                cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                cs.fillAndStroke()
            }
            mark.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            page.annotations.add(mark)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }
}
