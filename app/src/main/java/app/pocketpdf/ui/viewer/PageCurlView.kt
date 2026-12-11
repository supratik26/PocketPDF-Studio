package app.pocketpdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import app.pocketpdf.core.ReadingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MESH_COLS = 32
private const val MESH_ROWS = 8

/**
 * Physical-book-style 3D page-curl viewer supporting single-page and two-page spreads,
 * forward and backward drags with corner-angle tracking, snap-back cancellation, boundary
 * resistance on first/last pages, reading-theme colour filters, pinch-to-zoom (25%–500%),
 * pan when zoomed in, centering when zoomed out, and animated double-tap zoom reset.
 */
@Composable
fun PageCurlView(
    spreadRanges: List<IntRange>,
    loadPageFile: suspend (Int) -> File?,
    currentSpread: Int,
    reloadKey: Int,
    readingTheme: ReadingTheme,
    onSpreadChanged: (Int) -> Unit,
    onFlipComplete: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onScaleChanged: (Float) -> Unit = {},
    onTap: () -> Unit = {},
    resetTrigger: Int = 0,
    modifier: Modifier = Modifier,
) {
    if (spreadRanges.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No pages", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val scope = rememberCoroutineScope()
    val spreadCount = spreadRanges.size
    val safeCurrent = currentSpread.coerceIn(0, spreadCount - 1)

    // Sliding-window bitmap cache keyed by spread index; holds at most ~5 decoded spreads.
    val bitmapCache = remember { mutableStateMapOf<Int, Bitmap>() }
    var cacheEpoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(spreadRanges, reloadKey) {
        bitmapCache.clear()
        cacheEpoch++
    }

    LaunchedEffect(safeCurrent, cacheEpoch) {
        val requestEpoch = cacheEpoch
        val needed = listOf(safeCurrent, safeCurrent + 1, safeCurrent - 1, safeCurrent + 2)
            .filter { it in 0 until spreadCount }
        withContext(Dispatchers.IO) {
            for (idx in needed) {
                if (!bitmapCache.containsKey(idx)) {
                    val files = spreadRanges[idx].mapNotNull { pageIdx -> loadPageFile(pageIdx) }
                    val bmp = loadSpreadBitmap(files)
                    if (bmp != null) {
                        withContext(Dispatchers.Main) {
                            if (requestEpoch == cacheEpoch) {
                                bitmapCache[idx] = bmp
                            }
                        }
                    }
                }
            }
            val stale = bitmapCache.keys.filter { it < safeCurrent - 2 || it > safeCurrent + 2 }
            if (stale.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    if (requestEpoch == cacheEpoch) {
                        stale.forEach { bitmapCache.remove(it) }
                    }
                }
            }
        }
    }

    // ---- Synchronous zoom & pan state + animated reset -------------------------------------
    val padPx = 0f
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var zoomAnimJob by remember { mutableStateOf<Job?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    val currentBitmap = bitmapCache[safeCurrent]
    val nextBitmap = if (safeCurrent < spreadCount - 1) bitmapCache[safeCurrent + 1] else null
    val prevBitmap = if (safeCurrent > 0) bitmapCache[safeCurrent - 1] else null

    val isZoomedIn = scale > ReaderLayout.ZOOM_THRESHOLD

    LaunchedEffect(scale) {
        onZoomChanged(scale > ReaderLayout.ZOOM_THRESHOLD)
        onScaleChanged(scale)
    }

    fun animateZoomTo(targetScale: Float, targetOffset: Offset) {
        zoomAnimJob?.cancel()
        val startScale = scale
        val startOffset = offset
        zoomAnimJob = scope.launch {
            animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                scale = startScale + (targetScale - startScale) * t
                offset = Offset(
                    x = startOffset.x + (targetOffset.x - startOffset.x) * t,
                    y = startOffset.y + (targetOffset.y - startOffset.y) * t,
                )
            }
        }
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            animateZoomTo(1f, Offset.Zero)
        }
    }

    // ---- Synchronous 3D Curl state + animated completion/snap-back -------------------------
    var curlProgress by remember { mutableFloatStateOf(0f) }
    var curlAnimJob by remember { mutableStateOf<Job?>(null) }
    var dragYFraction by remember { mutableFloatStateOf(0.5f) }
    var isAnimatingTurn by remember { mutableStateOf(false) }

    LaunchedEffect(safeCurrent) {
        if (!isAnimatingTurn) {
            curlAnimJob?.cancel()
            curlProgress = 0f
        }
    }

    val latestSpread by rememberUpdatedState(safeCurrent)
    val latestCount by rememberUpdatedState(spreadCount)
    val latestOnSpreadChanged by rememberUpdatedState(onSpreadChanged)
    val latestOnFlipComplete by rememberUpdatedState(onFlipComplete)

    // Pinch-to-zoom + pan when zoomed in.
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        zoomAnimJob?.cancel()
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val cw = currentBitmap?.width?.toFloat() ?: vw
        val ch = currentBitmap?.height?.toFloat() ?: vh
        val fitted = ReaderLayout.computeFittedBounds(vw, vh, cw, ch, paddingPx = padPx)
        val newScale = (scale * zoomChange).coerceIn(ReaderLayout.MIN_ZOOM, ReaderLayout.MAX_ZOOM)
        val newOffset = ReaderLayout.clampPanOffset(
            offset = offset + panChange,
            scale = newScale,
            viewportW = vw,
            viewportH = vh,
            fittedW = fitted.width,
            fittedH = fitted.height,
        )
        scale = newScale
        offset = newOffset
    }

    // Double-tap zoom reset (or zoom in around tap point if at Fit-to-Page).
    val tapModifier = Modifier.pointerInput(currentBitmap, viewport) {
        detectTapGestures(
            onTap = { onTap() },
            onDoubleTap = { tap ->
                if (ReaderLayout.shouldResetOnDoubleTap(scale)) {
                    animateZoomTo(1f, Offset.Zero)
                } else {
                    val targetScale = ReaderLayout.DOUBLE_TAP_ZOOM
                    val vw = viewport.width.toFloat()
                    val vh = viewport.height.toFloat()
                    val cw = currentBitmap?.width?.toFloat() ?: vw
                    val ch = currentBitmap?.height?.toFloat() ?: vh
                    val fitted = ReaderLayout.computeFittedBounds(vw, vh, cw, ch, paddingPx = padPx)
                    val center = Offset(vw / 2f, vh / 2f)
                    val rawOffset = (center - tap) * (targetScale - 1f)
                    val clamped = ReaderLayout.clampPanOffset(rawOffset, targetScale, vw, vh, fitted.width, fitted.height)
                    animateZoomTo(targetScale, clamped)
                }
            },
        )
    }

    // 3D Curl horizontal drag gesture (active whenever not zoomed in).
    val curlGestureModifier = if (!isZoomedIn) {
        Modifier.pointerInput(safeCurrent, spreadCount) {
            val velocityTracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                    if (isAnimatingTurn) return@detectHorizontalDragGestures
                    curlAnimJob?.cancel()
                    velocityTracker.resetTracking()
                    dragYFraction = (startOffset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                },
                onDragEnd = {
                    if (isAnimatingTurn) return@detectHorizontalDragGestures
                    val vx = velocityTracker.calculateVelocity().x
                    val cur = latestSpread
                    val total = latestCount
                    val outcome = ReaderLayout.decideCurlOutcome(
                        progress = curlProgress,
                        velocityX = vx,
                        currentIndex = cur,
                        totalCount = total,
                    )
                    curlAnimJob?.cancel()
                    curlAnimJob = scope.launch {
                        isAnimatingTurn = true
                        try {
                            val start = curlProgress
                            when (outcome) {
                                1 -> {
                                    animate(start, 1f, animationSpec = tween(250)) { v, _ -> curlProgress = v }
                                    latestOnFlipComplete()
                                    latestOnSpreadChanged(cur + 1)
                                    curlProgress = 0f
                                }
                                -1 -> {
                                    animate(start, -1f, animationSpec = tween(250)) { v, _ -> curlProgress = v }
                                    latestOnFlipComplete()
                                    latestOnSpreadChanged(cur - 1)
                                    curlProgress = 0f
                                }
                                else -> {
                                    animate(start, 0f, animationSpec = tween(230)) { v, _ -> curlProgress = v }
                                }
                            }
                        } finally {
                            isAnimatingTurn = false
                        }
                    }
                },
                onDragCancel = {
                    if (isAnimatingTurn) return@detectHorizontalDragGestures
                    curlAnimJob?.cancel()
                    val start = curlProgress
                    curlAnimJob = scope.launch {
                        animate(start, 0f, animationSpec = tween(220)) { v, _ -> curlProgress = v }
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (isAnimatingTurn) return@detectHorizontalDragGestures
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    dragYFraction = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)

                    val widthPx = size.width.coerceAtLeast(1).toFloat()
                    val delta = -dragAmount / widthPx // swipe left → positive
                    val cur = latestSpread
                    val total = latestCount
                    val minBound = if (cur > 0) -1f else -0.045f
                    val maxBound = if (cur < total - 1) 1f else 0.045f
                    curlProgress = (curlProgress + delta).coerceIn(minBound, maxBound)
                },
            )
        }
    } else {
        Modifier
    }

    val meshRenderer = remember { CurlMeshRenderer() }
    val themeColorFilter = remember(readingTheme) { ReadingThemes.nativeColorFilter(readingTheme) }
    val backdrop = ReadingThemes.backdropColor(readingTheme)
    val backPaperColor = ReadingThemes.curlBackPaperColor(readingTheme)

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .then(tapModifier)
            .transformable(state = transformState, canPan = { scale > ReaderLayout.ZOOM_THRESHOLD })
            .then(curlGestureModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            if (backdrop != null) {
                drawRect(backdrop)
            }
            val p = curlProgress

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                if (p >= 0f) {
                    meshRenderer.drawTurn(
                        canvas = nc,
                        w = size.width,
                        h = size.height,
                        paddingPx = padPx,
                        topBitmap = currentBitmap,
                        underBitmap = nextBitmap,
                        t = p,
                        dragYFraction = dragYFraction,
                        colorFilter = themeColorFilter,
                        backPaperColor = backPaperColor,
                    )
                } else {
                    meshRenderer.drawTurn(
                        canvas = nc,
                        w = size.width,
                        h = size.height,
                        paddingPx = padPx,
                        topBitmap = prevBitmap,
                        underBitmap = currentBitmap,
                        t = (1f + p).coerceIn(0f, 1f),
                        dragYFraction = dragYFraction,
                        colorFilter = themeColorFilter,
                        backPaperColor = backPaperColor,
                    )
                }
            }
        }
    }
}

