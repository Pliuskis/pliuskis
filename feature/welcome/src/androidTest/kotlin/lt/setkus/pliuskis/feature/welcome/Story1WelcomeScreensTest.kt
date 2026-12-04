package lt.setkus.pliuskis.feature.welcome

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The words AC1 to AC6 name; the iOS app shows the same. */
private const val TITLE = "Find out what your plant needs"
private const val MESSAGE = "Take a photo of any houseplant. We'll name it and show you simple care steps."
private const val NO_ACCOUNT = "No account needed."
private const val SCAN = "Scan a plant"
private const val SIGN_IN = "Sign in"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val EXPLAINER_MESSAGE = "Next, your phone will ask for camera access. This is how we use it:"
private const val ROW_ONLY_WHILE_SCANNING = "Only while you scan"
private const val ROW_ONLY_TO_NAME = "Photos are used only to name your plant"
private const val ROW_NOT_KEPT = "We don't keep your photos unless you say so"
private const val ALLOW_CAMERA = "Allow camera"
private const val CHOOSE_FROM_GALLERY = "Choose from gallery"
private const val DENIED_TITLE = "Camera access is off"
private const val DENIED_MESSAGE =
    "You can still pick a photo of your plant from your gallery. Or turn the camera on in Settings."
private const val OPEN_SETTINGS = "Open settings"
private const val BACK = "Back"

/**
 * STORY-1 (first_launch_scan, PLIUS-93), AC1 to AC6: the three screens show their words, and each button calls its
 * own callback once and no other.
 */
@RunWith(AndroidJUnit4::class)
class Story1WelcomeScreensTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun render(content: @Composable () -> Unit) {
        composeTestRule.setContent { PliuskisTheme(darkTheme = false) { content() } }
    }

    private fun tap(text: String) {
        composeTestRule.onNodeWithText(text).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun tapBack() {
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertShown(vararg texts: String) {
        texts.forEach { composeTestRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
    }

    private fun renderWelcome() = render {
        WelcomeScreen(onScanPlant = { calls += "scan" }, onSignIn = { calls += "signIn" })
    }

    private fun renderExplainer() = render {
        CameraExplainerScreen(
            onAllowCamera = { calls += "allow" },
            onChooseFromGallery = { calls += "gallery" },
            onBack = { calls += "back" }
        )
    }

    private fun renderDenied() = render {
        CameraDeniedScreen(
            onChooseFromGallery = { calls += "gallery" },
            onOpenSettings = { calls += "settings" },
            onBack = { calls += "back" }
        )
    }

    // AC1
    // GIVEN the welcome screen
    // THEN it says what the app does and shows "Scan a plant" and "Sign in"
    @Test
    fun testStory1_welcomeShowsWhatTheAppDoes() {
        renderWelcome()

        assertShown(TITLE, MESSAGE, NO_ACCOUNT, SCAN, SIGN_IN)
    }

    // AC2
    // GIVEN the welcome screen
    // WHEN the user taps "Scan a plant"
    // THEN onScanPlant is called once and onSignIn not at all
    @Test
    fun testStory1_scanAPlantCallsOnScanPlantOnce() {
        renderWelcome()

        tap(SCAN)

        assertEquals(listOf("scan"), calls)
    }

    // AC2
    // GIVEN the welcome screen
    // WHEN the user taps "Sign in"
    // THEN onSignIn is called once and onScanPlant not at all
    @Test
    fun testStory1_signInCallsOnSignInOnce() {
        renderWelcome()

        tap(SIGN_IN)

        assertEquals(listOf("signIn"), calls)
    }

    // AC3
    // GIVEN the camera explainer
    // THEN it shows why the camera is needed, "Allow camera", "Choose from gallery" and Back
    @Test
    fun testStory1_explainerShowsWhyTheCameraIsNeeded() {
        renderExplainer()

        assertShown(
            EXPLAINER_TITLE,
            EXPLAINER_MESSAGE,
            ROW_ONLY_WHILE_SCANNING,
            ROW_ONLY_TO_NAME,
            ROW_NOT_KEPT,
            ALLOW_CAMERA,
            CHOOSE_FROM_GALLERY
        )
        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
    }

    // AC4
    // GIVEN the camera explainer
    // WHEN the user taps "Allow camera", then "Choose from gallery", then Back
    // THEN onAllowCamera, onChooseFromGallery and onBack are each called once, in that order
    @Test
    fun testStory1_explainerButtonsCallTheirCallbacksOnce() {
        renderExplainer()

        tap(ALLOW_CAMERA)
        tap(CHOOSE_FROM_GALLERY)
        tapBack()

        assertEquals(listOf("allow", "gallery", "back"), calls)
    }

    // AC5
    // GIVEN the camera denied screen
    // THEN it says camera access is off, how to turn it on, and shows "Choose from gallery", "Open settings" and Back
    @Test
    fun testStory1_deniedShowsGalleryAndSettings() {
        renderDenied()

        assertShown(DENIED_TITLE, DENIED_MESSAGE, CHOOSE_FROM_GALLERY, OPEN_SETTINGS)
        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
    }

    // AC6
    // GIVEN the camera denied screen
    // WHEN the user taps "Choose from gallery", then "Open settings", then Back
    // THEN onChooseFromGallery, onOpenSettings and onBack are each called once, in that order
    @Test
    fun testStory1_deniedButtonsCallTheirCallbacksOnce() {
        renderDenied()

        tap(CHOOSE_FROM_GALLERY)
        tap(OPEN_SETTINGS)
        tapBack()

        assertEquals(listOf("gallery", "settings", "back"), calls)
    }
}
