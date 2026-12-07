package lt.setkus.pliuskis.navigation

import android.net.Uri
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import lt.setkus.feature.control.ControlPane
import lt.setkus.pliuskis.feature.camera.navigation.cameraScreen
import lt.setkus.pliuskis.feature.camera.navigation.navigateToCamera
import lt.setkus.pliuskis.feature.devices.navigation.devicesScreen
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.landingScreen
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.navigateToCameraExplainer
import lt.setkus.pliuskis.feature.welcome.navigation.welcomeScreens
import lt.setkus.pliuskis.scan.IDENTIFY_PLACEHOLDER_ROUTE
import lt.setkus.pliuskis.scan.identifyPlaceholderScreen
import lt.setkus.pliuskis.ui.PliuskisAppState

@Composable
fun PliuskisNavHost(
    appState: PliuskisAppState,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
    startDestination: String = LANDING_ROUTE,
    accountActions: @Composable RowScope.(withMyDevices: Boolean) -> Unit = {},
) {
    val navController = appState.navController
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        landingScreen()
        welcomeScreens(
            navController = navController,
            onOpenCamera = { navController.openCamera(startingPhoto = null) },
            onPhotoChosen = { photo -> navController.openCamera(startingPhoto = photo) },
            homeActions = { accountActions(true) },
        )
        cameraScreen(
            onIdentify = { navController.navigate(IDENTIFY_PLACEHOLDER_ROUTE) },
            onClose = { navController.popBackStack() },
        )
        identifyPlaceholderScreen(onBack = { navController.popBackStack() })
        devicesScreen(
            detailPane = { deviceId, deviceName, showBack, onBack ->
                ControlPane(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    showBack = showBack,
                    onBackClick = onBack
                )
            },
            topBarActions = { accountActions(false) }
        )
    }
}

fun NavHostController.startScan(cameraGranted: Boolean) {
    if (cameraGranted) openCamera(startingPhoto = null) else navigateToCameraExplainer()
}

private fun NavHostController.openCamera(startingPhoto: Uri?) {
    navigateToCamera(startingPhoto) {
        popUpTo(WELCOME_ROUTE)
        launchSingleTop = true
    }
}
