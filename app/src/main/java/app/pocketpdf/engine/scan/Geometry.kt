package app.pocketpdf.engine.scan

/** A point in normalised image coordinates: 0..1 across and down. */
data class Pt(val x: Float, val y: Float)

/** Four page corners, in reading order, normalised to the image (0..1). */
data class Quad(val tl: Pt, val tr: Pt, val br: Pt, val bl: Pt) {

    fun toArray(): FloatArray = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)

    fun withCorner(index: Int, p: Pt): Quad = when (index) {
        0 -> copy(tl = p)
        1 -> copy(tr = p)
        2 -> copy(br = p)
        else -> copy(bl = p)
    }

    fun corner(index: Int): Pt = when (index) {
        0 -> tl
        1 -> tr
        2 -> br
        else -> bl
    }

    /** Largest corner movement between two quads, as a fraction of the image. */
    fun maxDelta(other: Quad): Float {
        var m = 0f
        for (i in 0 until 4) {
            val a = corner(i)
            val b = other.corner(i)
            val d = maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y))
            if (d > m) m = d
        }
        return m
    }

    companion object {
        fun fullFrame(inset: Float = 0.03f) = Quad(
            Pt(inset, inset),
            Pt(1f - inset, inset),
            Pt(1f - inset, 1f - inset),
            Pt(inset, 1f - inset),
        )

        fun fromArray(a: FloatArray) = Quad(Pt(a[0], a[1]), Pt(a[2], a[3]), Pt(a[4], a[5]), Pt(a[6], a[7]))
    }
}
