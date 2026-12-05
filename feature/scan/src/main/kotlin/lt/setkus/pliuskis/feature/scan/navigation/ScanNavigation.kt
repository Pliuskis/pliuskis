package lt.setkus.pliuskis.feature.scan.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.feature.scan.ScanFlow
import org.koin.androidx.compose.koinViewModel

const val SCAN_ROUTE = "scan_route"

fun NavGraphBuilder.scanGraph(
    onRetake: () -> Unit,
    scanViewModel: @Composable () -> ScanViewModel = { koinViewModel() },
) {
    composable(route = SCAN_ROUTE) {
        ScanFlow(viewModel = scanViewModel(), onRetake = onRetake)
    }
}
