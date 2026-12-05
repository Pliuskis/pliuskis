package lt.setkus.pliuskis

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.ui.PliuskisApp
import lt.setkus.pliuskis.ui.rememberPliuskisAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import lt.setkus.pliuskis.feature.devices.R as DevicesR

private const val GOOGLE_BUTTON = "Continue with Google"
private const val SCAN = "Scan a plant"
private const val WELCOME_SIGN_IN = "Sign in"
private const val ACCOUNT_MENU = "Account"
private const val SIGN_OUT = "Sign out"
private const val DELETE_ACCOUNT = "Delete account"
private const val TIMEOUT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
class Story1SignInNavigationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val authenticator = AppFakeAuthenticator()
    private lateinit var tokenStore: AppInMemoryTokenStore
    private lateinit var navController: NavHostController

    private val devicesTitle: String
        get() = composeTestRule.activity.getString(DevicesR.string.devices_title)

    private fun launchApp(storedSession: AuthTokens?) {
        tokenStore = AppInMemoryTokenStore(storedSession)
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { tokenStore }
            }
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

    private fun waitForDeviceList() = waitForText(devicesTitle)

    private fun openSignIn() {
        waitForText(SCAN)
        composeTestRule.onNodeWithText(WELCOME_SIGN_IN).performScrollTo().performClick()
        waitForText(GOOGLE_BUTTON)
    }

    private fun devicesEntry(): NavBackStackEntry {
        lateinit var entry: NavBackStackEntry
        composeTestRule.runOnUiThread { entry = navController.getBackStackEntry(DEVICES_ROUTE_PATTERN) }
        return entry
    }

    @Test
    fun testStory1_signedOutLaunchReachesSignInFromWelcome() {
        launchApp(storedSession = null)

        openSignIn()

        composeTestRule.onNodeWithText(GOOGLE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithText(devicesTitle).assertDoesNotExist()
    }

    @Test
    fun testStory1_signingInShowsDeviceListAndBackClosesApp() {
        launchApp(storedSession = null)
        openSignIn()

        composeTestRule.onNodeWithText(GOOGLE_BUTTON).performClick()
        waitForDeviceList()

        assertEquals(listOf(AuthProvider.GOOGLE), authenticator.signInRequests)
        composeTestRule.onNodeWithText(GOOGLE_BUTTON).assertDoesNotExist()

        val activity = composeTestRule.activity
        Espresso.pressBackUnconditionally()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        assertTrue("Back after sign-in must close the app", activity.isFinishing || activity.isDestroyed)
    }

    @Test
    fun testStory1_signedInLaunchShowsDeviceListFirst() {
        launchApp(storedSession = APP_TEST_TOKENS)

        waitForDeviceList()

        composeTestRule.onNodeWithText(GOOGLE_BUTTON).assertDoesNotExist()
        assertEquals(emptyList<AuthProvider>(), authenticator.signInRequests)
    }

    @Test
    fun testStory1_signOutAndDeleteAccountAreReachableFromDeviceList() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForDeviceList()

        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()

        composeTestRule.onNodeWithText(SIGN_OUT).assertIsDisplayed()
        composeTestRule.onNodeWithText(DELETE_ACCOUNT).assertIsDisplayed()
    }

    @Test
    fun testStory1_signOutShowsSignInAndClearsDeviceScreens() {
        launchApp(storedSession = APP_TEST_TOKENS)
        waitForDeviceList()
        val devices = devicesEntry()

        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()
        composeTestRule.onNodeWithText(SIGN_OUT).performClick()
        waitForText(SCAN)

        composeTestRule.onNodeWithText(SCAN).assertIsDisplayed()
        composeTestRule.onNodeWithText(devicesTitle).assertDoesNotExist()
        assertEquals(listOf(APP_TEST_TOKENS.refreshToken), authenticator.revokedRefreshTokens)
        assertEquals(null, tokenStore.stored)
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { devices.lifecycle.currentState == Lifecycle.State.DESTROYED }
    }
}
