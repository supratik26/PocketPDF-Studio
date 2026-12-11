package app.pocketpdf.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
)

/** deletedAt != null means the document sits in Trash; folderId == null means "no folder". */
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("folderId"), Index("deletedAt")],
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val folderId: String?,
    val pageCount: Int,
    val sizeBytes: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isFavourite: Boolean = false,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["documentId", "page_index"])],
)
data class PageEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    /** Order in the PDF, from 0. Stored as page_index because "index" is an SQL keyword. */
    @ColumnInfo(name = "page_index") val index: Int,
    /** Path relative to the app's files directory, e.g. documents/<docId>/page_0001.jpg */
    val imagePath: String,
    val rotation: Int = 0,
    val ocrText: String? = null,
    val ocrDone: Boolean = false,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["documentId", "page_index"])],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    @ColumnInfo(name = "page_index") val pageIndex: Int,
    val label: String,
    val createdAt: Long,
)

@Entity(tableName = "signatures")
data class SignatureEntity(
    @PrimaryKey val id: String,
    val label: String,
    val isInitials: Boolean = false,
    /** Relative path inside filesDir, e.g. signatures/<id>.png */
    val imagePath: String,
    val createdAt: Long,
)

/** Query result: a folder plus how many (non-trashed) documents it holds. */
data class FolderWithCount(
    @Embedded val folder: FolderEntity,
    val docCount: Int,
)
