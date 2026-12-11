package app.pocketpdf.engine.scan

/**
 * Finds the sheet of paper in a photo without any native library.
 *
 * Steps: grayscale, blur, Otsu threshold, then for both polarities (paper lighter or darker than
 * the table) take the biggest connected blob, reject it if it is really the background, and read
 * the four corners from its convex hull. The best-scoring blob wins. If nothing convincing is
 * found it returns null and the caller falls back to the whole frame; the scanner always lets
 * you drag the corners by hand.
 */
object PageDetector {

    private const val MIN_COVERAGE = 0.15
    private const val MAX_COVERAGE = 0.97
    private const val MIN_RECT_SCORE = 0.80

    private class Candidate(val quad: Quad, val score: Double)

    private class P(val x: Int, val y: Int)

    /** [argb] holds w*h packed pixels. The result is normalised to 0..1, or null if no page found. */
    fun detect(argb: IntArray, w: Int, h: Int): Quad? {
        if (w < 32 || h < 32 || argb.size < w * h) return null
        val gray = GrayOps.toGray(argb)
        val blurred = GrayOps.boxBlur(gray, w, h, maxOf(2, minOf(w, h) / 80))
        val threshold = GrayOps.otsu(blurred)
        var best: Candidate? = null
        for (bright in booleanArrayOf(true, false)) {
            val c = candidate(blurred, w, h, threshold, bright) ?: continue
            val current = best
            if (current == null || c.score > current.score) best = c
        }
        return best?.quad
    }

    private fun candidate(gray: ByteArray, w: Int, h: Int, threshold: Int, bright: Boolean): Candidate? {
        val n = w * h
        val mask = BooleanArray(n)
        for (i in 0 until n) {
            val v = gray[i].toInt() and 0xFF
            mask[i] = if (bright) v > threshold else v <= threshold
        }

        // Largest 4-connected blob, by flood fill with an explicit queue.
        val labels = IntArray(n)
        val queue = IntArray(n)
        var bestLabel = 0
        var bestSize = 0
        var label = 0
        for (start in 0 until n) {
            if (!mask[start] || labels[start] != 0) continue
            label++
            var head = 0
            var tail = 0
            queue[tail++] = start
            labels[start] = label
            while (head < tail) {
                val p = queue[head++]
                val x = p % w
                val y = p / w
                if (x > 0) {
                    val q = p - 1
                    if (mask[q] && labels[q] == 0) {
                        labels[q] = label
                        queue[tail++] = q
                    }
                }
                if (x < w - 1) {
                    val q = p + 1
                    if (mask[q] && labels[q] == 0) {
                        labels[q] = label
                        queue[tail++] = q
                    }
                }
                if (y > 0) {
                    val q = p - w
                    if (mask[q] && labels[q] == 0) {
                        labels[q] = label
                        queue[tail++] = q
                    }
                }
                if (y < h - 1) {
                    val q = p + w
                    if (mask[q] && labels[q] == 0) {
                        labels[q] = label
                        queue[tail++] = q
                    }
                }
            }
            if (tail > bestSize) {
                bestSize = tail
                bestLabel = label
            }
        }
        if (bestLabel == 0 || bestSize < MIN_COVERAGE * 0.7 * n) return null

        // Leftmost and rightmost blob pixel on every row; their hull is the blob's hull.
        val left = IntArray(h) { -1 }
        val right = IntArray(h) { -1 }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (labels[row + x] == bestLabel) {
                    if (left[y] < 0) left[y] = x
                    right[y] = x
                }
            }
        }
        var touches = 0
        if (left[0] >= 0) touches++
        if (left[h - 1] >= 0) touches++
        if ((0 until h).any { left[it] == 0 }) touches++
        if ((0 until h).any { right[it] == w - 1 }) touches++
        if (touches >= 3) return null // that blob is the background, not the page

        val points = ArrayList<P>()
        for (y in 0 until h) {
            if (left[y] >= 0) {
                points.add(P(left[y], y))
                if (right[y] != left[y]) points.add(P(right[y], y))
            }
        }
        if (points.size < 3) return null
        val hull = convexHull(points)
        if (hull.size < 3) return null

        val hullArea = polygonArea(hull)
        val coverage = hullArea / n
        if (coverage < MIN_COVERAGE || coverage > MAX_COVERAGE) return null

        var tl = hull[0]
        var br = hull[0]
        var tr = hull[0]
        var bl = hull[0]
        for (p in hull) {
            if (p.x + p.y < tl.x + tl.y) tl = p
            if (p.x + p.y > br.x + br.y) br = p
            if (p.x - p.y > tr.x - tr.y) tr = p
            if (p.x - p.y < bl.x - bl.y) bl = p
        }
        val quadPts = listOf(tl, tr, br, bl)
        if (!isConvex(quadPts)) return null
        val quadArea = polygonArea(quadPts)
        if (quadArea <= 0.0) return null
        val rectScore = minOf(hullArea, quadArea) / maxOf(hullArea, quadArea)
        if (rectScore < MIN_RECT_SCORE) return null

        val fw = w.toFloat()
        val fh = h.toFloat()
        val quad = Quad(
            Pt(tl.x / fw, tl.y / fh),
            Pt((tr.x + 1) / fw, tr.y / fh),
            Pt((br.x + 1) / fw, (br.y + 1) / fh),
            Pt(bl.x / fw, (bl.y + 1) / fh),
        )
        return Candidate(quad, coverage * rectScore)
    }

    private fun cross(o: P, a: P, b: P): Long =
        (a.x - o.x).toLong() * (b.y - o.y) - (a.y - o.y).toLong() * (b.x - o.x)

    /** Andrew's monotone chain. */
    private fun convexHull(input: List<P>): List<P> {
        val pts = input.sortedWith(compareBy<P>({ it.x }, { it.y }))
        val lower = ArrayList<P>()
        for (p in pts) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(p)
        }
        val upper = ArrayList<P>()
        for (p in pts.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(p)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    private fun polygonArea(poly: List<P>): Double {
        var sum = 0L
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            sum += a.x.toLong() * b.y - b.x.toLong() * a.y
        }
        return kotlin.math.abs(sum) / 2.0
    }

    private fun isConvex(poly: List<P>): Boolean {
        var sign = 0
        for (i in poly.indices) {
            val c = cross(poly[i], poly[(i + 1) % poly.size], poly[(i + 2) % poly.size])
            val s = if (c > 0) 1 else if (c < 0) -1 else 0
            if (s == 0) return false
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }
}
