package app.pocketpdf.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.engine.scan.Quad
import app.pocketpdf.engine.scan.ScanEngine
import app.pocketpdf.engine.scan.ScanFilter
import app.pocketpdf.ui.AppViewModelProvider
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.StudioSageDark
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.theme.trackPress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: ScanViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmDiscard by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedDocumentId) {
        state.savedDocumentId?.let(onSaved)
    }
    LaunchedEffect(state.message) {
        val m = state.message
        if (m != null) {
            snackbar.showSnackbar(m)
            viewModel.clearMessage()
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        viewModel.importUris(uris)
    }

    BackHandler {
        when (state.step) {
            ScanStep.Crop -> viewModel.discardDraft()
            ScanStep.Review -> viewModel.addAnotherPage()
            ScanStep.Camera -> if (state.pages.isEmpty()) onBack() else confirmDiscard = true
        }
    }

    Scaffold(
        containerColor = Color(0xFF0B0B0D),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        val reduceMotion = LocalReduceMotion.current
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner),
        ) {
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(Motion.quick()) togetherWith fadeOut(Motion.exit())
                    } else {
                        fadeIn(Motion.panelOpen()) togetherWith fadeOut(Motion.exit())
                    }
                },
                label = "scannerStep",
            ) { step ->
                when (step) {
                    ScanStep.Camera -> CameraStep(
                        state = state,
                        viewModel = viewModel,
                        onBack = { if (state.pages.isEmpty()) onBack() else confirmDiscard = true },
                        onGallery = { gallery.launch("image/*") },
                    )
                    ScanStep.Crop -> {
                        val draft = state.draft
                        if (draft != null) {
                            CropStep(
                                draft = draft,
                                busy = state.busy,
                                queued = state.queuedImports,
                                onConfirm = viewModel::confirmCrop,
                                onCancel = viewModel::discardDraft,
                            )
                        }
                    }
                    ScanStep.Review -> ReviewStep(
                        state = state,
                        viewModel = viewModel,
                        onSave = { showSave = true },
                    )
                }
            }
            if (state.busy && state.step != ScanStep.Camera) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = Color.White) }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Discard this scan?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("The ${state.pages.size} captured page(s) have not been saved.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onBack()
                }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep scanning") } },
        )
    }

    if (showSave) {
        SaveDialog(
            viewModel = viewModel,
            onDismiss = { showSave = false },
            onSave = { title, folder ->
                showSave = false
                viewModel.save(title, folder)
            },
        )
    }
}

