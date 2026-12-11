package app.pocketpdf.engine.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelFiltersTest {

    private fun gray(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    private fun red(c: Int) = (c shr 16) and 0xFF
    private fun green(c: Int) = (c shr 8) and 0xFF
    private fun blue(c: Int) = c and 0xFF

    @Test
    fun grayscaleMakesAllChannelsEqual() {
        val out = PixelFilters.grayscale(intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt()))
        for (c in out) {
            assertEquals(red(c), green(c))
            assertEquals(green(c), blue(c))
        }
    }

    @Test
    fun blackWhiteTurnsInkBlackAndPaperWhite() {
        val w = 60
        val h = 60
        val pixels = IntArray(w * h) { gray(215) }
        for (y in 28..31) for (x in 10..50) pixels[y * w + x] = gray(40)
        val out = PixelFilters.blackWhite(pixels, w, h)
        assertEquals(0xFF000000.toInt(), out[29 * w + 30])
        assertEquals(0xFFFFFFFF.toInt(), out[5 * w + 5])
        assertTrue(out.all { it == 0xFF000000.toInt() || it == 0xFFFFFFFF.toInt() })
    }

    @Test
    fun lightenBrightensAShadowedPaper() {
        val w = 80
        val h = 80
        val pixels = IntArray(w * h) { gray(150) }
        val out = PixelFilters.lighten(pixels, w, h)
        assertTrue(red(out[40 * w + 40]) > 200)
    }

    @Test
    fun originalIsUntouched() {
        val pixels = intArrayOf(gray(10), gray(200))
        assertTrue(PixelFilters.apply(ScanFilter.Original, pixels, 2, 1) === pixels)
    }

    @Test
    fun boxBlurOfFlatImageStaysFlat() {
        val flat = ByteArray(30 * 30) { 100 }
        val out = GrayOps.boxBlur(flat, 30, 30, 4)
        assertTrue(out.all { (it.toInt() and 0xFF) == 100 })
    }

    @Test
    fun otsuSeparatesTwoLevels() {
        val data = ByteArray(1000) { if (it < 500) 30 else 220.toByte() }
        val t = GrayOps.otsu(data)
        assertTrue(t in 30 until 220)
    }
}
