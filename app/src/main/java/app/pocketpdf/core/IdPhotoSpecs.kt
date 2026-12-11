package app.pocketpdf.core

import kotlin.math.roundToInt

/** One print size for the ID photo editor. All sizes are exact pixel counts at [dpi]. */
data class IdPreset(
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val dpi: Int,
    val note: String,
) {
    val aspect: Float get() = widthPx.toFloat() / heightPx.toFloat()
}

object IdPhotoSpecs {

    fun mmToPx(mm: Double, dpi: Int): Int = (mm / 25.4 * dpi).roundToInt()

    fun inchToPx(inch: Double, dpi: Int): Int = (inch * dpi).roundToInt()

    const val PRINT_DPI = 300

    val presets: List<IdPreset> = listOf(
        IdPreset("2 × 2 in", inchToPx(2.0, PRINT_DPI), inchToPx(2.0, PRINT_DPI), PRINT_DPI, "US passport, visa"),
        IdPreset("35 × 45 mm", mmToPx(35.0, PRINT_DPI), mmToPx(45.0, PRINT_DPI), PRINT_DPI, "India, UK, EU passport"),
        IdPreset("2 × 2.5 cm", mmToPx(20.0, PRINT_DPI), mmToPx(25.0, PRINT_DPI), PRINT_DPI, "Exam and ID cards"),
        IdPreset("600 × 600 px", 600, 600, PRINT_DPI, "Online uploads"),
    )

    /** How many copies of a photo fit on a sheet (no gaps counted beyond [gapPx]). */
    fun copiesPerSheet(sheetW: Int, sheetH: Int, photoW: Int, photoH: Int, gapPx: Int): Pair<Int, Int> {
        val cols = ((sheetW - gapPx) / (photoW + gapPx)).coerceAtLeast(0)
        val rows = ((sheetH - gapPx) / (photoH + gapPx)).coerceAtLeast(0)
        return cols to rows
    }
}

/** Writes the print resolution into a JPEG's JFIF header, so printers use the right size. */
object JpegDpi {

    private val JFIF = byteArrayOf(0x4A, 0x46, 0x49, 0x46, 0x00)

    fun withDpi(jpeg: ByteArray, dpi: Int): ByteArray {
        if (jpeg.size < 4 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte()) return jpeg
        val hasJfif = jpeg.size >= 18 &&
            jpeg[2] == 0xFF.toByte() && jpeg[3] == 0xE0.toByte() &&
            (0 until 5).all { jpeg[6 + it] == JFIF[it] }
        if (hasJfif) {
            val copy = jpeg.copyOf()
            writeDensity(copy, 13, dpi)
            return copy
        }
        // No JFIF segment: insert one right after the start-of-image marker.
        val segment = ByteArray(18)
        segment[0] = 0xFF.toByte()
        segment[1] = 0xE0.toByte()
        segment[2] = 0x00
        segment[3] = 0x10
        for (i in 0 until 5) segment[4 + i] = JFIF[i]
        segment[9] = 0x01
        segment[10] = 0x01
        // units, density and a 0x0 thumbnail are filled in below
        val out = ByteArray(jpeg.size + 18)
        out[0] = jpeg[0]
        out[1] = jpeg[1]
        System.arraycopy(segment, 0, out, 2, 18)
        System.arraycopy(jpeg, 2, out, 20, jpeg.size - 2)
        writeDensity(out, 13, dpi)
        return out
    }

    /** Reads the density back (units 1 = dots per inch), or null when there is no JFIF header. */
    fun readDpi(jpeg: ByteArray): Int? {
        if (jpeg.size < 18 || jpeg[2] != 0xFF.toByte() || jpeg[3] != 0xE0.toByte()) return null
        if (!(0 until 5).all { jpeg[6 + it] == JFIF[it] }) return null
        if (jpeg[13].toInt() != 1) return null
        return ((jpeg[14].toInt() and 0xFF) shl 8) or (jpeg[15].toInt() and 0xFF)
    }

    private fun writeDensity(bytes: ByteArray, unitsOffset: Int, dpi: Int) {
        bytes[unitsOffset] = 1
        bytes[unitsOffset + 1] = (dpi shr 8).toByte()
        bytes[unitsOffset + 2] = dpi.toByte()
        bytes[unitsOffset + 3] = (dpi shr 8).toByte()
        bytes[unitsOffset + 4] = dpi.toByte()
    }
}