// ---- Camera step ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraStep(
    state: ScanUiState,
    viewModel: ScanViewModel,
    onBack: () -> Unit,
    onGallery: () -> Unit,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted) permission.launch(Manifest.permission.CAMERA)
    }

    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    val background = remember { Executors.newSingleThreadExecutor() }
    val imageCapture = remember { CameraSupport.newImageCapture() }
    var cameraError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { background.shutdown() }
    }

    val analyzer = remember {
        var last = 0L
        ImageAnalysis.Analyzer { proxy ->
            val now = SystemClock.elapsedRealtime()
            if (now - last < 160) {
                proxy.close()
                return@Analyzer
            }
            last = now
            try {
                val rotation = proxy.imageInfo.rotationDegrees
                val raw = proxy.toBitmap()
                val small = BitmapUtils.orient(raw, rotation, 240)
                val quad = ScanEngine.detectQuadOrNull(small)
                small.recycle()
                mainExecutor.execute { viewModel.onLiveQuad(quad) }
            } catch (e: Throwable) {
                // a bad frame is simply skipped
            } finally {
                proxy.close()
            }
        }
    }

    val reduceMotion = LocalReduceMotion.current
    var flashAlpha by remember { mutableFloatStateOf(0f) }

    // Only react to a shutter press that happens while this step is on screen.
    val handled = remember { intArrayOf(state.captureTrigger) }
    LaunchedEffect(state.captureTrigger) {
        if (state.captureTrigger > handled[0]) {
            handled[0] = state.captureTrigger
            if (!granted) return@LaunchedEffect
            if (!reduceMotion) {
                flashAlpha = 0.72f
            }
            CameraSupport.takePhoto(
                capture = imageCapture,
                background = background,
                main = mainExecutor,
                onBitmap = viewModel::onBitmapReady,
                onError = viewModel::onCaptureFailed,
            )
        }
    }
    LaunchedEffect(flashAlpha) {
        if (flashAlpha > 0f) {
            delay(55)
            flashAlpha = 0f
        }
    }

    val animFlash by animateFloatAsState(
        targetValue = flashAlpha,
        animationSpec = if (flashAlpha > 0f || reduceMotion) snap() else tween(160, easing = Motion.EaseOut),
        label = "shutterFlash",
    )

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val previewBlock: @Composable (Modifier) -> Unit = { boxMod ->
        Box(
            boxMod,
            contentAlignment = Alignment.Center,
        ) {
            if (granted) {
                Box(
                    Modifier
                        .aspectRatio(if (isLandscape) 4f / 3f else 3f / 4f)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    CameraHost(
                        modifier = Modifier.fillMaxSize(),
                        torch = state.torch,
                        imageCapture = imageCapture,
                        analyzer = analyzer,
                        onError = { cameraError = it },
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        if (state.grid) {
                            val line = Color(0x55FFFFFF)
                            for (i in 1..2) {
                                val x = size.width * i / 3f
                                val y = size.height * i / 3f
                                drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                                drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                        }
                        val q = state.liveQuad
                        if (q != null) {
                            val pts = (0 until 4).map {
                                val c = q.corner(it)
                                Offset(c.x * size.width, c.y * size.height)
                            }
                            val path = Path().apply {
                                moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until 4) lineTo(pts[i].x, pts[i].y)
                                close()
                            }
                            drawPath(path, StudioSageDark.copy(alpha = 0.16f))
                            drawPath(path, StudioSageDark, style = Stroke(width = 2.8.dp.toPx()))
                        }
                    }
                    if (animFlash > 0.01f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = animFlash)),
                        )
                    }
                }

                // Floating edge-detection status pill
                val edgeLocked = state.liveQuad != null
                val pillBg by animateColorAsState(
                    targetValue = if (edgeLocked) StudioSageDark else Color(0xCC18191D),
                    animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
                    label = "edgePillBg",
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (edgeLocked) "EDGE LOCKED · READY" else "ALIGN PAGE IN FRAME",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (edgeLocked) Color(0xFF0E1410) else Color(0xFFD6D3CC),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        "Pocket PDF needs the camera to scan pages. Nothing is uploaded; photos stay on this phone.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { permission.launch(Manifest.permission.CAMERA) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioSageDark,
                            contentColor = Color(0xFF0E1410),
                        ),
                        modifier = Modifier.heightIn(min = 50.dp),
                    ) {
                        Text("Allow camera", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Or import photos from the gallery.",
                        color = Color(0xFFB4BEC8),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            cameraError?.let {
                Text(it, color = Color(0xFFFF8A80), modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
            }
        }
    }

    val shutterButton: @Composable () -> Unit = {
        var held by remember { mutableStateOf(false) }
        val innerScale by animateFloatAsState(
            targetValue = if (held) 0.86f else 1f,
            animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
            label = "shutterScale",
        )
        Box(
            modifier = Modifier
                .size(76.dp)
                .border(3.5.dp, if (state.liveQuad != null) StudioSageDark else Color.White, CircleShape)
                .padding(5.dp)
                .graphicsLayer {
                    scaleX = innerScale
                    scaleY = innerScale
                }
                .clip(CircleShape)
                .background(if (state.busy) Color(0xFF8A8F94) else Color.White)
                .trackPress { held = it }
                .clickable(enabled = granted && !state.busy) { viewModel.requestCapture() },
            contentAlignment = Alignment.Center,
        ) {
            if (state.busy) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp, color = Color(0xFF0E1410))
        }
    }

    val darkBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color(0xFF101114),
        navigationIconContentColor = Color.White,
        titleContentColor = Color.White,
        actionIconContentColor = Color.White,
    )

    Column(Modifier.fillMaxSize().displayCutoutPadding()) {
        TopAppBar(
            title = { Text("Scan", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = { viewModel.setAutoCapture(!state.autoCapture) }) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = "Auto capture",
                        tint = if (state.autoCapture) StudioSageDark else Color.White,
                    )
                }
                IconButton(onClick = { viewModel.setGrid(!state.grid) }) {
                    Icon(
                        if (state.grid) Icons.Filled.GridOn else Icons.Filled.GridOff,
                        contentDescription = "Grid",
                        tint = if (state.grid) Color.White else Color(0xFFA0A4AD),
                    )
                }
                IconButton(onClick = { viewModel.setTorch(!state.torch) }) {
                    Icon(
                        if (state.torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Flash",
                        tint = if (state.torch) Color(0xFFE4AF4E) else Color.White,
                    )
                }
            },
            colors = darkBarColors,
        )

        if (isLandscape) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                previewBlock(Modifier.weight(1f).fillMaxHeight())
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(Color(0xFF121216))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                        if (state.pages.isNotEmpty()) {
                            Button(
                                onClick = viewModel::goToReview,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioSageDark,
                                    contentColor = Color(0xFF0E1410),
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Review (${state.pages.size})", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                    shutterButton()
                    IconButton(onClick = onGallery) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Import from gallery", tint = Color.White)
                    }
                }
            }
        } else {
            previewBlock(Modifier.weight(1f).fillMaxWidth())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121216))
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1D1D22))
                        .border(1.dp, Color(0xFF34343C), CircleShape)
                        .clickable(onClick = onGallery)
                        .padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = "Import from gallery", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Gallery", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
                shutterButton()
                Box(Modifier.widthIn(min = 104.dp), contentAlignment = Alignment.CenterEnd) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.pages.isNotEmpty(),
                        enter = fadeIn(Motion.maybeInstant<Float>(reduceMotion, Motion.quick())),
                        exit = fadeOut(Motion.maybeInstant<Float>(reduceMotion, Motion.exit())),
                    ) {
                        Button(
                            onClick = viewModel::goToReview,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioSageDark,
                                contentColor = Color(0xFF0E1410),
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Review (${state.pages.size})", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

// ---- Crop step -----------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CropStep(
    draft: CropDraft,
    busy: Boolean,
    queued: Int,
    onConfirm: (Quad) -> Unit,
    onCancel: () -> Unit,
) {
    var quad by remember(draft.id, draft.quad) { mutableStateOf(draft.quad) }
    val bitmap by produceState<Bitmap?>(null, draft.srcPath) {
        value = withContext(Dispatchers.IO) { BitmapUtils.decodeFile(File(draft.srcPath), 1600) }
    }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val darkBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color(0xFF101114),
        navigationIconContentColor = Color.White,
        titleContentColor = Color.White,
        actionIconContentColor = Color.White,
    )
    Column(Modifier.fillMaxSize().displayCutoutPadding()) {
        TopAppBar(
            title = { Text(if (queued > 0) "Adjust corners ($queued more)" else "Adjust corners", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                }
            },
            colors = darkBarColors,
        )
        if (isLandscape) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    val b = bitmap
                    if (b == null) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        QuadEditor(bitmap = b, quad = quad, onQuadChange = { quad = it })
                    }
                }
                Column(
                    modifier = Modifier
                        .widthIn(min = 210.dp, max = 250.dp)
                        .fillMaxHeight()
                        .padding(16.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        "Drag the four dots onto the corners of the page.",
                        color = Color(0xFFB4BEC8),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { quad = Quad.fullFrame() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Full photo")
                    }
                    OutlinedButton(
                        onClick = { quad = draft.quad },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Reset")
                    }
                    Button(
                        onClick = { onConfirm(quad) },
                        enabled = !busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioSageDark,
                            contentColor = Color(0xFF0E1410),
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Text("Crop & Review", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val b = bitmap
                if (b == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    QuadEditor(bitmap = b, quad = quad, onQuadChange = { quad = it })
                }
            }
            Text(
                "Drag the four dots onto the corners of the page.",
                color = Color(0xFFB4BEC8),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { quad = Quad.fullFrame() },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text("Full")
                }
                OutlinedButton(
                    onClick = { quad = draft.quad },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = { onConfirm(quad) },
                    enabled = !busy,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioSageDark,
                        contentColor = Color(0xFF0E1410),
                    ),
                    modifier = Modifier.weight(1.3f).heightIn(min = 50.dp),
                ) {
                    Text("Crop & Review", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// ---- Review step ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewStep(
    state: ScanUiState,
    viewModel: ScanViewModel,
    onSave: () -> Unit,
) {
    val pages = state.pages
    val pagerState = rememberPagerState(initialPage = state.selected.coerceIn(0, (pages.size - 1).coerceAtLeast(0))) {
        pages.size
    }
    LaunchedEffect(pagerState.currentPage) { viewModel.select(pagerState.currentPage) }
    LaunchedEffect(state.selected, pages.size) {
        if (state.selected in pages.indices && pagerState.currentPage != state.selected) {
            pagerState.scrollToPage(state.selected)
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val current = pages.getOrNull(state.selected)

    val darkBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color(0xFF101114),
        navigationIconContentColor = Color.White,
        titleContentColor = Color.White,
        actionIconContentColor = Color.White,
    )
    Column(Modifier.fillMaxSize().displayCutoutPadding()) {
        TopAppBar(
            title = { Text("Review (${pages.size})", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = viewModel::addAnotherPage) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to camera")
                }
            },
            colors = darkBarColors,
        )

        if (isLandscape) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    key = { pages.getOrNull(it)?.id ?: it },
                ) { index ->
                    val page = pages.getOrNull(index)
                    if (page != null) PagePreview(page)
                }
                Column(
                    Modifier
                        .widthIn(min = 240.dp, max = 300.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Filter", style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (f in ScanFilter.values()) {
                            BrutalFilterChip(
                                selected = current?.filter == f,
                                onClick = { viewModel.setFilter(f) },
                                label = f.label,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Apply to all", modifier = Modifier.weight(1f))
                        Switch(checked = state.applyToAll, onCheckedChange = viewModel::setApplyToAll)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = viewModel::rotateSelected) {
                            Icon(Icons.Filled.RotateRight, contentDescription = "Rotate")
                        }
                        IconButton(onClick = viewModel::recropSelected) {
                            Icon(Icons.Filled.Crop, contentDescription = "Adjust corners")
                        }
                        IconButton(onClick = viewModel::deleteSelected) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete page")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = viewModel::addAnotherPage,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Add")
                        }
                        Button(
                            onClick = onSave,
                            enabled = !state.busy,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioSageDark,
                                contentColor = Color(0xFF0E1410),
                            ),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                        ) {
                            Text("Save PDF", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                key = { pages.getOrNull(it)?.id ?: it },
            ) { index ->
                val page = pages.getOrNull(index)
                if (page != null) PagePreview(page)
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding(),
            ) {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.hairlineBorder)
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (f in ScanFilter.values()) {
                        BrutalFilterChip(
                            selected = current?.filter == f,
                            onClick = { viewModel.setFilter(f) },
                            label = f.label,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Apply filter to all pages", modifier = Modifier.weight(1f))
                    Switch(checked = state.applyToAll, onCheckedChange = viewModel::setApplyToAll)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 14.dp, bottom = 10.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = viewModel::rotateSelected) {
                        Icon(Icons.Filled.RotateRight, contentDescription = "Rotate")
                    }
                    IconButton(onClick = viewModel::recropSelected) {
                        Icon(Icons.Filled.Crop, contentDescription = "Adjust corners")
                    }
                    IconButton(onClick = viewModel::deleteSelected) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete page")
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = viewModel::addAnotherPage,
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 46.dp),
                    ) { Text("+ Add") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onSave,
                        enabled = !state.busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioSageDark,
                            contentColor = Color(0xFF0E1410),
                        ),
                        modifier = Modifier.heightIn(min = 46.dp),
                    ) { Text("Save PDF", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun PagePreview(page: ScanPage) {
    val preview by produceState<Bitmap?>(null, page.id, page.version, page.rotation, page.filter) {
        value = withContext(Dispatchers.Default) {
            val bmp = BitmapUtils.decodeFile(File(page.cropPath), 1400) ?: return@withContext null
            val out = ScanEngine.finish(bmp, page.rotation, page.filter)
            if (out !== bmp) bmp.recycle()
            out
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val b = preview
        if (b == null) {
            CircularProgressIndicator(color = Color.White)
        } else {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = "Scanned page",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
            )
        }
    }
}

// ---- Save dialog ---------------------------------------------------------------------------

@Composable
private fun SaveDialog(
    viewModel: ScanViewModel,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    var title by remember { mutableStateOf(viewModel.defaultTitle()) }
    var folderId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Save document", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Folder", style = MaterialTheme.typography.labelLarge)
                FolderChoice("All Files (No folder)", folderId == null) { folderId = null }
                for (f in folders) {
                    FolderChoice(f.folder.name, folderId == f.folder.id) { folderId = f.folder.id }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, folderId) },
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save PDF") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FolderChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
