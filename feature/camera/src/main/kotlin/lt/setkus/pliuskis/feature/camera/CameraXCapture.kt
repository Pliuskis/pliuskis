package lt.setkus.pliuskis.feature.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import java.io.File
import kotlin.coroutines.resume

class CameraXCapture : CameraCapture {
    private var binding: CameraBinding? = null
    private var flashUnit by mutableStateOf(true)

    override val hasFlash: Boolean
        get() = flashUnit

    override fun isAvailable(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    @Composable
    override fun Preview(modifier: Modifier) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val previewView =
            remember(context) {
                PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            }
        DisposableEffect(lifecycleOwner, previewView) {
            val session = bind(context, lifecycleOwner, previewView)
            onDispose { session.close() }
        }
        AndroidView(factory = { previewView }, modifier = modifier)
    }

    override suspend fun takePhoto(flash: FlashMode): ByteArray? {
        val current = binding
        return if (current == null) null else current.capture.shoot(flash, current.directory)
    }

    private fun bind(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
    ): CameraSession {
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val session =
            CameraSession(
                onClose = {
                    if (providerFuture.isDone) runCatching { providerFuture.get().unbind(preview, capture) }
                    if (binding?.capture === capture) binding = null
                },
            )
        providerFuture.addListener(
            {
                if (!session.closed) {
                    runCatching {
                        val provider = providerFuture.get()
                        val camera = provider.bindToLifecycle(lifecycleOwner, provider.selector(), preview, capture)
                        flashUnit = camera.cameraInfo.hasFlashUnit()
                        binding = CameraBinding(capture, context.cacheDir)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        return session
    }
}

private class CameraBinding(
    val capture: ImageCapture,
    val directory: File,
)

private class CameraSession(
    private val onClose: () -> Unit,
) {
    var closed: Boolean = false
        private set

    fun close() {
        closed = true
        onClose()
    }
}

private fun ProcessCameraProvider.selector(): CameraSelector =
    if (hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
        CameraSelector.DEFAULT_BACK_CAMERA
    } else {
        CameraSelector.DEFAULT_FRONT_CAMERA
    }

private suspend fun ImageCapture.shoot(
    flash: FlashMode,
    directory: File,
): ByteArray? {
    val file = withContext(Dispatchers.IO) { File.createTempFile("camera-", ".jpg", directory) }
    val saved =
        runCatching {
            flashMode = if (flash == FlashMode.ON) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
            saveTo(file)
        }.getOrDefault(false)
    return withContext(Dispatchers.IO) {
        val bytes = if (saved) runCatching { file.readBytes() }.getOrNull() else null
        file.delete()
        bytes
    }
}

private suspend fun ImageCapture.saveTo(file: File): Boolean =
    suspendCancellableCoroutine { continuation ->
        takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            Dispatchers.IO.asExecutor(),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    continuation.resume(true)
                }

                override fun onError(exception: ImageCaptureException) {
                    continuation.resume(false)
                }
            },
        )
    }
