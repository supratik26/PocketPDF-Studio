package app.pocketpdf.engine.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.Formatters
import app.pocketpdf.data.db.PageEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ExternalPdfLaunch(
    val token: String,
    val title: String,
)

sealed interface ExternalSessionLoad {
    data class Ready(val session: ExternalPdfSession) : ExternalSessionLoad
    data class Error(val title: String, val message: String) : ExternalSessionLoad
}

/** Pure helpers for inspecting incoming external PDF intents, URIs, titles, and file headers. */
object ExternalPdfSupport {

    private val SUPPORTED_SCHEMES = setOf("content", "file")

    fun isSupportedScheme(scheme: String?): Boolean =
        scheme != null && scheme.lowercase() in SUPPORTED_SCHEMES

    /**
     * Extracts the target URI from a VIEW intent, checking both `intent.data` and `clipData`.
     * Ignores Recents history re-launches (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`).
     */
    fun extractViewUri(intent: Intent?): Uri? {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return null
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null
        val direct = intent.data
        if (direct != null && direct != Uri.EMPTY) return direct
        val clip = intent.clipData
        if (clip != null && clip.itemCount > 0) {
            val fromClip = clip.getItemAt(0)?.uri
            if (fromClip != null && fromClip != Uri.EMPTY) return fromClip
        }
        return null
    }

    /** Cleans a filename or URI segment into a readable document title without `.pdf` suffix. */
    fun cleanDocumentTitle(rawName: String?): String {
        val trimmed = rawName
            ?.substringAfterLast('/')
            ?.trim()
            .orEmpty()
        if (trimmed.isEmpty()) return "PDF Document"
        val noExt = if (trimmed.endsWith(".pdf", ignoreCase = true)) {
            trimmed.dropLast(4).trim()
        } else {
            trimmed
        }
        return noExt.ifEmpty { "PDF Document" }
    }

    /** Returns true if [headerBytes] contains the `%PDF-` signature within the leading bytes. */
    fun hasPdfSignature(headerBytes: ByteArray, length: Int = headerBytes.size): Boolean {
        if (length < 5) return false
        val limit = minOf(length, 1024) - 5
        for (i in 0..limit) {
            if (headerBytes[i] == '%'.code.toByte() &&
                headerBytes[i + 1] == 'P'.code.toByte() &&
                headerBytes[i + 2] == 'D'.code.toByte() &&
                headerBytes[i + 3] == 'F'.code.toByte() &&
                headerBytes[i + 4] == '-'.code.toByte()
            ) {
                return true
            }
        }
        return false
    }
}

/**
 * Holds one externally opened PDF session backed by a temporary cache directory.
 *
 * The PDF stream is copied via Android's [android.content.ContentResolver] as soon as the launch
 * intent arrives so the reader continues working smoothly even if the source app closes or revokes
 * temporary URI permissions. Pages are rendered on-demand (with gentle background pre-rendering)
 * so large external PDFs open immediately without blocking on all pages upfront.
 */
