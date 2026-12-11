package app.pocketpdf.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.Formatters
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.util.IdentityHashMap

/** The document needs a password to open, and none (or an empty one) was given. */
class PasswordRequiredException : Exception("This PDF is protected by a password.")

/** A password was given but it does not open the document. */
class WrongPasswordException : Exception("That password does not open this PDF.")

enum class CompressLevel(val label: String, val detail: String, val maxEdge: Int, val quality: Float) {
    Light("Light", "Best quality, modest saving", 2200, 0.80f),
    Balanced("Balanced", "About 150 dpi on A4, good for screen and print", 1754, 0.70f),
    Strong("Strong", "Smallest file, still readable", 1240, 0.55f),
}

/**
 * Everything that reads or writes a PDF. Every function blocks, so callers run them on
 * Dispatchers.IO. Sources are never modified: results always go to a new file.
 *
 * Writing PDFs uses PdfBox-Android (JPEG pages stay JPEG, so a 10-page scan is a few MB, not
 * tens). Rendering uses the system PdfRenderer.
 */
class PdfEngine(context: Context) {

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    // ---- Opening --------------------------------------------------------------------------

    private fun open(file: File, password: String?): PDDocument = try {
        PDDocument.load(file, password ?: "")
    } catch (e: InvalidPasswordException) {
        throw if (password.isNullOrEmpty()) PasswordRequiredException() else WrongPasswordException()
    }

    /** True when the file cannot be opened without a typed password. */
    fun needsPassword(file: File): Boolean = try {
        PDDocument.load(file, "").close()
        false
    } catch (e: InvalidPasswordException) {
        true
    }

    fun pageCount(file: File, password: String? = null): Int = open(file, password).use { it.numberOfPages }

    // ---- Creating -------------------------------------------------------------------------

    /** One page per image, page width A4, height following the image's shape. JPEG data is kept. */
    fun imagesToPdf(images: List<File>, out: File, quality: Float = 0.9f) {
        val doc = PDDocument()
        try {
            for (file in images) {
                val bitmap = BitmapUtils.decodeFile(file, 3000) ?: continue
                try {
                    val image = JPEGFactory.createFromImage(doc, bitmap, quality)
                    val w = A4_WIDTH
                    val h = (w * bitmap.height / bitmap.width).coerceIn(72f, 14000f)
                    val page = PDPage(PDRectangle(w, h))
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { it.drawImage(image, 0f, 0f, w, h) }
                } finally {
                    bitmap.recycle()
                }
            }
            require(doc.numberOfPages > 0) { "None of the images could be read." }
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            doc.close()
        }
    }

    /** Plain text to A4 pages. Uses the system fonts, so Bengali, Devanagari etc. work. */
    fun textToPdf(text: String, out: File, textSizePt: Float = 12f) {
        val pageW = 595
        val pageH = 842
        val margin = 54
        val contentW = pageW - 2 * margin
        val contentH = pageH - 2 * margin
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = textSizePt
        }
        val safe = if (text.isEmpty()) " " else text
        val layout = StaticLayout.Builder.obtain(safe, 0, safe.length, paint, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .build()
        val doc = PdfDocument()
        try {
            var line = 0
            var pageNo = 1
            while (true) {
                val top = layout.getLineTop(line)
                var last = line
                while (last < layout.lineCount && layout.getLineBottom(last) - top <= contentH) last++
                if (last == line) last = line + 1
                val bottom = layout.getLineBottom(last - 1)
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                val canvas = page.canvas
                canvas.save()
                canvas.translate(margin.toFloat(), margin.toFloat() - top)
                canvas.clipRect(0f, top.toFloat(), contentW.toFloat(), bottom.toFloat())
                layout.draw(canvas)
                canvas.restore()
                doc.finishPage(page)
                line = last
                pageNo++
                if (line >= layout.lineCount) break
            }
            out.parentFile?.mkdirs()
            out.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    // ---- Rendering ------------------------------------------------------------------------

    /** Renders every page to page_0001.jpg, page_0002.jpg, … in [outDir]. */
    fun renderPages(pdf: File, outDir: File, maxEdge: Int = 2000, quality: Int = 88): List<File> {
        outDir.mkdirs()
        val result = ArrayList<File>()
        val pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            require(renderer.pageCount <= MAX_PAGES) {
                "This PDF has ${renderer.pageCount} pages. Pocket PDF handles up to $MAX_PAGES; split it first."
            }
            val edge = if (renderer.pageCount > 60) minOf(maxEdge, 1400) else maxEdge
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                try {
                    val scale = edge.toFloat() / maxOf(page.width, page.height)
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val file = File(outDir, Formatters.pageFileName(i + 1))
                    BitmapUtils.saveJpeg(bitmap, file, quality)
                    bitmap.recycle()
                    result.add(file)
                } finally {
                    page.close()
                }
            }
        } finally {
            renderer.close()
            pfd.close()
        }
        return result
    }

