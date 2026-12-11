package app.pocketpdf.engine.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalPdfSupportTest {

    @Test
    fun isSupportedScheme_acceptsContentAndFileOnly() {
        assertTrue(ExternalPdfSupport.isSupportedScheme("content"))
        assertTrue(ExternalPdfSupport.isSupportedScheme("CONTENT"))
        assertTrue(ExternalPdfSupport.isSupportedScheme("file"))
        assertTrue(ExternalPdfSupport.isSupportedScheme("FILE"))
        assertFalse(ExternalPdfSupport.isSupportedScheme("http"))
        assertFalse(ExternalPdfSupport.isSupportedScheme("https"))
        assertFalse(ExternalPdfSupport.isSupportedScheme(null))
        assertFalse(ExternalPdfSupport.isSupportedScheme(""))
    }

    @Test
    fun cleanDocumentTitle_handlesSpacesSpecialCharsAndPaths() {
        assertEquals("Invoice 2026 (Final)", ExternalPdfSupport.cleanDocumentTitle("Invoice 2026 (Final).pdf"))
        assertEquals("Report #1 - Draft", ExternalPdfSupport.cleanDocumentTitle("/external_files/WhatsApp/Report #1 - Draft.PDF"))
        assertEquals("Untitled", ExternalPdfSupport.cleanDocumentTitle("Untitled"))
        assertEquals("PDF Document", ExternalPdfSupport.cleanDocumentTitle(".pdf"))
        assertEquals("PDF Document", ExternalPdfSupport.cleanDocumentTitle("   "))
        assertEquals("PDF Document", ExternalPdfSupport.cleanDocumentTitle(null))
    }

    @Test
    fun hasPdfSignature_validatesHeaderWithinLeadingBytes() {
        assertTrue(ExternalPdfSupport.hasPdfSignature("%PDF-1.7\n...".encodeToByteArray()))
        assertTrue(ExternalPdfSupport.hasPdfSignature("   \n%PDF-1.4\n".encodeToByteArray()))
        assertFalse(ExternalPdfSupport.hasPdfSignature("<html>not a pdf</html>".encodeToByteArray()))
        assertFalse(ExternalPdfSupport.hasPdfSignature(byteArrayOf()))
        assertFalse(ExternalPdfSupport.hasPdfSignature("%PDF".encodeToByteArray()))
    }
}
