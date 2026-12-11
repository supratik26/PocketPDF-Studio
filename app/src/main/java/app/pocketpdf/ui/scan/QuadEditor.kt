package app.pocketpdf.ui.scan

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pocketpdf.engine.scan.Pt
import app.pocketpdf.engine.scan.Quad

/** Where an image of size bw x bh lands when fitted into a w x h area with a margin. */
private class Fit(val left: Float, val top: Float, val width: Float, val height: Float)

private fun fit(w: Float, h: Float, bw: Int, bh: Int, margin: Float): Fit {
    val availW = (w - 2 * margin).coerceAtLeast(1f)
    val availH = (h - 2 * margin).coerceAtLeast(1f)
    val scale = minOf(availW / bw, availH / bh)
    val fw = bw * scale
    val fh = bh * scale
    return Fit((w - fw) / 2f, (h - fh) / 2f, fw, fh)
}

/** The photo with four draggable corner handles, so a missed auto-crop is a ten-second fix. */
@Composable
fun QuadEditor(
    bitmap: Bitmap,
    quad: Quad,
    onQuadChange: (Quad) -> Unit,
    modifier: Modifier = Modifier,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var dragging by remember { mutableIntStateOf(-1) }
    val currentQuad by rememberUpdatedState(quad)
    val currentChange by rememberUpdatedState(onQuadChange)
    val accent = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(bitmap) {
                val margin = 24.dp.toPx()
                val reach = 56.dp.toPx()
                detectDragGestures(
                    onDragStart = { start ->
                        val f = fit(size.width.toFloat(), size.height.toFloat(), bitmap.width, bitmap.height, margin)
                        var best = -1
                        var bestDistance = reach
                        for (i in 0 until 4) {
                            val c = currentQuad.corner(i)
                            val p = Offset(f.left + c.x * f.width, f.top + c.y * f.height)
                            val d = (p - start).getDistance()
                            if (d < bestDistance) {
                                bestDistance = d
                                best = i
                            }
                        }
                        dragging = best
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val index = dragging
                        if (index >= 0) {
                            val f = fit(size.width.toFloat(), size.height.toFloat(), bitmap.width, bitmap.height, margin)
                            val nx = ((change.position.x - f.left) / f.width).coerceIn(0f, 1f)
                            val ny = ((change.position.y - f.top) / f.height).coerceIn(0f, 1f)
                            currentChange(currentQuad.withCorner(index, Pt(nx, ny)))
                        }
                    },
                    onDragEnd = { dragging = -1 },
                    onDragCancel = { dragging = -1 },
                )
            },
    ) {
        val f = fit(size.width, size.height, bitmap.width, bitmap.height, 24.dp.toPx())
        drawImage(
            image = image,
            dstOffset = IntOffset(f.left.toInt(), f.top.toInt()),
            dstSize = IntSize(f.width.toInt().coerceAtLeast(1), f.height.toInt().coerceAtLeast(1)),
        )
        val pts = (0 until 4).map {
            val c = quad.corner(it)
            Offset(f.left + c.x * f.width, f.top + c.y * f.height)
        }
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until 4) lineTo(pts[i].x, pts[i].y)
            close()
        }
        drawPath(path, accent.copy(alpha = 0.18f))
        drawPath(path, accent, style = Stroke(width = 3.dp.toPx()))
        for ((i, p) in pts.withIndex()) {
            drawCircle(Color.White, radius = 15.dp.toPx(), center = p)
            drawCircle(if (i == dragging) Color(0xFFF5A524) else accent, radius = 11.dp.toPx(), center = p)
        }
    }
}
