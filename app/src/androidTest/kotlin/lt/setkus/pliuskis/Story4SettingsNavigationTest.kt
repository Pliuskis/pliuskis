package lt.setkus.pliuskis

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.data.privacy.PhotoTrainingResettingTokenStore
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.feature.signin.navigation.SETTINGS_ROUTE
import lt.setkus.pliuskis.ui.PliuskisApp
import lt.setkus.pliuskis.ui.PliuskisAppState
import lt.setkus.pliuskis.ui.rememberPliuskisAppState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val ACCOUNT_MENU = "Account"
private const val MY_DEVICES = "My devices"
private const val SETTINGS = "Settings"
private const val SHARE_USAGE_DATA = "Share usage data"
private const val SIGN_OUT = "Sign out"
private const val SCAN = "Scan a plant"
private const val GARDEN_TITLE = "Your garden"
private const val PRIVACY = "Privacy"
private const val TRAINING_LABEL = "Use my photos to improve plant identification"
private const val GOOGLE = "Sign in with Google"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val BACK = "Back"
private const val TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class Story4SettingsNavigationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private lateinit var appState: PliuskisAppState
    private lateinit var choice: PhotoTrainingChoice

    @Before
    fun resetChoice() {
        choice = GlobalContext.get().get()
        choice.set(false)
    }

    @After
    fun restoreChoice() {
        choice.set(false)
    }

    private fun launchApp(store: TokenStore? = null) {
        val tokens = store ?: AppInMemoryTokenStore(APP_TEST_TOKENS)
        loadKoinModules(
            module {
                single<Authenticator> { AppFakeAuthenticator() }
                single<TokenStore> { tokens }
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

    private fun openAccountMenu() {
        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()
        composeTestRule.waitForIdle()
    }

    private fun openDeviceList() {
        waitForText(SCAN)
        openAccountMenu()
        composeTestRule.onNodeWithText(MY_DEVICES).performClick()
        waitForText(GARDEN_TITLE)
    }

    private fun backStackRoutes(): List<String> {
        var routes = emptyList<String>()
        composeTestRule.runOnUiThread {
            routes = navController.currentBackStack.value.mapNotNull { it.destination.route }
        }
        return routes
    }

    private fun pressSystemBack() {
        Espresso.pressBack()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory4_theHomeAccountMenuListsSettingsBetweenMyDevicesAndShareUsageData() {
        launchApp()
        waitForText(SCAN)

        openAccountMenu()

        val tops =
            listOf(MY_DEVICES, SETTINGS, SHARE_USAGE_DATA, SIGN_OUT).map { text ->
                composeTestRule
                    .onNodeWithText(text)
                    .assertIsDisplayed()
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.distinct().size)
    }

    @Test
    fun testStory4_theDeviceListAccountMenuListsSettings() {
        launchApp()
        openDeviceList()

        openAccountMenu()

        composeTestRule.onNodeWithText(SETTINGS).assertIsDisplayed()
        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsDisplayed()
        composeTestRule.onAllNodesWithText(MY_DEVICES).assertCountEquals(0)
    }

    @Test
    fun testStory4_settingsFromTheHomeShowsTheSwitchOffAndSystemBackShowsTheHome() {
        launchApp()
        waitForText(SCAN)
        openAccountMenu()

        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)

        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().assertIsOff()
        assertTrue(backStackRoutes().contains(SETTINGS_ROUTE))
        pressSystemBack()
        waitForText(SCAN)

        assertFalse(backStackRoutes().contains(SETTINGS_ROUTE))
        composeTestRule.onAllNodesWithText(PRIVACY).assertCountEquals(0)
    }

    @Test
    fun testStory4_theTopBarBackOfSettingsFromTheHomeShowsTheHome() {
        launchApp()
        waitForText(SCAN)
        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)

        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        waitForText(SCAN)

        assertFalse(backStackRoutes().contains(SETTINGS_ROUTE))
        composeTestRule.onAllNodesWithText(PRIVACY).assertCountEquals(0)
    }

    @Test
    fun testStory4_settingsFromTheDeviceListReturnsToTheDeviceListOnSystemBackAndOnTopBarBack() {
        launchApp()
        openDeviceList()
        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)

        pressSystemBack()
        waitForText(GARDEN_TITLE)
        composeTestRule.onAllNodesWithText(SCAN).assertCountEquals(0)

        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        waitForText(GARDEN_TITLE)

        composeTestRule.onAllNodesWithText(SCAN).assertCountEquals(0)
        assertFalse(backStackRoutes().contains(SETTINGS_ROUTE))
    }

    @Test
    fun testStory4_turningTheSwitchOnChangesTheSharedChoice() {
        launchApp()
        waitForText(SCAN)
        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)

        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(choice.allowed.value)
        composeTestRule.onNodeWithText(TRAINING_LABEL).assertIsOn()
    }

    @Test
    fun testStory4_afterSigningOutAndInAgainSettingsShowsTheSwitchOff() {
        val store = PhotoTrainingResettingTokenStore(AppInMemoryTokenStore(APP_TEST_TOKENS), choice)
        launchApp(store)
        waitForText(SCAN)
        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)
        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(TRAINING_LABEL).assertIsOn()
        assertTrue(choice.allowed.value)
        pressSystemBack()
        waitForText(SCAN)

        openAccountMenu()
        composeTestRule.onNodeWithText(SIGN_OUT).performClick()
        waitForText(GOOGLE)
        composeTestRule.onNodeWithText(GOOGLE).performScrollTo().performClick()
        waitForText(EXPLAINER_TITLE)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        waitForText(SCAN)
        openAccountMenu()
        composeTestRule.onNodeWithText(SETTINGS).performClick()
        waitForText(PRIVACY)

        assertFalse(choice.allowed.value)
        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().assertIsOff()
        waitForNoText(GOOGLE)
    }
}
