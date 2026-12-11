package app.pocketpdf.engine.ocr

import android.graphics.Bitmap
import java.io.File
import java.lang.reflect.InvocationTargetException

/**
 * Tesseract for the scripts ML Kit cannot read. It is reached through reflection so the app
 * compiles and runs whether or not the Tesseract4Android library is on the class path.
 */
object TesseractOcr {

    private const val CLASS_NAME = "com.googlecode.tesseract.android.TessBaseAPI"

    fun available(): Boolean = try {
        Class.forName(CLASS_NAME)
        true
    } catch (e: Throwable) {
        false
    }

    /** [dataParent] is the folder that contains a `tessdata` folder with `<lang>.traineddata`. */
    fun recognize(dataParent: File, language: String, bitmap: Bitmap): String {
        val cls = Class.forName(CLASS_NAME)
        val api = cls.getDeclaredConstructor().newInstance()
        try {
            val ok = cls.getMethod("init", String::class.java, String::class.java)
                .invoke(api, dataParent.absolutePath, language) as Boolean
            check(ok) { "Tesseract could not load the $language language file." }
            cls.getMethod("setImage", Bitmap::class.java).invoke(api, bitmap)
            val text = cls.getMethod("getUTF8Text").invoke(api) as? String
            return text.orEmpty().trim()
        } catch (e: InvocationTargetException) {
            throw (e.targetException ?: e)
        } finally {
            try {
                val release = cls.methods.firstOrNull { it.name == "recycle" }
                    ?: cls.methods.firstOrNull { it.name == "end" }
                release?.invoke(api)
            } catch (e: Throwable) {
                // nothing useful to do if releasing fails
            }
        }
    }
}
