package app.pocketpdf.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class FormattersTest {

    @Test
    fun fileSize_bytesAndKilobytes() {
        assertEquals("0 B", Formatters.fileSize(0))
        assertEquals("1023 B", Formatters.fileSize(1023))
        assertEquals("1 KB", Formatters.fileSize(1024))
        assertEquals("2 KB", Formatters.fileSize(1536))
        assertEquals("1023 KB", Formatters.fileSize(1023L * 1024))
    }

    @Test
    fun fileSize_megabytesAndGigabytes() {
        assertEquals("1.0 MB", Formatters.fileSize(1024L * 1024))
        assertEquals("5.0 MB", Formatters.fileSize(5L * 1024 * 1024))
        assertEquals("1.0 GB", Formatters.fileSize(1024L * 1024 * 1024))
    }

    @Test
    fun fileSize_neverShows1024OfAUnit() {
        assertEquals("1.0 MB", Formatters.fileSize(1024L * 1024 - 1))
        assertEquals("1.0 GB", Formatters.fileSize(1024L * 1024 * 1024 - 1))
    }

    @Test
    fun pageFileName_isFourDigitsFromOne() {
        assertEquals("page_0001.jpg", Formatters.pageFileName(1))
        assertEquals("page_0012.jpg", Formatters.pageFileName(12))
        assertEquals("page_1000.jpg", Formatters.pageFileName(1000))
    }

    @Test
    fun pagesLabel_singularAndPlural() {
        assertEquals("1 page", Formatters.pagesLabel(1))
        assertEquals("3 pages", Formatters.pagesLabel(3))
    }

    @Test
    fun defaultTitle_usesPrefixAndDate() {
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals("Scan 1 Jan 1970 00.00", Formatters.defaultTitle(0L, utc, Locale.US))
        assertEquals("Sample 1 Jan 1970 00.00", Formatters.defaultTitle(0L, utc, Locale.US, "Sample"))
    }

    @Test
    fun trashDaysLeft_roundsUpAndNeverGoesNegative() {
        val day = 24L * 60 * 60 * 1000
        assertEquals(30, Formatters.trashDaysLeft(deletedAt = 0, now = 0))
        assertEquals(1, Formatters.trashDaysLeft(deletedAt = 0, now = 29 * day + day / 2))
        assertEquals(0, Formatters.trashDaysLeft(deletedAt = 0, now = 30 * day))
        assertEquals(0, Formatters.trashDaysLeft(deletedAt = 0, now = 45 * day))
    }

    @Test
    fun trashLabel_readsNaturally() {
        assertEquals("Deletes today", Formatters.trashLabel(0))
        assertEquals("Deletes in 1 day", Formatters.trashLabel(1))
        assertEquals("Deletes in 12 days", Formatters.trashLabel(12))
    }
}
