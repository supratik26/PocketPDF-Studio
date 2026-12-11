package app.pocketpdf.engine.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import java.io.StringWriter
import java.text.Normalizer

data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun intersects(other: NormRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

data class OutlineItem(
    val title: String,
    val pageIndex: Int,
    val level: Int,
)

data class PdfTextRun(
    val pageIndex: Int,
    val text: String,
    val bounds: NormRect,
    val fontSizePt: Float,
)

data class SearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val boxes: List<NormRect>,
)

sealed interface ReflowBlock {
    val pageIndex: Int

    data class Heading(
        override val pageIndex: Int,
        val text: String,
        val isMajor: Boolean,
    ) : ReflowBlock

    data class Paragraph(
        override val pageIndex: Int,
        val text: String,
    ) : ReflowBlock
}

/**
 * Extracts PDF table-of-contents outlines, normalized word/line bounding boxes for search and
 * text selection, and reflowed reading blocks for Mobile View.
 */
object PdfOutlineAndSearch {

    fun extractOutline(pdfFile: File, password: String? = null): List<OutlineItem> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val root = d.documentCatalog.documentOutline ?: return@use emptyList()
            val items = ArrayList<OutlineItem>()
            fun walk(node: PDOutlineItem?, level: Int) {
                var cur = node
                while (cur != null) {
                    val page = runCatching { cur.findDestinationPage(d) }.getOrNull()
                    val idx = if (page != null) d.pages.indexOf(page) else -1
                    val title = cur.title?.trim().orEmpty()
                    if (title.isNotEmpty() && idx >= 0) {
                        items.add(OutlineItem(title = title, pageIndex = idx, level = level))
                    }
                    walk(cur.firstChild, level + 1)
                    cur = cur.nextSibling
                }
            }
            walk(root.firstChild, 0)
            items
        }
    }

    fun extractPageTexts(pdfFile: File, password: String? = null): List<String> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val count = d.numberOfPages
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            (1..count).map { pageNum ->
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                stripper.getText(d).trim()
            }
        }
    }

    fun extractTextRunsForPage(
        pdfFile: File,
        pageIndex: Int,
        password: String? = null,
    ): List<PdfTextRun> {
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            if (pageIndex !in 0 until d.numberOfPages) return@use emptyList()
            extractRunsFromDoc(d, pageIndex)
        }
    }

    internal fun extractRunsFromDoc(doc: PDDocument, pageIndex: Int): List<PdfTextRun> {
        val page = doc.getPage(pageIndex)
        val box = page.cropBox ?: page.mediaBox
        val rot = ((page.rotation % 360) + 360) % 360
        val dispW = if (rot == 90 || rot == 270) box.height else box.width
        val dispH = if (rot == 90 || rot == 270) box.width else box.height
        if (dispW <= 0f || dispH <= 0f) return emptyList()

        val runs = ArrayList<PdfTextRun>()
        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                if (textPositions.isEmpty() || text.isBlank()) return
                // Split by whitespace into word-level boxes so search/highlight aligns tightly
                var wordStart = -1
                for (i in textPositions.indices) {
                    val ch = textPositions[i].unicode
                    val isWs = ch.isNullOrBlank()
                    if (!isWs && wordStart < 0) wordStart = i
                    if ((isWs || i == textPositions.lastIndex) && wordStart >= 0) {
                        val end = if (isWs) i - 1 else i
                        val slice = textPositions.subList(wordStart, end + 1)
                        val wordText = slice.joinToString("") { it.unicode.orEmpty() }.trim()
                        if (wordText.isNotEmpty()) {
                            var minX = Float.MAX_VALUE
                            var maxX = -Float.MAX_VALUE
                            var minY = Float.MAX_VALUE
                            var maxY = -Float.MAX_VALUE
                            var maxFont = 10f
                            for (tp in slice) {
                                val x0 = tp.xDirAdj
                                val x1 = x0 + tp.widthDirAdj
                                val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt * 0.6f).coerceAtLeast(4f)
                                val y0 = tp.yDirAdj - h * 1.15f
                                val y1 = tp.yDirAdj + h * 0.25f
                                if (x0 < minX) minX = x0
                                if (x1 > maxX) maxX = x1
                                if (y0 < minY) minY = y0
                                if (y1 > maxY) maxY = y1
                                if (tp.fontSizeInPt > maxFont) maxFont = tp.fontSizeInPt
                            }
                            runs.add(
                                PdfTextRun(
                                    pageIndex = pageIndex,
                                    text = wordText,
                                    bounds = NormRect(
                                        left = (minX / dispW).coerceIn(0f, 1f),
                                        top = (minY / dispH).coerceIn(0f, 1f),
                                        right = (maxX / dispW).coerceIn(0f, 1f),
                                        bottom = (maxY / dispH).coerceIn(0f, 1f),
                                    ),
                                    fontSizePt = maxFont,
                                ),
                            )
                        }
                        wordStart = -1
                    }
                }
            }
        }
        stripper.sortByPosition = true
        stripper.startPage = pageIndex + 1
        stripper.endPage = pageIndex + 1
        stripper.writeText(doc, StringWriter())
        return runs
    }

    fun search(
        pdfFile: File,
        query: String,
        password: String? = null,
        maxMatches: Int = 200,
    ): List<SearchMatch> {
        val needle = Normalizer.normalize(query.trim(), Normalizer.Form.NFKC).lowercase()
        if (needle.isEmpty()) return emptyList()
        val doc = PDDocument.load(pdfFile, password ?: "")
        return doc.use { d ->
            val results = ArrayList<SearchMatch>()
            for (p in 0 until d.numberOfPages) {
                val runs = extractRunsFromDoc(d, p)
                if (runs.isEmpty()) continue
                val needleWords = needle.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (needleWords.size <= 1) {
                    for (i in runs.indices) {
                        val normRun = Normalizer.normalize(runs[i].text, Normalizer.Form.NFKC).lowercase()
                        if (normRun.contains(needle)) {
                            val snippetStart = maxOf(0, i - 3)
                            val snippetEnd = minOf(runs.lastIndex, i + 5)
                            val snippet = runs.subList(snippetStart, snippetEnd + 1).joinToString(" ") { it.text }
                            results.add(SearchMatch(p, snippet, listOf(runs[i].bounds)))
                            if (results.size >= maxMatches) return@use results
                        }
                    }
                } else {
                    for (i in 0..(runs.size - needleWords.size)) {
                        var matched = true
                        for (k in needleWords.indices) {
                            val w = Normalizer.normalize(runs[i + k].text, Normalizer.Form.NFKC).lowercase()
                            if (!w.contains(needleWords[k])) {
                                matched = false
                                break
                            }
                        }
                        if (matched) {
                            val slice = runs.subList(i, i + needleWords.size)
                            val snippetStart = maxOf(0, i - 2)
                            val snippetEnd = minOf(runs.lastIndex, i + needleWords.size + 3)
                            val snippet = runs.subList(snippetStart, snippetEnd + 1).joinToString(" ") { it.text }
                            results.add(SearchMatch(p, snippet, slice.map { it.bounds }))
                            if (results.size >= maxMatches) return@use results
                        }
                    }
                }
            }
            results
        }
    }

    fun extractReflowBlocks(
        pdfFile: File,
        pageIndex: Int,
        fallbackOcrText: String? = null,
        password: String? = null,
    ): List<ReflowBlock> {
        val runs = runCatching { extractTextRunsForPage(pdfFile, pageIndex, password) }.getOrDefault(emptyList())
        if (runs.isEmpty()) {
            val ocr = fallbackOcrText?.trim().orEmpty()
            if (ocr.isEmpty()) return emptyList()
            return ocr.split(Regex("\n{2,}")).mapNotNull { para ->
                val clean = para.trim()
                if (clean.isEmpty()) null else ReflowBlock.Paragraph(pageIndex, clean)
            }
        }

        val sortedFonts = runs.map { it.fontSizePt }.sorted()
        val medianFont = sortedFonts[sortedFonts.size / 2]

        // Group word runs into visual lines by vertical center
        val lines = ArrayList<MutableList<PdfTextRun>>()
        for (run in runs) {
            val cy = (run.bounds.top + run.bounds.bottom) * 0.5f
            val prev = lines.lastOrNull()
            val prevCy = prev?.firstOrNull()?.let { (it.bounds.top + it.bounds.bottom) * 0.5f }
            val lineTol = (run.bounds.bottom - run.bounds.top).coerceAtLeast(0.012f) * 0.7f
            if (prev != null && prevCy != null && kotlin.math.abs(cy - prevCy) <= lineTol) {
                prev.add(run)
            } else {
                lines.add(mutableListOf(run))
            }
        }

        val blocks = ArrayList<ReflowBlock>()
        val paraBuf = StringBuilder()
        var lastBottom = -1f

        fun flushPara() {
            val t = paraBuf.toString().trim()
            if (t.isNotEmpty()) blocks.add(ReflowBlock.Paragraph(pageIndex, t))
            paraBuf.clear()
        }

        for (line in lines) {
            line.sortBy { it.bounds.left }
            val lineText = line.joinToString(" ") { it.text }.trim()
            if (lineText.isEmpty()) continue
            val avgFont = line.map { it.fontSizePt }.average().toFloat()
            val top = line.minOf { it.bounds.top }
            val bottom = line.maxOf { it.bounds.bottom }
            val lineHeight = (bottom - top).coerceAtLeast(0.015f)

            val isHeading = avgFont >= medianFont * 1.18f && lineText.length <= 120
            if (isHeading) {
                flushPara()
                blocks.add(
                    ReflowBlock.Heading(
                        pageIndex = pageIndex,
                        text = lineText,
                        isMajor = avgFont >= medianFont * 1.4f,
                    ),
                )
            } else {
                val gap = if (lastBottom >= 0f) top - lastBottom else 0f
                if (gap > lineHeight * 0.9f && paraBuf.isNotEmpty()) {
                    flushPara()
                }
                if (paraBuf.isNotEmpty()) {
                    if (paraBuf.endsWith("-")) {
                        paraBuf.deleteCharAt(paraBuf.length - 1)
                    } else {
                        paraBuf.append(' ')
                    }
                }
                paraBuf.append(lineText)
            }
            lastBottom = bottom
        }
        flushPara()
        return blocks
    }
}
