package app.pocketpdf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageRangesTest {

    @Test
    fun parsesSinglePagesAndRanges() {
        assertEquals(listOf(1..3, 5..5, 8..10), PageRanges.parse("1-3, 5, 8-10", 10))
    }

    @Test
    fun openEndedRangeRunsToTheLastPage() {
        assertEquals(listOf(4..12), PageRanges.parse("4-", 12))
    }

    @Test
    fun rejectsOutOfRangeBackwardsAndGarbage() {
        assertNull(PageRanges.parse("0", 5))
        assertNull(PageRanges.parse("6", 5))
        assertNull(PageRanges.parse("4-2", 5))
        assertNull(PageRanges.parse("a-b", 5))
        assertNull(PageRanges.parse("", 5))
        assertNull(PageRanges.parse("1-3", 0))
    }

    @Test
    fun indexesAreZeroBasedAndKeepTheWrittenOrder() {
        assertEquals(listOf(4, 0, 1), PageRanges.indexes(listOf(5..5, 1..2)))
    }

    @Test
    fun moveShiftsAnItemAndIgnoresBadIndexes() {
        assertEquals(listOf("b", "c", "a"), PageRanges.move(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("c", "a", "b"), PageRanges.move(listOf("a", "b", "c"), 2, 0))
        assertEquals(listOf("a", "b"), PageRanges.move(listOf("a", "b"), 0, 5))
    }
}
