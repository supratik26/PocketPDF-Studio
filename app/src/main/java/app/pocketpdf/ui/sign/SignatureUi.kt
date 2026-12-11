package app.pocketpdf.ui.sign

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.data.db.SignatureEntity
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.PastelButter
import app.pocketpdf.ui.theme.PastelPeriwinkle
import app.pocketpdf.ui.theme.PastelSage
import app.pocketpdf.ui.theme.brutalBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The saved signature: one transparent PNG in private storage. */
object SignatureStore {
    private fun file(context: Context) = File(context.filesDir, "signature.png")

    fun exists(context: Context): Boolean = file(context).exists()

    fun load(context: Context): Bitmap? =
        if (exists(context)) BitmapFactory.decodeFile(file(context).absolutePath) else null

    fun save(context: Context, bitmap: Bitmap) {
        file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun delete(context: Context) {
        file(context).delete()
    }
}

private val InkColor = 0xFF10243A.toInt()

/** Draw a signature with a finger; saved as a PNG with a transparent background, trimmed to the ink. */
@Composable
fun SignaturePadDialog(onSaved: (Bitmap) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 4.dp.toPx() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Draw your signature", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
                ) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { current = listOf(it) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        current = current + change.position
                                    },
                                    onDragEnd = {
                                        if (current.isNotEmpty()) strokes.add(current)
                                        current = emptyList()
                                    },
                                    onDragCancel = { current = emptyList() },
                                )
                            },
                    ) {
                        for (stroke in strokes + listOf(current)) {
                            if (stroke.size < 2) continue
                            val path = Path().apply {
                                moveTo(stroke[0].x, stroke[0].y)
                                for (i in 1 until stroke.size) lineTo(stroke[i].x, stroke[i].y)
                            }
                            drawPath(
                                path,
                                Color(InkColor),
                                style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    strokes.clear()
                    current = emptyList()
                }) { Text("Clear") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bitmap = render(strokes.toList(), widthPx)
                if (bitmap == null) {
                    error = "Draw your signature first."
                } else {
                    SignatureStore.save(context, bitmap)
                    onSaved(bitmap)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Renders the strokes into a tightly cropped transparent bitmap, or null if there is no ink. */
private fun render(strokes: List<List<Offset>>, strokeWidth: Float, inkColor: Int = InkColor): Bitmap? {
    val drawable = strokes.filter { it.size >= 2 }
    if (drawable.isEmpty()) return null
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (s in drawable) for (p in s) {
        if (p.x < minX) minX = p.x
        if (p.y < minY) minY = p.y
        if (p.x > maxX) maxX = p.x
        if (p.y > maxY) maxY = p.y
    }
    val pad = strokeWidth * 2
    val w = (maxX - minX + 2 * pad).toInt().coerceAtLeast(8)
    val h = (maxY - minY + 2 * pad).toInt().coerceAtLeast(8)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = inkColor
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    for (s in drawable) {
        val path = AndroidPath()
        path.moveTo(s[0].x - minX + pad, s[0].y - minY + pad)
        for (i in 1 until s.size) path.lineTo(s[i].x - minX + pad, s[i].y - minY + pad)
        canvas.drawPath(path, paint)
    }
    return bitmap
}

/**
 * Multi-signature wallet picker allowing users to choose from saved signatures/initials,
 * delete old ones, draw new ones, or open PKCS#12 digital certificate signing.
 */
@Composable
fun SignatureWalletDialog(
    signatures: List<SignatureEntity>,
    resolveFile: (SignatureEntity) -> File,
    legacySignature: Bitmap?,
    onPickBitmap: (Bitmap) -> Unit,
    onDelete: (SignatureEntity) -> Unit,
    onDrawNew: (isInitials: Boolean) -> Unit,
    onOpenCertificateSign: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Signatures, 2=Initials
    val filtered = remember(signatures, filterMode) {
        when (filterMode) {
            1 -> signatures.filter { !it.isInitials }
            2 -> signatures.filter { it.isInitials }
            else -> signatures
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Signature Wallet", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BrutalFilterChip(selected = filterMode == 0, label = "All", onClick = { filterMode = 0 })
                    BrutalFilterChip(selected = filterMode == 1, label = "Sign", onClick = { filterMode = 1 })
                    BrutalFilterChip(selected = filterMode == 2, label = "Initials", onClick = { filterMode = 2 })
                }
                Spacer(Modifier.height(10.dp))

                if (filtered.isEmpty() && (legacySignature == null || filterMode == 2)) {
                    BrutalGlassCard(
                        containerColor = PastelButter.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "No saved signatures yet. Draw a signature or initials below to save it to your wallet.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    ) {
                        items(filtered, key = { it.id }) { sig ->
                            val file = remember(sig.id) { resolveFile(sig) }
                            val bmp by produceState<Bitmap?>(null, file.absolutePath) {
                                value = withContext(Dispatchers.IO) {
                                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                                }
                            }
                            BrutalGlassCard(
                                onClick = { bmp?.let(onPickBitmap) },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 46.dp)
                                            .background(Color(0xFFFAF8F3), RoundedCornerShape(12.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val b = bmp
                                        if (b != null) {
                                            Image(
                                                bitmap = b.asImageBitmap(),
                                                contentDescription = sig.label,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            sig.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (sig.isInitials) PastelPeriwinkle else PastelSage,
                                                    CircleShape,
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                if (sig.isInitials) "INITIALS" else "SIGNATURE",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDelete(sig) }) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Delete signature",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                        if (signatures.isEmpty() && legacySignature != null && filterMode != 2) {
                            item("legacy") {
                                BrutalGlassCard(
                                    onClick = { onPickBitmap(legacySignature) },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                    ) {
                                        Image(
                                            bitmap = legacySignature.asImageBitmap(),
                                            contentDescription = "Quick signature",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(width = 88.dp, height = 46.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Saved Signature", style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onDrawNew(false) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Signature")
                    }
                    OutlinedButton(
                        onClick = { onDrawNew(true) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Initials")
                    }
                }
                if (onOpenCertificateSign != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenCertificateSign,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Digital Certificate (.p12 / .pfx)")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/**
 * Draw a signature or initials with label, type toggle, and ink color selection to store in
 * the multi-signature wallet.
 */
@Composable
fun WalletSignaturePadDialog(
    initialIsInitials: Boolean = false,
    onSaved: (label: String, isInitials: Boolean, bitmap: Bitmap) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var isInitials by remember { mutableStateOf(initialIsInitials) }
    var label by remember { mutableStateOf(if (initialIsInitials) "Initials" else "Signature") }
    val inkChoices = listOf(0xFF10243A.toInt(), 0xFF141517.toInt(), 0xFF1858B8.toInt())
    var selectedInk by remember { mutableIntStateOf(inkChoices[0]) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val widthPx = with(LocalDensity.current) { 4.dp.toPx() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isInitials) "DRAW INITIALS" else "DRAW SIGNATURE",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrutalFilterChip(
                        selected = !isInitials,
                        label = "Signature",
                        onClick = {
                            if (label == "Initials") label = "Signature"
                            isInitials = false
                        },
                    )
                    BrutalFilterChip(
                        selected = isInitials,
                        label = "Initials",
                        onClick = {
                            if (label == "Signature") label = "Initials"
                            isInitials = true
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Ink:", style = MaterialTheme.typography.labelLarge)
                    inkChoices.forEach { argb ->
                        val active = selectedInk == argb
                        Box(
                            modifier = Modifier
                                .size(if (active) 28.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.brutalBorder,
                                    shape = CircleShape,
                                )
                                .clickable { selectedInk = argb },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        strokes.clear()
                        current = emptyList()
                    }) { Text("Clear") }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .border(1.dp, MaterialTheme.colorScheme.brutalBorder, RoundedCornerShape(18.dp)),
                ) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { current = listOf(it) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        current = current + change.position
                                    },
                                    onDragEnd = {
                                        if (current.isNotEmpty()) strokes.add(current)
                                        current = emptyList()
                                    },
                                    onDragCancel = { current = emptyList() },
                                )
                            },
                    ) {
                        for (stroke in strokes + listOf(current)) {
                            if (stroke.size < 2) continue
                            val path = Path().apply {
                                moveTo(stroke[0].x, stroke[0].y)
                                for (i in 1 until stroke.size) lineTo(stroke[i].x, stroke[i].y)
                            }
                            drawPath(
                                path,
                                Color(selectedInk),
                                style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bitmap = render(strokes.toList(), widthPx, selectedInk)
                if (bitmap == null) {
                    error = "Draw your ${if (isInitials) "initials" else "signature"} first."
                } else {
                    if (!isInitials) SignatureStore.save(context, bitmap)
                    onSaved(label.trim().ifEmpty { if (isInitials) "Initials" else "Signature" }, isInitials, bitmap)
                }
            }) { Text("Save & Place") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Shows a page and lets the person drag the signature to where it belongs and size it. [onApply]
 * receives the top-left corner and the width as fractions of the page as shown.
 */
@Composable
fun SignaturePlacementDialog(
    pageFile: File,
    signature: Bitmap,
    onApply: (Float, Float, Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val page by produceState<Bitmap?>(null, pageFile) {
        value = withContext(Dispatchers.IO) { BitmapUtils.decodeFile(pageFile, 1400) }
    }
    var nx by remember { mutableFloatStateOf(0.55f) }
    var ny by remember { mutableFloatStateOf(0.82f) }
    var nw by remember { mutableFloatStateOf(0.30f) }
    val sigImage = remember(signature) { signature.asImageBitmap() }
    val currentNw by rememberUpdatedState(nw)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp),
        ) {
            Text("Drag the signature into place", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val p = page
                if (p != null) {
                    val pageImage = remember(p) { p.asImageBitmap() }
                    val pageAspect = p.width.toFloat() / p.height
                    val sigAspect = signature.height.toFloat() / signature.width
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(p) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val availW = size.width.toFloat()
                                    val availH = size.height.toFloat()
                                    val scale = minOf(availW / p.width, availH / p.height)
                                    val fw = p.width * scale
                                    val fh = p.height * scale
                                    val nh = currentNw * sigAspect * pageAspect
                                    nx = (nx + drag.x / fw).coerceIn(0f, (1f - currentNw).coerceAtLeast(0f))
                                    ny = (ny + drag.y / fh).coerceIn(0f, (1f - nh).coerceAtLeast(0f))
                                }
                            },
                    ) {
                        val scale = minOf(size.width / p.width, size.height / p.height)
                        val fw = p.width * scale
                        val fh = p.height * scale
                        val left = (size.width - fw) / 2f
                        val top = (size.height - fh) / 2f
                        drawImage(
                            pageImage,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(fw.toInt(), fh.toInt()),
                        )
                        val sw = nw * fw
                        val sh = sw * sigAspect
                        drawImage(
                            sigImage,
                            dstOffset = IntOffset((left + nx * fw).toInt(), (top + ny * fh).toInt()),
                            dstSize = IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)),
                        )
                        drawRect(
                            Color(0xFF1877D2),
                            topLeft = Offset(left + nx * fw, top + ny * fh),
                            size = androidx.compose.ui.geometry.Size(sw, sh),
                            style = Stroke(width = 1.5f),
                        )
                    }
                }
            }
            Text("Size", style = MaterialTheme.typography.labelLarge)
            Slider(value = nw, onValueChange = { nw = it }, valueRange = 0.10f..0.60f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = { onApply(nx, ny, nw) }, modifier = Modifier.weight(1f)) { Text("Place here") }
            }
        }
    }
}
