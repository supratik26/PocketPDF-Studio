package app.pocketpdf.engine.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import com.tom_roush.pdfbox.pdmodel.PDDocument
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Bidirectional format conversions (Module 7) using pure-Kotlin OOXML ZIP/XML builders & parsers,
 * PdfBox-Android text/layout extraction, and Android PdfDocument / PdfRenderer.
 */
object OfficeConverter {

    private fun xmlEscape(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun ZipOutputStream.writeTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun ZipOutputStream.writeBytesEntry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    // ---- 7.1 FROM PDF: Long Stitched Image ------------------------------------------------

    fun pdfToLongStitchedImage(
        pdfFile: File,
        outFile: File,
        png: Boolean = false,
        pageIndexes: List<Int>? = null,
    ) {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            val total = renderer.pageCount
            val targets = (pageIndexes ?: (0 until total).toList()).filter { it in 0 until total }
            require(targets.isNotEmpty()) { "No pages selected." }

            // Compute safe width so total bitmap fits cleanly within memory (~36 MB pixel cap)
            var targetWidth = 1080
            val heights = IntArray(targets.size)
            fun recomputeHeights(): Int {
                var sum = 0
                for (i in targets.indices) {
                    renderer.openPage(targets[i]).use { p ->
                        val h = (p.height.toFloat() / p.width.coerceAtLeast(1) * targetWidth).toInt().coerceAtLeast(1)
                        heights[i] = h
                        sum += h
                    }
                }
                return sum
            }

            var totalHeight = recomputeHeights()
            val maxPixels = 16_000_000L
            if (targetWidth.toLong() * totalHeight > maxPixels) {
                val factor = kotlin.math.sqrt(maxPixels.toDouble() / (targetWidth.toLong() * totalHeight))
                targetWidth = (targetWidth * factor).toInt().coerceAtLeast(360)
                totalHeight = recomputeHeights()
            }

            val stitched = Bitmap.createBitmap(targetWidth, totalHeight.coerceAtLeast(1), Bitmap.Config.RGB_565)
            try {
                val canvas = Canvas(stitched)
                canvas.drawColor(Color.WHITE)
                var y = 0f
                val dividerPaint = Paint().apply {
                    color = Color.LTGRAY
                    strokeWidth = 2f
                }
                for (i in targets.indices) {
                    val h = heights[i]
                    val tile = Bitmap.createBitmap(targetWidth, h, Bitmap.Config.ARGB_8888)
                    tile.eraseColor(Color.WHITE)
                    renderer.openPage(targets[i]).use { page ->
                        page.render(tile, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    }
                    canvas.drawBitmap(tile, 0f, y, null)
                    tile.recycle()
                    y += h
                    if (i < targets.lastIndex) {
                        canvas.drawLine(0f, y, targetWidth.toFloat(), y, dividerPaint)
                    }
                }
                outFile.parentFile?.mkdirs()
                outFile.outputStream().use { out ->
                    if (png) stitched.compress(Bitmap.CompressFormat.PNG, 100, out)
                    else stitched.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            } finally {
                stitched.recycle()
            }
        } finally {
            renderer.close()
            pfd.close()
        }
    }

    // ---- 7.1 FROM PDF: PDF -> Word (.docx) -------------------------------------------------

    fun pdfToDocx(
        pdfFile: File,
        outDocx: File,
        fallbackOcrTexts: List<String> = emptyList(),
    ) {
        val pageCount = PDDocument.load(pdfFile).use { it.numberOfPages }
        val blocksByPage = (0 until pageCount).map { p ->
            PdfOutlineAndSearch.extractReflowBlocks(
                pdfFile = pdfFile,
                pageIndex = p,
                fallbackOcrText = fallbackOcrTexts.getOrNull(p),
            )
        }

        // If no text exists anywhere, embed rendered page images so scanned PDFs still convert cleanly
        val hasAnyText = blocksByPage.any { it.isNotEmpty() }
        val mediaImages = ArrayList<Pair<String, ByteArray>>()
        if (!hasAnyText) {
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            try {
                for (i in 0 until minOf(renderer.pageCount, 50)) {
                    renderer.openPage(i).use { page ->
                        val w = 1000
                        val h = (page.height.toFloat() / page.width.coerceAtLeast(1) * w).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                        bmp.recycle()
                        mediaImages.add("page_${i + 1}.jpg" to baos.toByteArray())
                    }
                }
            } finally {
                renderer.close()
                pfd.close()
            }
        }

        val bodyXml = StringBuilder()
        if (hasAnyText) {
            blocksByPage.forEachIndexed { pageIdx, blocks ->
                for (b in blocks) {
                    when (b) {
                        is ReflowBlock.Heading -> {
                            val sz = if (b.isMajor) 32 else 26
                            bodyXml.append(
                                """<w:p><w:r><w:rPr><w:b/><w:sz w:val="$sz"/></w:rPr><w:t xml:space="preserve">${xmlEscape(b.text)}</w:t></w:r></w:p>""",
                            )
                        }
                        is ReflowBlock.Paragraph -> {
                            bodyXml.append(
                                """<w:p><w:r><w:rPr><w:sz w:val="22"/></w:rPr><w:t xml:space="preserve">${xmlEscape(b.text)}</w:t></w:r></w:p>""",
                            )
                        }
                    }
                }
                if (pageIdx < blocksByPage.lastIndex) {
                    bodyXml.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
            }
        } else {
            mediaImages.forEachIndexed { idx, _ ->
                val rId = "rIdImg${idx + 1}"
                bodyXml.append(
                    """
                    <w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
                      <wp:extent cx="5486400" cy="7772400"/>
                      <wp:docPr id="${idx + 1}" name="Page ${idx + 1}"/>
                      <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                        <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                          <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                            <pic:nvPicPr><pic:cNvPr id="${idx + 1}" name="Page ${idx + 1}"/><pic:cNvPicPr/></pic:nvPicPr>
                            <pic:blipFill><a:blip r:embed="$rId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>
                            <pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="5486400" cy="7772400"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
                          </pic:pic>
                        </a:graphicData>
                      </a:graphic>
                    </wp:inline></w:drawing></w:r></w:p>
                    """.trimIndent(),
                )
            }
        }

        val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <w:body>$bodyXml<w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr></w:body>
</w:document>"""

        val docRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            mediaImages.forEachIndexed { idx, (name, _) ->
                append("""<Relationship Id="rIdImg${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/$name"/>""")
            }
            append("</Relationships>")
        }

        outDocx.parentFile?.mkdirs()
        ZipOutputStream(outDocx.outputStream()).use { zos ->
            zos.writeTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>""",
            )
            zos.writeTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""",
            )
            zos.writeTextEntry("word/document.xml", docXml)
            zos.writeTextEntry("word/_rels/document.xml.rels", docRels)
            for ((name, bytes) in mediaImages) {
                zos.writeBytesEntry("word/media/$name", bytes)
            }
        }
    }

    // ---- 7.1 FROM PDF: PDF -> Excel (.xlsx) ------------------------------------------------

    fun pdfToXlsx(pdfFile: File, outXlsx: File) {
        val pageCount = PDDocument.load(pdfFile).use { it.numberOfPages }
        val rows = ArrayList<List<String>>()

        for (p in 0 until pageCount) {
            val runs = PdfOutlineAndSearch.extractTextRunsForPage(pdfFile, p)
            if (runs.isEmpty()) continue
            // Cluster into visual rows by Y center, then columns by X gap
            val lineGroups = ArrayList<MutableList<PdfTextRun>>()
            for (r in runs) {
                val cy = (r.bounds.top + r.bounds.bottom) * 0.5f
                val prev = lineGroups.lastOrNull()
                val prevCy = prev?.firstOrNull()?.let { (it.bounds.top + it.bounds.bottom) * 0.5f }
                if (prev != null && prevCy != null && kotlin.math.abs(cy - prevCy) <= 0.012f) {
                    prev.add(r)
                } else {
                    lineGroups.add(mutableListOf(r))
                }
            }
            for (line in lineGroups) {
                line.sortBy { it.bounds.left }
                val cells = ArrayList<String>()
                val curCell = StringBuilder()
                var lastRight = -1f
                for (r in line) {
                    if (lastRight >= 0f && (r.bounds.left - lastRight) > 0.032f && curCell.isNotEmpty()) {
                        cells.add(curCell.toString().trim())
                        curCell.clear()
                    }
                    if (curCell.isNotEmpty()) curCell.append(' ')
                    curCell.append(r.text)
                    lastRight = r.bounds.right
                }
                if (curCell.isNotEmpty()) cells.add(curCell.toString().trim())
                if (cells.isNotEmpty()) rows.add(cells)
            }
        }

        if (rows.isEmpty()) {
            rows.add(listOf("No selectable text table found. Run Searchable OCR first for scanned PDFs."))
        }

        fun colRef(colIdx: Int): String {
            var n = colIdx + 1
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.append(('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.reverse().toString()
        }

        val sheetRowsXml = buildString {
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colRef(cIdx)}$rowNum"
                    val num = cellVal.replace(",", "").toDoubleOrNull()
                    if (num != null && cellVal.length <= 15 && !cellVal.startsWith("0")) {
                        append("""<c r="$ref"><v>$num</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
        }

        outXlsx.parentFile?.mkdirs()
        ZipOutputStream(outXlsx.outputStream()).use { zos ->
            zos.writeTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""",
            )
            zos.writeTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""",
            )
            zos.writeTextEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Extracted" sheetId="1" r:id="rId1"/></sheets>
</workbook>""",
            )
            zos.writeTextEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""",
            )
            zos.writeTextEntry(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>$sheetRowsXml</sheetData>
</worksheet>""",
            )
        }
    }

    // ---- 7.1 FROM PDF: PDF -> PowerPoint (.pptx) -------------------------------------------

    fun pdfToPptx(pdfFile: File, outPptx: File) {
        val pageTexts = PdfOutlineAndSearch.extractPageTexts(pdfFile)
        val slides = ArrayList<Triple<Int, ByteArray, String>>()
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            val limit = minOf(renderer.pageCount, 60)
            for (i in 0 until limit) {
                renderer.openPage(i).use { page ->
                    val maxEdge = 1280f
                    val scale = maxEdge / maxOf(page.width, page.height).coerceAtLeast(1)
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 86, baos)
                    bmp.recycle()
                    slides.add(Triple(i + 1, baos.toByteArray(), pageTexts.getOrNull(i).orEmpty()))
                }
            }
        } finally {
            renderer.close()
            pfd.close()
        }

        outPptx.parentFile?.mkdirs()
        ZipOutputStream(outPptx.outputStream()).use { zos ->
            val overrides = buildString {
                append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
                append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
                append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
                slides.forEach { (num, _, _) ->
                    append("""<Override PartName="/ppt/slides/slide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
                }
            }
            zos.writeTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  $overrides
</Types>""",
            )
            zos.writeTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>""",
            )

            val sldIds = slides.joinToString("") { (num, _, _) ->
                """<p:sldId id="${255 + num}" r:id="rIdSlide$num"/>"""
            }
            zos.writeTextEntry(
                "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rIdMaster"/></p:sldMasterIdLst>
  <p:sldIdLst>$sldIds</p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>""",
            )

            val presRels = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                append("""<Relationship Id="rIdMaster" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
                slides.forEach { (num, _, _) ->
                    append("""<Relationship Id="rIdSlide$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$num.xml"/>""")
                }
                append("</Relationships>")
            }
            zos.writeTextEntry("ppt/_rels/presentation.xml.rels", presRels)

            zos.writeTextEntry(
                "ppt/slideMasters/slideMaster1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rIdLayout1"/></p:sldLayoutIdLst>
</p:sldMaster>""",
            )
            zos.writeTextEntry(
                "ppt/slideMasters/_rels/slideMaster1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rIdLayout1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>""",
            )
            zos.writeTextEntry(
                "ppt/slideLayouts/slideLayout1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>""",
            )
            zos.writeTextEntry(
                "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rIdMaster" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>""",
            )

            for ((num, jpgBytes, _) in slides) {
                zos.writeBytesEntry("ppt/media/slide$num.jpg", jpgBytes)
                zos.writeTextEntry(
                    "ppt/slides/slide$num.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:pic>
      <p:nvPicPr><p:cNvPr id="2" name="Page $num"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr>
      <p:blipFill><a:blip r:embed="rIdImg"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
      <p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="12192000" cy="6858000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
    </p:pic>
  </p:spTree></p:cSld>
</p:sld>""",
                )
                zos.writeTextEntry(
                    "ppt/slides/_rels/slide$num.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rIdLayout" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rIdImg" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/slide$num.jpg"/>
</Relationships>""",
                )
            }
        }
    }

    // ---- 7.2 TO PDF: Word (.docx), Excel (.xlsx), PowerPoint (.pptx) -> PDF ----------------

    fun officeToPdf(srcFile: File, extension: String, outPdf: File) {
        when (extension.lowercase().trimStart('.')) {
            "docx" -> docxToPdf(srcFile, outPdf)
            "xlsx" -> xlsxToPdf(srcFile, outPdf)
            "pptx" -> pptxToPdf(srcFile, outPdf)
            else -> throw IllegalArgumentException("Unsupported Office format: $extension")
        }
    }

    fun docxToPdf(docxFile: File, outPdf: File) {
        val entries = readZipEntries(docxFile)
        val docBytes = entries["word/document.xml"]
            ?: throw IllegalStateException("Invalid .docx file (missing word/document.xml).")
        val paragraphs = parseXmlParagraphs(docBytes, paragraphTag = "p", textTag = "t")
        val text = if (paragraphs.isEmpty()) " " else paragraphs.joinToString("\n\n")
        renderPaginatedTextPdf(text, outPdf, landscape = false)
    }

    fun pptxToPdf(pptxFile: File, outPdf: File) {
        val entries = readZipEntries(pptxFile)
        val slideKeys = entries.keys
            .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
            .sortedBy { it.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 9999 }
        require(slideKeys.isNotEmpty()) { "No slides found in .pptx file." }

        val pageW = 842
        val pageH = 595
        val margin = 48
        val contentW = pageW - 2 * margin
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
        }
        val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
        }

        val doc = PdfDocument()
        try {
            slideKeys.forEachIndexed { idx, key ->
                val paras = parseXmlParagraphs(entries[key]!!, paragraphTag = "p", textTag = "t")
                val slideText = paras.joinToString("\n\n").ifBlank { "(Slide ${idx + 1})" }
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.drawText("Slide ${idx + 1}", margin.toFloat(), 30f, titleTp)
                val layout = StaticLayout.Builder.obtain(slideText, 0, slideText.length, tp, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.25f)
                    .build()
                canvas.save()
                canvas.translate(margin.toFloat(), 54f)
                layout.draw(canvas)
                canvas.restore()
                doc.finishPage(page)
            }
            outPdf.parentFile?.mkdirs()
            outPdf.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    fun xlsxToPdf(xlsxFile: File, outPdf: File) {
        val entries = readZipEntries(xlsxFile)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetKeys = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
        require(sheetKeys.isNotEmpty()) { "No worksheets found in .xlsx file." }

        val rows = ArrayList<List<String>>()
        for (sheet in sheetKeys) {
            rows.addAll(parseSheetRows(entries[sheet]!!, sharedStrings))
        }
        if (rows.isEmpty()) rows.add(listOf("(Empty workbook)"))

        val pageW = 842
        val pageH = 595
        val margin = 32
        val rowH = 22f
        val maxCols = rows.maxOf { it.size }.coerceIn(1, 10)
        val colW = (pageW - margin * 2f) / maxCols

        val borderPaint = Paint().apply {
            color = Color.GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
        }

        val doc = PdfDocument()
        try {
            var pageNo = 1
            var y = margin.toFloat()
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            for (row in rows) {
                if (y + rowH > pageH - margin) {
                    doc.finishPage(page)
                    pageNo++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    y = margin.toFloat()
                }
                for (c in 0 until maxCols) {
                    val x = margin + c * colW
                    canvas.drawRect(x, y, x + colW, y + rowH, borderPaint)
                    val cellText = row.getOrNull(c).orEmpty().take(28)
                    if (cellText.isNotEmpty()) {
                        canvas.drawText(cellText, x + 4f, y + rowH * 0.68f, textPaint)
                    }
                }
                y += rowH
            }
            doc.finishPage(page)
            outPdf.parentFile?.mkdirs()
            outPdf.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    private fun renderPaginatedTextPdf(text: String, outPdf: File, landscape: Boolean) {
        val pageW = if (landscape) 842 else 595
        val pageH = if (landscape) 595 else 842
        val margin = 50
        val contentW = pageW - 2 * margin
        val contentH = pageH - 2 * margin
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.2f)
            .build()
        val doc = PdfDocument()
        try {
            var line = 0
            var pageNo = 1
            while (line < layout.lineCount) {
                val top = layout.getLineTop(line)
                var last = line
                while (last < layout.lineCount && layout.getLineBottom(last) - top <= contentH) last++
                if (last == line) last = line + 1
                val bottom = layout.getLineBottom(last - 1)
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.save()
                canvas.translate(margin.toFloat(), margin.toFloat() - top)
                canvas.clipRect(0f, top.toFloat(), contentW.toFloat(), bottom.toFloat())
                layout.draw(canvas)
                canvas.restore()
                doc.finishPage(page)
                line = last
                pageNo++
            }
            outPdf.parentFile?.mkdirs()
            outPdf.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    private fun readZipEntries(zipFile: File): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun parseXmlParagraphs(xmlBytes: ByteArray, paragraphTag: String, textTag: String): List<String> {
        val out = ArrayList<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val buf = StringBuilder()
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == paragraphTag) buf.clear()
                    if (parser.name == textTag) inText = true
                }
                XmlPullParser.TEXT -> if (inText) buf.append(parser.text)
                XmlPullParser.END_TAG -> {
                    if (parser.name == textTag) inText = false
                    if (parser.name == paragraphTag) {
                        val s = buf.toString().trim()
                        if (s.isNotEmpty()) out.add(s)
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> =
        parseXmlParagraphs(xmlBytes, paragraphTag = "si", textTag = "t")

    private fun parseSheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var currentRow = ArrayList<String>()
        var cellType = ""
        var inVal = false
        val valBuf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = ArrayList()
                    "c" -> cellType = parser.getAttributeValue(null, "t").orEmpty()
                    "v", "t" -> {
                        inVal = true
                        valBuf.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inVal) valBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v", "t" -> inVal = false
                    "c" -> {
                        val raw = valBuf.toString().trim()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                        } else {
                            raw
                        }
                        currentRow.add(resolved)
                        valBuf.clear()
                    }
                    "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                }
            }
            event = parser.next()
        }
        return rows
    }
}
