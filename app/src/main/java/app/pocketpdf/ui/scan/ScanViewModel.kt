package app.pocketpdf.ui.scan

import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.Formatters
import app.pocketpdf.data.db.FolderWithCount
import app.pocketpdf.engine.scan.Quad
import app.pocketpdf.engine.scan.ScanEngine
import app.pocketpdf.engine.scan.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class ScanStep { Camera, Crop, Review }

/** One captured page: the full photo, the flattened crop, and the edits chosen for it. */
data class ScanPage(
    val id: String,
    val srcPath: String,
    val cropPath: String,
    val quad: Quad,
    val rotation: Int = 0,
    val filter: ScanFilter = ScanFilter.Original,
    val version: Int = 0,
)

/** A photo waiting for its corners to be confirmed. replaceIndex -1 means a new page. */
data class CropDraft(val id: String, val srcPath: String, val quad: Quad, val replaceIndex: Int)

data class ScanUiState(
    val step: ScanStep = ScanStep.Camera,
    val pages: List<ScanPage> = emptyList(),
    val draft: CropDraft? = null,
    val selected: Int = 0,
    val applyToAll: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    val liveQuad: Quad? = null,
    val captureTrigger: Int = 0,
    val torch: Boolean = false,
    val grid: Boolean = false,
    val autoCapture: Boolean = false,
    val queuedImports: Int = 0,
    val savedDocumentId: String? = null,
)

/** Holds the whole multi-page scanning session: capture, crop, review, save. */
class ScanViewModel(private val app: PocketPdfApp) : ViewModel() {

    private val container = app.container
    private val settings = container.settings
    private val repo = container.repository

    private val sessionDir = File(app.cacheDir, "scan_session").apply {
        deleteRecursively()
        mkdirs()
    }

    private val _state = MutableStateFlow(
        ScanUiState(grid = settings.showGrid, autoCapture = settings.autoCapture),
    )
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    val folders: Flow<List<FolderWithCount>> = repo.observeFolders()

    private val importQueue = ArrayDeque<Uri>()
    private var lastQuad: Quad? = null
    private var stableSince = 0L

    // ---- Camera ---------------------------------------------------------------------------

    fun setTorch(on: Boolean) = _state.update { it.copy(torch = on) }

    fun setGrid(on: Boolean) {
        settings.showGrid = on
        _state.update { it.copy(grid = on) }
    }

    fun setAutoCapture(on: Boolean) {
        settings.autoCapture = on
        stableSince = SystemClock.elapsedRealtime()
        _state.update { it.copy(autoCapture = on) }
    }

    fun requestCapture() {
        _state.update {
            if (it.busy) it else it.copy(captureTrigger = it.captureTrigger + 1, busy = true)
        }
    }

    fun onCaptureFailed(message: String) {
        _state.update { it.copy(busy = false, message = message) }
    }

    /** Called about six times a second with whatever page the camera currently sees. */
    fun onLiveQuad(quad: Quad?) {
        val s = _state.value
        if (s.step != ScanStep.Camera || s.busy) return
        val now = SystemClock.elapsedRealtime()
        var fire = false
        val last = lastQuad
        if (quad != null && last != null && quad.maxDelta(last) < 0.025f) {
            if (s.autoCapture && now - stableSince > 1200) {
                fire = true
                stableSince = now + 2500 // cool-down so one page is not captured twice
            }
        } else {
            stableSince = now
        }
        lastQuad = quad
        _state.update {
            if (fire) {
                it.copy(liveQuad = quad, captureTrigger = it.captureTrigger + 1, busy = true)
            } else {
                it.copy(liveQuad = quad)
            }
        }
    }

    // ---- Capture and import ---------------------------------------------------------------

