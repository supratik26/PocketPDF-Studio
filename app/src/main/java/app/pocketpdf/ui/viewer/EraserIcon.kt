package app.pocketpdf.ui.viewer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Tilted eraser block (sleeve + rubber) over a baseline; tinted by the caller. */
val EraserIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Eraser",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // sleeve (lower-left half)
            moveTo(4.5f, 13.5f)
            lineTo(8f, 10f)
            lineTo(14.5f, 16.5f)
            lineTo(11f, 20f)
            close()
            // rubber (upper-right half)
            moveTo(9f, 9f)
            lineTo(14.5f, 3.5f)
            lineTo(21f, 10f)
            lineTo(15.5f, 15.5f)
            close()
            // baseline
            moveTo(3f, 20.5f)
            lineTo(8.5f, 20.5f)
            lineTo(8.5f, 22f)
            lineTo(3f, 22f)
            close()
        }
    }.build()
}
