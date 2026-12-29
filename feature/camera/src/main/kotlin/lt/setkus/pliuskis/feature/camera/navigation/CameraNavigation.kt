package lt.setkus.pliuskis.feature.camera.navigation

import android.net.Uri
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import lt.setkus.pliuskis.feature.camera.CameraRoute

const val CAMERA_ROUTE = "camera_route"
private const val PHOTO_ARGUMENT = "photo"
private const val CAMERA_ROUTE_PATTERN = "$CAMERA_ROUTE?$PHOTO_ARGUMENT={$PHOTO_ARGUMENT}"

fun NavController.navigateToCamera(
    startingPhoto: Uri? = null,
    builder: NavOptionsBuilder.() -> Unit = {},
) {
    val route = startingPhoto?.let { "$CAMERA_ROUTE?$PHOTO_ARGUMENT=${Uri.encode(it.toString())}" } ?: CAMERA_ROUTE
    navigate(route, builder)
}

fun NavGraphBuilder.cameraScreen(
    onIdentify: (List<ByteArray>) -> Unit,
    onClose: () -> Unit,
) {
    composable(
        route = CAMERA_ROUTE_PATTERN,
        arguments =
            listOf(
                navArgument(PHOTO_ARGUMENT) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { entry ->
        val startingPhoto = remember(entry) { entry.arguments?.getString(PHOTO_ARGUMENT)?.let(Uri::parse) }
        CameraRoute(onIdentify = onIdentify, onClose = onClose, startingPhoto = startingPhoto)
    }
}
