package lt.setkus.pliuskis.feature.scan.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun PlantSearchRoute(
    session: Int,
    onChoose: (CareCardTarget) -> Unit,
    onRetake: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: PlantSearchViewModel = koinViewModel(key = "plant-search-$session")
    val text by viewModel.text.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlantSearchScreen(
        text = text,
        state = state,
        onTextChange = viewModel::onQueryChange,
        onChoose = { speciesId -> viewModel.choose(speciesId)?.let(onChoose) },
        onRetake = onRetake,
        onBack = onBack,
        modifier = modifier,
    )
}
