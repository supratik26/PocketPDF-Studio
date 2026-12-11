package app.pocketpdf.ui.viewer

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.PdfPrintAdapter
import app.pocketpdf.core.PrintPrepOptions
import app.pocketpdf.core.TtsState
import app.pocketpdf.data.db.BookmarkEntity
import app.pocketpdf.data.db.PageEntity
import app.pocketpdf.data.db.SignatureEntity
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.pdf.AnnotationSummary
import app.pocketpdf.engine.pdf.CompressLevel
import app.pocketpdf.engine.pdf.ExternalPdfSession
import app.pocketpdf.engine.pdf.ExternalSessionLoad
import app.pocketpdf.engine.pdf.FormFieldItem
import app.pocketpdf.engine.pdf.FormFieldKind
import app.pocketpdf.engine.pdf.HeaderFooterOptions
import app.pocketpdf.engine.pdf.InkToolKind
import app.pocketpdf.engine.pdf.MarkupKind
import app.pocketpdf.engine.pdf.NormRect
import app.pocketpdf.engine.pdf.OutlineItem
import app.pocketpdf.engine.pdf.PdfAnnotationEngine
import app.pocketpdf.engine.pdf.PdfDirectEditor
import app.pocketpdf.engine.pdf.PdfEngine
import app.pocketpdf.engine.pdf.PdfLinkItem
import app.pocketpdf.engine.pdf.PdfOutlineAndSearch
import app.pocketpdf.engine.pdf.ReflowBlock
import app.pocketpdf.engine.pdf.SearchMatch
import app.pocketpdf.engine.pdf.ShapeKind
import app.pocketpdf.engine.pdf.SignatureInfo
import app.pocketpdf.engine.pdf.TextInsertOptions
import app.pocketpdf.engine.pdf.WatermarkBackgroundOptions
import app.pocketpdf.ui.pocketApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class OcrState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val text: String? = null,
    val error: String? = null,
)

data class ViewerUiState(
    val loaded: Boolean = false,
    val title: String = "",
    val pages: List<PageEntity> = emptyList(),
    val sizeBytes: Long = 0,
    val busy: String? = null,
    val failed: Boolean = false,
    val message: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val ocr: OcrState = OcrState(),
    val version: Int = 0,
    val isExternal: Boolean = false,
    val errorMessage: String? = null,
    val savedDocumentId: String? = null,
    val outline: List<OutlineItem> = emptyList(),
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val annotations: List<AnnotationSummary> = emptyList(),
    val formFields: List<FormFieldItem> = emptyList(),
    val links: List<PdfLinkItem> = emptyList(),
    val signaturesInfo: List<SignatureInfo> = emptyList(),
    val searchQuery: String = "",
    val searchMatches: List<SearchMatch> = emptyList(),
    val activeMatchIndex: Int = 0,
    val reflowPageIndex: Int = -1,
    val reflowBlocks: List<ReflowBlock> = emptyList(),
)

/**
 * Coordinates viewing, navigation, search, reflow, TTS, annotations, direct content editing,
 * forms, signatures, redaction, and multi-step undo/redo for one PDF document.
 */
