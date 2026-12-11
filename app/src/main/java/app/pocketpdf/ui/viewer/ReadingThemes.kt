package app.pocketpdf.ui.viewer

import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import app.pocketpdf.core.ReadingTheme

/**
 * Pure non-destructive display filters and reader backdrop colours for [ReadingTheme].
 * Original PDF files on disk are never modified.
 */
object ReadingThemes {

    /**
     * Returns the 4×5 RGBA colour matrix for [theme], or `null` for [ReadingTheme.Original].
     *
     * - [ReadingTheme.Sepia]: warm parchment tones with dark brown ink while preserving diagram hues.
     * - [ReadingTheme.Dark]: hue-preserving smart invert so paper becomes soft dark charcoal (#161616),
     *   black text becomes crisp off-white (#E2E2E2), and coloured highlights/links keep their hue.
     * - [ReadingTheme.WarmPaper]: subtle eye-comfort cream tint (#FAF3E2).
     */
    fun matrixValues(theme: ReadingTheme): FloatArray? = when (theme) {
        ReadingTheme.Original -> null
        ReadingTheme.Sepia -> floatArrayOf(
            0.78f, 0f, 0f, 0f, 42f,
            0f, 0.77f, 0f, 0f, 32f,
            0f, 0f, 0.70f, 0f, 20f,
            0f, 0f, 0f, 1f, 0f,
        )
        ReadingTheme.Dark -> floatArrayOf(
            0.459f, -1.144f, -0.115f, 0f, 226f,
            -0.341f, -0.344f, -0.115f, 0f, 226f,
            -0.341f, -1.144f, 0.685f, 0f, 226f,
            0f, 0f, 0f, 1f, 0f,
        )
        ReadingTheme.WarmPaper -> floatArrayOf(
            0.91f, 0f, 0f, 0f, 18f,
            0f, 0.89f, 0f, 0f, 16f,
            0f, 0f, 0.83f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Hardware-accelerated Compose [ColorFilter] for `AsyncImage` and `Canvas.drawImage`. */
    fun composeColorFilter(theme: ReadingTheme): ColorFilter? =
        matrixValues(theme)?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }

    /** Native Android [ColorMatrixColorFilter] for `android.graphics.Canvas.drawBitmapMesh`. */
    fun nativeColorFilter(theme: ReadingTheme): ColorMatrixColorFilter? =
        matrixValues(theme)?.let { ColorMatrixColorFilter(AndroidColorMatrix(it)) }

    /** Reader viewport backdrop colour behind letterboxed pages, or `null` to use app theme background. */
    fun backdropColor(theme: ReadingTheme): Color? = when (theme) {
        ReadingTheme.Original -> null
        ReadingTheme.Sepia -> Color(0xFFE4D8C1)
        ReadingTheme.Dark -> Color(0xFF101215)
        ReadingTheme.WarmPaper -> Color(0xFFEDE4D2)
    }

    /** Unfiltered base colour of the paper back face shown during a 3D page curl. */
    fun curlBackPaperColor(theme: ReadingTheme): Int = when (theme) {
        ReadingTheme.Original -> 0xFFF3F3F0.toInt()
        ReadingTheme.Sepia -> 0xFFE5D4B2.toInt()
        ReadingTheme.Dark -> 0xFF23272D.toInt()
        ReadingTheme.WarmPaper -> 0xFFEEE3CD.toInt()
    }

    /** Swatch colour shown in the theme selector UI. */
    fun swatchColor(theme: ReadingTheme): Color = when (theme) {
        ReadingTheme.Original -> Color.White
        ReadingTheme.Sepia -> Color(0xFFF1E4C6)
        ReadingTheme.Dark -> Color(0xFF1C2026)
        ReadingTheme.WarmPaper -> Color(0xFFFAF3E2)
    }

    /** Text preview colour inside the theme selector swatch. */
    fun swatchTextColor(theme: ReadingTheme): Color = when (theme) {
        ReadingTheme.Original -> Color(0xFF1A1F24)
        ReadingTheme.Sepia -> Color(0xFF3E2D1A)
        ReadingTheme.Dark -> Color(0xFFE2E5E9)
        ReadingTheme.WarmPaper -> Color(0xFF26211B)
    }
}
