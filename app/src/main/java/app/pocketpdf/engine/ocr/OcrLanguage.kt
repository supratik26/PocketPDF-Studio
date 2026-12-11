package app.pocketpdf.engine.ocr

enum class OcrKind { MlLatin, MlDevanagari, Tesseract }

/**
 * English and the Devanagari scripts run on ML Kit models bundled in the app. The other Indian
 * scripts use Tesseract, which needs one small `<code>.traineddata` file per language that you
 * import once (Settings, OCR languages): the app has no internet access to download it.
 */
enum class OcrLanguage(val label: String, val kind: OcrKind, val tessCode: String? = null) {
    English("English", OcrKind.MlLatin),
    Devanagari("Hindi, Marathi, Sanskrit (Devanagari)", OcrKind.MlDevanagari),
    Bengali("Bengali", OcrKind.Tesseract, "ben"),
    Tamil("Tamil", OcrKind.Tesseract, "tam"),
    Telugu("Telugu", OcrKind.Tesseract, "tel"),
    Gujarati("Gujarati", OcrKind.Tesseract, "guj"),
    Kannada("Kannada", OcrKind.Tesseract, "kan"),
    Malayalam("Malayalam", OcrKind.Tesseract, "mal"),
    Urdu("Urdu", OcrKind.Tesseract, "urd"),
    ;

    companion object {
        fun fromName(name: String?): OcrLanguage = values().firstOrNull { it.name == name } ?: English
    }
}
