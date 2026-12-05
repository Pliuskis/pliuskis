package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import lt.setkus.pliuskis.core.presentation.scan.ScanState

@Composable
fun ScanScreen(state: ScanState, actions: ScanScreenActions, modifier: Modifier = Modifier) {
    when (state) {
        ScanState.Capturing -> Box(modifier = modifier.fillMaxSize())
        is ScanState.Uploading, is ScanState.Analysing -> IdentifyingScreen(
            onBack = actions.onRetake,
            modifier = modifier
        )
        is ScanState.Identified -> IdentifiedScreen(state = state, actions = actions, modifier = modifier)
        is ScanState.LowConfidence -> LowConfidenceScreen(state = state, actions = actions, modifier = modifier)
        is ScanState.NoPlantFound -> NoPlantScreen(state = state, actions = actions, modifier = modifier)
        is ScanState.QueuedOffline -> OfflineScreen(actions = actions, modifier = modifier)
        is ScanState.Error -> ScanErrorScreen(reason = state.reason, actions = actions, modifier = modifier)
    }
}
