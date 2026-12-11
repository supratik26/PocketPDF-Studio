package app.pocketpdf.ui.qr

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.QrInfo
import app.pocketpdf.core.QrKind
import app.pocketpdf.core.QrParsing
import app.pocketpdf.core.Sharing
import app.pocketpdf.ui.scan.CameraHost
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.appBarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as PocketPdfApp
    val ocr = app.container.ocr
    val scope = rememberCoroutineScope()

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted) permission.launch(Manifest.permission.CAMERA)
    }

    var raw by remember { mutableStateOf<String?>(null) }
    var torch by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val analyzer = remember {
        var last = 0L
        ImageAnalysis.Analyzer { proxy ->
            val now = SystemClock.elapsedRealtime()
            if (raw != null || now - last < 250) {
                proxy.close()
                return@Analyzer
            }
            last = now
            try {
                val rotation = proxy.imageInfo.rotationDegrees
                val bitmap = BitmapUtils.orient(proxy.toBitmap(), rotation, 960)
                val found = ocr.decodeBarcodesBlocking(bitmap)
                bitmap.recycle()
                val value = found.firstNotNullOfOrNull { it.rawValue }
                if (value != null) mainExecutor.execute { if (raw == null) raw = value }
            } catch (e: Throwable) {
                // skip this frame
            } finally {
                proxy.close()
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val value = withContext(Dispatchers.IO) {
                    val bitmap = BitmapUtils.decodeUri(context, uri, 1600)
                    if (bitmap == null) null else ocr.decodeBarcodes(bitmap).firstNotNullOfOrNull { it.rawValue }
                }
                if (value != null) raw = value else note = "No QR code or barcode found in that picture."
            }
        }
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = { Text("QR and barcode scanner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { torch = !torch }) {
                        Icon(if (torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff, contentDescription = "Flash")
                    }
                    IconButton(onClick = { gallery.launch("image/*") }) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Scan from a picture")
                    }
                },
                colors = appBarColors(),
            )
        },
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner),
        ) {
            if (granted) {
                CameraHost(
                    modifier = Modifier.fillMaxSize(),
                    torch = torch,
                    imageCapture = null,
                    analyzer = analyzer,
                    onError = { note = it },
                )
                Canvas(Modifier.fillMaxSize()) {
                    val side = minOf(size.width, size.height) * 0.62f
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f - 40.dp.toPx()),
                        size = Size(side, side),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            } else {
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "The camera is needed to scan codes. Nothing is uploaded.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
            }

            val value = raw
            if (value == null) {
                Text(
                    note ?: "Point the camera at a QR code or barcode",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(24.dp)
                        .navigationBarsPadding(),
                )
            } else {
                ResultCard(
                    value = value,
                    onAgain = {
                        raw = null
                        note = null
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ResultCard(value: String, onAgain: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val info: QrInfo = remember(value) { QrParsing.describe(value) }
    var error by remember { mutableStateOf<String?>(null) }

    BrutalGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevationOffset = 4.dp,
        cornerRadius = 24.dp,
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(info.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            SelectionContainer {
                Column {
                    for ((label, text) in info.fields) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info.canOpen) {
                    Button(
                        shape = CircleShape,
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(value.trim()))
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } catch (e: ActivityNotFoundException) {
                                error = "No app on this phone can open that."
                            } catch (e: Exception) {
                                error = "Could not open that."
                            }
                        },
                    ) { Text(if (info.kind == QrKind.Upi) "Pay with UPI app" else "Open") }
                }
                OutlinedButton(shape = CircleShape, onClick = { Sharing.copyText(context, value) }) { Text("Copy") }
                OutlinedButton(shape = CircleShape, onClick = { Sharing.shareText(context, value) }) { Text("Share") }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(shape = CircleShape, onClick = onAgain) { Text("Scan again") }
        }
    }
}
