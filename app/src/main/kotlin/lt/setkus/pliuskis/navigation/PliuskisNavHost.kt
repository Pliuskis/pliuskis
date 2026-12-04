package lt.setkus.pliuskis.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import lt.setkus.feature.control.ControlPane
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.feature.devices.navigation.devicesScreen
import lt.setkus.pliuskis.feature.signin.navigation.SIGN_IN_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.signInScreen
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.welcomeScreens
import lt.setkus.pliuskis.scan.SCAN_ENTRY_ROUTE
import lt.setkus.pliuskis.scan.scanEntryScreen
import lt.setkus.pliuskis.ui.PliuskisAppState

/**
 * The app's destinations: the welcome and camera permission screens, the scan entry, sign-in and the devices (list and
 * control). [startDestination] is the first one for the session at launch (welcome when signed out, the devices when
 * signed in); after that `PliuskisAppState.showScreenFor` switches between them. Sign-in is opened from welcome.
 * [deviceListActions] go to the device list's top bar (the account menu).
 */
@Composable
fun PliuskisNavHost(
    appState: PliuskisAppState,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
    startDestination: String = DEVICES_ROUTE_PATTERN,
    deviceListActions: @Composable RowScope.() -> Unit = {},
) {
    val navController = appState.navController
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        welcomeScreens(
            navController = navController,
            onSignIn = { navController.navigate(SIGN_IN_ROUTE) },
            // PLIUS-94 seam: the camera and a chosen photo go to the scan entry screen until the camera (PLIUS-94)
            // and identification (PLIUS-98) replace it. Back from it returns to welcome.
            onOpenCamera = { navController.navigateToScanEntry() },
            onPhotoChosen = { navController.navigateToScanEntry() },
        )
        scanEntryScreen(onBack = { navController.popBackStack() })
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

private fun NavHostController.navigateToScanEntry() {
    navigate(SCAN_ENTRY_ROUTE) {
        popUpTo(WELCOME_ROUTE)
        launchSingleTop = true
    }
}