class ExternalPdfSession(
    val token: String,
    val title: String,
    val sessionDir: File,
    val sourcePdf: File,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val pageCount: Int,
) {
    val pages: List<PageEntity> = (0 until pageCount).map { i ->
        PageEntity(
            id = "${token}_$i",
            documentId = token,
            index = i,
            imagePath = "external/$token/${Formatters.pageFileName(i + 1)}",
        )
    }

    private val renderMutex = Mutex()
    private val displayEdge = if (pageCount > 60) 1400 else 1800

    @Volatile
    private var closed = false
    private var preRenderJob: Job? = null

    fun pageFile(index: Int): File = File(sessionDir, Formatters.pageFileName(index + 1))

    private fun thumbFile(index: Int): File = File(sessionDir, "thumb_${index + 1}.jpg")

    fun cachedPageFileIfReady(index: Int): File? {
        if (index !in 0 until pageCount) return null
        val f = pageFile(index)
        return if (f.exists() && f.length() > 0L) f else null
    }

    suspend fun ensurePageRendered(index: Int): File? {
        if (closed || index !in 0 until pageCount) return null
        cachedPageFileIfReady(index)?.let { return it }
        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                if (closed) return@withContext null
                cachedPageFileIfReady(index)?.let { return@withContext it }
                renderToFile(index, pageFile(index), maxEdge = displayEdge, quality = 88)
            }
        }
    }

    suspend fun ensurePreviewRendered(index: Int): File? {
        if (closed || index !in 0 until pageCount) return null
        cachedPageFileIfReady(index)?.let { return it }
        val thumb = thumbFile(index)
        if (thumb.exists() && thumb.length() > 0L) return thumb
        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                if (closed) return@withContext null
                cachedPageFileIfReady(index)?.let { return@withContext it }
                if (thumb.exists() && thumb.length() > 0L) return@withContext thumb
                renderToFile(index, thumb, maxEdge = 320, quality = 76)
            }
        }
    }

    fun startBackgroundPreRender(scope: CoroutineScope) {
        if (preRenderJob != null || pageCount <= 1) return
        preRenderJob = scope.launch(Dispatchers.IO) {
            val limit = minOf(pageCount, 40)
            for (i in 0 until limit) {
                if (closed) break
                if (cachedPageFileIfReady(i) == null) {
                    renderMutex.withLock {
                        if (!closed && cachedPageFileIfReady(i) == null) {
                            renderToFile(i, pageFile(i), maxEdge = displayEdge, quality = 88)
                        }
                    }
                }
                yield()
            }
        }
    }

    private fun renderToFile(index: Int, out: File, maxEdge: Int, quality: Int): File? {
        return runCatching {
            val page = renderer.openPage(index)
            try {
                val scale = maxEdge.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)
                val w = (page.width * scale).toInt().coerceAtLeast(1)
                val h = (page.height * scale).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                try {
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val tmp = File(sessionDir, "${out.name}.tmp")
                    BitmapUtils.saveJpeg(bmp, tmp, quality)
                    tmp.renameTo(out)
                } finally {
                    bmp.recycle()
                }
            } finally {
                page.close()
            }
            if (out.exists() && out.length() > 0L) out else null
        }.getOrNull()
    }

    suspend fun close() {
        closed = true
        preRenderJob?.cancel()
        renderMutex.withLock {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
            runCatching { sessionDir.deleteRecursively() }
        }
    }
}

/**
 * Manages temporary sessions for PDFs opened from external Android apps (`ACTION_VIEW`).
 * Never imports into the permanent library unless the user explicitly chooses to save.
 */
