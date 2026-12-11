package app.pocketpdf.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdPhotoSpecsTest {

    @Test
    fun presetsHaveTheExactPixelSizesForPrint() {
        val byName = IdPhotoSpecs.presets.associateBy { it.name }
        assertEquals(600 to 600, byName.getValue("2 × 2 in").let { it.widthPx to it.heightPx })
        assertEquals(413 to 531, byName.getValue("35 × 45 mm").let { it.widthPx to it.heightPx })
        assertEquals(236 to 295, byName.getValue("2 × 2.5 cm").let { it.widthPx to it.heightPx })
        assertEquals(600 to 600, byName.getValue("600 × 600 px").let { it.widthPx to it.heightPx })
        assertTrue(IdPhotoSpecs.presets.all { it.dpi == 300 })
    }

    @Test
    fun millimetresAndInchesConvertAtGivenDpi() {
        assertEquals(300, IdPhotoSpecs.mmToPx(25.4, 300))
        assertEquals(600, IdPhotoSpecs.inchToPx(2.0, 300))
        assertEquals(1, IdPhotoSpecs.mmToPx(0.2, 150))
    }

    @Test
    fun copiesPerSheetCountsColumnsAndRows() {
        // A 4 x 6 in sheet at 300 dpi holds 2 x 3 passport photos (35 x 45 mm).
        assertEquals(2 to 3, IdPhotoSpecs.copiesPerSheet(1200, 1800, 413, 531, 18))
        assertEquals(0 to 0, IdPhotoSpecs.copiesPerSheet(100, 100, 413, 531, 18))
    }

    @Test
    fun jpegDpiPatchesAnExistingJfifHeader() {
        val jpeg = jfifJpeg()
        val patched = JpegDpi.withDpi(jpeg, 300)
        assertEquals(jpeg.size, patched.size)
        assertEquals(300, JpegDpi.readDpi(patched))
    }

    @Test
    fun jpegDpiInsertsAHeaderWhenThereIsNone() {
        val bare = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDB.toByte(), 0, 4, 1, 2, 0xFF.toByte(), 0xD9.toByte())
        val patched = JpegDpi.withDpi(bare, 300)
        assertEquals(bare.size + 18, patched.size)
        assertEquals(300, JpegDpi.readDpi(patched))
        // the original bytes after the start-of-image marker are untouched
        assertArrayEquals(bare.copyOfRange(2, bare.size), patched.copyOfRange(20, patched.size))
    }

    @Test
    fun jpegDpiLeavesNonJpegDataAlone() {
        val data = byteArrayOf(1, 2, 3, 4, 5)
        assertArrayEquals(data, JpegDpi.withDpi(data, 300))
        assertNull(JpegDpi.readDpi(data))
    }

    private fun jfifJpeg(): ByteArray {
        val b = ByteArray(24)
        b[0] = 0xFF.toByte(); b[1] = 0xD8.toByte()
        b[2] = 0xFF.toByte(); b[3] = 0xE0.toByte()
        b[4] = 0; b[5] = 16
        b[6] = 0x4A; b[7] = 0x46; b[8] = 0x49; b[9] = 0x46; b[10] = 0
        b[11] = 1; b[12] = 1
        b[13] = 0 // units: none
        b[14] = 0; b[15] = 1; b[16] = 0; b[17] = 1
        return b
    }
}