// ===========================================================================================
// 3D Page-Curl Mesh Renderer (zero per-frame heap churn)
// ===========================================================================================

private class CurlMeshRenderer {

    private val vertCount = (MESH_COLS + 1) * (MESH_ROWS + 1) * 2
    private val frontVerts = FloatArray(vertCount)
    private val backVerts = FloatArray(vertCount)

    private val rowFoldX = FloatArray(MESH_ROWS + 1)
    private val rowCrestX = FloatArray(MESH_ROWS + 1)
    private val rowCrestY = FloatArray(MESH_ROWS + 1)
    private val rowTipX = FloatArray(MESH_ROWS + 1)
    private val rowTipY = FloatArray(MESH_ROWS + 1)

    private val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val backPaperPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backBleedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val backPath = Path()
    private val underRect = RectF()
    private val flatRect = RectF()

    fun drawTurn(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        paddingPx: Float,
        topBitmap: Bitmap?,
        underBitmap: Bitmap?,
        t: Float,
        dragYFraction: Float,
        colorFilter: ColorMatrixColorFilter?,
        backPaperColor: Int,
    ) {
        pagePaint.colorFilter = colorFilter
        backBleedPaint.colorFilter = colorFilter
        backBleedPaint.alpha = 36

        if (underBitmap != null) {
            val ub = ReaderLayout.computeFittedBounds(
                w, h, underBitmap.width.toFloat(), underBitmap.height.toFloat(), paddingPx,
            )
            underRect.set(ub.left, ub.top, ub.left + ub.width, ub.top + ub.height)
            canvas.drawBitmap(underBitmap, null, underRect, pagePaint)
        }

        if (topBitmap == null || t >= 0.998f) return

        val tb = ReaderLayout.computeFittedBounds(
            w, h, topBitmap.width.toFloat(), topBitmap.height.toFloat(), paddingPx,
        )

        if (t <= 0.002f) {
            flatRect.set(tb.left, tb.top, tb.left + tb.width, tb.top + tb.height)
            canvas.drawBitmap(topBitmap, null, flatRect, pagePaint)
            return
        }

        val left = tb.left
        val top = tb.top
        val pw = tb.width
        val ph = tb.height
        val centerY = top + ph * 0.5f

        val tilt = ((dragYFraction - 0.5f) * 2f).coerceIn(-1f, 1f)
        val maxSkew = 0.18f * (1f - t)
        val radius = (pw * 0.13f * sin(t * PI).toFloat()).coerceIn(5f, pw * 0.14f)
        val quarterArc = (radius * PI * 0.5).toFloat()
        val halfArc = (radius * PI).toFloat()
        val perspDivisor = (pw * 3.1f).coerceAtLeast(1f)

        for (r in 0..MESH_ROWS) {
            val v = r.toFloat() / MESH_ROWS
            val dy = (v - 0.5f) * ph
            val uFold = (1f - t - (v - 0.5f) * tilt * maxSkew).coerceIn(0f, 1f)
            val foldX = left + uFold * pw
            val uCrest = (uFold + quarterArc / pw).coerceIn(uFold, 1f)
            val crestTheta = ((uCrest - uFold) * pw / radius).coerceIn(0f, (PI * 0.5).toFloat())
            val crestX = foldX + radius * sin(crestTheta)
            val crestZ = radius * (1f - cos(crestTheta))
            val crestY = centerY + dy * (1f + crestZ / perspDivisor)

            rowFoldX[r] = foldX
            rowCrestX[r] = crestX
            rowCrestY[r] = crestY

            var lastBackX = crestX
            var lastBackY = crestY

            for (c in 0..MESH_COLS) {
                val u = c.toFloat() / MESH_COLS
                val idx = (r * (MESH_COLS + 1) + c) * 2
                val s = (u - uFold) * pw

                if (s <= 0f) {
                    frontVerts[idx] = left + u * pw
                    frontVerts[idx + 1] = top + v * ph
                } else if (s <= quarterArc) {
                    val theta = s / radius
                    val z = radius * (1f - cos(theta))
                    val persp = 1f + z / perspDivisor
                    frontVerts[idx] = foldX + radius * sin(theta)
                    frontVerts[idx + 1] = centerY + dy * persp
                } else {
                    frontVerts[idx] = crestX
                    frontVerts[idx + 1] = crestY
                }

                if (u <= uCrest) {
                    backVerts[idx] = crestX
                    backVerts[idx + 1] = crestY
                } else if (s <= halfArc) {
                    val theta = s / radius
                    val z = radius * (1f - cos(theta))
                    val persp = 1f + z / perspDivisor
                    val bx = foldX + radius * sin(theta)
                    val by = centerY + dy * persp
                    backVerts[idx] = bx
                    backVerts[idx + 1] = by
                    lastBackX = bx
                    lastBackY = by
                } else {
                    val flatDist = s - halfArc
                    val z = (2f * radius * (1f - (flatDist / pw) * 0.35f)).coerceAtLeast(0f)
                    val persp = 1f + z / perspDivisor
                    val bx = foldX - flatDist
                    val by = centerY + dy * persp
                    backVerts[idx] = bx
                    backVerts[idx + 1] = by
                    lastBackX = bx
                    lastBackY = by
                }
            }
            rowTipX[r] = lastBackX
            rowTipY[r] = lastBackY
        }

        canvas.drawBitmapMesh(topBitmap, MESH_COLS, MESH_ROWS, frontVerts, 0, null, 0, pagePaint)

        val avgFoldX = rowFoldX[MESH_ROWS / 2]
        val avgCrestX = rowCrestX[MESH_ROWS / 2]
        val creaseW = (radius * 0.9f).coerceAtLeast(8f)
        shadowPaint.shader = LinearGradient(
            avgFoldX - creaseW, 0f,
            avgCrestX, 0f,
            intArrayOf(0x00000000, 0x26000000, 0x16FFFFFF),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.save()
        canvas.clipRect(left, top - 16f, avgCrestX + 2f, top + ph + 16f)
        canvas.drawRect(avgFoldX - creaseW, top - 16f, avgCrestX + 2f, top + ph + 16f, shadowPaint)
        canvas.restore()

        val castW = (radius * 1.4f).coerceAtLeast(12f)
        if (avgCrestX < left + pw) {
            shadowPaint.shader = LinearGradient(
                avgCrestX, 0f,
                avgCrestX + castW, 0f,
                intArrayOf(0x42000000, 0x14000000, 0x00000000),
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(
                avgCrestX,
                top - 4f,
                (avgCrestX + castW).coerceAtMost(left + pw + 24f),
                top + ph + 4f,
                shadowPaint,
            )
        }

        backPath.reset()
        backPath.moveTo(rowCrestX[0], rowCrestY[0])
        for (r in 1..MESH_ROWS) {
            backPath.lineTo(rowCrestX[r], rowCrestY[r])
        }
        for (r in MESH_ROWS downTo 0) {
            backPath.lineTo(rowTipX[r], rowTipY[r])
        }
        backPath.close()

        val avgTipX = rowTipX[MESH_ROWS / 2]
        if (avgCrestX - avgTipX > 2f) {
            val tipShadowW = (radius * 1.1f).coerceAtLeast(10f)
            shadowPaint.shader = LinearGradient(
                avgTipX - tipShadowW, 0f,
                avgTipX + 2f, 0f,
                intArrayOf(0x00000000, 0x34000000),
                null,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(avgTipX - tipShadowW, top - 24f, avgTipX + 2f, top + ph + 24f, shadowPaint)

            backPaperPaint.color = backPaperColor
            backPaperPaint.shader = null
            canvas.drawPath(backPath, backPaperPaint)

            shadowPaint.shader = LinearGradient(
                avgTipX, 0f,
                avgCrestX, 0f,
                intArrayOf(0x16000000, 0x00000000, 0x22FFFFFF, 0x18000000),
                floatArrayOf(0f, 0.45f, 0.82f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawPath(backPath, shadowPaint)

            canvas.save()
            canvas.clipPath(backPath)
            canvas.drawBitmapMesh(topBitmap, MESH_COLS, MESH_ROWS, backVerts, 0, null, 0, backBleedPaint)
            canvas.restore()

            edgeStrokePaint.color = 0x2E000000
            canvas.drawPath(backPath, edgeStrokePaint)
        }
    }
}

private fun loadSpreadBitmap(files: List<File>): Bitmap? {
    if (files.isEmpty()) return null
    if (files.size == 1) {
        return decodeSampled(files[0], maxEdge = 1600)
    }
    val left = decodeSampled(files[0], maxEdge = 1100)
    val right = decodeSampled(files[1], maxEdge = 1100)
    if (left == null && right == null) return null
    if (left == null) return right
    if (right == null) return left

    return try {
        val targetH = maxOf(left.height, right.height).coerceAtMost(1300)
        val lw = (left.width.toFloat() * targetH / left.height).toInt().coerceAtLeast(1)
        val rw = (right.width.toFloat() * targetH / right.height).toInt().coerceAtLeast(1)
        val gap = 6
        val totalW = (lw + gap + rw).coerceAtLeast(2)
        val out = Bitmap.createBitmap(totalW, targetH, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(out)
        c.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(left, null, RectF(0f, 0f, lw.toFloat(), targetH.toFloat()), paint)
        c.drawBitmap(right, null, RectF((lw + gap).toFloat(), 0f, totalW.toFloat(), targetH.toFloat()), paint)
        val gutter = Paint().apply {
            shader = LinearGradient(
                lw - 14f, 0f,
                lw + gap + 14f, 0f,
                intArrayOf(0x00000000, 0x24000000, 0x36000000, 0x24000000, 0x00000000),
                floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(lw - 14f, 0f, lw + gap + 14f, targetH.toFloat(), gutter)
        out
    } finally {
        left.recycle()
        right.recycle()
    }
}

private fun decodeSampled(file: File, maxEdge: Int): Bitmap? {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w <= 0 || h <= 0) return null
    var sample = 1
    val longest = maxOf(w, h)
    while (longest / (sample * 2) >= maxEdge) {
        sample *= 2
    }
    return runCatching {
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    }.getOrNull()
}
