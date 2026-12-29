package lt.setkus.pliuskis

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import lt.setkus.pliuskis.feature.camera.CameraCapture
import lt.setkus.pliuskis.ui.PliuskisApp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val SCAN = "Scan a plant"
private const val WELCOME_TITLE = "Find out what your plant needs"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val CHOOSE_FROM_GALLERY = "Choose from gallery"
private const val OLD_SCAN_ENTRY_MESSAGE =
    "Scanning comes next. Soon the camera opens here and Pliuškis names your plant."
private const val TAKE_PHOTO = "Take photo"
private const val CLOSE_CAMERA = "Close camera"
private const val NO_PHOTOS = "0 of 3 photos"
private const val ONE_PHOTO = "1 of 3 photos"
private const val IDENTIFY_ONE = "Identify (1 photo)"
private const val IDENTIFYING = "Identifying your plant…"
private const val PLACEHOLDER_TEXT = "Pliuškis will name your plant here."
private const val CANCEL = "Cancel"
private const val TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class Story3CameraNavigationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = AppPhotoPickerRegistry()

    private fun launchSignedIn(cameraGranted: Boolean) {
        val authenticator = AppFakeAuthenticator()
        val tokenStore = AppInMemoryTokenStore(initial = APP_TEST_TOKENS)
        val camera = AppFakeCameraCapture()
        loadKoinModules(
            listOf(
                module {
                    single<Authenticator> { authenticator }
                    single<TokenStore> { tokenStore }
                    single<CameraCapture> { camera }
                },
                appScanFakesModule(
                    repository = AppFakeScanRepository(),
                    connectivity = AppFakeScanConnectivity(online = true),
                    keptScans = AppInMemoryKeptScans(),
                ),
            ),
        )
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = registry
            }
        composeTestRule.setContent {
            val connectivity: NetworkConnectivity = koinInject()
            val context = LocalContext.current
            val permissionContext = remember(context) { CameraPermissionContext(context, cameraGranted) }
            CompositionLocalProvider(
                LocalContext provides permissionContext,
                LocalActivityResultRegistryOwner provides owner,
            ) {
                PliuskisTheme(darkTheme = false) { PliuskisApp(connectivityMonitor = connectivity) }
            }
        }
        waitForText(SCAN)
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForLabel(label: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun tapScan() {
        composeTestRule.onNodeWithText(SCAN).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun tapLabel(label: String) {
        composeTestRule.onNodeWithContentDescription(label).performClick()
        composeTestRule.waitForIdle()
    }

    private fun openCamera() {
        tapScan()
        waitForLabel(TAKE_PHOTO)
    }

    private fun assertWelcomeShown() {
        waitForText(WELCOME_TITLE)
        composeTestRule.onNodeWithText(WELCOME_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(SCAN).assertIsDisplayed()
        assertTrue(
            "the camera must be gone",
            composeTestRule.onAllNodesWithContentDescription(TAKE_PHOTO).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun testStory3_scanWithCameraAccessOpensTheCameraNotTheScanEntryScreen() {
        launchSignedIn(cameraGranted = true)

        openCamera()

        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).assertIsDisplayed()
        composeTestRule.onNodeWithText(NO_PHOTOS).assertIsDisplayed()
        composeTestRule.onNodeWithText(OLD_SCAN_ENTRY_MESSAGE).assertDoesNotExist()
    }

    @Test
    fun testStory3_photoChosenOnTheExplainerOpensTheCameraWithIt() {
        launchSignedIn(cameraGranted = false)
        registry.answer = appFixtureUri()
        tapScan()
        waitForText(EXPLAINER_TITLE)

        composeTestRule.onNodeWithText(CHOOSE_FROM_GALLERY).performScrollTo().performClick()
        waitForText(ONE_PHOTO)

        composeTestRule.onNodeWithText(ONE_PHOTO).assertIsDisplayed()
        composeTestRule.onNodeWithText(IDENTIFY_ONE).assertIsDisplayed()
    }

    @Test
    fun testStory3_closeCameraReturnsToWelcome() {
        launchSignedIn(cameraGranted = true)
        openCamera()

        tapLabel(CLOSE_CAMERA)

        assertWelcomeShown()
    }

    @Test
    fun testStory3_systemBackFromCameraReturnsToWelcome() {
        launchSignedIn(cameraGranted = true)
        openCamera()

        composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()

        assertWelcomeShown()
    }

    @Test
    fun testStory3_identifyOpensTheScanAndCancelKeepsThePhoto() {
        launchSignedIn(cameraGranted = true)
        openCamera()
        tapLabel(TAKE_PHOTO)
        waitForText(ONE_PHOTO)

        composeTestRule.onNodeWithText(IDENTIFY_ONE).performClick()
        waitForText(IDENTIFYING)

        composeTestRule.onNodeWithText(IDENTIFYING).assertIsDisplayed()
        composeTestRule.onNodeWithText(PLACEHOLDER_TEXT).assertDoesNotExist()

        composeTestRule.onNodeWithText(CANCEL).performClick()
        waitForText(ONE_PHOTO)

        composeTestRule.onNodeWithText(ONE_PHOTO).assertIsDisplayed()
        composeTestRule.onNodeWithText(IDENTIFYING).assertDoesNotExist()
    }
}
