package app.pocketpdf.ui.viewer

import app.pocketpdf.core.ReadingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingThemesTest {

    @Test
    fun originalThemeHasNoMatrixOrCustomBackdrop() {
        assertNull(ReadingThemes.matrixValues(ReadingTheme.Original))
        assertNull(ReadingThemes.backdropColor(ReadingTheme.Original))
    }

    @Test
    fun nonOriginalThemesProvideValid20ElementMatrices() {
        for (theme in listOf(ReadingTheme.Sepia, ReadingTheme.Dark, ReadingTheme.WarmPaper)) {
            val matrix = ReadingThemes.matrixValues(theme)
            assertNotNull(matrix)
            assertEquals(20, matrix!!.size)
            assertNotNull(ReadingThemes.backdropColor(theme))
        }
    }

    @Test
    fun darkThemeMapsWhiteToDarkAndBlackToLightPreservingNeutralBalance() {
        val m = ReadingThemes.matrixValues(ReadingTheme.Dark)!!
        fun transform(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
            val outR = m[0] * r + m[1] * g + m[2] * b + m[4]
            val outG = m[5] * r + m[6] * g + m[7] * b + m[9]
            val outB = m[10] * r + m[11] * g + m[12] * b + m[14]
            return Triple(outR, outG, outB)
        }

        val whiteOut = transform(255f, 255f, 255f)
        assertTrue(whiteOut.first < 40f && whiteOut.second < 40f && whiteOut.third < 40f)
        assertEquals(whiteOut.first, whiteOut.second, 1f)
        assertEquals(whiteOut.second, whiteOut.third, 1f)

        val blackOut = transform(0f, 0f, 0f)
        assertTrue(blackOut.first > 200f && blackOut.second > 200f && blackOut.third > 200f)
        assertEquals(blackOut.first, blackOut.second, 1f)
    }
}
