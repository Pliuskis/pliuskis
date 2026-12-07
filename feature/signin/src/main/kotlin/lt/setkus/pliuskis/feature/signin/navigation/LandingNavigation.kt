package lt.setkus.pliuskis.feature.signin.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.feature.signin.LandingRoute

const val LANDING_ROUTE = "landing_route"

fun NavGraphBuilder.landingScreen() {
    composable(route = LANDING_ROUTE) {
        LandingRoute()
    }
}
