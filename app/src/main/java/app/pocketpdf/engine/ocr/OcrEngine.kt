package app.pocketpdf.engine.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import app.pocketpdf.core.BitmapUtils
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}

data class OcrWordBox(
    val text: String,
    val bounds: Rect,
)

/** Text recognition (ML Kit and Tesseract) and barcode / QR decoding, all on the device. */
class OcrEngine(context: Context) {

    private val appContext = context.applicationContext

    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val devanagari by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
    private val barcodes by lazy {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build(),
        )
    }

    private val tessParent: File get() = File(appContext.filesDir, "tesseract")
    private val tessData: File get() = File(tessParent, "tessdata")

    // ---- Language data --------------------------------------------------------------------

    /** Whether [language] can be used right now. */
    fun isInstalled(language: OcrLanguage): Boolean {
        val code = language.tessCode ?: return true
        return TesseractOcr.available() && File(tessData, "$code.traineddata").exists()
    }

    /** Why [language] cannot run, or null if it can. */
    fun unavailableReason(language: OcrLanguage): String? {
        val code = language.tessCode ?: return null
        if (!TesseractOcr.available()) return "Tesseract is not included in this build."
        if (!File(tessData, "$code.traineddata").exists()) {
            return "${language.label} needs its language file. Import $code.traineddata in Settings."
        }
        return null
    }

    /** Copies a picked `<code>.traineddata` file into private storage. */
    fun installTrainedData(uri: Uri, language: OcrLanguage) {
        val code = requireNotNull(language.tessCode) { "${language.label} does not need a language file." }
        tessData.mkdirs()
        val target = File(tessData, "$code.traineddata")
        val temp = File(tessData, "$code.traineddata.tmp")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { input.copyTo(it) }
        } ?: throw IllegalStateException("Could not read that file.")
        require(temp.length() > 100_000) { "That file is too small to be a Tesseract language file." }
        if (target.exists()) target.delete()
        check(temp.renameTo(target)) { "Could not save the language file." }
    }

    fun removeTrainedData(language: OcrLanguage) {
        language.tessCode?.let { File(tessData, "$it.traineddata").delete() }
    }

    // ---- Text -----------------------------------------------------------------------------

    suspend fun recognize(bitmap: Bitmap, language: OcrLanguage): String {
        unavailableReason(language)?.let { throw IllegalStateException(it) }
        return when (language.kind) {
            OcrKind.MlLatin -> latin.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().text.trim()
            OcrKind.MlDevanagari -> devanagari.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().text.trim()
            OcrKind.Tesseract -> withContext(Dispatchers.Default) {
                TesseractOcr.recognize(tessParent, requireNotNull(language.tessCode), bitmap)
            }
        }
    }

    suspend fun recognizeFile(file: File, language: OcrLanguage): String {
        val bitmap = withContext(Dispatchers.IO) { BitmapUtils.decodeFile(file, 2400) }
            ?: throw IllegalStateException("Could not read the page image.")
        return try {
            recognize(bitmap, language)
        } finally {
            bitmap.recycle()
        }
    }

    /** Recognizes text along with word bounding boxes in [bitmap] pixel coordinates for searchable PDF layers. */
    suspend fun recognizeWordBoxes(bitmap: Bitmap, language: OcrLanguage): List<OcrWordBox> {
        unavailableReason(language)?.let { throw IllegalStateException(it) }
        return when (language.kind) {
            OcrKind.MlLatin, OcrKind.MlDevanagari -> {
                val client = if (language.kind == OcrKind.MlDevanagari) devanagari else latin
                val result = client.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()
                val out = ArrayList<OcrWordBox>()
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        for (element in line.elements) {
                            val box = element.boundingBox ?: continue
                            val txt = element.text.trim()
                            if (txt.isNotEmpty()) out.add(OcrWordBox(txt, box))
                        }
                    }
                }
                out
            }
            OcrKind.Tesseract -> {
                val full = recognize(bitmap, language)
                if (full.isBlank()) emptyList()
                else listOf(OcrWordBox(full, Rect(0, 0, bitmap.width, bitmap.height)))
            }
        }
    }

    // ---- Barcodes -------------------------------------------------------------------------

    suspend fun decodeBarcodes(bitmap: Bitmap): List<Barcode> =
        barcodes.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()

    /** Blocking variant for the camera analyser thread. */
    fun decodeBarcodesBlocking(bitmap: Bitmap): List<Barcode> {
        val task = barcodes.process(InputImage.fromBitmap(bitmap, 0))
        val latch = java.util.concurrent.CountDownLatch(1)
        var result: List<Barcode> = emptyList()
        task.addOnSuccessListener {
            result = it
            latch.countDown()
        }
        task.addOnFailureListener { latch.countDown() }
        latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
        return result
    }
}
