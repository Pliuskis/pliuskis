package lt.setkus.pliuskis.feature.camera

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.presentation.camera.CameraViewModel
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.data.photo.PhotoProcessor
import org.koin.compose.koinInject

@Suppress("LongParameterList")
@Composable
fun CameraRoute(
    onIdentify: (List<ByteArray>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    startingPhoto: Uri? = null,
    camera: CameraCapture = koinInject(),
    photoProcessor: PhotoProcessor = koinInject(),
    scanAttempts: ScanAttempts = koinInject(),
) {
    val viewModel = viewModel { CameraViewModel(scanAttempts) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val intake = remember(context, photoProcessor) { PhotoIntake(context.contentResolver, photoProcessor) }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch { intake.add(source = { intake.read(uri) }, onPhoto = viewModel::addPhoto) }
            }
        }
    var startingPhotoAdded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startingPhoto) {
        if (startingPhoto != null && !startingPhotoAdded) {
            intake.add(source = { intake.read(startingPhoto) }, onPhoto = viewModel::addPhoto)
            startingPhotoAdded = true
        }
    }
    CameraScreen(
        state = state,
        cameraAvailable = camera.isAvailable(context),
        flashAvailable = camera.hasFlash,
        preview = { camera.Preview(Modifier.fillMaxSize()) },
        onSelectGuide = viewModel::selectGuide,
        onToggleFlash = viewModel::toggleFlash,
        onTakePhoto = {
            val flash = viewModel.state.value.flash
            scope.launch { intake.add(source = { camera.takePhoto(flash) }, onPhoto = viewModel::addPhoto) }
        },
        onChooseFromGallery = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemovePhoto = viewModel::removePhoto,
        onIdentify = { viewModel.identify(onIdentify) },
        onTryAgain = viewModel::dismissTips,
        onClose = onClose,
        modifier = modifier,
    )
}
