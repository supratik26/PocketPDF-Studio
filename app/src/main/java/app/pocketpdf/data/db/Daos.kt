package app.pocketpdf.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class OcrSnippetHit(
    val documentId: String,
    val pageIndex: Int,
    val ocrText: String,
)

@Dao
interface FolderDao {

    @Query(
        """
        SELECT f.*, (
            SELECT COUNT(*) FROM documents d
            WHERE d.folderId = f.id AND d.deletedAt IS NULL
        ) AS docCount
        FROM folders f
        ORDER BY f.createdAt ASC
        """
    )
    fun observeWithCounts(): Flow<List<FolderWithCount>>

    @Insert
    suspend fun insert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(folder: FolderEntity)

    @Query("SELECT * FROM folders ORDER BY createdAt ASC")
    suspend fun all(): List<FolderEntity>

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface DocumentDao {

    @Query(
        """
        SELECT * FROM documents
        WHERE ((:trashed = 1 AND deletedAt IS NOT NULL) OR (:trashed = 0 AND deletedAt IS NULL))
          AND (:favouritesOnly = 0 OR isFavourite = 1)
          AND (:folderId IS NULL OR folderId = :folderId)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR EXISTS (
              SELECT 1 FROM pages WHERE pages.documentId = documents.id AND pages.ocrText LIKE '%' || :query || '%'
          ))
          AND updatedAt >= :since
        ORDER BY CASE WHEN :trashed = 1 THEN deletedAt ELSE updatedAt END DESC
        """
    )
    fun observe(
        trashed: Boolean,
        favouritesOnly: Boolean,
        folderId: String?,
        query: String,
        since: Long,
    ): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM documents WHERE deletedAt IS NOT NULL")
    fun observeTrashCount(): Flow<Int>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: String): DocumentEntity?

    @Query("SELECT * FROM documents")
    suspend fun all(): List<DocumentEntity>

    @Insert
    suspend fun insert(document: DocumentEntity)

    @Query("UPDATE documents SET isFavourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: String, favourite: Boolean)

    @Query("UPDATE documents SET title = :title, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, title: String, now: Long)

    @Query("UPDATE documents SET folderId = :folderId WHERE id = :id")
    suspend fun setFolder(id: String, folderId: String?)

    @Query("UPDATE documents SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setDeletedAt(id: String, deletedAt: Long?)

    @Query("UPDATE documents SET sizeBytes = :sizeBytes WHERE id = :id")
    suspend fun setSize(id: String, sizeBytes: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT id FROM documents WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun idsTrashedBefore(before: Long): List<String>

    @Query("SELECT id FROM documents WHERE deletedAt IS NOT NULL")
    suspend fun trashedIds(): List<String>

    @Query("SELECT * FROM documents WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun allActive(): List<DocumentEntity>

    @Query("UPDATE documents SET pageCount = :pageCount, sizeBytes = :sizeBytes, updatedAt = :now WHERE id = :id")
    suspend fun updateStats(id: String, pageCount: Int, sizeBytes: Long, now: Long)
}

@Dao
interface PageDao {

    @Query("SELECT * FROM pages WHERE documentId = :documentId ORDER BY page_index ASC")
    suspend fun forDocument(documentId: String): List<PageEntity>

    @Insert
    suspend fun insertAll(pages: List<PageEntity>)

    @Query("DELETE FROM pages WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: String)

    @Query("UPDATE pages SET ocrText = :text, ocrDone = :done WHERE id = :id")
    suspend fun updateOcr(id: String, text: String?, done: Boolean)

    @Query("SELECT DISTINCT documentId FROM pages WHERE ocrDone = 1")
    fun observeOcrDocumentIds(): Flow<List<String>>

    @Query(
        """
        SELECT documentId, page_index AS pageIndex, ocrText
        FROM pages
        WHERE :query != '' AND ocrText IS NOT NULL AND ocrText LIKE '%' || :query || '%'
        ORDER BY page_index ASC
        """
    )
    fun observeMatchingSnippets(query: String): Flow<List<OcrSnippetHit>>
}

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmarks WHERE documentId = :documentId ORDER BY page_index ASC, createdAt ASC")
    fun observeForDocument(documentId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE documentId = :documentId ORDER BY page_index ASC")
    suspend fun forDocument(documentId: String): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET label = :label WHERE id = :id")
    suspend fun rename(id: String, label: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM bookmarks WHERE documentId = :documentId AND page_index = :pageIndex")
    suspend fun deleteAtPage(documentId: String, pageIndex: Int)
}

@Dao
interface SignatureDao {

    @Query("SELECT * FROM signatures ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SignatureEntity>>

    @Query("SELECT * FROM signatures ORDER BY createdAt DESC")
    suspend fun all(): List<SignatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(signature: SignatureEntity)

    @Query("DELETE FROM signatures WHERE id = :id")
    suspend fun delete(id: String)
}
