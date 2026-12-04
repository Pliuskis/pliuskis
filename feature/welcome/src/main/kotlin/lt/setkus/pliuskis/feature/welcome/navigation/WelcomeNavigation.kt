package lt.setkus.pliuskis.feature.welcome.navigation

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.feature.welcome.CameraDeniedScreen
import lt.setkus.pliuskis.feature.welcome.CameraExplainerScreen
import lt.setkus.pliuskis.feature.welcome.WelcomeScreen
import lt.setkus.pliuskis.feature.welcome.hasCameraPermission
import lt.setkus.pliuskis.feature.welcome.openAppSettings

/** The first screen of a signed-out app. */
const val WELCOME_ROUTE = "welcome_route"
internal const val CAMERA_EXPLAINER_ROUTE = "camera_explainer_route"
internal const val CAMERA_DENIED_ROUTE = "camera_denied_route"

/**
 * The welcome screen and the camera permission screens (PLIUS-93). "Scan a plant" opens the camera at once when the
 * camera may be used, otherwise the explainer first; its "Allow camera" asks the system, and a refusal shows the
 * denied screen. Back on either camera screen returns to welcome.
 *
 * PLIUS-94 seam: the app decides where the camera ([onOpenCamera]) and a photo from the system photo picker
 * ([onPhotoChosen]) lead; for now both go to the app's scan entry screen. [onSignIn] opens sign-in.
 * [isCameraGranted] and [openSettings] are the platform calls, replaced in tests.
 */
@Suppress("LongParameterList")
fun NavGraphBuilder.welcomeScreens(
    navController: NavController,
    onSignIn: () -> Unit,
    onOpenCamera: () -> Unit,
    onPhotoChosen: (Uri) -> Unit,
    isCameraGranted: (Context) -> Boolean = ::hasCameraPermission,
    openSettings: (Context) -> Unit = ::openAppSettings,
) {
    composable(route = WELCOME_ROUTE) {
        val context = LocalContext.current
        WelcomeScreen(
            onScanPlant = {
                if (isCameraGranted(context)) onOpenCamera() else navController.navigate(CAMERA_EXPLAINER_ROUTE)
            },
            onSignIn = onSignIn
        )
    }
    composable(route = CAMERA_EXPLAINER_ROUTE) {
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                onOpenCamera()
            } else {
                // The denied screen replaces the explainer, so its Back returns to welcome.
                navController.navigate(CAMERA_DENIED_ROUTE) {
                    popUpTo(CAMERA_EXPLAINER_ROUTE) { inclusive = true }
                }
            }
        }
        val gallery = rememberPhotoPicker(onPhotoChosen)
        CameraExplainerScreen(
            onAllowCamera = { permission.launch(Manifest.permission.CAMERA) },
            onChooseFromGallery = { gallery.launchForImage() },
            onBack = { navController.popBackStack() }
        )
    }
    composable(route = CAMERA_DENIED_ROUTE) {
        val context = LocalContext.current
        val gallery = rememberPhotoPicker(onPhotoChosen)
        CameraDeniedScreen(
            onChooseFromGallery = { gallery.launchForImage() },
            onOpenSettings = { openSettings(context) },
            onBack = { navController.popBackStack() }
        )
    }
}

/** The system photo picker; it needs no permission. A cancelled pick returns no photo and changes nothing. */
@Composable
private fun rememberPhotoPicker(
    onPhotoChosen: (Uri) -> Unit,
): ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?> =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotoChosen(uri)
    }

private fun ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>.launchForImage() {
    launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
}
