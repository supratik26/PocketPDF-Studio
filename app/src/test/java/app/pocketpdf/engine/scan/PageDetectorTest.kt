package app.pocketpdf.engine.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageDetectorTest {

    private val w = 200
    private val h = 300

    private fun gray(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    /** A flat background with a filled page (optionally with dark "text" lines inside). */
    private fun scene(bg: Int, page: Int, x0: Int, y0: Int, x1: Int, y1: Int, text: Boolean = false): IntArray {
        val pixels = IntArray(w * h) { gray(bg) }
        for (y in y0..y1) for (x in x0..x1) pixels[y * w + x] = gray(page)
        if (text) {
            var y = y0 + 15
            while (y < y1 - 10) {
                for (x in x0 + 12..x1 - 12) pixels[y * w + x] = gray(40)
                y += 14
            }
        }
        return pixels
    }

    private fun assertCorner(expectedX: Int, expectedY: Int, p: Pt, tolerance: Float = 0.04f) {
        assertEquals(expectedX / w.toFloat(), p.x, tolerance)
        assertEquals(expectedY / h.toFloat(), p.y, tolerance)
    }

    @Test
    fun findsALightPageOnADarkTable() {
        val quad = PageDetector.detect(scene(35, 235, 40, 50, 160, 250), w, h)
        assertNotNull(quad)
        quad!!
        assertCorner(40, 50, quad.tl)
        assertCorner(161, 50, quad.tr)
        assertCorner(161, 251, quad.br)
        assertCorner(40, 251, quad.bl)
    }

    @Test
    fun findsAPageWithTextOnIt() {
        val quad = PageDetector.detect(scene(40, 230, 30, 40, 170, 260, text = true), w, h)
        assertNotNull(quad)
        quad!!
        assertCorner(30, 40, quad.tl)
        assertCorner(171, 261, quad.br)
    }

    @Test
    fun findsADarkPageOnALightBackground() {
        val quad = PageDetector.detect(scene(225, 50, 50, 60, 150, 240), w, h)
        assertNotNull(quad)
        quad!!
        assertCorner(50, 60, quad.tl)
        assertCorner(151, 241, quad.br)
    }

    @Test
    fun returnsNullWhenThereIsNoPage() {
        val flat = IntArray(w * h) { gray(128) }
        assertNull(PageDetector.detect(flat, w, h))
    }

    @Test
    fun ignoresTinyObjects() {
        assertNull(PageDetector.detect(scene(30, 240, 90, 120, 110, 140), w, h))
    }

    @Test
    fun cornersAreInReadingOrder() {
        val quad = PageDetector.detect(scene(35, 235, 40, 50, 160, 250), w, h)!!
        assertTrue(quad.tl.x < quad.tr.x && quad.bl.x < quad.br.x)
        assertTrue(quad.tl.y < quad.bl.y && quad.tr.y < quad.br.y)
    }
}
