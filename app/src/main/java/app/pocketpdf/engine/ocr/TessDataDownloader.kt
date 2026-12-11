package app.pocketpdf.engine.ocr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads Tesseract fast traineddata packs directly from the official tessdata_fast repository
 * into private app storage. Uses INTERNET permission.
 */
class TessDataDownloader(private val context: Context) {

    suspend fun download(
        language: OcrLanguage,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        val code = requireNotNull(language.tessCode) { "${language.label} is already built in." }
        val tessDir = File(File(context.filesDir, "tesseract"), "tessdata").apply { mkdirs() }
        val target = File(tessDir, "$code.traineddata")
        val temp = File(tessDir, "$code.traineddata.tmp")
        val url = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/$code.traineddata"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "PocketPDF/2.0 (Android)")
        }
        try {
            val status = conn.responseCode
            require(status in 200..299) { "Download failed (HTTP $status)." }
            val total = conn.contentLengthLong
            var copied = 0L
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        copied += n
                        onProgress(copied, total)
                    }
                }
            }
            require(temp.length() > 100_000) { "Downloaded file appears incomplete." }
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "Could not store $code.traineddata." }
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }
}
