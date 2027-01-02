package lt.setkus.pliuskis.feature.plants.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsViewModel
import lt.setkus.pliuskis.feature.plants.MyPlantsScreen
import org.koin.androidx.compose.koinViewModel

const val MY_PLANTS_ROUTE = "my_plants_route"

fun NavGraphBuilder.myPlantsScreen(
    navController: NavController,
    onScanPlant: () -> Unit,
) {
    composable(route = MY_PLANTS_ROUTE) {
        val viewModel: MyPlantsViewModel = koinViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        MyPlantsScreen(
            state = state,
            loadPhoto = viewModel::photo,
            onBack = { navController.popBackStack(MY_PLANTS_ROUTE, inclusive = true) },
            onRetry = viewModel::retry,
            onScanPlant = onScanPlant,
        )
    }
}

fun NavController.navigateToMyPlants() {
    navigate(MY_PLANTS_ROUTE) { launchSingleTop = true }
}