class ExternalPdfManager(
    context: Context,
    private val pdfEngine: PdfEngine,
) {
    private val appContext = context.applicationContext
    private val rootCacheDir = File(appContext.cacheDir, "external")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val entries = ConcurrentHashMap<String, CompletableDeferred<ExternalSessionLoad>>()

    /**
     * Immediately starts reading [uri] using [callerContext]'s active URI permission grant and
     * returns a clean navigation token.
     */
    fun prepareFromIntent(callerContext: Context, uri: Uri, flags: Int): ExternalPdfLaunch {
        val token = "ext_${UUID.randomUUID().toString().replace("-", "")}"
        val title = resolveDisplayTitle(callerContext, uri)
        val deferred = CompletableDeferred<ExternalSessionLoad>()
        entries[token] = deferred

        if (!ExternalPdfSupport.isSupportedScheme(uri.scheme)) {
            deferred.complete(
                ExternalSessionLoad.Error(
                    title = title,
                    message = "This PDF link cannot be opened directly. Save the PDF to your phone first.",
                ),
            )
            return ExternalPdfLaunch(token, title)
        }

        if ((flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
            runCatching {
                callerContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

        val resolver = callerContext.contentResolver
        scope.launch {
            pruneOldSessions(keepToken = token)
            val result = loadSession(token, title, resolver, uri)
            deferred.complete(result)
            if (result is ExternalSessionLoad.Ready) {
                result.session.startBackgroundPreRender(scope)
            }
        }

        return ExternalPdfLaunch(token, title)
    }

    /** Creates an immediate error session when an incoming ACTION_VIEW intent lacks a readable URI. */
    fun createErrorLaunch(title: String, message: String): ExternalPdfLaunch {
        val token = "ext_${UUID.randomUUID().toString().replace("-", "")}"
        val deferred = CompletableDeferred<ExternalSessionLoad>()
        deferred.complete(ExternalSessionLoad.Error(title = title, message = message))
        entries[token] = deferred
        return ExternalPdfLaunch(token, title)
    }

    suspend fun awaitSession(token: String): ExternalSessionLoad {
        val deferred = entries[token]
            ?: return ExternalSessionLoad.Error("PDF Document", "This PDF session is no longer available.")
        return deferred.await()
    }

    fun release(token: String) {
        val deferred = entries.remove(token) ?: return
        scope.launch {
            val loaded = runCatching { deferred.await() }.getOrNull()
            if (loaded is ExternalSessionLoad.Ready) {
                loaded.session.close()
            } else {
                runCatching { File(rootCacheDir, token).deleteRecursively() }
            }
        }
    }

    private suspend fun loadSession(
        token: String,
        title: String,
        resolver: android.content.ContentResolver,
        uri: Uri,
    ): ExternalSessionLoad {
        val sessionDir = File(rootCacheDir, token).apply { mkdirs() }
        val sourcePdf = File(sessionDir, "source.pdf")
        try {
            val copied = try {
                val input = resolver.openInputStream(uri)
                    ?: resolver.openAssetFileDescriptor(uri, "r")?.createInputStream()
                    ?: return cleanupAndError(
                        sessionDir,
                        title,
                        "Could not read this PDF. The sharing app may have closed or removed the file.",
                    )
                input.use { src ->
                    sourcePdf.outputStream().use { dst -> src.copyTo(dst) }
                }
                true
            } catch (_: SecurityException) {
                return cleanupAndError(
                    sessionDir,
                    title,
                    "Permission denied. Pocket PDF does not have permission to access this file.",
                )
            } catch (_: FileNotFoundException) {
                return cleanupAndError(
                    sessionDir,
                    title,
                    "This PDF could not be found. It may have been moved, deleted, or expired.",
                )
            } catch (_: Exception) {
                return cleanupAndError(
                    sessionDir,
                    title,
                    "Could not open this PDF from the sharing app.",
                )
            }

            if (!copied || !sourcePdf.exists() || sourcePdf.length() == 0L) {
                return cleanupAndError(sessionDir, title, "This PDF file is empty or unreadable.")
            }

            // Validate %PDF- header before handing to PdfRenderer.
            val header = ByteArray(1024)
            val readLen = sourcePdf.inputStream().use { it.read(header) }
            if (!ExternalPdfSupport.hasPdfSignature(header, readLen)) {
                return cleanupAndError(sessionDir, title, "This file does not appear to be a valid PDF.")
            }

            val pfd = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(pfd)
            } catch (e: SecurityException) {
                runCatching { pfd.close() }
                val protected = runCatching { pdfEngine.needsPassword(sourcePdf) }.getOrDefault(false)
                val msg = if (protected) {
                    "This PDF is password protected. Import it into Pocket PDF and use Tools → Remove password to open it."
                } else {
                    "This PDF is restricted and cannot be opened."
                }
                return cleanupAndError(sessionDir, title, msg)
            } catch (e: Exception) {
                runCatching { pfd.close() }
                return cleanupAndError(sessionDir, title, "This PDF appears to be corrupted or unsupported.")
            }

            val count = renderer.pageCount
            if (count <= 0) {
                runCatching { renderer.close() }
                runCatching { pfd.close() }
                return cleanupAndError(sessionDir, title, "This PDF has no pages.")
            }

            val session = ExternalPdfSession(
                token = token,
                title = title,
                sessionDir = sessionDir,
                sourcePdf = sourcePdf,
                pfd = pfd,
                renderer = renderer,
                pageCount = count,
            )

            // Render first page (and second if present) immediately so the viewer displays right away.
            session.ensurePageRendered(0)
            if (count > 1) session.ensurePageRendered(1)

            return ExternalSessionLoad.Ready(session)
        } catch (e: Exception) {
            return cleanupAndError(sessionDir, title, e.message ?: "Could not open this PDF.")
        }
    }

    private fun cleanupAndError(dir: File, title: String, message: String): ExternalSessionLoad.Error {
        runCatching { dir.deleteRecursively() }
        return ExternalSessionLoad.Error(title = title, message = message)
    }

    private fun resolveDisplayTitle(context: Context, uri: Uri): String {
        var displayName: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = c.getString(idx)
                }
            }
        }
        val fallback = runCatching { Uri.decode(uri.lastPathSegment) }.getOrNull()
        return ExternalPdfSupport.cleanDocumentTitle(displayName ?: fallback)
    }

    private fun pruneOldSessions(keepToken: String) {
        if (!rootCacheDir.exists()) return
        val cutoff = System.currentTimeMillis() - STALE_SESSION_MS
        rootCacheDir.listFiles()?.forEach { dir ->
            if (dir.isDirectory && dir.name != keepToken && !entries.containsKey(dir.name) && dir.lastModified() < cutoff) {
                runCatching { dir.deleteRecursively() }
            }
        }
    }

    private companion object {
        const val STALE_SESSION_MS = 2 * 60 * 60 * 1000L
    }
}
