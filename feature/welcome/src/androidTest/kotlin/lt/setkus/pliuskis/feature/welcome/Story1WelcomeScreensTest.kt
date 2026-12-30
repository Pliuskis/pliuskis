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

private const val TITLE = "Find out what your plant needs"
private const val MESSAGE = "Take a photo of any houseplant. We'll name it and show you simple care steps."
private const val NO_ACCOUNT = "No account needed."
private const val SCAN = "Scan a plant"
private const val SIGN_IN = "Sign in"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val EXPLAINER_MESSAGE = "Next, your phone will ask for camera access. This is how we use it:"
private const val ROW_ONLY_WHILE_SCANNING = "Only while you scan"
private const val ROW_ONLY_TO_NAME = "Photos are used to name your plant, and to show it if you save it"
private const val ROW_NOT_KEPT = "We don't keep your photos unless you say so"
private const val ALLOW_CAMERA = "Allow camera"
private const val CHOOSE_FROM_GALLERY = "Choose from gallery"
private const val DENIED_TITLE = "Camera access is off"
private const val DENIED_MESSAGE =
    "You can still pick a photo of your plant from your gallery. Or turn the camera on in Settings."
private const val OPEN_SETTINGS = "Open settings"
private const val BACK = "Back"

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

    private fun renderWelcome() =
        render {
            WelcomeScreen(onScanPlant = { calls += "scan" })
        }

    private fun renderExplainer() =
        render {
            CameraExplainerScreen(
                onAllowCamera = { calls += "allow" },
                onChooseFromGallery = { calls += "gallery" },
                onBack = { calls += "back" },
            )
        }

    private fun renderDenied() =
        render {
            CameraDeniedScreen(
                onChooseFromGallery = { calls += "gallery" },
                onOpenSettings = { calls += "settings" },
                onBack = { calls += "back" },
            )
        }

    @Test
    fun testStory1_welcomeShowsWhatTheAppDoes() {
        renderWelcome()

        assertShown(TITLE, MESSAGE, SCAN)
        composeTestRule.onNodeWithText(NO_ACCOUNT).assertDoesNotExist()
        composeTestRule.onNodeWithText(SIGN_IN).assertDoesNotExist()
    }

    @Test
    fun testStory1_scanAPlantCallsOnScanPlantOnce() {
        renderWelcome()

        tap(SCAN)

        assertEquals(listOf("scan"), calls)
    }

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
            CHOOSE_FROM_GALLERY,
        )
        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
    }

    @Test
    fun testStory1_explainerButtonsCallTheirCallbacksOnce() {
        renderExplainer()

        tap(ALLOW_CAMERA)
        tap(CHOOSE_FROM_GALLERY)
        tapBack()

        assertEquals(listOf("allow", "gallery", "back"), calls)
    }

    @Test
    fun testStory1_deniedShowsGalleryAndSettings() {
        renderDenied()

        assertShown(DENIED_TITLE, DENIED_MESSAGE, CHOOSE_FROM_GALLERY, OPEN_SETTINGS)
        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
    }

    @Test
    fun testStory1_deniedButtonsCallTheirCallbacksOnce() {
        renderDenied()

        tap(CHOOSE_FROM_GALLERY)
        tap(OPEN_SETTINGS)
        tapBack()

        assertEquals(listOf("gallery", "settings", "back"), calls)
    }
}