    /** A photo from the camera or the gallery: keep it, guess the corners, go to the crop step. */
    fun onBitmapReady(bitmap: Bitmap) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val draft = withContext(Dispatchers.Default) {
                val id = UUID.randomUUID().toString()
                val src = File(sessionDir, "$id.src.jpg")
                BitmapUtils.saveJpeg(bitmap, src, 92)
                val quad = ScanEngine.detectQuad(bitmap)
                bitmap.recycle()
                CropDraft(id, src.absolutePath, quad, -1)
            }
            lastQuad = null
            _state.update { it.copy(step = ScanStep.Crop, draft = draft, busy = false, liveQuad = null) }
        }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        importQueue.addAll(uris)
        _state.update { it.copy(queuedImports = importQueue.size) }
        if (_state.value.draft == null) processNextImport()
    }

    private fun processNextImport() {
        val uri = importQueue.removeFirstOrNull()
        _state.update { it.copy(queuedImports = importQueue.size) }
        if (uri == null) {
            _state.update { it.copy(step = if (it.pages.isEmpty()) ScanStep.Camera else it.step) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val bitmap = withContext(Dispatchers.IO) { BitmapUtils.decodeUri(app, uri, 3200) }
            if (bitmap == null) {
                _state.update { it.copy(busy = false, message = "Could not read one of the images.") }
                processNextImport()
            } else {
                onBitmapReady(bitmap)
            }
        }
    }

    // ---- Crop -----------------------------------------------------------------------------

    fun confirmCrop(quad: Quad) {
        val draft = _state.value.draft ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val existing = _state.value.pages.getOrNull(draft.replaceIndex)
            val version = (existing?.version ?: 0) + 1
            val page = withContext(Dispatchers.Default) {
                val src = BitmapUtils.decodeFile(File(draft.srcPath), 3200) ?: return@withContext null
                val warped = ScanEngine.warp(src, quad)
                src.recycle()
                val crop = File(sessionDir, "${draft.id}.crop$version.jpg")
                BitmapUtils.saveJpeg(warped, crop, 92)
                warped.recycle()
                ScanPage(
                    id = draft.id,
                    srcPath = draft.srcPath,
                    cropPath = crop.absolutePath,
                    quad = quad,
                    rotation = existing?.rotation ?: 0,
                    filter = existing?.filter ?: settings.defaultFilter,
                    version = version,
                )
            }
            if (page == null) {
                _state.update { it.copy(busy = false, message = "Could not read the photo.") }
                return@launch
            }
            _state.update { s ->
                val pages = s.pages.toMutableList()
                val index = if (draft.replaceIndex in pages.indices) {
                    pages[draft.replaceIndex] = page
                    draft.replaceIndex
                } else {
                    pages.add(page)
                    pages.lastIndex
                }
                s.copy(
                    pages = pages,
                    selected = index,
                    draft = null,
                    busy = false,
                    step = if (draft.replaceIndex >= 0) ScanStep.Review else ScanStep.Camera,
                )
            }
            if (importQueue.isNotEmpty()) processNextImport()
        }
    }

    /** Drops the photo being cropped (Retake) and any gallery images still waiting. */
    fun discardDraft() {
        val s = _state.value
        val draft = s.draft ?: return
        if (draft.replaceIndex < 0) File(draft.srcPath).delete()
        importQueue.clear()
        _state.update {
            it.copy(
                draft = null,
                queuedImports = 0,
                step = if (draft.replaceIndex >= 0) ScanStep.Review else ScanStep.Camera,
            )
        }
    }

    // ---- Review ---------------------------------------------------------------------------

    fun goToReview() {
        if (_state.value.pages.isNotEmpty()) _state.update { it.copy(step = ScanStep.Review) }
    }

    fun addAnotherPage() = _state.update { it.copy(step = ScanStep.Camera) }

    fun select(index: Int) = _state.update {
        if (index in it.pages.indices && index != it.selected) it.copy(selected = index) else it
    }

    fun setApplyToAll(on: Boolean) = _state.update { it.copy(applyToAll = on) }

    fun setFilter(filter: ScanFilter) {
        settings.defaultFilter = filter
        _state.update { s ->
            s.copy(
                pages = s.pages.mapIndexed { i, p ->
                    if (s.applyToAll || i == s.selected) p.copy(filter = filter) else p
                },
            )
        }
    }

    fun rotateSelected() = _state.update { s ->
        s.copy(
            pages = s.pages.mapIndexed { i, p ->
                if (i == s.selected) p.copy(rotation = (p.rotation + 90) % 360) else p
            },
        )
    }

    fun deleteSelected() = _state.update { s ->
        if (s.pages.isEmpty()) {
            s
        } else {
            val pages = s.pages.toMutableList()
            val removed = pages.removeAt(s.selected.coerceIn(0, pages.lastIndex))
            File(removed.srcPath).delete()
            File(removed.cropPath).delete()
            s.copy(
                pages = pages,
                selected = s.selected.coerceAtMost((pages.size - 1).coerceAtLeast(0)),
                step = if (pages.isEmpty()) ScanStep.Camera else s.step,
            )
        }
    }

    fun recropSelected() {
        val s = _state.value
        val page = s.pages.getOrNull(s.selected) ?: return
        _state.update {
            it.copy(step = ScanStep.Crop, draft = CropDraft(page.id, page.srcPath, page.quad, s.selected))
        }
    }

    // ---- Save -----------------------------------------------------------------------------

    fun defaultTitle(): String = Formatters.defaultTitle(System.currentTimeMillis())

    fun save(title: String, folderId: String?) {
        val pages = _state.value.pages
        if (pages.isEmpty() || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                val finals = withContext(Dispatchers.Default) {
                    pages.mapIndexed { i, p ->
                        val crop = BitmapUtils.decodeFile(File(p.cropPath), 3200)
                            ?: error("Could not read page ${i + 1}.")
                        val result = ScanEngine.finish(crop, p.rotation, p.filter)
                        if (result !== crop) crop.recycle()
                        val file = File(sessionDir, "final_${i + 1}.jpg")
                        BitmapUtils.saveJpeg(result, file, 90)
                        result.recycle()
                        file
                    }
                }
                val id = repo.createDocument(title.trim().ifEmpty { defaultTitle() }, folderId, finals)
                _state.update { it.copy(busy = false, savedDocumentId = id) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, message = e.message ?: "Could not save the document.") }
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    override fun onCleared() {
        sessionDir.deleteRecursively()
        super.onCleared()
    }
}
