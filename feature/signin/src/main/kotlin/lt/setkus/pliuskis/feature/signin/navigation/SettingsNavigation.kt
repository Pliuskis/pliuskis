package lt.setkus.pliuskis.feature.signin.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.feature.signin.SettingsScreen
import org.koin.compose.koinInject

const val SETTINGS_ROUTE = "settings_route"

fun NavController.navigateToSettings() {
    navigate(SETTINGS_ROUTE) { launchSingleTop = true }
}

fun NavGraphBuilder.settingsScreen(onBack: () -> Unit) {
    composable(route = SETTINGS_ROUTE) {
        val photoTraining: PhotoTrainingChoice = koinInject()
        SettingsScreen(photoTraining = photoTraining, onBack = onBack)
    }
}