class ViewerViewModel(
    private val documentId: String?,
    private val externalToken: String?,
    app: PocketPdfApp,
) : ViewModel() {

    private val container = app.container
    private val repo = container.repository
    private val pdf = container.pdf
    private val ocrEngine = container.ocr
    private val externalPdfs = container.externalPdfs
    private val ttsReader = container.tts
    private val cacheDir = File(app.cacheDir, "viewer").apply { mkdirs() }

    private val _state = MutableStateFlow(ViewerUiState(isExternal = externalToken != null))
    val state: StateFlow<ViewerUiState> = _state.asStateFlow()

    val ttsState: StateFlow<TtsState> = ttsReader.state

    val savedSignatures: StateFlow<List<SignatureEntity>> = repo.observeSignatures()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var ocrJob: Job? = null
    private var searchJob: Job? = null
    private var externalSession: ExternalPdfSession? = null
    private var externalCachedOcrText: String? = null

    init {
        if (externalToken != null) {
            loadExternal(externalToken)
        } else {
            reload()
        }
    }

    fun pdfFile(): File = externalSession?.sourcePdf ?: repo.pdfFile(documentId.orEmpty())

    fun pageFile(page: PageEntity): File =
        externalSession?.pageFile(page.index) ?: repo.file(page.imagePath)

    fun pageFileByPath(relativePath: String): File = repo.file(relativePath)

    fun cachedPageFileOrNull(page: PageEntity): File? {
        val ext = externalSession
        return if (ext != null) ext.cachedPageFileIfReady(page.index) else repo.file(page.imagePath)
    }

    suspend fun awaitPageFile(pageIndex: Int, thumbnailOnly: Boolean = false): File? {
        val ext = externalSession
        if (ext != null) {
            return if (thumbnailOnly) ext.ensurePreviewRendered(pageIndex) else ext.ensurePageRendered(pageIndex)
        }
        return _state.value.pages.getOrNull(pageIndex)?.let { repo.file(it.imagePath) }
    }

    private fun loadExternal(token: String) {
        viewModelScope.launch {
            when (val result = externalPdfs.awaitSession(token)) {
                is ExternalSessionLoad.Ready -> {
                    val session = result.session
                    externalSession = session
                    _state.update {
                        it.copy(
                            loaded = true,
                            isExternal = true,
                            title = session.title,
                            pages = session.pages,
                            sizeBytes = session.sourcePdf.length(),
                            errorMessage = null,
                            version = it.version + 1,
                        )
                    }
                    refreshMetadata(session.sourcePdf)
                }
                is ExternalSessionLoad.Error -> {
                    _state.update {
                        it.copy(
                            loaded = true,
                            isExternal = true,
                            title = result.title,
                            pages = emptyList(),
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun reload() {
        val id = documentId ?: return
        viewModelScope.launch {
            val doc = repo.document(id)
            val pages = repo.pages(id)
            val bookmarks = repo.bookmarks(id)
            _state.update {
                it.copy(
                    loaded = true,
                    title = doc?.title.orEmpty(),
                    pages = pages,
                    sizeBytes = doc?.sizeBytes ?: 0,
                    canUndo = repo.hasUndo(id),
                    canRedo = repo.hasRedo(id),
                    bookmarks = bookmarks,
                    version = it.version + 1,
                )
            }
            val file = repo.pdfFile(id)
            if (file.exists()) refreshMetadata(file)
        }
    }

    private fun refreshMetadata(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            val outline = runCatching { PdfOutlineAndSearch.extractOutline(file) }.getOrDefault(emptyList())
            val annots = runCatching { PdfAnnotationEngine.listAnnotations(file) }.getOrDefault(emptyList())
            val forms = runCatching { PdfAnnotationEngine.listFormFields(file) }.getOrDefault(emptyList())
            val links = runCatching { PdfAnnotationEngine.listLinks(file) }.getOrDefault(emptyList())
            val sigs = runCatching { PdfDirectEditor.inspectSignatures(file) }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    outline = outline,
                    annotations = annots,
                    formFields = forms,
                    links = links,
                    signaturesInfo = sigs,
                )
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun saveExternalToLibrary() {
        val session = externalSession ?: return
        if (_state.value.busy != null || _state.value.savedDocumentId != null) return
        _state.update { it.copy(busy = "Saving to library…", failed = false) }
        viewModelScope.launch {
            try {
                val newId = withContext(Dispatchers.IO) {
                    repo.importPdf(session.sourcePdf, session.title, null)
                }
                _state.update {
                    it.copy(
                        busy = null,
                        savedDocumentId = newId,
                        message = "Saved “${session.title}” to Library.",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        busy = null,
                        failed = true,
                        message = e.message ?: "Could not save this PDF to Library.",
                    )
                }
            }
        }
    }

    private fun edit(label: String, success: String? = null, build: suspend (File, File) -> Unit) {
        val id = documentId ?: return
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = label, failed = false) }
        viewModelScope.launch {
            val result = File(cacheDir, "edit_${System.nanoTime()}.pdf")
            try {
                withContext(Dispatchers.IO) {
                    build(repo.pdfFile(id), result)
                    repo.replacePdf(id, result)
                }
                reload()
                _state.update { it.copy(busy = null, message = success) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, failed = true, message = e.message ?: "That did not work.") }
            } finally {
                result.delete()
            }
        }
    }

    // ---- Module 1: Bookmarks, Search, Reflow, TTS ------------------------------------------

    fun toggleBookmark(pageIndex: Int) {
        val id = documentId ?: return
        viewModelScope.launch {
            val added = repo.toggleBookmark(id, pageIndex, "Page ${pageIndex + 1}")
            val updated = repo.bookmarks(id)
            _state.update {
                it.copy(
                    bookmarks = updated,
                    message = if (added) "Bookmarked page ${pageIndex + 1}." else "Bookmark removed.",
                )
            }
        }
    }

    fun renameBookmark(bookmarkId: String, label: String) {
        val id = documentId ?: return
        if (label.isBlank()) return
        viewModelScope.launch {
            repo.renameBookmark(bookmarkId, label)
            _state.update { it.copy(bookmarks = repo.bookmarks(id)) }
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        val id = documentId ?: return
        viewModelScope.launch {
            repo.deleteBookmark(bookmarkId)
            _state.update { it.copy(bookmarks = repo.bookmarks(id)) }
        }
    }

    fun searchText(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }
        val file = pdfFile()
        searchJob = viewModelScope.launch {
            val matches = withContext(Dispatchers.IO) {
                runCatching { PdfOutlineAndSearch.search(file, trimmed) }.getOrDefault(emptyList())
            }
            _state.update {
                it.copy(
                    searchQuery = trimmed,
                    searchMatches = matches,
                    activeMatchIndex = 0,
                    message = if (matches.isEmpty()) "No matches for “$trimmed”." else null,
                )
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update { it.copy(searchQuery = "", searchMatches = emptyList(), activeMatchIndex = 0) }
    }

    fun nextSearchMatch(): SearchMatch? {
        val matches = _state.value.searchMatches
        if (matches.isEmpty()) return null
        val next = (_state.value.activeMatchIndex + 1) % matches.size
        _state.update { it.copy(activeMatchIndex = next) }
        return matches[next]
    }

    fun prevSearchMatch(): SearchMatch? {
        val matches = _state.value.searchMatches
        if (matches.isEmpty()) return null
        val prev = (_state.value.activeMatchIndex - 1 + matches.size) % matches.size
        _state.update { it.copy(activeMatchIndex = prev) }
        return matches[prev]
    }

    fun loadReflow(pageIndex: Int) {
        val file = pdfFile()
        val fallbackOcr = _state.value.pages.getOrNull(pageIndex)?.ocrText
        viewModelScope.launch {
            val blocks = withContext(Dispatchers.Default) {
                PdfOutlineAndSearch.extractReflowBlocks(file, pageIndex, fallbackOcr)
            }
            _state.update { it.copy(reflowPageIndex = pageIndex, reflowBlocks = blocks) }
        }
    }

    fun startTts(startPage: Int, onPageAdvance: (Int) -> Unit) {
        val file = pdfFile()
        val pageOcrFallback = _state.value.pages.map { it.ocrText.orEmpty() }
        viewModelScope.launch {
            val texts = withContext(Dispatchers.IO) {
                val extracted = runCatching { PdfOutlineAndSearch.extractPageTexts(file) }.getOrDefault(emptyList())
                if (extracted.any { it.isNotBlank() }) extracted else pageOcrFallback
            }
            ttsReader.start(texts, startPage, onPageAdvance)
        }
    }

    fun toggleTtsPlayPause() = ttsReader.togglePlayPause()
    fun nextTtsSentence() = ttsReader.nextSentence()
    fun prevTtsSentence() = ttsReader.previousSentence()
    fun setTtsSpeed(speed: Float) = ttsReader.setSpeed(speed)
    fun stopTts() = ttsReader.stop()

    // ---- Module 2: Annotations, Markup, Drawing, Shapes, Comments, Stamps ------------------

    fun addMarkup(
        pageIndex: Int,
        kind: MarkupKind,
        rects: List<NormRect>,
        colorArgb: Int,
        note: String = "",
    ) = edit("Adding ${kind.label.lowercase()}…", "${kind.label} added.") { src, out ->
        PdfAnnotationEngine.addTextMarkup(src, out, pageIndex, kind, rects, colorArgb, note = note)
    }

    fun addInk(
        pageIndex: Int,
        strokes: List<PdfAnnotationEngine.InkStrokeInput>,
        kind: InkToolKind,
    ) = edit("Saving drawing…", "${kind.label} saved.") { src, out ->
        PdfAnnotationEngine.addInkStrokes(src, out, pageIndex, strokes, kind)
    }

    fun addShape(
        pageIndex: Int,
        kind: ShapeKind,
        start: Pair<Float, Float>,
        end: Pair<Float, Float>,
        strokeColorArgb: Int,
        fillColorArgb: Int? = null,
    ) = edit("Adding ${kind.label.lowercase()}…", "${kind.label} added.") { src, out ->
        PdfAnnotationEngine.addShape(src, out, pageIndex, kind, start, end, strokeColorArgb, fillColorArgb)
    }

    fun addCalloutOrTextBox(
        pageIndex: Int,
        box: NormRect,
        text: String,
        colorArgb: Int,
        isCallout: Boolean,
        anchor: Pair<Float, Float>? = null,
    ) = edit("Saving note box…", "Saved.") { src, out ->
        PdfAnnotationEngine.addCalloutOrTextBox(src, out, pageIndex, box, text, colorArgb, isCallout, anchor)
    }

    fun addComment(
        pageIndex: Int,
        nx: Float,
        ny: Float,
        text: String,
        replyToAnnotIndex: Int? = null,
    ) = edit("Adding comment…", "Comment saved.") { src, out ->
        PdfAnnotationEngine.addStickyComment(src, out, pageIndex, nx, ny, text, replyToAnnotIndex = replyToAnnotIndex)
    }

    fun addStamp(
        pageIndex: Int,
        label: String,
        box: NormRect,
        colorArgb: Int,
    ) = edit("Placing stamp…", "Stamp “$label” placed.") { src, out ->
        PdfAnnotationEngine.addRubberStamp(src, out, pageIndex, label, box, colorArgb)
    }

    fun deleteAnnotation(pageIndex: Int, annotIndex: Int) =
        edit("Removing annotation…", "Annotation deleted.") { src, out ->
            PdfAnnotationEngine.deleteAnnotation(src, out, pageIndex, annotIndex)
        }

    suspend fun exportAnnotationsMarkdown(): String = withContext(Dispatchers.IO) {
        PdfAnnotationEngine.exportAnnotationsMarkdown(pdfFile(), _state.value.title)
    }

    suspend fun exportAnnotationsXfdf(): String = withContext(Dispatchers.IO) {
        PdfAnnotationEngine.exportAnnotationsXfdf(pdfFile())
    }

    // ---- Module 3: Direct Editing (Text, Images, Links, H/F, Watermark & BG) ---------------

    fun addTextBox(pageIndex: Int, options: TextInsertOptions) =
        edit("Adding text…", "Text added.") { src, out ->
            PdfDirectEditor.addTextBox(src, out, pageIndex, options)
        }

    fun insertImage(pageIndex: Int, imageFile: File, box: NormRect) =
        edit("Inserting image…", "Image inserted.") { src, out ->
            PdfDirectEditor.insertImage(src, out, pageIndex, imageFile, box)
        }

    fun addLink(pageIndex: Int, box: NormRect, url: String?, targetPage: Int?) =
        edit("Adding link…", "Link added.") { src, out ->
            PdfAnnotationEngine.addLink(src, out, pageIndex, box, url, targetPage)
        }

    fun applyHeadersFooters(options: HeaderFooterOptions) =
        edit("Applying headers & page numbers…", "Page numbers applied.") { src, out ->
            PdfDirectEditor.applyHeadersFooters(src, out, options)
        }

    fun applyWatermarkAndBg(options: WatermarkBackgroundOptions) =
        edit("Applying style…", "Updated.") { src, out ->
            PdfDirectEditor.applyWatermarkAndBackground(src, out, options)
        }

    // ---- Module 4: Organize, Insert, Crop, Extract -----------------------------------------

    fun rotatePage(index: Int, degrees: Int) = edit("Rotating…") { src, out ->
        val n = pdf.pageCount(src)
        pdf.rearrange(src, out, (0 until n).toList(), mapOf(index to degrees))
    }

    fun deletePage(index: Int) {
        val count = _state.value.pages.size
        if (count <= 1) {
            _state.update { it.copy(message = "A document needs at least one page. Delete the document instead.") }
            return
        }
        edit("Deleting page…") { src, out ->
            val n = pdf.pageCount(src)
            pdf.rearrange(src, out, (0 until n).filter { it != index })
        }
    }

    fun applyOrganize(order: List<Int>, rotation: Map<Int, Int>) = edit("Applying changes…", "Pages updated.") { src, out ->
        pdf.rearrange(src, out, order, rotation)
    }

    fun insertBlankPage(atIndex: Int) = edit("Inserting blank page…", "Blank page inserted.") { src, out ->
        PdfDirectEditor.insertBlankPage(src, out, atIndex)
    }

    fun insertExternalPdf(externalFile: File, atIndex: Int) =
        edit("Inserting pages…", "Pages inserted.") { src, out ->
            PdfDirectEditor.insertExternalPdf(src, externalFile, out, atIndex)
        }

    fun cropMargins(cropNorm: NormRect, pageIndexes: List<Int>?) =
        edit("Cropping margins…", "Margins cropped.") { src, out ->
            PdfDirectEditor.cropMargins(src, out, cropNorm, pageIndexes)
        }

    fun extractPagesToLibrary(indexes: List<Int>, title: String, onCreated: (String) -> Unit = {}) {
        if (indexes.isEmpty() || _state.value.busy != null) return
        _state.update { it.copy(busy = "Extracting pages…", failed = false) }
        viewModelScope.launch {
            val out = File(cacheDir, "extract_${System.nanoTime()}.pdf")
            try {
                val newId = withContext(Dispatchers.IO) {
                    pdf.rearrange(pdfFile(), out, indexes)
                    repo.importPdf(out, title, null)
                }
                _state.update { it.copy(busy = null, message = "Extracted ${indexes.size} page(s) to “$title”.") }
                onCreated(newId)
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, failed = true, message = e.message ?: "Could not extract pages.") }
            } finally {
                out.delete()
            }
        }
    }

    fun compress(level: CompressLevel) {
        val id = documentId ?: return
        val before = pdfFile().length()
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = "Compressing…", failed = false) }
        viewModelScope.launch {
            val result = File(cacheDir, "compress_${System.nanoTime()}.pdf")
            try {
                val smaller = withContext(Dispatchers.IO) { pdf.compress(repo.pdfFile(id), result, level) }
                if (smaller) {
                    val after = result.length()
                    withContext(Dispatchers.IO) { repo.replacePdf(id, result) }
                    reload()
                    _state.update {
                        it.copy(
                            busy = null,
                            message = "Compressed: ${Formatters.fileSize(before)} to ${Formatters.fileSize(after)} (PDF file).",
                        )
                    }
                } else {
                    _state.update { it.copy(busy = null, message = "No saving possible: the images are already small.") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, message = e.message ?: "Could not compress.") }
            } finally {
                result.delete()
            }
        }
    }

    fun watermark(options: PdfEngine.WatermarkOptions) = edit("Adding watermark…", "Watermark added.") { src, out ->
        pdf.watermark(src, out, options)
    }

    // ---- Module 5: Forms, Signature Wallet & PKCS#12 ---------------------------------------

    fun saveFormValues(updates: Map<String, String>, checkboxes: Map<String, Boolean>, flatten: Boolean) =
        edit("Saving form…", if (flatten) "Form flattened." else "Form saved.") { src, out ->
            PdfAnnotationEngine.fillFormFields(src, out, updates, checkboxes, flatten)
        }

    fun addFormField(pageIndex: Int, kind: FormFieldKind, box: NormRect, fieldName: String) =
        edit("Adding form field…", "${kind.label} field added.") { src, out ->
            PdfAnnotationEngine.addFormField(src, out, pageIndex, kind, box, fieldName)
        }

    fun stamp(pageIndex: Int, image: Bitmap, nx: Float, ny: Float, nw: Float) =
        edit("Placing signature…", "Signature placed.") { src, out ->
            pdf.stampImage(src, out, pageIndex, image, nx, ny, nw)
        }

    fun saveSignatureToWallet(label: String, isInitials: Boolean, bitmap: Bitmap) {
        viewModelScope.launch {
            repo.saveSignature(label, isInitials, bitmap)
        }
    }

    fun deleteWalletSignature(sig: SignatureEntity) {
        viewModelScope.launch {
            repo.deleteSignature(sig)
        }
    }

    fun signatureWalletFile(sig: SignatureEntity): File = repo.file(sig.imagePath)

    fun signWithCertificate(
        p12File: File,
        password: String,
        reason: String,
        location: String,
        visiblePageIndex: Int?,
    ) = edit("Signing with certificate…", "Cryptographic signature applied.") { src, out ->
        PdfDirectEditor.signWithPkcs12(
            src = src,
            out = out,
            p12File = p12File,
            p12Password = password,
            reason = reason,
            location = location,
            visiblePageIndex = visiblePageIndex,
            visibleRectNorm = if (visiblePageIndex != null) NormRect(0.58f, 0.85f, 0.94f, 0.94f) else null,
        )
    }

    // ---- Module 8: Redaction & Enhanced Print ----------------------------------------------

    fun markRedaction(pageIndex: Int, box: NormRect, overlayText: String = "REDACTED") =
        edit("Marking redaction…", "Redaction area marked. Tap Apply Redactions to scrub permanently.") { src, out ->
            PdfAnnotationEngine.addRedactionMark(src, out, pageIndex, box, overlayText)
        }

    fun applyAllRedactions() = edit("Permanently scrubbing redacted data…", "Redactions permanently applied.") { src, out ->
        val count = PdfDirectEditor.applyRedactions(src, out)
        require(count > 0) { "No redaction marks found. Mark an area first." }
    }

    fun preparePrint(context: Context, options: PrintPrepOptions) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    PdfPrintAdapter.printWithOptions(
                        context = context,
                        pdfEngine = pdf,
                        sourceFile = pdfFile(),
                        jobName = _state.value.title.ifBlank { "PocketPDF" },
                        options = options,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(message = e.message ?: "Could not prepare print job.") }
            }
        }
    }

    // ---- Multi-step Undo / Redo & Rename ---------------------------------------------------

    fun undo() {
        val id = documentId ?: return
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = "Undoing…", failed = false) }
        viewModelScope.launch {
            try {
                val ok = repo.undoLastEdit(id)
                reload()
                _state.update { it.copy(busy = null, message = if (ok) "Last change undone." else "Nothing to undo.") }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, message = e.message ?: "Could not undo.") }
            }
        }
    }

    fun redo() {
        val id = documentId ?: return
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = "Redoing…", failed = false) }
        viewModelScope.launch {
            try {
                val ok = repo.redoLastEdit(id)
                reload()
                _state.update { it.copy(busy = null, message = if (ok) "Change redone." else "Nothing to redo.") }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, message = e.message ?: "Could not redo.") }
            }
        }
    }

    fun rename(title: String) {
        val id = documentId ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.renameDocument(id, title)
            reload()
        }
    }

    // ---- OCR ------------------------------------------------------------------------------

    fun cachedText(): String? {
        if (externalToken != null) return externalCachedOcrText
        val pages = _state.value.pages
        if (pages.isEmpty() || pages.any { !it.ocrDone }) return null
        return joinPages(pages.map { it.ocrText.orEmpty() })
    }

    fun showCachedText() {
        val text = cachedText() ?: return
        _state.update { it.copy(ocr = OcrState(text = text)) }
    }

    fun runOcr(language: OcrLanguage) {
        if (_state.value.ocr.running) return
        val pages = _state.value.pages
        ocrJob = viewModelScope.launch {
            _state.update { it.copy(ocr = OcrState(running = true, total = pages.size)) }
            try {
                val texts = ArrayList<String>()
                for ((i, page) in pages.withIndex()) {
                    val file = awaitPageFile(i)
                        ?: throw IllegalStateException("Could not render page ${i + 1} for text recognition.")
                    val text = ocrEngine.recognizeFile(file, language)
                    if (externalToken == null) {
                        repo.setPageOcr(page.id, text)
                    }
                    texts.add(text)
                    _state.update { it.copy(ocr = it.ocr.copy(done = i + 1)) }
                }
                val joined = joinPages(texts)
                if (externalToken != null) {
                    externalCachedOcrText = joined
                }
                _state.update { it.copy(ocr = OcrState(text = joined)) }
                container.settings.ocrLanguage = language
                if (externalToken == null) reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(ocr = OcrState(error = e.message ?: "Text recognition failed.")) }
            }
        }
    }

    fun cancelOcr() {
        ocrJob?.cancel()
        _state.update { it.copy(ocr = OcrState()) }
    }

    fun closeOcr() = _state.update { it.copy(ocr = OcrState()) }

    private fun joinPages(texts: List<String>): String =
        if (texts.size == 1) texts[0] else texts.mapIndexed { i, t -> "— Page ${i + 1} —\n$t" }.joinToString("\n\n")

    override fun onCleared() {
        ttsReader.stop()
        cacheDir.listFiles()?.forEach { it.delete() }
        externalToken?.let { externalPdfs.release(it) }
        super.onCleared()
    }
}

fun viewerFactory(documentId: String? = null, externalToken: String? = null) = viewModelFactory {
    initializer { ViewerViewModel(documentId, externalToken, pocketApp()) }
}
