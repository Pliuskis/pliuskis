package lt.setkus.pliuskis.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.deleteExpired
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.feature.scan.navigation.ScanStart
import lt.setkus.pliuskis.feature.scan.navigation.navigateToReadyScan
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.navigateToSettings
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.notification.ReadyScanOpening

private const val STOP_TIMEOUT_MILLIS = 5_000L

fun startDestinationFor(session: SessionState): String =
    if (session ==
        SessionState.SignedIn
    ) {
        WELCOME_ROUTE
    } else {
        LANDING_ROUTE
    }

@Composable
fun rememberPliuskisAppState(
    connectivity: NetworkConnectivity,
    navHostController: NavHostController = rememberNavController(),
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): PliuskisAppState =
    remember(navHostController, coroutineScope) {
        PliuskisAppState(navHostController, coroutineScope, connectivity)
    }

@Stable
class PliuskisAppState(
    val navController: NavHostController,
    coroutineScope: CoroutineScope,
    connectivity: NetworkConnectivity,
) {
    val currentDestination: NavDestination?
        @Composable get() = navController.currentBackStackEntryAsState().value?.destination

    val isOffline =
        connectivity.isOnline
            .map(Boolean::not)
            .stateIn(
                scope = coroutineScope,
                started = WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = false,
            )

    val scanStart = ScanStart()

    fun destinationFor(session: SessionState): String = startDestinationFor(session)

    fun openMyDevices() {
        navController.navigate(DEVICES_ROUTE_PATTERN)
    }

    fun openSettings() {
        navController.navigateToSettings()
    }

    suspend fun openReadyScan(
        opening: ReadyScanOpening,
        keptScans: KeptScanStore,
        clock: ScanClock,
    ) {
        val scanId = (opening as? ReadyScanOpening.Scan)?.scanId
        keptScans.deleteExpired(clock.nowMillis())
        val ready = keptScans.all().any { it.state is KeptScanState.Ready && (scanId == null || it.id == scanId) }
        if (ready) navController.navigateToReadyScan(scanStart, scanId)
    }

    fun showScreenFor(
        session: SessionState,
        onSignedIn: () -> Unit = {},
    ) {
        val destination = destinationFor(session)
        val current = navController.currentBackStackEntry?.destination?.route
        if (current != null && current != destination) {
            navController.navigate(destination) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            if (session == SessionState.SignedIn) onSignedIn()
        }
    }
}
