package app.pocketpdf.engine.scan

/** Plain-array image maths (no Android types), shared by page detection and the filters. */
object GrayOps {

    fun toGray(argb: IntArray): ByteArray {
        val out = ByteArray(argb.size)
        for (i in argb.indices) {
            val c = argb[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            out[i] = ((r * 299 + g * 587 + b * 114) / 1000).toByte()
        }
        return out
    }

    /** Mean filter over a (2r+1) square window, edges clamped. Values are 0..255 stored in bytes. */
    fun boxBlur(src: ByteArray, w: Int, h: Int, r: Int): ByteArray {
        if (r <= 0) return src.copyOf()
        val tmp = IntArray(w * h)
        val win = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sum = 0
            for (k in -r..r) sum += src[row + k.coerceIn(0, w - 1)].toInt() and 0xFF
            for (x in 0 until w) {
                tmp[row + x] = sum
                val add = (x + r + 1).coerceAtMost(w - 1)
                val sub = (x - r).coerceAtLeast(0)
                sum += (src[row + add].toInt() and 0xFF) - (src[row + sub].toInt() and 0xFF)
            }
        }
        val out = ByteArray(w * h)
        val area = win * win
        for (x in 0 until w) {
            var sum = 0
            for (k in -r..r) sum += tmp[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = (sum / area).toByte()
                val add = (y + r + 1).coerceAtMost(h - 1)
                val sub = (y - r).coerceAtLeast(0)
                sum += tmp[add * w + x] - tmp[sub * w + x]
            }
        }
        return out
    }

    /** Otsu's threshold: pixels at or below the result are "dark", above are "light". */
    fun otsu(gray: ByteArray): Int {
        val hist = IntArray(256)
        for (b in gray) hist[b.toInt() and 0xFF]++
        val total = gray.size
        var sumAll = 0L
        for (i in 0 until 256) sumAll += i.toLong() * hist[i]
        var sumB = 0L
        var wB = 0
        var best = -1.0
        var threshold = 127
        for (t in 0 until 256) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t.toLong() * hist[t]
            val mB = sumB.toDouble() / wB
            val mF = (sumAll - sumB).toDouble() / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                threshold = t
            }
        }
        return threshold
    }
}
