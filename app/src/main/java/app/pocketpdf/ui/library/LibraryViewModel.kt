package app.pocketpdf.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pocketpdf.data.db.DocumentEntity
import app.pocketpdf.data.db.FolderWithCount
import app.pocketpdf.data.repo.DocumentRepository
import app.pocketpdf.data.repo.LibraryFilter
import app.pocketpdf.data.repo.OcrMatchPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySort(val label: String) {
    Updated("Newest"),
    Title("A–Z"),
    Size("Size"),
}

data class LibraryUiState(
    val filter: LibraryFilter = LibraryFilter.All,
    val sort: LibrarySort = LibrarySort.Updated,
    val folderId: String? = null,
    val query: String = "",
    val folders: List<FolderWithCount> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val ocrDocumentIds: Set<String> = emptySet(),
    val ocrMatches: Map<String, OcrMatchPreview> = emptyMap(),
    val trashCount: Int = 0,
    val loaded: Boolean = false,
) {
    val selectedFolder: FolderWithCount?
        get() = folders.firstOrNull { it.folder.id == folderId }

    val totalBytes: Long
        get() = documents.sumOf { it.sizeBytes }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val repo: DocumentRepository) : ViewModel() {

    private val filter = MutableStateFlow(LibraryFilter.All)
    private val sort = MutableStateFlow(LibrarySort.Updated)
    private val folderId = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")

    private val documents = combine(filter, folderId, query) { f, id, q -> Triple(f, id, q.trim()) }
        .flatMapLatest { (f, id, q) -> repo.observeDocuments(f, id, q) }

    private val ocrIds = repo.observeOcrDocumentIds().map { it.toSet() }

    private val ocrMatches = query.flatMapLatest { repo.observeOcrSnippets(it) }

    val state: StateFlow<LibraryUiState> = combine(
        combine(filter, sort, folderId, query) { f, s, id, q ->
            listOf(f, s, id, q)
        },
        repo.observeFolders(),
        documents,
        combine(ocrIds, ocrMatches, repo.observeTrashCount()) { ids, matches, trash ->
            Triple(ids, matches, trash)
        },
    ) { meta, folders, docs, extra ->
        val f = meta[0] as LibraryFilter
        val s = meta[1] as LibrarySort
        val id = meta[2] as String?
        val q = meta[3] as String
        val (ocrSet, matchMap, trashCount) = extra
        val sorted = when (s) {
            LibrarySort.Updated -> docs
            LibrarySort.Title -> docs.sortedBy { it.title.lowercase() }
            LibrarySort.Size -> docs.sortedByDescending { it.sizeBytes }
        }
        LibraryUiState(
            filter = f,
            sort = s,
            folderId = id,
            query = q,
            folders = folders,
            documents = sorted,
            ocrDocumentIds = ocrSet,
            ocrMatches = matchMap,
            trashCount = trashCount,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setFilter(value: LibraryFilter) {
        filter.value = value
    }

    fun setSort(value: LibrarySort) {
        sort.value = value
    }

    fun selectFolder(id: String?) {
        folderId.value = id
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { folderId.value = repo.createFolder(name) }
    }

    fun renameFolder(id: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.renameFolder(id, name) }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch {
            repo.deleteFolder(id)
            if (folderId.value == id) folderId.value = null
        }
    }

    fun toggleFavourite(doc: DocumentEntity) {
        viewModelScope.launch { repo.setFavourite(doc.id, !doc.isFavourite) }
    }

    fun rename(doc: DocumentEntity, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repo.renameDocument(doc.id, title) }
    }

    fun moveToFolder(doc: DocumentEntity, target: String?) {
        viewModelScope.launch { repo.moveToFolder(doc.id, target) }
    }

    fun moveAllToFolder(ids: Set<String>, target: String?) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repo.moveToFolder(it, target) }
        }
    }

    fun moveToTrash(doc: DocumentEntity) {
        viewModelScope.launch { repo.moveToTrash(doc.id) }
    }

    fun moveAllToTrash(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repo.moveToTrash(it) }
        }
    }

    fun restore(doc: DocumentEntity) {
        viewModelScope.launch { repo.restore(doc.id) }
    }

    fun deleteForever(doc: DocumentEntity) {
        viewModelScope.launch { repo.deleteForever(doc.id) }
    }

    fun emptyTrash() {
        viewModelScope.launch { repo.emptyTrash() }
    }

    fun addSample() {
        viewModelScope.launch { repo.createSampleDocument(folderId.value) }
    }
}
