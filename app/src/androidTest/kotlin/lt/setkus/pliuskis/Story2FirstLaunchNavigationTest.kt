package lt.setkus.pliuskis

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.ui.PliuskisApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import lt.setkus.pliuskis.feature.devices.R as DevicesR

private const val SCAN = "Scan a plant"
private const val WELCOME_TITLE = "Find out what your plant needs"
private const val SIGN_IN = "Sign in"
private const val GOOGLE_BUTTON = "Continue with Google"
private const val APPLE_BUTTON = "Sign in with Apple"
private const val ACCOUNT_MENU = "Account"
private const val SIGN_OUT = "Sign out"
private const val TIMEOUT_MILLIS = 5_000L

/**
 * STORY-2 (first_launch_scan, PLIUS-93), AC8 and AC9: the real app with a fake session (no stored session at launch).
 * It starts at the welcome screen without asking to sign in; sign-in is one tap away for people who want their
 * devices, and signing out returns to the welcome screen.
 */
@RunWith(AndroidJUnit4::class)
class Story2FirstLaunchNavigationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val devicesTitle: String
        get() = composeTestRule.activity.getString(DevicesR.string.devices_title)

    private fun launchSignedOut() {
        val authenticator = AppFakeAuthenticator()
        val tokenStore = AppInMemoryTokenStore(initial = null)
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { tokenStore }
            }
        )
        composeTestRule.setContent {
            val connectivity: NetworkConnectivity = koinInject()
            PliuskisTheme(darkTheme = false) { PliuskisApp(connectivityMonitor = connectivity) }
        }
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // AC8
    // GIVEN no stored session (a first launch)
    // WHEN the app starts
    // THEN the welcome screen is the first screen and no sign-in button is shown
    @Test
    fun testStory2_firstLaunchShowsWelcomeNotSignIn() {
        launchSignedOut()

        waitForText(SCAN)

        composeTestRule.onNodeWithText(WELCOME_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(GOOGLE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithText(APPLE_BUTTON).assertDoesNotExist()
    }

    // AC9
    // GIVEN the welcome screen
    // WHEN the user taps "Sign in", signs in with Google, then signs out from the account menu
    // THEN the sign-in screen, then the device list, then the welcome screen are shown
    @Test
    fun testStory2_signInFromWelcomeThenSignOutReturnsToWelcome() {
        launchSignedOut()
        waitForText(SCAN)

        composeTestRule.onNodeWithText(SIGN_IN).performScrollTo().performClick()
        waitForText(GOOGLE_BUTTON)
        composeTestRule.onNodeWithText(GOOGLE_BUTTON).performClick()
        waitForText(devicesTitle)
        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()
        composeTestRule.onNodeWithText(SIGN_OUT).performClick()
        waitForText(SCAN)

        composeTestRule.onNodeWithText(WELCOME_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(devicesTitle).assertDoesNotExist()
    }
}
