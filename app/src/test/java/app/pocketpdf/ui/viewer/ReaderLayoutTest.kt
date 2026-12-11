package app.pocketpdf.ui.viewer

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderLayoutTest {

    @Test
    fun shouldUseTwoPageLayout_respectsScreenSizeAndOrientation() {
        assertFalse(ReaderLayout.shouldUseTwoPageLayout(false, 10, 800, true))
        assertFalse(ReaderLayout.shouldUseTwoPageLayout(true, 1, 800, true))
        assertFalse(ReaderLayout.shouldUseTwoPageLayout(true, 10, 390, false))
        assertTrue(ReaderLayout.shouldUseTwoPageLayout(true, 10, 680, true))
        assertTrue(ReaderLayout.shouldUseTwoPageLayout(true, 10, 600, false))
    }

    @Test
    fun buildSpreads_handlesFirstPageBoundariesAndCounts() {
        assertEquals(emptyList<IntRange>(), ReaderLayout.buildSpreads(0, twoPageActive = true))
        assertEquals(listOf(0..0), ReaderLayout.buildSpreads(1, twoPageActive = true))
        assertEquals(listOf(0..0, 1..1), ReaderLayout.buildSpreads(2, twoPageActive = true))
        assertEquals(listOf(0..0, 1..2), ReaderLayout.buildSpreads(3, twoPageActive = true))
        assertEquals(listOf(0..0, 1..2, 3..3), ReaderLayout.buildSpreads(4, twoPageActive = true))
        assertEquals(listOf(0..0, 1..2, 3..4), ReaderLayout.buildSpreads(5, twoPageActive = true))
        assertEquals(listOf(0..0, 1..1, 2..2), ReaderLayout.buildSpreads(3, twoPageActive = false))
    }

    @Test
    fun spreadIndexForPage_mapsAndClampsCorrectly() {
        assertEquals(0, ReaderLayout.spreadIndexForPage(0, 10, twoPageActive = true))
        assertEquals(1, ReaderLayout.spreadIndexForPage(1, 10, twoPageActive = true))
        assertEquals(1, ReaderLayout.spreadIndexForPage(2, 10, twoPageActive = true))
        assertEquals(2, ReaderLayout.spreadIndexForPage(3, 10, twoPageActive = true))
        assertEquals(5, ReaderLayout.spreadIndexForPage(9, 10, twoPageActive = true))
        assertEquals(5, ReaderLayout.spreadIndexForPage(99, 10, twoPageActive = true))
        assertEquals(3, ReaderLayout.spreadIndexForPage(3, 10, twoPageActive = false))
    }

    @Test
    fun progressForSpread_calculatesSingleAndTwoPageProgress() {
        val single = ReaderLayout.progressForSpread(0, 1, twoPageActive = false)
        assertEquals("1 / 1 · 100%", single.formatLabel())
        assertEquals(1.0f, single.fraction, 0.001f)

        val pair = ReaderLayout.progressForSpread(1, 10, twoPageActive = true)
        assertEquals("2–3 / 10 · 30%", pair.formatLabel())
        assertEquals(0.3f, pair.fraction, 0.001f)

        val end = ReaderLayout.progressForSpread(4, 9, twoPageActive = true)
        assertEquals("8–9 / 9 · 100%", end.formatLabel())
        assertEquals(1.0f, end.fraction, 0.001f)
    }

    @Test
    fun clampPanOffset_centersZoomedOutAndPreventsEdgeSticking() {
        val centeredOut = ReaderLayout.clampPanOffset(
            offset = Offset(180f, -240f),
            scale = 0.25f,
            viewportW = 1000f,
            viewportH = 2000f,
            fittedW = 1000f,
            fittedH = 1414f,
        )
        assertEquals(Offset.Zero, centeredOut)

        val centeredFit = ReaderLayout.clampPanOffset(
            offset = Offset(40f, 40f),
            scale = 1.0f,
            viewportW = 1000f,
            viewportH = 2000f,
            fittedW = 1000f,
            fittedH = 1414f,
        )
        assertEquals(Offset.Zero, centeredFit)

        // When zoomed to 1.2x on a 1414px-tall page in 2000px viewport: 1414 * 1.2 = 1696.8 < 2000,
        // so Y stays centered at 0 while X can pan by (1200 - 1000) / 2 = 100px.
        val partialPan = ReaderLayout.clampPanOffset(
            offset = Offset(250f, 150f),
            scale = 1.2f,
            viewportW = 1000f,
            viewportH = 2000f,
            fittedW = 1000f,
            fittedH = 1414f,
        )
        assertEquals(100f, partialPan.x, 0.01f)
        assertEquals(0f, partialPan.y, 0.01f)
    }

    @Test
    fun decideCurlOutcome_handlesForwardBackwardCancelAndBoundaries() {
        // First page cannot turn backward.
        assertEquals(0, ReaderLayout.decideCurlOutcome(-0.6f, 1200f, currentIndex = 0, totalCount = 5))
        // Last page cannot turn forward.
        assertEquals(0, ReaderLayout.decideCurlOutcome(0.6f, -1200f, currentIndex = 4, totalCount = 5))
        // Threshold completion forward & backward.
        assertEquals(1, ReaderLayout.decideCurlOutcome(0.35f, 0f, currentIndex = 1, totalCount = 5))
        assertEquals(-1, ReaderLayout.decideCurlOutcome(-0.35f, 0f, currentIndex = 1, totalCount = 5))
        // Insufficient swipe cancels.
        assertEquals(0, ReaderLayout.decideCurlOutcome(0.15f, -100f, currentIndex = 1, totalCount = 5))
        // Fast flick completes.
        assertEquals(1, ReaderLayout.decideCurlOutcome(0.10f, -1000f, currentIndex = 1, totalCount = 5))
        assertEquals(-1, ReaderLayout.decideCurlOutcome(-0.10f, 1000f, currentIndex = 1, totalCount = 5))
    }
}
