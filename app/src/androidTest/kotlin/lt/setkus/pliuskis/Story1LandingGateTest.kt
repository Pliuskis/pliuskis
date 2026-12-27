package lt.setkus.pliuskis

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.core.auth.AuthNetworkException
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.SignInCancelledException
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.ui.PliuskisApp
import lt.setkus.pliuskis.ui.PliuskisAppState
import lt.setkus.pliuskis.ui.rememberPliuskisAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val BRAND = "Pliuškis"
private const val TITLE = "Find out what your plant needs"
private const val MESSAGE = "Take a photo of any houseplant. We'll name it and show you simple care steps."
private const val FREE_TO_START = "Free to start. Sign in to scan your first plant."
private const val APPLE = "Sign in with Apple"
private const val GOOGLE = "Sign in with Google"
private const val LEGAL = "By continuing you agree to the Terms and the Privacy Policy."
private const val SIGN_IN_FAILED = "Couldn't sign in. Check your connection and try again."
private const val SCAN = "Scan a plant"
private const val NO_ACCOUNT_NEEDED = "No account needed."
private const val OLD_SIGN_IN = "Sign in"
private const val ACCOUNT_MENU = "Account"
private const val SIGN_OUT = "Sign out"
private const val DELETE_ACCOUNT = "Delete account"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val CAMERA_CLOSE = "Close camera"
private const val CHECKING = "Checking your sign-in…"
private const val BACK = "Back"
private const val TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class Story1LandingGateTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val authenticator = ScriptedAuthenticator()
    private lateinit var tokenStore: TokenStore
    private lateinit var navController: NavHostController
    private lateinit var appState: PliuskisAppState

    private fun launchApp(
        storedSession: AuthTokens?,
        store: TokenStore = AppInMemoryTokenStore(storedSession),
    ) {
        tokenStore = store
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { tokenStore }
            },
        )
        composeTestRule.setContent {
            val connectivity: NetworkConnectivity = koinInject()
            val context = LocalContext.current
            val deniedCamera = remember(context) { CameraPermissionContext(context, cameraGranted = false) }
            navController = rememberNavController()
            appState = rememberPliuskisAppState(connectivity, navHostController = navController)
            CompositionLocalProvider(LocalContext provides deniedCamera) {
                PliuskisTheme(darkTheme = false) {
                    PliuskisApp(connectivityMonitor = connectivity, appState = appState)
                }
            }
        }
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForNoText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForContentDescription(description: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun tap(text: String) {
        composeTestRule.onNodeWithText(text).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun backStackRoutes(): List<String> {
        var routes = emptyList<String>()
        composeTestRule.runOnUiThread {
            routes = navController.currentBackStack.value.mapNotNull { it.destination.route }
        }
        return routes
    }

    private fun assertAppClosedByBack() {
        val activity = composeTestRule.activity
        Espresso.pressBackUnconditionally()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertTrue("Back must close the app", activity.isFinishing || activity.isDestroyed)
    }

    @Test
    fun testStory1_signedOutLaunchShowsTheLandingScreen() {
        launchApp(storedSession = null)
        waitForText(TITLE)

        listOf(BRAND, TITLE, MESSAGE, FREE_TO_START, APPLE, GOOGLE, LEGAL).forEach { text ->
            composeTestRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithText(SCAN).assertDoesNotExist()
        composeTestRule.onNodeWithText(NO_ACCOUNT_NEEDED).assertDoesNotExist()
    }

    @Test
    fun testStory1_destinationForSessionState() {
        launchApp(storedSession = null)
        waitForText(TITLE)

        assertEquals(LANDING_ROUTE, appState.destinationFor(SessionState.SignedOut))
        assertEquals(WELCOME_ROUTE, appState.destinationFor(SessionState.SignedIn))
    }

    @Test
    fun testStory1_signedOutBackStackHoldsOnlyTheLandingScreen() {
        launchApp(storedSession = null)
        waitForText(TITLE)

        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
        composeTestRule.onNodeWithText(EXPLAINER_TITLE).assertDoesNotExist()
        composeTestRule.onAllNodesWithContentDescription(CAMERA_CLOSE).assertCountEquals(0)
    }

    @Test
    fun testStory1_systemBackOnTheLandingScreenClosesTheApp() {
        launchApp(storedSession = null)
        waitForText(TITLE)

        assertAppClosedByBack()
    }

    @Test
    fun testStory1_firstSignInWithoutCameraAccessShowsTheExplainerAndBackReturnsToTheHome() {
        launchApp(storedSession = null)
        waitForText(GOOGLE)

        tap(GOOGLE)
        waitForText(EXPLAINER_TITLE)

        assertEquals(listOf(AuthProvider.GOOGLE), authenticator.signInRequests)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        waitForText(SCAN)
        composeTestRule.onNodeWithText(GOOGLE).assertDoesNotExist()
        composeTestRule.onNodeWithText(TITLE).assertIsDisplayed()
    }

    @Test
    fun testStory1_signingInWithAppleUsesTheAppleProvider() {
        launchApp(storedSession = null)
        waitForText(APPLE)

        tap(APPLE)
        waitForText(EXPLAINER_TITLE)

        assertEquals(listOf(AuthProvider.APPLE), authenticator.signInRequests)
    }

    @Test
    fun testStory1_cancelledSignInStaysOnTheLandingScreenWithoutBanner() {
        authenticator.outcomes += { throw SignInCancelledException() }
        launchApp(storedSession = null)
        waitForText(GOOGLE)

        tap(GOOGLE)

        composeTestRule.waitUntil(TIMEOUT_MILLIS) { authenticator.signInRequests.size == 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(FREE_TO_START).assertIsDisplayed()
        composeTestRule.onNodeWithText(SIGN_IN_FAILED).assertDoesNotExist()
        composeTestRule.onNodeWithText(GOOGLE).assertIsEnabled()
        composeTestRule.onNodeWithText(APPLE).assertIsEnabled()
        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
    }

    @Test
    fun testStory1_failedSignInShowsTheBannerAndAnotherTapStartsANewSignIn() {
        authenticator.outcomes += { throw IllegalStateException("sign-in failed") }
        launchApp(storedSession = null)
        waitForText(GOOGLE)

        tap(GOOGLE)
        waitForText(SIGN_IN_FAILED)

        composeTestRule.onNodeWithText(FREE_TO_START).assertDoesNotExist()
        composeTestRule.onNodeWithText(GOOGLE).assertIsEnabled()
        composeTestRule.onNodeWithText(APPLE).assertIsEnabled()

        tap(APPLE)
        waitForText(EXPLAINER_TITLE)

        assertEquals(listOf(AuthProvider.GOOGLE, AuthProvider.APPLE), authenticator.signInRequests)
    }

    @Test
    fun testStory1_offlineSignInShowsTheSameBannerWithBothButtonsEnabled() {
        authenticator.outcomes += { throw AuthNetworkException() }
        launchApp(storedSession = null)
        waitForText(APPLE)

        tap(APPLE)
        waitForText(SIGN_IN_FAILED)

        composeTestRule.onNodeWithText(GOOGLE).assertIsEnabled()
        composeTestRule.onNodeWithText(APPLE).assertIsEnabled()
        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
    }

    @Test
    fun testStory1_storedSessionNeverShowsTheLandingScreen() {
        val store = GatedTokenStore(APP_TEST_TOKENS)
        launchApp(storedSession = null, store = store)

        waitForContentDescription(CHECKING)
        composeTestRule.onNodeWithText(TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithText(GOOGLE).assertDoesNotExist()
        composeTestRule.onNodeWithText(SCAN).assertDoesNotExist()

        store.release()
        waitForText(SCAN)

        composeTestRule.onNodeWithText(GOOGLE).assertDoesNotExist()
        composeTestRule.onNodeWithText(APPLE).assertDoesNotExist()
        assertEquals(emptyList<AuthProvider>(), authenticator.signInRequests)
    }

    @Test
    fun testStory1_signedInStartOffersScanAndTheAccountMenuButNoSignIn() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)

        composeTestRule.onNodeWithText(SCAN).assertIsDisplayed()
        composeTestRule.onNodeWithText(NO_ACCOUNT_NEEDED).assertDoesNotExist()
        composeTestRule.onNode(hasText(OLD_SIGN_IN) and hasClickAction()).assertDoesNotExist()

        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()

        composeTestRule.onNodeWithText(SIGN_OUT).assertIsDisplayed()
        composeTestRule.onNodeWithText(DELETE_ACCOUNT).assertIsDisplayed()
    }

    @Test
    fun testStory1_signedInScanWithoutCameraAccessShowsTheExplainer() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)

        tap(SCAN)

        waitForText(EXPLAINER_TITLE)
    }

    @Test
    fun testStory1_signOutFromTheSignedInStartShowsTheLandingScreen() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)

        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()
        composeTestRule.onNodeWithText(SIGN_OUT).performClick()
        waitForText(GOOGLE)

        composeTestRule.onNodeWithText(TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(SCAN).assertDoesNotExist()
        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
    }

    @Test
    fun testStory1_signOutWhileTheExplainerIsOpenShowsLandingAndBackClosesTheApp() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)
        tap(SCAN)
        waitForText(EXPLAINER_TITLE)

        runBlocking { tokenStore.clear() }
        waitForText(GOOGLE)

        composeTestRule.onNodeWithText(EXPLAINER_TITLE).assertDoesNotExist()
        assertEquals(listOf(LANDING_ROUTE), backStackRoutes())
        assertAppClosedByBack()
    }

    @Test
    fun testStory1_accountDeletedShowsTheLandingScreen() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForText(SCAN)

        runBlocking { tokenStore.clear() }
        waitForNoText(SCAN)

        composeTestRule.onNodeWithText(GOOGLE).assertIsDisplayed()
    }
}
