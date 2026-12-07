package lt.setkus.pliuskis.feature.scan.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.feature.scan.ScanFlow
import org.koin.androidx.compose.koinViewModel

const val SCAN_ROUTE = "scan_route"

class ScanStart {
    private var request: ((ScanViewModel) -> Unit)? = null

    fun hand(photos: List<ByteArray>) {
        val handed = photos.toList()
        request = { it.scan(handed) }
    }

    fun handReady(scanId: String?) {
        request = { viewModel -> scanId?.let(viewModel::openReady) ?: viewModel.openOldestReady() }
    }

    internal fun take(): ((ScanViewModel) -> Unit)? = request.also { request = null }
}

fun NavController.navigateToScan(start: ScanStart, photos: List<ByteArray>) {
    start.hand(photos)
    navigate(SCAN_ROUTE) { launchSingleTop = true }
}

fun NavController.navigateToReadyScan(start: ScanStart, scanId: String?) {
    start.handReady(scanId)
    navigate(SCAN_ROUTE) { launchSingleTop = true }
}

@Suppress("LongParameterList")
fun NavGraphBuilder.scanGraph(
    onRetake: () -> Unit,
    onBackToHome: () -> Unit = {},
    start: ScanStart? = null,
    backGoesHome: () -> Boolean = { false },
    keptScanEffects: @Composable () -> Unit = {},
    scanViewModel: @Composable () -> ScanViewModel = { koinViewModel() },
) {
    composable(route = SCAN_ROUTE) {
        val viewModel = scanViewModel()
        LaunchedEffect(viewModel) { start?.take()?.invoke(viewModel) }
        ScanFlow(
            viewModel = viewModel,
            onRetake = onRetake,
            onBackToHome = onBackToHome,
            backGoesHome = backGoesHome,
            keptScanEffects = keptScanEffects,
        )
    }
}
