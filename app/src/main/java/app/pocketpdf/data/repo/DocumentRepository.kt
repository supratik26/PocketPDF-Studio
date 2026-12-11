package app.pocketpdf.data.repo

import android.content.Context
import android.graphics.Bitmap
import androidx.room.withTransaction
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.SamplePages
import app.pocketpdf.core.Thumbnails
import app.pocketpdf.data.db.AppDatabase
import app.pocketpdf.data.db.BookmarkEntity
import app.pocketpdf.data.db.DocumentEntity
import app.pocketpdf.data.db.FolderEntity
import app.pocketpdf.data.db.FolderWithCount
import app.pocketpdf.data.db.PageEntity
import app.pocketpdf.data.db.SignatureEntity
import app.pocketpdf.engine.pdf.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class LibraryFilter { All, Recent, Favourite, Trash }

data class OcrMatchPreview(
    val pageNumber: Int,
    val snippet: String,
)

/**
 * The single source of truth for the file tree. A document is a folder under
 * filesDir/documents/<id> plus a Room row; nothing is written to the database that is not
 * already a file, so a damaged database costs titles and thumbnails, never pages.
 */
class DocumentRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val pdf: PdfEngine,
) {
    private val folderDao = db.folderDao()
    private val documentDao = db.documentDao()
    private val pageDao = db.pageDao()
    private val bookmarkDao = db.bookmarkDao()
    private val signatureDao = db.signatureDao()

    private val documentsRoot: File get() = File(context.filesDir, "documents")
    private val thumbsRoot: File get() = File(context.filesDir, "thumbs")
    private val signaturesRoot: File get() = File(context.filesDir, "signatures")

    /** Resolves a path stored in the database (always relative to filesDir). */
    fun file(relativePath: String): File = File(context.filesDir, relativePath)

    fun thumbnailFile(documentId: String): File = File(thumbsRoot, "$documentId.jpg")

    /** The assembled PDF: the source of truth for a document's pages. */
    fun pdfFile(documentId: String): File = File(File(documentsRoot, documentId), "output.pdf")

    private fun historyDir(documentId: String): File = File(File(documentsRoot, documentId), "history")

    private fun stackFiles(documentId: String, prefix: String): List<File> {
        val dir = historyDir(documentId)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".pdf") }
            ?.sortedBy { it.name }
            ?: emptyList()
    }

    /** True when at least one edit can be undone. */
    fun hasUndo(documentId: String): Boolean = stackFiles(documentId, "undo_").isNotEmpty()

    /** True when at least one undone edit can be redone. */
    fun hasRedo(documentId: String): Boolean = stackFiles(documentId, "redo_").isNotEmpty()

    // ---- Observing ----------------------------------------------------------------------

    fun observeFolders(): Flow<List<FolderWithCount>> = folderDao.observeWithCounts()

    fun observeDocuments(
        filter: LibraryFilter,
        folderId: String?,
        query: String,
    ): Flow<List<DocumentEntity>> = documentDao.observe(
        trashed = filter == LibraryFilter.Trash,
        favouritesOnly = filter == LibraryFilter.Favourite,
        folderId = if (filter == LibraryFilter.Trash) null else folderId,
        query = query,
        since = if (filter == LibraryFilter.Recent) System.currentTimeMillis() - RECENT_WINDOW_MS else 0L,
    )

    suspend fun document(id: String): DocumentEntity? = documentDao.get(id)

    suspend fun pages(documentId: String): List<PageEntity> = pageDao.forDocument(documentId)

    fun observeOcrDocumentIds(): Flow<List<String>> = pageDao.observeOcrDocumentIds()

    fun observeTrashCount(): Flow<Int> = documentDao.observeTrashCount()

    fun observeOcrSnippets(query: String): Flow<Map<String, OcrMatchPreview>> {
        val clean = query.trim()
        if (clean.isEmpty()) return flowOf(emptyMap())
        return pageDao.observeMatchingSnippets(clean).map { hits ->
            val result = LinkedHashMap<String, OcrMatchPreview>()
            for (hit in hits) {
                if (hit.documentId in result) continue
                val text = hit.ocrText.replace(Regex("\\s+"), " ").trim()
                val idx = text.indexOf(clean, ignoreCase = true)
                val excerpt = if (idx >= 0) {
                    val start = (idx - 22).coerceAtLeast(0)
                    val end = (idx + clean.length + 42).coerceAtMost(text.length)
                    val prefix = if (start > 0) "…" else ""
                    val suffix = if (end < text.length) "…" else ""
                    "$prefix${text.substring(start, end)}$suffix"
                } else {
                    text.take(64)
                }
                result[hit.documentId] = OcrMatchPreview(
                    pageNumber = hit.pageIndex + 1,
                    snippet = excerpt,
                )
            }
            result
        }
    }

    // ---- Bookmarks ----------------------------------------------------------------------

    fun observeBookmarks(documentId: String): Flow<List<BookmarkEntity>> =
        bookmarkDao.observeForDocument(documentId)

    suspend fun bookmarks(documentId: String): List<BookmarkEntity> =
        bookmarkDao.forDocument(documentId)

    suspend fun addBookmark(documentId: String, pageIndex: Int, label: String): String {
        val id = newId()
        val clean = label.trim().ifEmpty { "Page ${pageIndex + 1}" }
        bookmarkDao.insert(
            BookmarkEntity(
                id = id,
                documentId = documentId,
                pageIndex = pageIndex,
                label = clean,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return id
    }

    suspend fun toggleBookmark(documentId: String, pageIndex: Int, defaultLabel: String = "Page ${pageIndex + 1}"): Boolean {
        val existing = bookmarkDao.forDocument(documentId).firstOrNull { it.pageIndex == pageIndex }
        return if (existing != null) {
            bookmarkDao.delete(existing.id)
            false
        } else {
            addBookmark(documentId, pageIndex, defaultLabel)
            true
        }
    }

    suspend fun renameBookmark(id: String, label: String) = bookmarkDao.rename(id, label.trim())

    suspend fun deleteBookmark(id: String) = bookmarkDao.delete(id)

    // ---- Multi-Signature Wallet ---------------------------------------------------------

    fun observeSignatures(): Flow<List<SignatureEntity>> = signatureDao.observeAll()

    suspend fun signatures(): List<SignatureEntity> = signatureDao.all()

    suspend fun saveSignature(label: String, isInitials: Boolean, bitmap: Bitmap): SignatureEntity =
        withContext(Dispatchers.IO) {
            signaturesRoot.mkdirs()
            val id = newId()
            val target = File(signaturesRoot, "$id.png")
            target.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val entity = SignatureEntity(
                id = id,
                label = label.trim().ifEmpty { if (isInitials) "Initials" else "Signature" },
                isInitials = isInitials,
                imagePath = "signatures/$id.png",
                createdAt = System.currentTimeMillis(),
            )
            signatureDao.insert(entity)
            entity
        }

    suspend fun deleteSignature(entity: SignatureEntity) = withContext(Dispatchers.IO) {
        file(entity.imagePath).delete()
        signatureDao.delete(entity.id)
    }

    // ---- Folders ------------------------------------------------------------------------

    suspend fun createFolder(name: String): String {
        val id = newId()
        folderDao.insert(FolderEntity(id = id, name = name.trim(), createdAt = System.currentTimeMillis()))
        return id
    }

    suspend fun renameFolder(id: String, name: String) = folderDao.rename(id, name.trim())

    /** Documents inside fall back to "no folder": the foreign key sets their folderId to NULL. */
    suspend fun deleteFolder(id: String) = folderDao.delete(id)

    // ---- Documents ----------------------------------------------------------------------

    /** Copies [pageSources] into a new document folder as page_0001.jpg, page_0002.jpg, … */
    suspend fun createDocument(
        title: String,
        folderId: String?,
        pageSources: List<File>,
    ): String = withContext(Dispatchers.IO) {
        require(pageSources.isNotEmpty()) { "A document needs at least one page" }
        val id = newId()
        val dir = File(documentsRoot, id).apply { mkdirs() }

        val rows = pageSources.mapIndexed { i, source ->
            val target = File(dir, Formatters.pageFileName(i + 1))
            source.copyTo(target, overwrite = true)
            PageEntity(
                id = newId(),
                documentId = id,
                index = i,
                imagePath = "documents/$id/${target.name}",
            )
        }
        try {
            pdf.imagesToPdf(rows.map { file(it.imagePath) }, File(dir, "output.pdf"))
        } catch (e: Exception) {
            dir.deleteRecursively()
            throw e
        }
        Thumbnails.create(file(rows.first().imagePath), thumbnailFile(id))

        val now = System.currentTimeMillis()
        db.withTransaction {
            documentDao.insert(
                DocumentEntity(
                    id = id,
                    title = title,
                    folderId = folderId,
                    pageCount = rows.size,
                    sizeBytes = directorySize(dir),
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            pageDao.insertAll(rows)
        }
        id
    }

    /**
     * Adds an existing PDF (merge result, split part, import, restore) as a new document.
     */
    suspend fun importPdf(
        source: File,
        title: String,
        folderId: String?,
        id: String = newId(),
        favourite: Boolean = false,
        createdAt: Long = System.currentTimeMillis(),
    ): String = withContext(Dispatchers.IO) {
        val dir = File(documentsRoot, id).apply { mkdirs() }
        try {
            source.copyTo(File(dir, "output.pdf"), overwrite = true)
            val rendered = pdf.renderPages(pdfFile(id), dir)
            require(rendered.isNotEmpty()) { "This PDF has no pages." }
            Thumbnails.create(rendered.first(), thumbnailFile(id))
            val rows = rendered.mapIndexed { i, f ->
                PageEntity(id = newId(), documentId = id, index = i, imagePath = "documents/$id/${f.name}")
            }
            db.withTransaction {
                documentDao.insert(
                    DocumentEntity(
                        id = id,
                        title = title,
                        folderId = folderId,
                        pageCount = rows.size,
                        sizeBytes = directorySize(dir),
                        createdAt = createdAt,
                        updatedAt = System.currentTimeMillis(),
                        isFavourite = favourite,
                    ),
                )
                pageDao.insertAll(rows)
            }
        } catch (e: Exception) {
            dir.deleteRecursively()
            thumbnailFile(id).delete()
            throw e
        }
        id
    }

    /**
     * Swaps in an edited PDF for a document, pushing the previous version onto the multi-step
     * undo stack (clearing redo), then re-renders page images.
     */
    suspend fun replacePdf(id: String, newPdf: File) = withContext(Dispatchers.IO) {
        val current = pdfFile(id)
        val hDir = historyDir(id).apply { mkdirs() }
        var pushedUndo: File? = null
        if (current.exists()) {
            val undoFile = File(hDir, "undo_${System.currentTimeMillis()}_${System.nanoTime() % 10000}.pdf")
            current.copyTo(undoFile, overwrite = true)
            pushedUndo = undoFile
            val existingUndos = stackFiles(id, "undo_")
            if (existingUndos.size > MAX_HISTORY_STEPS) {
                existingUndos.take(existingUndos.size - MAX_HISTORY_STEPS).forEach { it.delete() }
            }
        }
        stackFiles(id, "redo_").forEach { it.delete() }
        newPdf.copyTo(current, overwrite = true)
        try {
            rebuildPages(id)
        } catch (e: Exception) {
            if (pushedUndo != null && pushedUndo.exists()) {
                pushedUndo.copyTo(current, overwrite = true)
                pushedUndo.delete()
                runCatching { rebuildPages(id) }
            }
            throw e
        }
    }

    /** Restores the previous revision from the undo stack and pushes current onto redo. */
    suspend fun undoLastEdit(id: String): Boolean = withContext(Dispatchers.IO) {
        val undos = stackFiles(id, "undo_")
        val latest = undos.lastOrNull() ?: return@withContext false
        val current = pdfFile(id)
        val hDir = historyDir(id).apply { mkdirs() }
        if (current.exists()) {
            val redoFile = File(hDir, "redo_${System.currentTimeMillis()}_${System.nanoTime() % 10000}.pdf")
            current.copyTo(redoFile, overwrite = true)
            val redos = stackFiles(id, "redo_")
            if (redos.size > MAX_HISTORY_STEPS) {
                redos.take(redos.size - MAX_HISTORY_STEPS).forEach { it.delete() }
            }
        }
        latest.copyTo(current, overwrite = true)
        latest.delete()
        rebuildPages(id)
        true
    }

    /** Re-applies the most recently undone revision from the redo stack. */
    suspend fun redoLastEdit(id: String): Boolean = withContext(Dispatchers.IO) {
        val redos = stackFiles(id, "redo_")
        val latest = redos.lastOrNull() ?: return@withContext false
        val current = pdfFile(id)
        val hDir = historyDir(id).apply { mkdirs() }
        if (current.exists()) {
            val undoFile = File(hDir, "undo_${System.currentTimeMillis()}_${System.nanoTime() % 10000}.pdf")
            current.copyTo(undoFile, overwrite = true)
        }
        latest.copyTo(current, overwrite = true)
        latest.delete()
        rebuildPages(id)
        true
    }

    private suspend fun rebuildPages(id: String) {
        val dir = File(documentsRoot, id)
        dir.listFiles { f -> f.name.startsWith("page_") }?.forEach { it.delete() }
        val rendered = pdf.renderPages(pdfFile(id), dir)
        require(rendered.isNotEmpty()) { "This PDF has no pages." }
        Thumbnails.create(rendered.first(), thumbnailFile(id))
        val rows = rendered.mapIndexed { i, f ->
            PageEntity(id = newId(), documentId = id, index = i, imagePath = "documents/$id/${f.name}")
        }
        db.withTransaction {
            pageDao.deleteForDocument(id)
            pageDao.insertAll(rows)
            documentDao.updateStats(id, rows.size, directorySize(dir), System.currentTimeMillis())
        }
    }

    suspend fun setPageOcr(pageId: String, text: String?) = pageDao.updateOcr(pageId, text, text != null)

    suspend fun activeDocuments(): List<DocumentEntity> = documentDao.allActive()

    suspend fun allFolders(): List<FolderEntity> = db.folderDao().all()

    suspend fun restoreFolder(id: String, name: String, createdAt: Long) =
        db.folderDao().insertIfAbsent(FolderEntity(id = id, name = name, createdAt = createdAt))

    /** A two-page test document, so the library can be tried before the scanner exists. */
    suspend fun createSampleDocument(folderId: String?): String = withContext(Dispatchers.IO) {
        val scratch = File(context.cacheDir, "sample-${System.nanoTime()}").apply { mkdirs() }
        try {
            val sources = (1..SAMPLE_PAGES).map { SamplePages.render(it, SAMPLE_PAGES, scratch) }
            val title = Formatters.defaultTitle(System.currentTimeMillis(), prefix = "Sample")
            createDocument(title, folderId, sources)
        } finally {
            scratch.deleteRecursively()
        }
    }

    suspend fun renameDocument(id: String, title: String) =
        documentDao.rename(id, title.trim(), System.currentTimeMillis())

    suspend fun setFavourite(id: String, favourite: Boolean) = documentDao.setFavourite(id, favourite)

    suspend fun moveToFolder(id: String, folderId: String?) = documentDao.setFolder(id, folderId)

    // ---- Trash --------------------------------------------------------------------------

    suspend fun moveToTrash(id: String) = documentDao.setDeletedAt(id, System.currentTimeMillis())

    suspend fun restore(id: String) = documentDao.setDeletedAt(id, null)

    suspend fun deleteForever(id: String) = withContext(Dispatchers.IO) {
        File(documentsRoot, id).deleteRecursively()
        thumbnailFile(id).delete()
        documentDao.delete(id)
    }

    suspend fun emptyTrash() {
        documentDao.trashedIds().forEach { deleteForever(it) }
    }

    suspend fun purgeExpiredTrash(now: Long = System.currentTimeMillis()) {
        val cutoff = now - TRASH_RETENTION_DAYS * DAY_MS
        documentDao.idsTrashedBefore(cutoff).forEach { deleteForever(it) }
    }

    suspend fun recomputeSizes() = withContext(Dispatchers.IO) {
        for (doc in documentDao.all()) {
            val actual = directorySize(File(documentsRoot, doc.id))
            if (actual != doc.sizeBytes) documentDao.setSize(doc.id, actual)
        }
    }

    // ---- Helpers ------------------------------------------------------------------------

    private fun directorySize(dir: File): Long =
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        const val TRASH_RETENTION_DAYS = 30
        private const val MAX_HISTORY_STEPS = 10
        private const val DAY_MS = 24L * 60 * 60 * 1000
        private const val RECENT_WINDOW_MS = 7 * DAY_MS
        private const val SAMPLE_PAGES = 2
    }
}
