package app.pocketpdf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrParsingTest {

    @Test
    fun upiCodeShowsPayeeIdAmountAndNote() {
        val info = QrParsing.describe("upi://pay?pa=shop@okbank&pn=Sharma%20Store&am=120.50&tn=Lunch&cu=INR")
        assertEquals(QrKind.Upi, info.kind)
        assertTrue(info.canOpen)
        assertEquals("Sharma Store", info.fields.first { it.first == "Payee" }.second)
        assertEquals("shop@okbank", info.fields.first { it.first == "UPI ID" }.second)
        assertEquals("₹120.50", info.fields.first { it.first == "Amount" }.second)
        assertEquals("Lunch", info.fields.first { it.first == "Note" }.second)
    }

    @Test
    fun linksAreRecognisedAndCanBeOpened() {
        val info = QrParsing.describe("  https://example.com/a?b=c ")
        assertEquals(QrKind.Url, info.kind)
        assertTrue(info.canOpen)
    }

    @Test
    fun wifiCodeIsParsedWithEscapes() {
        val info = QrParsing.describe("WIFI:T:WPA;S:Home\\;Net;P:pass123;;")
        assertEquals(QrKind.Wifi, info.kind)
        assertEquals("Home;Net", info.fields.first { it.first == "Network" }.second)
        assertEquals("pass123", info.fields.first { it.first == "Password" }.second)
        assertFalse(info.canOpen)
    }

    @Test
    fun plainTextFallsThrough() {
        val info = QrParsing.describe("hello")
        assertEquals(QrKind.Text, info.kind)
        assertFalse(info.canOpen)
    }

    @Test
    fun queryParsingDecodesAndLowercasesKeys() {
        val q = QrParsing.queryOf("upi://pay?PA=a%40b&tn=hi+there")
        assertEquals("a@b", q["pa"])
        assertEquals("hi there", q["tn"])
    }
}
