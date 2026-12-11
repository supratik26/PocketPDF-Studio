package app.pocketpdf.engine.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.engine.ocr.OcrWordBox
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.PDSignature
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions
import com.tom_roush.pdfbox.util.Matrix
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cms.CMSProcessableByteArray
import org.bouncycastle.cms.CMSSignedData
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.util.Selector
import java.io.File
import java.io.InputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Security
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale

enum class TextAlignMode { Left, Center, Right }
enum class FontFamilyOption { Sans, Serif, Mono }
enum class PageNumberFormat(val label: String) {
    Plain("1, 2, 3"),
    SlashTotal("1 / N"),
    PageOfTotal("Page 1 of N"),
}

enum class VerticalSlot(val label: String) { Top("Header"), Bottom("Footer") }
enum class HorizontalSlot(val label: String) { Left("Left"), Center("Center"), Right("Right") }

data class TextInsertOptions(
    val text: String,
    val boxNorm: NormRect,
    val fontFamily: FontFamilyOption = FontFamilyOption.Sans,
    val fontSizePt: Float = 14f,
    val colorArgb: Int = 0xFF141517.toInt(),
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: TextAlignMode = TextAlignMode.Left,
    val lineSpacing: Float = 1.25f,
    val coverBehind: Boolean = false,
)

data class HeaderFooterOptions(
    val customText: String = "",
    val includePageNumber: Boolean = true,
    val pageNumberFormat: PageNumberFormat = PageNumberFormat.PageOfTotal,
    val startNumber: Int = 1,
    val verticalSlot: VerticalSlot = VerticalSlot.Bottom,
    val horizontalSlot: HorizontalSlot = HorizontalSlot.Center,
    val fontSizePt: Float = 10f,
    val pageIndexes: List<Int>? = null,
)

data class WatermarkBackgroundOptions(
    val watermarkText: String = "",
    val watermarkImage: File? = null,
    val opacity: Float = 0.25f,
    val fontSizePt: Float = 52f,
    val angleDegrees: Float = 45f,
    val scale: Float = 1.0f,
    val tiled: Boolean = false,
    val backgroundColorArgb: Int? = null,
    val backgroundImage: File? = null,
    val pageIndexes: List<Int>? = null,
)

data class PageImageItem(
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val suffix: String,
)

data class ProtectionOptions(
    val openPassword: String = "",
    val ownerPassword: String = "",
    val allowPrint: Boolean = true,
    val allowCopy: Boolean = true,
    val allowModify: Boolean = true,
    val allowAnnotate: Boolean = true,
    val useAes256: Boolean = true,
)

data class SignatureInfo(
    val signerName: String,
    val reason: String,
    val location: String,
    val signDate: Date?,
    val validIntegrity: Boolean,
)

/**
 * Direct PDF content editing (Module 3), page/extraction/repair utilities (Module 4),
 * searchable OCR layers (Module 6.2), and encryption/PKCS#12/redaction (Module 8).
 */
object PdfDirectEditor {

    private fun pdColor(argb: Int): PDColor {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return PDColor(floatArrayOf(r, g, b), PDDeviceRGB.INSTANCE)
    }

    private fun pickFont(family: FontFamilyOption, bold: Boolean, italic: Boolean): PDType1Font = when (family) {
        FontFamilyOption.Sans -> when {
            bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
            bold -> PDType1Font.HELVETICA_BOLD
            italic -> PDType1Font.HELVETICA_OBLIQUE
            else -> PDType1Font.HELVETICA
        }
        FontFamilyOption.Serif -> when {
            bold && italic -> PDType1Font.TIMES_BOLD_ITALIC
            bold -> PDType1Font.TIMES_BOLD
            italic -> PDType1Font.TIMES_ITALIC
            else -> PDType1Font.TIMES_ROMAN
        }
        FontFamilyOption.Mono -> when {
            bold && italic -> PDType1Font.COURIER_BOLD_OBLIQUE
            bold -> PDType1Font.COURIER_BOLD
            italic -> PDType1Font.COURIER_OBLIQUE
            else -> PDType1Font.COURIER
        }
    }

