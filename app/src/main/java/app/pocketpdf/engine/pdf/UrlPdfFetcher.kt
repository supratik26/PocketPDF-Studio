package app.pocketpdf.engine.pdf

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class RemoteDownloadResult(
    val file: File,
    val suggestedName: String,
    val extension: String,
)

/**
 * Downloads PDFs, images, or Office documents from web URLs and common cloud share links
 * (Google Drive, Dropbox, direct HTTPS links). Requires INTERNET permission.
 */
class UrlPdfFetcher(private val context: Context) {

    suspend fun download(
        rawUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): RemoteDownloadResult = withContext(Dispatchers.IO) {
        val normalized = normalizeCloudUrl(rawUrl.trim())
        require(normalized.startsWith("https://") || normalized.startsWith("http://")) {
            "Enter an http:// or https:// URL."
        }

        val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "PocketPDF/2.0 (Android)")
        }

        try {
            val code = conn.responseCode
            require(code in 200..299) { "Server returned HTTP $code." }
            val contentLength = conn.contentLengthLong
            require(contentLength <= MAX_REMOTE_BYTES) { "Remote file exceeds 150 MB limit." }

            val mime = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val dispositionName = parseContentDisposition(conn.getHeaderField("Content-Disposition"))
            val urlName = URL(normalized).path.substringAfterLast('/').takeIf { it.isNotBlank() }
            val rawName = dispositionName ?: urlName ?: "Downloaded"
            val ext = inferExtension(rawName, mime)

            val temp = File(context.cacheDir, "remote_${System.nanoTime()}.$ext")
            var copied = 0L
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        copied += n
                        if (copied > MAX_REMOTE_BYTES) {
                            temp.delete()
                            throw IllegalStateException("Remote file exceeds 150 MB limit.")
                        }
                        output.write(buf, 0, n)
                        onProgress(copied, contentLength)
                    }
                }
            }

            if (ext == "pdf" && !looksLikePdf(temp)) {
                temp.delete()
                throw IllegalStateException("The downloaded link did not return a valid PDF file (check sharing permissions).")
            }

            val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "Downloaded Document" }
            RemoteDownloadResult(temp, cleanTitle, ext)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val MAX_REMOTE_BYTES = 150L * 1024L * 1024L

        fun normalizeCloudUrl(url: String): String {
            // Google Drive share link -> direct download
            val driveMatch = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""").find(url)
            if (driveMatch != null) {
                return "https://drive.google.com/uc?export=download&id=${driveMatch.groupValues[1]}"
            }
            // Dropbox share link -> direct download
            if (url.contains("dropbox.com")) {
                return when {
                    url.contains("dl=0") -> url.replace("dl=0", "dl=1")
                    url.contains("dl=1") -> url
                    url.contains("?") -> "$url&dl=1"
                    else -> "$url?dl=1"
                }
            }
            return url
        }

        private fun parseContentDisposition(header: String?): String? {
            if (header.isNullOrBlank()) return null
            val m = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE).find(header)
            return m?.groupValues?.getOrNull(1)?.trim()
        }

        private fun inferExtension(name: String, mime: String): String {
            val fromName = name.substringAfterLast('.', "").lowercase()
            if (fromName in setOf("pdf", "docx", "xlsx", "pptx", "txt", "jpg", "jpeg", "png")) {
                return if (fromName == "jpeg") "jpg" else fromName
            }
            return when {
                mime.contains("pdf") -> "pdf"
                mime.contains("wordprocessingml") -> "docx"
                mime.contains("spreadsheetml") -> "xlsx"
                mime.contains("presentationml") -> "pptx"
                mime.startsWith("text/") -> "txt"
                mime == "image/png" -> "png"
                mime.startsWith("image/") -> "jpg"
                else -> "pdf"
            }
        }

        private fun looksLikePdf(file: File): Boolean {
            if (file.length() < 5) return false
            val head = ByteArray(1024)
            val n = file.inputStream().use { it.read(head) }
            if (n < 5) return false
            return String(head, 0, n, Charsets.US_ASCII).contains("%PDF-")
        }
    }
}
