package app.pocketpdf.engine.scan

enum class ScanFilter(val label: String) {
    Original("Original"),
    Grayscale("Grayscale"),
    BlackWhite("B&W"),
    Lighten("Lighten"),
    ColorEnhance("Color Enhance"),
}

/** The filters as pure functions over packed ARGB pixels, so they can be tested without Android. */
object PixelFilters {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun grayscale(argb: IntArray): IntArray {
        val gray = GrayOps.toGray(argb)
        return IntArray(argb.size) {
            val v = gray[it].toInt() and 0xFF
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
    }

    /** Adaptive threshold: a pixel is ink when it is clearly darker than its neighbourhood. */
    fun blackWhite(argb: IntArray, w: Int, h: Int): IntArray {
        val gray = GrayOps.toGray(argb)
        val mean = GrayOps.boxBlur(gray, w, h, maxOf(8, minOf(w, h) / 24))
        return IntArray(argb.size) {
            val g = gray[it].toInt() and 0xFF
            val m = mean[it].toInt() and 0xFF
            if (g < m * 0.90) BLACK else WHITE
        }
    }

    /** Flattens shadows and whitens the paper by dividing each pixel by its local background. */
    fun lighten(argb: IntArray, w: Int, h: Int): IntArray {
        val gray = GrayOps.toGray(argb)
        val bg = GrayOps.boxBlur(gray, w, h, maxOf(10, minOf(w, h) / 12))
        return IntArray(argb.size) {
            val c = argb[it]
            val b = maxOf(30, bg[it].toInt() and 0xFF)
            val scale = 250f / b
            val r = adjust(((c shr 16) and 0xFF) * scale)
            val g = adjust(((c shr 8) and 0xFF) * scale)
            val bl = adjust((c and 0xFF) * scale)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }

    /** Whitens paper shadows while boosting ink saturation and crisp contrast. */
    fun colorEnhance(argb: IntArray, w: Int, h: Int): IntArray {
        val gray = GrayOps.toGray(argb)
        val bg = GrayOps.boxBlur(gray, w, h, maxOf(10, minOf(w, h) / 12))
        return IntArray(argb.size) {
            val c = argb[it]
            val b = maxOf(36, bg[it].toInt() and 0xFF)
            val scale = 252f / b
            var r = ((c shr 16) and 0xFF) * scale
            var g = ((c shr 8) and 0xFF) * scale
            var bl = (c and 0xFF) * scale
            val lum = 0.299f * r + 0.587f * g + 0.114f * bl
            // Mild saturation boost (1.28x) + contrast punch
            val sat = 1.28f
            r = (lum + (r - lum) * sat - 10f) * 1.10f
            g = (lum + (g - lum) * sat - 10f) * 1.10f
            bl = (lum + (bl - lum) * sat - 10f) * 1.10f
            (0xFF shl 24) or
                (r.toInt().coerceIn(0, 255) shl 16) or
                (g.toInt().coerceIn(0, 255) shl 8) or
                bl.toInt().coerceIn(0, 255)
        }
    }

    private fun adjust(v: Float): Int = ((v - 12f) * 1.08f).toInt().coerceIn(0, 255)

    fun apply(filter: ScanFilter, argb: IntArray, w: Int, h: Int): IntArray = when (filter) {
        ScanFilter.Original -> argb
        ScanFilter.Grayscale -> grayscale(argb)
        ScanFilter.BlackWhite -> blackWhite(argb, w, h)
        ScanFilter.Lighten -> lighten(argb, w, h)
        ScanFilter.ColorEnhance -> colorEnhance(argb, w, h)
    }
}
