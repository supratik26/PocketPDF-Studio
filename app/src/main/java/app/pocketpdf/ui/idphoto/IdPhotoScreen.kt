package app.pocketpdf.ui.idphoto

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.IdPhotoSpecs
import app.pocketpdf.core.IdPreset
import app.pocketpdf.core.JpegDpi
import app.pocketpdf.core.Sharing
import app.pocketpdf.core.rememberFileSaver
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassBackdrop
import app.pocketpdf.ui.theme.appBarColors
import app.pocketpdf.ui.theme.glassSurface
import app.pocketpdf.ui.theme.hairlineBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class Frame(val left: Float, val top: Float, val width: Float, val height: Float)

private fun frameFor(canvas: IntSize, aspect: Float): Frame {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    var fw = w * 0.86f
    var fh = fw / aspect
    if (fh > h * 0.86f) {
        fh = h * 0.86f
        fw = fh * aspect
    }
    return Frame((w - fw) / 2f, (h - fh) / 2f, fw, fh)
}

private fun brightnessMatrix(brightness: Float): FloatArray {
    val offset = brightness * 255f
    return floatArrayOf(
        1f, 0f, 0f, 0f, offset,
        0f, 1f, 0f, 0f, offset,
        0f, 0f, 1f, 0f, offset,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** Crops the visible frame out of [source] at exactly the preset's pixel size. */
private fun renderPhoto(
    source: Bitmap,
    preset: IdPreset,
    scale: Float,
    tx: Float,
    ty: Float,
    frame: Frame,
    brightness: Float,
): Bitmap {
    val out = Bitmap.createBitmap(preset.widthPx, preset.heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(android.graphics.Color.WHITE)
    val sx = (frame.left - tx) / scale
    val sy = (frame.top - ty) / scale
    val sw = frame.width / scale
    val sh = frame.height / scale
    val m = Matrix()
    m.postTranslate(-sx, -sy)
    m.postScale(preset.widthPx / sw, preset.heightPx / sh)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    if (brightness != 0f) {
        paint.colorFilter = ColorMatrixColorFilter(AndroidColorMatrix(brightnessMatrix(brightness)))
    }
    canvas.drawBitmap(source, m, paint)
    return out
}

/** Tiles copies of the photo on a 4 x 6 in sheet (portrait or landscape, whichever fits more). */
private fun renderSheet(photo: Bitmap, dpi: Int): Bitmap {
    val gap = (dpi * 0.06f).toInt()
    val a = IdPhotoSpecs.copiesPerSheet(6 * dpi, 4 * dpi, photo.width, photo.height, gap)
    val b = IdPhotoSpecs.copiesPerSheet(4 * dpi, 6 * dpi, photo.width, photo.height, gap)
    val landscape = a.first * a.second > b.first * b.second
    val sheetW = if (landscape) 6 * dpi else 4 * dpi
    val sheetH = if (landscape) 4 * dpi else 6 * dpi
    val (cols, rows) = if (landscape) a else b
    val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(sheet)
    canvas.drawColor(android.graphics.Color.WHITE)
    val usedW = cols * photo.width + (cols - 1).coerceAtLeast(0) * gap
    val usedH = rows * photo.height + (rows - 1).coerceAtLeast(0) * gap
    val startX = (sheetW - usedW) / 2f
    val startY = (sheetH - usedH) / 2f
    val guide = Paint().apply {
        color = 0xFFBBBBBB.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val x = startX + c * (photo.width + gap)
            val y = startY + r * (photo.height + gap)
            canvas.drawBitmap(photo, x, y, null)
            canvas.drawRect(x, y, x + photo.width, y + photo.height, guide)
        }
    }
    return sheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdPhotoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var presetIndex by remember { mutableIntStateOf(1) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }

    val preset = IdPhotoSpecs.presets[presetIndex]
    val frame = frameFor(canvasSize, preset.aspect)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { BitmapUtils.decodeUri(context, uri, 3000) }
                if (bitmap == null) snackbar.showSnackbar("Could not read that picture.") else source = bitmap
            }
        }
    }

    // Fit the photo to the frame whenever the picture, the size or the preset changes.
    LaunchedEffect(source, presetIndex, canvasSize) {
        val b = source
        if (b != null && canvasSize.width > 0) {
            val f = frameFor(canvasSize, preset.aspect)
            val s = maxOf(f.width / b.width, f.height / b.height)
            scale = s
            tx = f.left + (f.width - b.width * s) / 2f
            ty = f.top + (f.height - b.height * s) / 2f
        }
    }

    fun clamp() {
        val b = source ?: return
        val f = frameFor(canvasSize, preset.aspect)
        val minScale = maxOf(f.width / b.width, f.height / b.height)
        scale = scale.coerceIn(minScale, minScale * 6f)
        tx = tx.coerceIn(f.left + f.width - b.width * scale, f.left)
        ty = ty.coerceIn(f.top + f.height - b.height * scale, f.top)
    }

    val saveJpeg = rememberFileSaver("image/jpeg") { ok ->
        scope.launch { snackbar.showSnackbar(if (ok) "Saved." else "Not saved.") }
    }

    /** Renders the photo (or the print sheet), writes it with the right DPI, then hands it on. */
    fun export(sheet: Boolean, share: Boolean) {
        val b = source ?: return
        if (busy) return
        busy = true
        val snapshotScale = scale
        val snapshotTx = tx
        val snapshotTy = ty
        val snapshotFrame = frame
        val snapshotBrightness = brightness
        scope.launch {
            try {
                val name = "ID photo " + preset.name.replace(" × ", "x").replace(" ", "") + if (sheet) " sheet" else ""
                val file = withContext(Dispatchers.Default) {
                    val photo = renderPhoto(b, preset, snapshotScale, snapshotTx, snapshotTy, snapshotFrame, snapshotBrightness)
                    val image = if (sheet) renderSheet(photo, preset.dpi) else photo
                    val bytes = JpegDpi.withDpi(BitmapUtils.jpegBytes(image, 95), preset.dpi)
                    val out = File(context.cacheDir, "idphoto_${System.nanoTime()}.jpg")
                    out.writeBytes(bytes)
                    if (image !== photo) image.recycle()
                    photo.recycle()
                    out
                }
                if (share) Sharing.shareFile(context, file, "$name.jpg") else saveJpeg(file, "$name.jpg")
            } catch (e: Exception) {
                snackbar.showSnackbar(e.message ?: "Could not create the photo.")
            } finally {
                busy = false
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    BrutalGlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("ID Photo", style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = appBarColors(),
                )
                HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
            }
        },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IdPhotoSpecs.presets.forEachIndexed { i, p ->
                    BrutalFilterChip(
                        selected = presetIndex == i,
                        onClick = { presetIndex = i },
                        label = p.name,
                    )
                }
            }
            Text(
                "${preset.widthPx} × ${preset.heightPx} px at ${preset.dpi} dpi. ${preset.note}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val b = source
                if (b == null) {
                    Button(onClick = { picker.launch("image/*") }) { Text("Choose a photo") }
                } else {
                    val image = remember(b) { b.asImageBitmap() }
                    val filter = remember(brightness) {
                        if (brightness == 0f) null else ColorFilter.colorMatrix(ColorMatrix(brightnessMatrix(brightness)))
                    }
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(b, presetIndex) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val old = scale
                                    val f = frameFor(canvasSize, preset.aspect)
                                    val minScale = maxOf(f.width / b.width, f.height / b.height)
                                    val next = (old * zoom).coerceIn(minScale, minScale * 6f)
                                    // Zoom around the fingers, then follow them.
                                    tx = centroid.x - (centroid.x - tx) * next / old + pan.x
                                    ty = centroid.y - (centroid.y - ty) * next / old + pan.y
                                    scale = next
                                    clamp()
                                }
                            },
                    ) {
                        drawImage(
                            image = image,
                            dstOffset = IntOffset(tx.toInt(), ty.toInt()),
                            dstSize = IntSize((b.width * scale).toInt(), (b.height * scale).toInt()),
                            colorFilter = filter,
                        )
                        // Dim everything outside the frame.
                        val dim = Color(0xAA000000)
                        drawRect(dim, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, frame.top))
                        drawRect(
                            dim,
                            Offset(0f, frame.top + frame.height),
                            androidx.compose.ui.geometry.Size(size.width, size.height - frame.top - frame.height),
                        )
                        drawRect(dim, Offset(0f, frame.top), androidx.compose.ui.geometry.Size(frame.left, frame.height))
                        drawRect(
                            dim,
                            Offset(frame.left + frame.width, frame.top),
                            androidx.compose.ui.geometry.Size(size.width - frame.left - frame.width, frame.height),
                        )
                        drawRect(
                            Color.White,
                            Offset(frame.left, frame.top),
                            androidx.compose.ui.geometry.Size(frame.width, frame.height),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
            }

            Surface(color = scheme.glassSurface) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                    Column(Modifier.padding(14.dp)) {
                    if (source != null) {
                        Text("Brightness", style = MaterialTheme.typography.labelLarge)
                        Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -0.25f..0.25f)
                        Text("Pinch to zoom, drag to position. The frame is the final photo.", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = { picker.launch("image/*") }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Text(if (source == null) "Choose" else "Change")
                        }
                        Button(onClick = { export(sheet = false, share = false) }, enabled = source != null && !busy, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Text("Save photo")
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { export(sheet = true, share = false) }, enabled = source != null && !busy, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Text("Save 4 × 6 sheet")
                        }
                        OutlinedButton(onClick = { export(sheet = false, share = true) }, enabled = source != null && !busy, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Text("Share")
                        }
                    }
                    if (busy) CircularProgressIndicator(Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
    }
}
