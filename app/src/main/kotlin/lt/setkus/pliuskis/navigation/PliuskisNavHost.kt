package lt.setkus.pliuskis.navigation

import android.net.Uri
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.navOptions
import kotlinx.coroutines.launch
import lt.setkus.feature.control.ControlPane
import lt.setkus.pliuskis.R
import lt.setkus.pliuskis.feature.camera.navigation.CAMERA_ROUTE
import lt.setkus.pliuskis.feature.camera.navigation.cameraScreen
import lt.setkus.pliuskis.feature.camera.navigation.navigateToCamera
import lt.setkus.pliuskis.feature.devices.navigation.devicesScreen
import lt.setkus.pliuskis.feature.plants.hasPlantsToShow
import lt.setkus.pliuskis.feature.plants.navigation.myPlantsScreen
import lt.setkus.pliuskis.feature.plants.navigation.navigateToMyPlants
import lt.setkus.pliuskis.feature.scan.navigation.SCAN_ROUTE
import lt.setkus.pliuskis.feature.scan.navigation.navigateToScan
import lt.setkus.pliuskis.feature.scan.navigation.scanGraph
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.landingScreen
import lt.setkus.pliuskis.feature.signin.navigation.settingsScreen
import lt.setkus.pliuskis.feature.welcome.hasCameraPermission
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.navigateToCameraExplainer
import lt.setkus.pliuskis.feature.welcome.navigation.welcomeScreens
import lt.setkus.pliuskis.scan.KeptScanEffects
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
    val scanStart = appState.scanStart
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        landingScreen()
        settingsScreen(onBack = { navController.popBackStack() })
        welcomeScreens(
            navController = navController,
            onOpenCamera = { navController.openCamera(startingPhoto = null) },
            onPhotoChosen = { photo -> navController.openCamera(startingPhoto = photo) },
            homeActions = { accountActions(true) },
            openMyPlants = { if (hasPlantsToShow()) navController::navigateToMyPlants else null },
        )
        myPlantsScreen(
            navController = navController,
            onScanPlant = { navController.startScan(cameraGranted = hasCameraPermission(context)) },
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
            onPlantSaved = { name ->
                navController.showSavedPlant()
                scope.launch { onShowSnackbar(context.getString(R.string.plant_saved, name), null) }
            },
        )
        devicesScreen(
            detailPane = { deviceId, deviceName, showBack, onBack ->
                ControlPane(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    showBack = showBack,
                    onBackClick = onBack,
                )
            },
            topBarActions = { accountActions(false) },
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

private fun NavHostController.showSavedPlant() {
    if (currentDestination?.route == SCAN_ROUTE) {
        if (!popBackStack(WELCOME_ROUTE, inclusive = false)) {
            navigate(WELCOME_ROUTE) { popUpTo(graph.id) { inclusive = true } }
        }
        navigateToMyPlants()
    }
}

private fun NavHostController.backToHome() {
    val home = graph.findStartDestination().id
    val leftScan = currentDestination?.route == SCAN_ROUTE
    if (leftScan && !popBackStack(home, inclusive = false)) {
        navigate(home, null, navOptions { popUpTo(graph.id) { inclusive = true } })
    }
}
