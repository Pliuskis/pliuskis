package lt.setkus.pliuskis

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.ui.PliuskisApp
import lt.setkus.pliuskis.ui.rememberPliuskisAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val GOOGLE = "Sign in with Google"
private const val SCAN = "Scan a plant"
private const val TITLE = "Find out what your plant needs"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val CAMERA_CLOSE = "Close camera"
private const val TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class Story1LandingGateCameraGrantedTest {
    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(GrantPermissionRule.grant(Manifest.permission.CAMERA))
            .around(composeTestRule)

    private val authenticator = ScriptedAuthenticator()
    private lateinit var tokenStore: TokenStore
    private lateinit var navController: NavHostController

    private fun launchApp(storedSession: AuthTokens?) {
        tokenStore = AppInMemoryTokenStore(storedSession)
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { tokenStore }
            },
        )
        composeTestRule.setContent {
            val connectivity: NetworkConnectivity = koinInject()
            navController = rememberNavController()
            PliuskisTheme(darkTheme = false) {
                PliuskisApp(
                    connectivityMonitor = connectivity,
                    appState = rememberPliuskisAppState(connectivity, navHostController = navController),
                )
            }
        }
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForCamera() {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule
                .onAllNodesWithContentDescription(CAMERA_CLOSE)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun backStackRoutes(): List<String> {
        var routes = emptyList<String>()
        composeTestRule.runOnUiThread {
            routes = navController.currentBackStack.value.mapNotNull { it.destination.route }
        }
        return routes
    }

    @Test
    fun testStory1_firstSignInWithCameraAccessShowsTheCameraAndBackReturnsToTheHome() {
        launchApp(storedSession = null)
        waitForText(GOOGLE)

        composeTestRule.onNodeWithText(GOOGLE).performScrollTo().performClick()
        waitForCamera()

        composeTestRule.onNodeWithText(EXPLAINER_TITLE).assertDoesNotExist()
        Espresso.pressBack()
        waitForText(SCAN)
        composeTestRule.onNodeWithText(GOOGLE).assertDoesNotExist()
    }

    @Test
    fun testStory1_signOutWhileTheCameraIsOpenShowsLandingAndBackClosesTheApp() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)
        composeTestRule.onNodeWithText(SCAN).performScrollTo().performClick()
        waitForCamera()

        runBlocking { tokenStore.clear() }
        waitForText(GOOGLE)

        composeTestRule.onAllNodesWithContentDescription(CAMERA_CLOSE).assertCountEquals(0)
        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
        val activity = composeTestRule.activity
        Espresso.pressBackUnconditionally()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertTrue("Back must close the app, not return to the camera", activity.isFinishing || activity.isDestroyed)
    }

    @Test
    fun testStory1_signedInStartWithCameraAccessOpensTheCameraFromScan() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)

        composeTestRule.onNodeWithText(SCAN).performScrollTo().performClick()
        waitForCamera()

        composeTestRule.onNodeWithText(EXPLAINER_TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithText(TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(CAMERA_CLOSE).performClick()
        waitForText(SCAN)
    }
}
