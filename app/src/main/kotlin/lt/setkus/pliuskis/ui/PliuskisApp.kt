package lt.setkus.pliuskis.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.R
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.designsystem.component.OfflineBanner
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.component.PliuskisLoading
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.core.presentation.session.SessionViewModel
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.plants.MyPlantsScanSpace
import lt.setkus.pliuskis.feature.plants.navigation.MY_PLANTS_ROUTE
import lt.setkus.pliuskis.feature.signin.AccountDeletionDialog
import lt.setkus.pliuskis.feature.signin.AccountMenu
import lt.setkus.pliuskis.feature.signin.AnalyticsConsentDialog
import lt.setkus.pliuskis.feature.welcome.hasCameraPermission
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.navigation.PliuskisNavHost
import lt.setkus.pliuskis.navigation.startScan
import lt.setkus.pliuskis.notification.ReadyScanOpening
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PliuskisApp(
    connectivityMonitor: NetworkConnectivity,
    appState: PliuskisAppState = rememberPliuskisAppState(connectivityMonitor),
    sessionViewModel: SessionViewModel = koinViewModel(),
    readyScanOpening: ReadyScanOpening? = null,
    consent: AnalyticsConsent = koinInject(),
) {
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    val accountDeletion by sessionViewModel.accountDeletion.collectAsStateWithLifecycle()
    PliuskisBackground {
        val snackbarHostState = remember { SnackbarHostState() }
        val isOffline by appState.isOffline.collectAsStateWithLifecycle()

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .semantics { testTagsAsResourceId = true }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = isOffline, enter = expandVertically(), exit = shrinkVertically()) {
                    OfflineBanner(message = stringResource(R.string.not_network_connected))
                }
                if (session == SessionState.Checking) {
                    PliuskisLoading(contentDescription = stringResource(R.string.session_checking))
                } else {
                    val startDestination = remember { appState.destinationFor(session) }
                    PliuskisNavHost(
                        appState = appState,
                        onShowSnackbar = { message, action ->
                            snackbarHostState.showSnackbar(
                                message = message,
                                actionLabel = action,
                                duration = SnackbarDuration.Short,
                            ) == SnackbarResult.ActionPerformed
                        },
                        modifier = if (isOffline) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier,
                        startDestination = startDestination,
                        accountActions = { withMyDevices ->
                            AppAccountMenu(sessionViewModel, appState, consent, withMyDevices)
                        },
                    )
                    ScreenForSession(appState = appState, session = session)
                    ReadyScanOpener(appState = appState, opening = readyScanOpening)
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = appState.snackbarLift()),
            )
        }
        AnalyticsConsentPrompt(session = session, route = appState.currentDestination?.route, consent = consent)
        AccountDeletionDialog(
            state = accountDeletion,
            onConfirm = sessionViewModel::confirmAccountDeletion,
            onCancel = sessionViewModel::cancelAccountDeletion,
        )
    }
}

@Composable
private fun PliuskisAppState.snackbarLift(): Dp =
    if (currentDestination?.route == MY_PLANTS_ROUTE) MyPlantsScanSpace else 0.dp

@Composable
private fun AppAccountMenu(
    sessionViewModel: SessionViewModel,
    appState: PliuskisAppState,
    consent: AnalyticsConsent,
    withMyDevices: Boolean,
) {
    AccountMenu(
        onSignOut = sessionViewModel::signOut,
        onDeleteAccount = sessionViewModel::requestAccountDeletion,
        onMyDevices = if (withMyDevices) appState::openMyDevices else null,
        onSettings = appState::openSettings,
        consent = consent,
    )
}

@Composable
private fun AnalyticsConsentPrompt(
    session: SessionState,
    route: String?,
    consent: AnalyticsConsent,
) {
    if (session == SessionState.SignedIn && route == WELCOME_ROUTE) {
        AnalyticsConsentDialog(consent)
    }
}

@Composable
private fun ScreenForSession(
    appState: PliuskisAppState,
    session: SessionState,
) {
    val context = LocalContext.current
    var shownDestination by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(session) {
        val destination = appState.destinationFor(session)
        if (shownDestination != destination) {
            appState.showScreenFor(session) {
                appState.navController.startScan(cameraGranted = hasCameraPermission(context))
            }
            shownDestination = destination
        }
    }
}

@Composable
private fun ReadyScanOpener(
    appState: PliuskisAppState,
    opening: ReadyScanOpening?,
    keptScans: KeptScanStore = koinInject(),
    clock: ScanClock = koinInject(),
) {
    LaunchedEffect(opening) { opening?.let { appState.openReadyScan(it, keptScans, clock) } }
}
