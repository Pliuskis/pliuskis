package lt.setkus.pliuskis.navigation

import android.net.Uri
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.navOptions
import lt.setkus.feature.control.ControlPane
import lt.setkus.pliuskis.feature.camera.navigation.CAMERA_ROUTE
import lt.setkus.pliuskis.feature.camera.navigation.cameraScreen
import lt.setkus.pliuskis.feature.camera.navigation.navigateToCamera
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.feature.devices.navigation.devicesScreen
import lt.setkus.pliuskis.feature.scan.navigation.SCAN_ROUTE
import lt.setkus.pliuskis.feature.scan.navigation.navigateToScan
import lt.setkus.pliuskis.feature.scan.navigation.scanGraph
import lt.setkus.pliuskis.feature.signin.navigation.SIGN_IN_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.signInScreen
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.welcomeScreens
import lt.setkus.pliuskis.scan.KeptScanEffects
import lt.setkus.pliuskis.ui.PliuskisAppState

@Composable
fun PliuskisNavHost(
    appState: PliuskisAppState,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
    startDestination: String = DEVICES_ROUTE_PATTERN,
    deviceListActions: @Composable RowScope.() -> Unit = {},
) {
    val navController = appState.navController
    val scanStart = appState.scanStart
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        welcomeScreens(
            navController = navController,
            onSignIn = { navController.navigate(SIGN_IN_ROUTE) },
            onOpenCamera = { navController.openCamera(startingPhoto = null) },
            onPhotoChosen = { photo -> navController.openCamera(startingPhoto = photo) },
        )
        cameraScreen(
            onIdentify = { photos -> navController.navigateToScan(scanStart, photos) },
            onClose = { navController.popBackStack() },
        )
        scanGraph(
            onRetake = navController::leaveScan,
            onBackToHome = navController::backToHome,
            start = scanStart,
            backGoesHome = { !navController.cameFromCamera() },
            keptScanEffects = { KeptScanEffects() },
        )
        signInScreen()
        devicesScreen(
            detailPane = { deviceId, deviceName, showBack, onBack ->
                ControlPane(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    showBack = showBack,
                    onBackClick = onBack
                )
            },
            topBarActions = deviceListActions
        )
    }
}

private fun NavHostController.openCamera(startingPhoto: Uri?) {
    navigateToCamera(startingPhoto) {
        popUpTo(WELCOME_ROUTE)
        launchSingleTop = true
    }
}

private fun NavHostController.cameFromCamera(): Boolean =
    previousBackStackEntry?.destination?.route?.startsWith(CAMERA_ROUTE) == true

private fun NavHostController.leaveScan() {
    if (currentDestination?.route == SCAN_ROUTE) {
        if (cameFromCamera()) {
            popBackStack()
        } else {
            navigateToCamera { popUpTo(SCAN_ROUTE) { inclusive = true } }
        }
    }
}

private fun NavHostController.backToHome() {
    val home = graph.findStartDestination().id
    val leftScan = currentDestination?.route == SCAN_ROUTE
    if (leftScan && !popBackStack(home, inclusive = false)) {
        navigate(home, null, navOptions { popUpTo(graph.id) { inclusive = true } })
    }
}