    private fun isAsciiPrintable(text: String): Boolean =
        text.all { it == '\n' || it == '\r' || it == '\t' || it.code in 0x20..0x7E }

    // ---- Module 3.1: Add / Edit Text -------------------------------------------------------

    fun addTextBox(src: File, out: File, pageIndex: Int, options: TextInsertOptions) {
        require(options.text.isNotBlank()) { "Enter text first." }
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val rect = PdfAnnotationEngine.normRectToPdfRect(page, options.boxNorm)

            if (isAsciiPrintable(options.text)) {
                val font = pickFont(options.fontFamily, options.bold, options.italic)
                val lines = wrapText(options.text, font, options.fontSizePt, (rect.width - 8f).coerceAtLeast(36f))
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    if (options.coverBehind) {
                        cs.setNonStrokingColor(1f, 1f, 1f)
                        cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                        cs.fill()
                    }
                    cs.setNonStrokingColor(pdColor(options.colorArgb))
                    val leading = options.fontSizePt * options.lineSpacing
                    var y = rect.upperRightY - options.fontSizePt - 2f
                    for (line in lines) {
                        if (y < rect.lowerLeftY) break
                        val lw = font.getStringWidth(line) / 1000f * options.fontSizePt
                        val x = when (options.align) {
                            TextAlignMode.Left -> rect.lowerLeftX + 4f
                            TextAlignMode.Center -> rect.lowerLeftX + ((rect.width - lw) / 2f).coerceAtLeast(4f)
                            TextAlignMode.Right -> (rect.upperRightX - lw - 4f).coerceAtLeast(rect.lowerLeftX + 4f)
                        }
                        cs.beginText()
                        cs.setFont(font, options.fontSizePt)
                        cs.newLineAtOffset(x, y)
                        cs.showText(line)
                        cs.endText()
                        y -= leading
                    }
                }
            } else {
                // Unicode/Indic script fallback via high-DPI Android StaticLayout -> transparent lossless stamp
                val scale = 3f
                val wPx = (rect.width * scale).toInt().coerceIn(32, 2400)
                val hPx = (rect.height * scale).toInt().coerceIn(32, 2400)
                val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                if (options.coverBehind) canvas.drawColor(android.graphics.Color.WHITE)
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = options.colorArgb
                    textSize = options.fontSizePt * scale
                    isFakeBoldText = options.bold
                }
                val layoutAlign = when (options.align) {
                    TextAlignMode.Left -> Layout.Alignment.ALIGN_NORMAL
                    TextAlignMode.Center -> Layout.Alignment.ALIGN_CENTER
                    TextAlignMode.Right -> Layout.Alignment.ALIGN_OPPOSITE
                }
                val layout = StaticLayout.Builder.obtain(options.text, 0, options.text.length, tp, wPx)
                    .setAlignment(layoutAlign)
                    .setLineSpacing(0f, options.lineSpacing)
                    .build()
                layout.draw(canvas)
                val xobj = LosslessFactory.createFromImage(doc, bmp)
                bmp.recycle()
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(xobj, rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    private fun wrapText(text: String, font: PDFont, sizePt: Float, maxWidthPt: Float): List<String> {
        val out = ArrayList<String>()
        for (rawLine in text.split('\n')) {
            val words = rawLine.split(' ')
            val cur = StringBuilder()
            for (word in words) {
                val candidate = if (cur.isEmpty()) word else "$cur $word"
                val w = runCatching { font.getStringWidth(candidate) / 1000f * sizePt }.getOrDefault(candidate.length * sizePt * 0.5f)
                if (w > maxWidthPt && cur.isNotEmpty()) {
                    out.add(cur.toString())
                    cur.clear()
                    cur.append(word)
                } else {
                    if (cur.isNotEmpty()) cur.append(' ')
                    cur.append(word)
                }
            }
            out.add(cur.toString())
        }
        return out
    }

    // ---- Module 3.2: Image Editing ---------------------------------------------------------

    fun listPageImages(pdfFile: File, pageIndex: Int): List<PageImageItem> {
        PDDocument.load(pdfFile).use { doc ->
            val page = doc.getPage(pageIndex)
            val res = page.resources ?: return emptyList()
            val out = ArrayList<PageImageItem>()
            for (name in res.xObjectNames) {
                val xo = res.getXObject(name)
                if (xo is PDImageXObject) {
                    out.add(PageImageItem(name.name, xo.width, xo.height, xo.suffix ?: "png"))
                }
            }
            return out
        }
    }

    fun insertImage(
        src: File,
        out: File,
        pageIndex: Int,
        imageFile: File,
        boxNorm: NormRect,
        rotationDeg: Float = 0f,
        opacity: Float = 1f,
    ) {
        val bitmap = BitmapUtils.decodeFile(imageFile, 2400) ?: throw IllegalStateException("Could not decode image.")
        try {
            PDDocument.load(src).use { doc ->
                val page = doc.getPage(pageIndex)
                val rect = PdfAnnotationEngine.normRectToPdfRect(page, boxNorm)
                val xobj = if (bitmap.hasAlpha()) {
                    LosslessFactory.createFromImage(doc, bitmap)
                } else {
                    JPEGFactory.createFromImage(doc, bitmap, 0.9f)
                }
                val cx = rect.lowerLeftX + rect.width / 2f
                val cy = rect.lowerLeftY + rect.height / 2f
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    if (opacity < 0.99f) {
                        val gs = PDExtendedGraphicsState().apply { setNonStrokingAlphaConstant(opacity.coerceIn(0.05f, 1f)) }
                        cs.setGraphicsStateParameters(gs)
                    }
                    val m = Matrix()
                    m.translate(cx, cy)
                    if (rotationDeg != 0f) m.rotate(Math.toRadians(rotationDeg.toDouble()))
                    m.translate(-rect.width / 2f, -rect.height / 2f)
                    m.scale(rect.width, rect.height)
                    cs.drawImage(xobj, m)
                }
                out.parentFile?.mkdirs()
                doc.save(out)
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun replacePageImage(src: File, out: File, pageIndex: Int, xObjectName: String, replacementImage: File) {
        val bitmap = BitmapUtils.decodeFile(replacementImage, 2400) ?: throw IllegalStateException("Could not decode image.")
        try {
            PDDocument.load(src).use { doc ->
                val page = doc.getPage(pageIndex)
                val res = page.resources ?: throw IllegalStateException("Page has no image resources.")
                val xobj = if (bitmap.hasAlpha()) {
                    LosslessFactory.createFromImage(doc, bitmap)
                } else {
                    JPEGFactory.createFromImage(doc, bitmap, 0.9f)
                }
                res.put(COSName.getPDFName(xObjectName), xobj)
                out.parentFile?.mkdirs()
                doc.save(out)
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun deletePageImage(src: File, out: File, pageIndex: Int, xObjectName: String) {
        PDDocument.load(src).use { doc ->
            val page = doc.getPage(pageIndex)
            val parser = PDFStreamParser(page)
            parser.parse()
            val tokens = parser.tokens
            val filtered = ArrayList<Any>(tokens.size)
            var i = 0
            while (i < tokens.size) {
                val cur = tokens[i]
                val next = tokens.getOrNull(i + 1)
                if (cur is COSName && cur.name == xObjectName && next is Operator && next.name == "Do") {
                    i += 2
                    continue
                }
                filtered.add(cur)
                i++
            }
            val newStream = PDStream(doc)
            newStream.createOutputStream(COSName.FLATE_DECODE).use { os ->
                ContentStreamWriter(os).writeTokens(filtered)
            }
            page.setContents(newStream)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 3.4: Headers, Footers & Page Numbers ---------------------------------------

    fun applyHeadersFooters(src: File, out: File, options: HeaderFooterOptions) {
        PDDocument.load(src).use { doc ->
            val total = doc.numberOfPages
            val targets = options.pageIndexes?.filter { it in 0 until total } ?: (0 until total).toList()
            val font = PDType1Font.HELVETICA
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

            for ((seq, pageIdx) in targets.withIndex()) {
                val page = doc.getPage(pageIdx)
                val box = page.cropBox ?: page.mediaBox
                val pageNum = options.startNumber + seq
                val numText = when (options.pageNumberFormat) {
                    PageNumberFormat.Plain -> "$pageNum"
                    PageNumberFormat.SlashTotal -> "$pageNum / $total"
                    PageNumberFormat.PageOfTotal -> "Page $pageNum of $total"
                }
                val raw = buildString {
                    if (options.customText.isNotBlank()) append(options.customText.trim())
                    if (options.includePageNumber) {
                        if (isNotEmpty()) append("  •  ")
                        append(numText)
                    }
                }.replace("{page}", pageNum.toString())
                    .replace("{total}", total.toString())
                    .replace("{date}", dateStr)
                    .replace(Regex("[^\\u0020-\\u007E]"), " ")

                if (raw.isBlank()) continue
                val tw = font.getStringWidth(raw) / 1000f * options.fontSizePt
                val margin = 28f
                val x = when (options.horizontalSlot) {
                    HorizontalSlot.Left -> box.lowerLeftX + margin
                    HorizontalSlot.Center -> box.lowerLeftX + (box.width - tw) / 2f
                    HorizontalSlot.Right -> (box.upperRightX - margin - tw).coerceAtLeast(box.lowerLeftX + margin)
                }
                val y = when (options.verticalSlot) {
                    VerticalSlot.Top -> box.upperRightY - margin
                    VerticalSlot.Bottom -> box.lowerLeftY + margin * 0.7f
                }

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.beginText()
                    cs.setFont(font, options.fontSizePt)
                    cs.setNonStrokingColor(0.25f, 0.25f, 0.28f)
                    cs.newLineAtOffset(x, y)
                    cs.showText(raw)
                    cs.endText()
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 3.5: Watermarks (Text / Image / Tiled) & Page Backgrounds ------------------

    fun applyWatermarkAndBackground(src: File, out: File, options: WatermarkBackgroundOptions) {
        val wmBitmap = options.watermarkImage?.let { BitmapUtils.decodeFile(it, 1200) }
        val bgBitmap = options.backgroundImage?.let { BitmapUtils.decodeFile(it, 1800) }
        try {
            PDDocument.load(src).use { doc ->
                val wmXObj = wmBitmap?.let {
                    if (it.hasAlpha()) LosslessFactory.createFromImage(doc, it) else JPEGFactory.createFromImage(doc, it, 0.85f)
                }
                val bgXObj = bgBitmap?.let { JPEGFactory.createFromImage(doc, it, 0.85f) }
                val total = doc.numberOfPages
                val targets = options.pageIndexes?.filter { it in 0 until total } ?: (0 until total).toList()
                val font = PDType1Font.HELVETICA_BOLD
                val gs = PDExtendedGraphicsState().apply {
                    setNonStrokingAlphaConstant(options.opacity.coerceIn(0.05f, 1f))
                    setStrokingAlphaConstant(options.opacity.coerceIn(0.05f, 1f))
                }

                for (pageIdx in targets) {
                    val page = doc.getPage(pageIdx)
                    val box = page.cropBox ?: page.mediaBox

                    // Page background (prepended underneath content)
                    if (options.backgroundColorArgb != null || bgXObj != null) {
                        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.PREPEND, true, true).use { cs ->
                            if (options.backgroundColorArgb != null) {
                                cs.setNonStrokingColor(pdColor(options.backgroundColorArgb))
                                cs.addRect(box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                                cs.fill()
                            }
                            if (bgXObj != null) {
                                cs.drawImage(bgXObj, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                            }
                        }
                    }

                    // Watermark (appended with alpha)
                    if (options.watermarkText.isNotBlank() || wmXObj != null) {
                        val radians = Math.toRadians(options.angleDegrees.toDouble())
                        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                            cs.setGraphicsStateParameters(gs)
                            val cols = if (options.tiled) 3 else 1
                            val rows = if (options.tiled) 4 else 1
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    val cx = if (options.tiled) {
                                        box.lowerLeftX + box.width * ((c + 0.5f) / cols)
                                    } else {
                                        box.lowerLeftX + box.width / 2f
                                    }
                                    val cy = if (options.tiled) {
                                        box.lowerLeftY + box.height * ((r + 0.5f) / rows)
                                    } else {
                                        box.lowerLeftY + box.height / 2f
                                    }
                                    if (options.watermarkText.isNotBlank()) {
                                        val safe = options.watermarkText.replace(Regex("[^\\u0020-\\u007E]"), "")
                                        if (safe.isNotEmpty()) {
                                            val size = (options.fontSizePt * options.scale).coerceIn(12f, 140f)
                                            val tw = font.getStringWidth(safe) / 1000f * size
                                            val dx = (tw / 2f * Math.cos(radians)).toFloat()
                                            val dy = (tw / 2f * Math.sin(radians)).toFloat()
                                            val sx = cx - dx + (size * 0.3f * Math.sin(radians)).toFloat()
                                            val sy = cy - dy - (size * 0.3f * Math.cos(radians)).toFloat()
                                            cs.beginText()
                                            cs.setFont(font, size)
                                            cs.setNonStrokingColor(0.35f, 0.35f, 0.38f)
                                            cs.setTextMatrix(Matrix.getRotateInstance(radians, sx, sy))
                                            cs.showText(safe)
                                            cs.endText()
                                        }
                                    } else if (wmXObj != null) {
                                        val baseW = box.width * 0.4f * options.scale
                                        val baseH = baseW * wmXObj.height / wmXObj.width.coerceAtLeast(1)
                                        val m = Matrix()
                                        m.translate(cx, cy)
                                        m.rotate(radians)
                                        m.translate(-baseW / 2f, -baseH / 2f)
                                        m.scale(baseW, baseH)
                                        cs.drawImage(wmXObj, m)
                                    }
                                }
                            }
                        }
                    }
                }
                out.parentFile?.mkdirs()
                doc.save(out)
            }
        } finally {
            wmBitmap?.recycle()
            bgBitmap?.recycle()
        }
    }

    // ---- Module 4: Page Insert, Crop, Extract Images, Split, Repair ------------------------

    fun insertBlankPage(src: File, out: File, insertAtIndex: Int) {
        PDDocument.load(src).use { doc ->
            val refBox = doc.getPage(insertAtIndex.coerceIn(0, doc.numberOfPages - 1)).mediaBox ?: PDRectangle.A4
            val blank = PDPage(refBox)
            if (insertAtIndex >= doc.numberOfPages) {
                doc.addPage(blank)
            } else {
                val target = doc.getPage(insertAtIndex.coerceAtLeast(0))
                doc.pages.insertBefore(blank, target)
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    fun insertExternalPdf(src: File, externalPdf: File, out: File, insertAtIndex: Int) {
        PDDocument.load(src).use { dst ->
            PDDocument.load(externalPdf).use { ext ->
                val anchor = if (insertAtIndex in 0 until dst.numberOfPages) dst.getPage(insertAtIndex) else null
                for (p in ext.pages) {
                    val imported = dst.importPage(p)
                    if (anchor != null) {
                        dst.pages.remove(imported)
                        dst.pages.insertBefore(imported, anchor)
                    }
                }
                out.parentFile?.mkdirs()
                dst.save(out)
            }
        }
    }

    fun cropMargins(
        src: File,
        out: File,
        cropNorm: NormRect,
        pageIndexes: List<Int>? = null,
    ) {
        PDDocument.load(src).use { doc ->
            val targets = pageIndexes?.filter { it in 0 until doc.numberOfPages } ?: (0 until doc.numberOfPages).toList()
            for (i in targets) {
                val page = doc.getPage(i)
                val pr = PdfAnnotationEngine.normRectToPdfRect(page, cropNorm)
                page.cropBox = pr
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    fun extractEmbeddedImages(pdfFile: File, outDir: File): List<File> {
        outDir.mkdirs()
        val exported = ArrayList<File>()
        PDDocument.load(pdfFile).use { doc ->
            val seen = IdentityHashMap<COSBase, Boolean>()
            var seq = 1
            fun scanResources(res: PDResources?) {
                if (res == null) return
                for (name in res.xObjectNames) {
                    val xo = runCatching { res.getXObject(name) }.getOrNull() ?: continue
                    if (seen.put(xo.cosObject, true) != null) continue
                    if (xo is PDImageXObject) {
                        val bmp = runCatching { xo.image }.getOrNull() ?: continue
                        try {
                            val file = File(outDir, "extracted_${seq++}.png")
                            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            exported.add(file)
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
            for (page in doc.pages) {
                scanResources(page.resources)
            }
        }
        return exported
    }

    fun splitByFixedCount(src: File, outDir: File, pagesPerPart: Int, baseName: String): List<File> {
        require(pagesPerPart >= 1) { "Pages per split must be at least 1." }
        outDir.mkdirs()
        val parts = ArrayList<File>()
        PDDocument.load(src).use { doc ->
            val total = doc.numberOfPages
            var start = 0
            var partNo = 1
            while (start < total) {
                val end = minOf(total, start + pagesPerPart)
                val out = File(outDir, "${baseName}_part$partNo.pdf")
                PDDocument().use { chunk ->
                    for (i in start until end) chunk.importPage(doc.getPage(i))
                    chunk.save(out)
                }
                parts.add(out)
                start = end
                partNo++
            }
        }
        return parts
    }

    fun repairPdf(src: File, out: File) {
        PDDocument.load(src, "", MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            doc.isAllSecurityToBeRemoved = doc.isEncrypted
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 6.2: Searchable OCR Text Layer ---------------------------------------------

    fun embedSearchableOcrLayer(
        src: File,
        out: File,
        pageWords: Map<Int, List<OcrWordBox>>,
        pageImageSizes: Map<Int, Pair<Int, Int>>,
    ) {
        PDDocument.load(src).use { doc ->
            val font = PDType1Font.HELVETICA
            for ((pageIdx, words) in pageWords) {
                if (pageIdx !in 0 until doc.numberOfPages || words.isEmpty()) continue
                val (imgW, imgH) = pageImageSizes[pageIdx] ?: continue
                if (imgW <= 0 || imgH <= 0) continue
                val page = doc.getPage(pageIdx)
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setRenderingMode(RenderingMode.NEITHER)
                    for (w in words) {
                        val safe = w.text.replace(Regex("[^\\u0020-\\u007E]"), "").trim()
                        if (safe.isEmpty()) continue
                        val nr = NormRect(
                            left = (w.bounds.left.toFloat() / imgW).coerceIn(0f, 1f),
                            top = (w.bounds.top.toFloat() / imgH).coerceIn(0f, 1f),
                            right = (w.bounds.right.toFloat() / imgW).coerceIn(0f, 1f),
                            bottom = (w.bounds.bottom.toFloat() / imgH).coerceIn(0f, 1f),
                        )
                        val pr = PdfAnnotationEngine.normRectToPdfRect(page, nr)
                        val fontSize = (pr.height * 0.85f).coerceIn(4f, 72f)
                        val unscaledW = runCatching { font.getStringWidth(safe) / 1000f * fontSize }.getOrDefault(pr.width)
                        val hScale = if (unscaledW > 0.1f) ((pr.width / unscaledW) * 100f).coerceIn(20f, 400f) else 100f
                        cs.beginText()
                        cs.setFont(font, fontSize)
                        cs.setHorizontalScaling(hScale)
                        cs.newLineAtOffset(pr.lowerLeftX, pr.lowerLeftY + pr.height * 0.12f)
                        cs.showText(safe)
                        cs.endText()
                    }
                    cs.setRenderingMode(RenderingMode.FILL)
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 8.1: Encryption & Granular Permissions -------------------------------------

    fun protectWithPermissions(src: File, out: File, options: ProtectionOptions) {
        val owner = options.ownerPassword.ifEmpty { options.openPassword }
        require(owner.isNotEmpty() || options.openPassword.isNotEmpty()) {
            "Enter an open password or an owner permissions password."
        }
        ensureBcProvider()
        PDDocument.load(src).use { doc ->
            val perms = AccessPermission().apply {
                setCanPrint(options.allowPrint)
                setCanPrintDegraded(options.allowPrint)
                setCanExtractContent(options.allowCopy)
                setCanExtractForAccessibility(true)
                setCanModify(options.allowModify)
                setCanModifyAnnotations(options.allowAnnotate)
                setCanFillInForm(options.allowAnnotate)
                setCanAssembleDocument(options.allowModify)
            }
            val policy = StandardProtectionPolicy(owner, options.openPassword, perms).apply {
                encryptionKeyLength = if (options.useAes256) 256 else 128
                setPreferAES(true)
            }
            doc.protect(policy)
            out.parentFile?.mkdirs()
            doc.save(out)
        }
    }

    // ---- Module 5.4: PKCS#12 Cryptographic Digital Signatures ------------------------------

    fun signWithPkcs12(
        src: File,
        out: File,
        p12File: File,
        p12Password: String,
        reason: String,
        location: String,
        visiblePageIndex: Int? = null,
        visibleRectNorm: NormRect? = null,
    ) {
        ensureBcProvider()
        val ks = KeyStore.getInstance("PKCS12")
        p12File.inputStream().use { ks.load(it, p12Password.toCharArray()) }
        val alias = ks.aliases().asSequence().firstOrNull { ks.isKeyEntry(it) }
            ?: throw IllegalStateException("No private key found in certificate file.")
        val privateKey = ks.getKey(alias, p12Password.toCharArray()) as PrivateKey
        val chain = ks.getCertificateChain(alias).map { it as X509Certificate }
        val signerCert = chain.first()
        val signerCn = signerCert.subjectX500Principal.name

        val sig = PDSignature().apply {
            setFilter(PDSignature.FILTER_ADOBE_PPKLITE)
            setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED)
            name = signerCn
            this.reason = reason.ifBlank { "Approved" }
            this.location = location.ifBlank { "PocketPDF" }
            signDate = Calendar.getInstance()
        }

        val signatureInterface = SignatureInterface { content: InputStream ->
            val data = content.readBytes()
            val gen = CMSSignedDataGenerator()
            val sigAlg = if (privateKey.algorithm.equals("EC", ignoreCase = true)) "SHA256withECDSA" else "SHA256withRSA"
            val contentSigner = JcaContentSignerBuilder(sigAlg).setProvider("BC").build(privateKey)
            val digestProvider = JcaDigestCalculatorProviderBuilder().setProvider("BC").build()
            gen.addSignerInfoGenerator(JcaSignerInfoGeneratorBuilder(digestProvider).build(contentSigner, signerCert))
            gen.addCertificates(JcaCertStore(chain))
            val signedData = gen.generate(CMSProcessableByteArray(data), false)
            signedData.encoded
        }

        src.copyTo(out, overwrite = true)
        PDDocument.load(src).use { doc ->
            val sigOpts = SignatureOptions().apply {
                preferredSignatureSize = 16384
                if (visiblePageIndex != null && visiblePageIndex in 0 until doc.numberOfPages) {
                    page = visiblePageIndex
                }
            }
            doc.addSignature(sig, signatureInterface, sigOpts)
            if (visiblePageIndex != null && visibleRectNorm != null && visiblePageIndex in 0 until doc.numberOfPages) {
                val p = doc.getPage(visiblePageIndex)
                val rect = PdfAnnotationEngine.normRectToPdfRect(p, visibleRectNorm)
                PDPageContentStream(doc, p, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setStrokingColor(0.15f, 0.45f, 0.28f)
                    cs.setNonStrokingColor(0.92f, 0.97f, 0.93f)
                    cs.setLineWidth(1.2f)
                    cs.addRect(rect.lowerLeftX, rect.lowerLeftY, rect.width, rect.height)
                    cs.fillAndStroke()
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 8.5f)
                    cs.setNonStrokingColor(0.1f, 0.35f, 0.2f)
                    cs.newLineAtOffset(rect.lowerLeftX + 5f, rect.upperRightY - 12f)
                    val safeCn = signerCn.take(36).replace(Regex("[^\\u0020-\\u007E]"), "")
                    cs.showText("Digitally Signed: $safeCn")
                    cs.endText()
                }
            }
            out.outputStream().use { doc.saveIncremental(it) }
            sigOpts.close()
        }
    }

    fun inspectSignatures(pdfFile: File): List<SignatureInfo> {
        ensureBcProvider()
        val bytes = pdfFile.readBytes()
        PDDocument.load(pdfFile).use { doc ->
            return doc.signatureDictionaries.map { sig ->
                val valid = runCatching {
                    val contents = sig.getContents(bytes)
                    val signedContent = sig.getSignedContent(bytes)
                    val cms = CMSSignedData(CMSProcessableByteArray(signedContent), contents)
                    val store = cms.certificates
                    val signer = cms.signerInfos.signers.first()
                    @Suppress("UNCHECKED_CAST")
                    val matches = store.getMatches(signer.sid as Selector<X509CertificateHolder>)
                    matches.isNotEmpty()
                }.getOrDefault(false)
                SignatureInfo(
                    signerName = sig.name ?: "Unknown Signer",
                    reason = sig.reason.orEmpty(),
                    location = sig.location.orEmpty(),
                    signDate = sig.signDate?.time,
                    validIntegrity = valid,
                )
            }
        }
    }

    // ---- Module 8.2 Stage 2: Permanent Redaction Scrub -------------------------------------

    /**
     * Permanently removes text runs intersecting marked `/Redact` annotations from page content
     * streams, removes intersecting annotations, and paints opaque black redaction blocks.
     * Returns number of redaction regions applied.
     */
    fun applyRedactions(src: File, out: File): Int {
        var appliedCount = 0
        PDDocument.load(src).use { doc ->
            for (p in 0 until doc.numberOfPages) {
                val page = doc.getPage(p)
                val marks = page.annotations.filter { it.subtype == "Redact" }
                if (marks.isEmpty()) continue
                val redactNorms = marks.mapNotNull { it.rectangle?.let { r -> PdfAnnotationEngine.pdfRectToNormRect(page, r) } }
                if (redactNorms.isEmpty()) continue
                appliedCount += redactNorms.size

                // Collect word strings whose bounding boxes intersect any redaction rectangle
                val wordsToStrip = PdfOutlineAndSearch.extractRunsFromDoc(doc, p)
                    .filter { run -> redactNorms.any { rr -> run.bounds.intersects(rr) } }
                    .map { it.text }
                    .toSet()

                if (wordsToStrip.isNotEmpty()) {
                    stripMatchingTextTokens(doc, page, wordsToStrip)
                }

                // Remove intersecting annotations and the redaction marks themselves
                val toRemove = page.annotations.filter { a ->
                    if (a.subtype == "Redact") return@filter true
                    val ar = a.rectangle?.let { PdfAnnotationEngine.pdfRectToNormRect(page, it) } ?: return@filter false
                    redactNorms.any { rr -> ar.intersects(rr) }
                }
                page.annotations.removeAll(toRemove.toSet())

                // Draw permanent opaque black redaction bars
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setNonStrokingColor(0f, 0f, 0f)
                    for (m in marks) {
                        val r = m.rectangle ?: continue
                        cs.addRect(r.lowerLeftX, r.lowerLeftY, r.width, r.height)
                        cs.fill()
                    }
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        }
        return appliedCount
    }

    private fun stripMatchingTextTokens(doc: PDDocument, page: PDPage, wordsToStrip: Set<String>) {
        val parser = PDFStreamParser(page)
        parser.parse()
        val tokens = parser.tokens
        val updated = ArrayList<Any>(tokens.size)
        for (tok in tokens) {
            when (tok) {
                is COSString -> {
                    var s = tok.string
                    for (w in wordsToStrip) {
                        if (w.isNotEmpty() && s.contains(w)) {
                            s = s.replace(w, " ".repeat(w.length))
                        }
                    }
                    updated.add(COSString(s))
                }
                is COSArray -> {
                    val newArr = COSArray()
                    for (elem in tok) {
                        if (elem is COSString) {
                            var s = elem.string
                            for (w in wordsToStrip) {
                                if (w.isNotEmpty() && s.contains(w)) {
                                    s = s.replace(w, " ".repeat(w.length))
                                }
                            }
                            newArr.add(COSString(s))
                        } else {
                            newArr.add(elem)
                        }
                    }
                    updated.add(newArr)
                }
                else -> updated.add(tok)
            }
        }
        val stream = PDStream(doc)
        stream.createOutputStream(COSName.FLATE_DECODE).use { os ->
            ContentStreamWriter(os).writeTokens(updated)
        }
        page.setContents(stream)
    }

    private fun ensureBcProvider() {
        if (Security.getProvider("BC") == null) {
            Security.addProvider(BouncyCastleProvider())
        }
    }
}
