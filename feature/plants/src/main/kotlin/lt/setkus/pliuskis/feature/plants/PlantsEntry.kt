package lt.setkus.pliuskis.feature.plants

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun hasPlantsToShow(viewModel: MyPlantsViewModel = koinViewModel()): Boolean {
    val state by viewModel.state.collectAsStateWithLifecycle()
    return when (val current = state) {
        MyPlantsState.Loading -> false
        MyPlantsState.Error -> true
        is MyPlantsState.Content -> current.plants.isNotEmpty()
    }
}