    /** Renders pages to image files at a given resolution (72 dpi = one pixel per PDF point). */
    fun exportImages(
        pdf: File,
        outDir: File,
        dpi: Int,
        png: Boolean,
        baseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): List<File> {
        outDir.mkdirs()
        val result = ArrayList<File>()
        val pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            val total = renderer.pageCount
            for (i in 0 until total) {
                onProgress(i, total)
                val page = renderer.openPage(i)
                try {
                    var scale = dpi / 72f
                    val longest = maxOf(page.width, page.height) * scale
                    if (longest > MAX_EXPORT_EDGE) scale *= MAX_EXPORT_EDGE / longest
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val name = if (total == 1) baseName else "${baseName}_${i + 1}"
                    val file = File(outDir, name + if (png) ".png" else ".jpg")
                    file.outputStream().use {
                        if (png) bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        else bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)
                    }
                    bitmap.recycle()
                    result.add(file)
                } finally {
                    page.close()
                }
            }
            onProgress(total, total)
        } finally {
            renderer.close()
            pfd.close()
        }
        return result
    }

    // ---- Merge, split, reorder, rotate, delete ---------------------------------------------

    fun merge(inputs: List<File>, out: File) {
        val target = PDDocument()
        val opened = ArrayList<PDDocument>()
        try {
            for (file in inputs) {
                val source = open(file, null)
                opened.add(source) // must stay open until the target is saved
                for (page in source.pages) target.importPage(page)
            }
            out.parentFile?.mkdirs()
            target.save(out)
        } finally {
            opened.forEach { runCatching { it.close() } }
            runCatching { target.close() }
        }
    }

    /**
     * Builds [out] from the pages of [src] listed in [order] (zero-based, repeats and omissions
     * allowed), turning each page clockwise by the degrees in [extraRotation] first.
     * Rotate, delete, reorder and split are all this one function.
     */
    fun rearrange(
        src: File,
        out: File,
        order: List<Int>,
        extraRotation: Map<Int, Int> = emptyMap(),
        password: String? = null,
    ) {
        require(order.isNotEmpty()) { "Nothing to keep: a PDF needs at least one page." }
        val source = open(src, password)
        val target = PDDocument()
        try {
            for (index in order) {
                val imported = target.importPage(source.getPage(index))
                val extra = extraRotation[index] ?: 0
                if (extra != 0) {
                    imported.rotation = (((imported.rotation + extra) % 360) + 360) % 360
                }
            }
            out.parentFile?.mkdirs()
            target.save(out)
        } finally {
            runCatching { target.close() }
            runCatching { source.close() }
        }
    }

    // ---- Compress -------------------------------------------------------------------------

    /**
     * Re-encodes the JPEG images inside the PDF at lower quality and, if they are bigger than the
     * level's limit, fewer pixels. Text, fonts and vector graphics are not touched, so a PDF with a
     * text layer keeps selectable, searchable text. Returns true if the output is smaller.
     */
    fun compress(src: File, out: File, level: CompressLevel): Boolean {
        val doc = open(src, null)
        try {
            val replaced = IdentityHashMap<COSBase, PDImageXObject>()
            val seenResources = IdentityHashMap<COSBase, Boolean>()
            for (page in doc.pages) {
                val resources = page.resources ?: continue
                if (seenResources.put(resources.cosObject, true) != null) continue
                for (name in resources.getXObjectNames().toList()) {
                    val xo = resources.getXObject(name)
                    if (xo !is PDImageXObject) continue
                    val key: COSBase = xo.cosObject
                    val already = replaced[key]
                    if (already != null) {
                        resources.put(name, already)
                        continue
                    }
                    val suffix = xo.suffix ?: continue
                    if (suffix != "jpg" && suffix != "jpeg") continue
                    val replacement: PDImageXObject? = try {
                        recompress(doc, xo, level)
                    } catch (e: Exception) {
                        null // an image we cannot decode (odd colour space): leave it as it was
                    }
                    if (replacement == null) continue
                    replaced[key] = replacement
                    resources.put(name, replacement)
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            runCatching { doc.close() }
        }
        return out.length() in 1 until src.length()
    }

    private fun recompress(doc: PDDocument, xo: PDImageXObject, level: CompressLevel): PDImageXObject? {
        val bitmap = xo.image ?: return null
        val scaled = BitmapUtils.scaleToMaxEdge(bitmap, level.maxEdge)
        val flat = if (scaled.hasAlpha()) BitmapUtils.flattenOnWhite(scaled) else scaled
        val replacement = JPEGFactory.createFromImage(doc, flat, level.quality)
        if (flat !== scaled) flat.recycle()
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return replacement
    }

    // ---- Watermark ------------------------------------------------------------------------

    class WatermarkOptions(
        val text: String,
        val opacity: Float = 0.25f,
        val fontSize: Float = 64f,
        val angleDegrees: Float = 45f,
        val gray: Float = 0.45f,
    )

    /** Latin text only: the built-in PDF fonts have no Bengali or Devanagari glyphs. */
    fun watermark(src: File, out: File, options: WatermarkOptions) {
        val doc = open(src, null)
        try {
            val font = PDType1Font.HELVETICA_BOLD
            val textWidth = try {
                font.getStringWidth(options.text) / 1000f * options.fontSize
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("Watermarks support Latin letters, digits and common punctuation only.")
            }
            val gs = PDExtendedGraphicsState()
            gs.setNonStrokingAlphaConstant(options.opacity)
            gs.setStrokingAlphaConstant(options.opacity)
            val radians = Math.toRadians(options.angleDegrees.toDouble())
            for (page in doc.pages) {
                val box = page.mediaBox
                val cx = box.lowerLeftX + box.width / 2f
                val cy = box.lowerLeftY + box.height / 2f
                // Start so the text's centre lands on the page centre after rotation.
                val dx = (textWidth / 2f * Math.cos(radians)).toFloat()
                val dy = (textWidth / 2f * Math.sin(radians)).toFloat()
                val startX = cx - dx + (options.fontSize * 0.3f * Math.sin(radians)).toFloat()
                val startY = cy - dy - (options.fontSize * 0.3f * Math.cos(radians)).toFloat()
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(gs)
                    cs.beginText()
                    cs.setFont(font, options.fontSize)
                    cs.setNonStrokingColor(options.gray, options.gray, options.gray)
                    cs.setTextMatrix(Matrix.getRotateInstance(radians, startX, startY))
                    cs.showText(options.text)
                    cs.endText()
                }
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            runCatching { doc.close() }
        }
    }

    // ---- Signature / image stamp ----------------------------------------------------------

    /**
     * Places [image] on page [pageIndex]. [nx], [ny] are the image's top-left corner and [nw] its
     * width, all as fractions of the page *as displayed* (after its rotation), so what the person
     * dragged around on screen is where it lands.
     */
    fun stampImage(src: File, out: File, pageIndex: Int, image: Bitmap, nx: Float, ny: Float, nw: Float) {
        val doc = open(src, null)
        try {
            val page = doc.getPage(pageIndex)
            val box = page.mediaBox
            val pw = box.width
            val ph = box.height
            val rot = ((page.rotation % 360) + 360) % 360
            val dispW = if (rot == 90 || rot == 270) ph else pw
            val dispH = if (rot == 90 || rot == 270) pw else ph

            val dw = nw * dispW
            val dh = dw * image.height / image.width
            val dx = nx * dispW
            val dy = ny * dispH

            // Display space has its origin top-left with y down; map a displayed point into the
            // page's own (unrotated, y up) space.
            fun toPage(px: Float, py: Float): Pair<Float, Float> = when (rot) {
                90 -> py to px
                180 -> (pw - px) to py
                270 -> (pw - py) to (ph - px)
                else -> px to (ph - py)
            }
            val o = toPage(dx, dy + dh)
            val u = toPage(dx + dw, dy + dh)
            val v = toPage(dx, dy)
            val ox = o.first + box.lowerLeftX
            val oy = o.second + box.lowerLeftY
            val matrix = Matrix(
                u.first - o.first, u.second - o.second,
                v.first - o.first, v.second - o.second,
                ox, oy,
            )
            val xobject = LosslessFactory.createFromImage(doc, image)
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
                it.drawImage(xobject, matrix)
            }
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            runCatching { doc.close() }
        }
    }

    // ---- Text -----------------------------------------------------------------------------

    /** True when the first pages carry real, selectable text (not just a scanned picture). */
    fun hasTextLayer(file: File, password: String? = null): Boolean {
        val doc = open(file, password)
        try {
            val stripper = PDFTextStripper()
            stripper.startPage = 1
            stripper.endPage = minOf(doc.numberOfPages, 3)
            return stripper.getText(doc).count { !it.isWhitespace() } >= 20
        } finally {
            runCatching { doc.close() }
        }
    }

    fun extractText(file: File, password: String? = null): String {
        val doc = open(file, password)
        try {
            val stripper = PDFTextStripper()
            stripper.sortByPosition = true
            return stripper.getText(doc).trim()
        } finally {
            runCatching { doc.close() }
        }
    }

    // ---- Passwords ------------------------------------------------------------------------

    /** AES-128. The owner password is the same as the user password, so it cannot be bypassed. */
    fun addPassword(src: File, out: File, password: String) {
        require(password.isNotEmpty()) { "Choose a password first." }
        val doc = open(src, null)
        try {
            val policy = StandardProtectionPolicy(password, password, AccessPermission())
            policy.setEncryptionKeyLength(128)
            policy.setPreferAES(true)
            doc.protect(policy)
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            runCatching { doc.close() }
        }
    }

    /**
     * Removes the password. A PDF with only an owner password (restrictions, no prompt) is
     * unlocked with [password] left empty; one that asks for a password needs it typed in.
     * Nothing here tries to guess a password.
     */
    fun removePassword(src: File, out: File, password: String?) {
        val doc = open(src, password)
        try {
            doc.setAllSecurityToBeRemoved(true)
            out.parentFile?.mkdirs()
            doc.save(out)
        } finally {
            runCatching { doc.close() }
        }
    }

    companion object {
        const val A4_WIDTH = 595.28f
        const val MAX_PAGES = 300
        private const val MAX_EXPORT_EDGE = 6000f
    }
}
