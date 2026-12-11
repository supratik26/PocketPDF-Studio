package app.pocketpdf.data.backup

import android.content.Context
import android.net.Uri
import app.pocketpdf.data.repo.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Library backup as one zip: manifest.json (folders, titles, favourites) plus each document's PDF.
 * Page images are not stored; they are re-rendered from the PDFs on restore. Trash is not included.
 */
class BackupManager(
    private val context: Context,
    private val repo: DocumentRepository,
) {

    suspend fun export(target: Uri): Int = withContext(Dispatchers.IO) {
        val docs = repo.activeDocuments().filter { repo.pdfFile(it.id).exists() }
        val folders = repo.allFolders()

        val manifest = JSONObject()
        manifest.put("version", 1)
        manifest.put(
            "folders",
            JSONArray().also { arr ->
                folders.forEach {
                    arr.put(JSONObject().put("id", it.id).put("name", it.name).put("createdAt", it.createdAt))
                }
            },
        )
        manifest.put(
            "documents",
            JSONArray().also { arr ->
                docs.forEach {
                    arr.put(
                        JSONObject()
                            .put("id", it.id)
                            .put("title", it.title)
                            .put("folderId", it.folderId ?: JSONObject.NULL)
                            .put("favourite", it.isFavourite)
                            .put("createdAt", it.createdAt),
                    )
                }
            },
        )

        val out = context.contentResolver.openOutputStream(target)
            ?: throw IllegalStateException("Could not write to that location.")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (doc in docs) {
                zip.putNextEntry(ZipEntry("documents/${doc.id}.pdf"))
                repo.pdfFile(doc.id).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        docs.size
    }

    /** Adds every document from a backup that is not already in the library. Returns how many. */
    suspend fun restore(source: Uri): Int = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Could not read that file.")
        var restored = 0
        val scratch = File(context.cacheDir, "restore").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            ZipInputStream(input.buffered()).use { zip ->
                var meta: Map<String, JSONObject> = emptyMap()
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == "manifest.json") {
                        val root = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
                        val folders = root.optJSONArray("folders") ?: JSONArray()
                        for (i in 0 until folders.length()) {
                            val f = folders.getJSONObject(i)
                            repo.restoreFolder(f.getString("id"), f.getString("name"), f.optLong("createdAt", System.currentTimeMillis()))
                        }
                        val docs = root.optJSONArray("documents") ?: JSONArray()
                        val map = HashMap<String, JSONObject>()
                        for (i in 0 until docs.length()) {
                            val d = docs.getJSONObject(i)
                            map[d.getString("id")] = d
                        }
                        meta = map
                    } else if (entry.name.startsWith("documents/") && entry.name.endsWith(".pdf")) {
                        val id = entry.name.removePrefix("documents/").removeSuffix(".pdf")
                        val temp = File(scratch, "$id.pdf")
                        temp.outputStream().use { zip.copyTo(it) }
                        val d = meta[id]
                        if (d != null && repo.document(id) == null) {
                            val folderId = if (d.isNull("folderId")) null else d.getString("folderId")
                            repo.importPdf(
                                source = temp,
                                title = d.optString("title", "Restored document"),
                                folderId = folderId,
                                id = id,
                                favourite = d.optBoolean("favourite", false),
                                createdAt = d.optLong("createdAt", System.currentTimeMillis()),
                            )
                            restored++
                        }
                        temp.delete()
                    }
                    zip.closeEntry()
                }
            }
        } finally {
            scratch.deleteRecursively()
        }
        restored
    }
}
