package app.pocketpdf.engine.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import app.pocketpdf.core.BitmapUtils
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Detection, the perspective warp and the filters, glued to Android bitmaps. */
object ScanEngine {

    private const val DETECT_EDGE = 480

    /** Best-guess page corners for [bitmap]; falls back to the whole frame when none are found. */
    fun detectQuad(bitmap: Bitmap): Quad {
        val longest = maxOf(bitmap.width, bitmap.height)
        val scale = if (longest > DETECT_EDGE) DETECT_EDGE.toFloat() / longest else 1f
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val small = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
        val pixels = BitmapUtils.toPixels(small)
        if (small !== bitmap) small.recycle()
        return PageDetector.detect(pixels, w, h) ?: Quad.fullFrame()
    }

    /** Detection for the live preview: returns null when nothing convincing is in view. */
    fun detectQuadOrNull(bitmap: Bitmap): Quad? {
        val pixels = BitmapUtils.toPixels(bitmap)
        return PageDetector.detect(pixels, bitmap.width, bitmap.height)
    }

    /** Flattens the page inside [quad] into an upright rectangle of at most [maxEdge] px. */
    fun warp(src: Bitmap, quad: Quad, maxEdge: Int = 2400): Bitmap {
        val sw = src.width.toFloat()
        val sh = src.height.toFloat()
        val tlx = quad.tl.x * sw
        val tly = quad.tl.y * sh
        val trx = quad.tr.x * sw
        val try_ = quad.tr.y * sh
        val brx = quad.br.x * sw
        val bry = quad.br.y * sh
        val blx = quad.bl.x * sw
        val bly = quad.bl.y * sh

        val top = hypot((trx - tlx).toDouble(), (try_ - tly).toDouble())
        val bottom = hypot((brx - blx).toDouble(), (bry - bly).toDouble())
        val left = hypot((blx - tlx).toDouble(), (bly - tly).toDouble())
        val right = hypot((brx - trx).toDouble(), (bry - try_).toDouble())
        var outW = maxOf(top, bottom)
        var outH = maxOf(left, right)
        val longest = maxOf(outW, outH)
        if (longest > maxEdge) {
            val k = maxEdge / longest
            outW *= k
            outH *= k
        }
        val w = outW.roundToInt().coerceAtLeast(16)
        val h = outH.roundToInt().coerceAtLeast(16)

        val srcPts = floatArrayOf(tlx, tly, trx, try_, brx, bry, blx, bly)
        val dstPts = floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat())
        val matrix = Matrix()
        matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Applies rotation (multiples of 90) and then the filter. The input is left untouched. */
    fun finish(src: Bitmap, rotation: Int, filter: ScanFilter): Bitmap {
        val rotated = if (rotation % 360 != 0) BitmapUtils.rotate(src, rotation) else src
        if (filter == ScanFilter.Original) {
            return if (rotated === src) (src.copy(Bitmap.Config.ARGB_8888, false) ?: src) else rotated
        }
        val pixels = BitmapUtils.toPixels(rotated)
        val w = rotated.width
        val h = rotated.height
        if (rotated !== src) rotated.recycle()
        return BitmapUtils.fromPixels(PixelFilters.apply(filter, pixels, w, h), w, h)
    }
}
