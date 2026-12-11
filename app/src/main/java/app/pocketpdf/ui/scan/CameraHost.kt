package app.pocketpdf.ui.scan

import android.graphics.Bitmap
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.pocketpdf.core.BitmapUtils
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** Shared camera plumbing for the page scanner and the QR scanner. */
object CameraSupport {

    private fun resolution(): ResolutionSelector = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .build()

    fun newImageCapture(): ImageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(resolution())
        .build()

    fun newPreview(): Preview = Preview.Builder().setResolutionSelector(resolution()).build()

    fun newAnalysis(): ImageAnalysis = ImageAnalysis.Builder()
        .setResolutionSelector(resolution())
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()

    /** Takes a photo and hands back an upright bitmap (longest side at most 3200 px) on [main]. */
    fun takePhoto(
        capture: ImageCapture,
        background: Executor,
        main: Executor,
        onBitmap: (Bitmap) -> Unit,
        onError: (String) -> Unit,
    ) {
        capture.takePicture(
            background,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val rotation = image.imageInfo.rotationDegrees
                        val raw = image.toBitmap()
                        val upright = BitmapUtils.orient(raw, rotation, 3200)
                        main.execute { onBitmap(upright) }
                    } catch (e: Throwable) {
                        main.execute { onError("Could not read the photo. Try again.") }
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    main.execute { onError("The camera could not take the photo.") }
                }
            },
        )
    }
}

/**
 * Live camera preview bound to the screen's lifecycle. Pass [imageCapture] for a shutter and an
 * [analyzer] for per-frame work (the analyzer must close each ImageProxy itself).
 */
@Composable
fun CameraHost(
    modifier: Modifier = Modifier,
    torch: Boolean,
    imageCapture: ImageCapture?,
    analyzer: ImageAnalysis.Analyzer?,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val currentAnalyzer by rememberUpdatedState(analyzer)
    val currentOnError by rememberUpdatedState(onError)

    DisposableEffect(lifecycleOwner, imageCapture) {
        val executor = Executors.newSingleThreadExecutor()
        val analysis = CameraSupport.newAnalysis()
        analysis.setAnalyzer(executor) { proxy ->
            val active = currentAnalyzer
            if (active == null) proxy.close() else active.analyze(proxy)
        }
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener(
            {
                if (!disposed) {
                    try {
                        val p = future.get()
                        provider = p
                        val preview = CameraSupport.newPreview()
                        preview.setSurfaceProvider(previewView.surfaceProvider)
                        val useCases = mutableListOf<UseCase>(preview, analysis)
                        if (imageCapture != null) useCases.add(imageCapture)
                        p.unbindAll()
                        camera = p.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            *useCases.toTypedArray(),
                        )
                    } catch (e: Exception) {
                        currentOnError("The camera could not start.")
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            disposed = true
            camera = null
            try {
                provider?.unbindAll()
            } catch (e: Exception) {
                // already gone
            }
            analysis.clearAnalyzer()
            executor.shutdown()
        }
    }

    LaunchedEffect(torch, camera) {
        camera?.cameraControl?.enableTorch(torch)
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
