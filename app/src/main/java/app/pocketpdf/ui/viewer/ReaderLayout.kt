package app.pocketpdf.ui.viewer

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

data class ReadingProgress(
    val firstPage: Int,
    val lastPage: Int,
    val totalPages: Int,
    val percentage: Int,
    val fraction: Float,
) {
    /** Compact human-readable progress string, e.g. `"2–3 / 10 · 30%"` or `"4 / 10 · 40%"`. */
    fun formatLabel(): String {
        if (totalPages <= 0) return "0 / 0 · 0%"
        val pagePart = if (firstPage == lastPage) {
            "${firstPage + 1}"
        } else {
            "${firstPage + 1}–${lastPage + 1}"
        }
        return "$pagePart / $totalPages · $percentage%"
    }
}

data class FittedBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Pure layout, spread, progress, zoom-bounds, and page-curl decision helpers for the PDF reader.
 * Kept free of Android framework state so every rule can be verified with fast unit tests.
 */
object ReaderLayout {

    const val MIN_ZOOM = 0.25f
    const val MAX_ZOOM = 5.0f
    const val DOUBLE_TAP_ZOOM = 2.5f
    const val ZOOM_THRESHOLD = 1.02f

    /**
     * Two-page layout is only enabled when the user wants it, the document has at least 2 pages,
     * and the viewport is wide enough that side-by-side pages stay readable (landscape or tablet).
     */
    fun shouldUseTwoPageLayout(
        twoPageEnabled: Boolean,
        pageCount: Int,
        screenWidthDp: Int,
        isLandscape: Boolean,
    ): Boolean {
        if (!twoPageEnabled || pageCount <= 1) return false
        return screenWidthDp >= 560 || (isLandscape && screenWidthDp >= 480)
    }

    /**
     * Groups 0-based page indexes into display spreads.
     * In two-page mode, page 0 (the cover/first page) is displayed solo, then subsequent pages
     * are paired `(1..2)`, `(3..4)`, …, keeping odd final pages within document boundaries.
     */
    fun buildSpreads(pageCount: Int, twoPageActive: Boolean): List<IntRange> {
        if (pageCount <= 0) return emptyList()
        if (!twoPageActive || pageCount == 1) {
            return (0 until pageCount).map { it..it }
        }
        val spreads = ArrayList<IntRange>((pageCount + 1) / 2 + 1)
        spreads.add(0..0)
        var i = 1
        while (i < pageCount) {
            val end = (i + 1).coerceAtMost(pageCount - 1)
            spreads.add(i..end)
            i += 2
        }
        return spreads
    }

    /** Maps a 0-based real page index to the spread index that contains it. */
    fun spreadIndexForPage(pageIndex: Int, pageCount: Int, twoPageActive: Boolean): Int {
        if (pageCount <= 0) return 0
        val p = pageIndex.coerceIn(0, pageCount - 1)
        if (!twoPageActive || pageCount == 1) return p
        return if (p == 0) 0 else 1 + (p - 1) / 2
    }

    /** Computes accurate reading progress for the currently visible spread. */
    fun progressForSpread(spreadIndex: Int, pageCount: Int, twoPageActive: Boolean): ReadingProgress {
        if (pageCount <= 0) return ReadingProgress(0, 0, 0, 0, 0f)
        val spreads = buildSpreads(pageCount, twoPageActive)
        val range = spreads[spreadIndex.coerceIn(0, spreads.lastIndex)]
        val reached = range.last + 1
        val fraction = (reached.toFloat() / pageCount.toFloat()).coerceIn(0f, 1f)
        val percentage = ((reached * 100) / pageCount).coerceIn(0, 100)
        return ReadingProgress(
            firstPage = range.first,
            lastPage = range.last,
            totalPages = pageCount,
            percentage = percentage,
            fraction = fraction,
        )
    }

    /** Computes the fitted content rectangle inside a viewport (`ContentScale.Fit`). */
    fun computeFittedBounds(
        viewportW: Float,
        viewportH: Float,
        contentW: Float,
        contentH: Float,
        paddingPx: Float = 0f,
    ): FittedBounds {
        val availW = (viewportW - 2f * paddingPx).coerceAtLeast(1f)
        val availH = (viewportH - 2f * paddingPx).coerceAtLeast(1f)
        val cw = contentW.coerceAtLeast(1f)
        val ch = contentH.coerceAtLeast(1f)
        val scale = minOf(availW / cw, availH / ch)
        val w = cw * scale
        val h = ch * scale
        val left = (viewportW - w) / 2f
        val top = (viewportH - h) / 2f
        return FittedBounds(left, top, w, h)
    }

    /**
     * Clamps pan translation so zoomed-in content stays within the viewport edges and any axis
     * smaller than the viewport (including all zoom-outs <= 1.0×) remains strictly centered at 0.
     */
    fun clampPanOffset(
        offset: Offset,
        scale: Float,
        viewportW: Float,
        viewportH: Float,
        fittedW: Float,
        fittedH: Float,
    ): Offset {
        if (scale <= ZOOM_THRESHOLD || viewportW <= 0f || viewportH <= 0f) {
            return Offset.Zero
        }
        val maxX = ((fittedW * scale - viewportW) / 2f).coerceAtLeast(0f)
        val maxY = ((fittedH * scale - viewportH) / 2f).coerceAtLeast(0f)
        return Offset(
            x = if (maxX == 0f) 0f else offset.x.coerceIn(-maxX, maxX),
            y = if (maxY == 0f) 0f else offset.y.coerceIn(-maxY, maxY),
        )
    }

    /**
     * Decides the outcome of a 3D page-curl drag release:
     * `+1` = complete forward turn, `-1` = complete backward turn, `0` = cancel & snap back.
     */
    fun decideCurlOutcome(
        progress: Float,
        velocityX: Float,
        currentIndex: Int,
        totalCount: Int,
        progressThreshold: Float = 0.25f,
        velocityThreshold: Float = 750f,
    ): Int {
        if (totalCount <= 1) return 0
        val canForward = currentIndex < totalCount - 1
        val canBackward = currentIndex > 0

        // Note: swiping left gives negative velocityX and positive progress.
        if (canForward && (progress > progressThreshold || (progress > 0.04f && velocityX < -velocityThreshold))) {
            return 1
        }
        if (canBackward && (progress < -progressThreshold || (progress < -0.04f && velocityX > velocityThreshold))) {
            return -1
        }
        return 0
    }

    /** True when the current zoom differs enough from 1.0× to warrant a reset on double-tap. */
    fun shouldResetOnDoubleTap(scale: Float): Boolean = abs(scale - 1f) > 0.05f
}
