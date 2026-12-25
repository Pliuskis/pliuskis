package lt.setkus.pliuskis.feature.camera

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.data.photo.AndroidPhotoProcessor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LEAF = "Leaf"
private const val LEAF_HINT = "Fill the frame with one leaf"
private const val TAKE_PHOTO = "Take photo"
private const val FLASH_OFF = "Flash off"
private const val FLASH_ON = "Flash on"
private const val TWO_PHOTOS = "2 of 3 photos"
private const val TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class Story3CameraRotationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = FakePhotoPickerRegistry()
    private val scanAttempts = ScanAttempts()
    private val camera = FakeCameraCapture()

    private fun showCamera() {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = registry
            }
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    PliuskisTheme(darkTheme = false) {
                        CameraRoute(
                            onIdentify = {},
                            onClose = {},
                            camera = camera,
                            photoProcessor = AndroidPhotoProcessor(),
                            scanAttempts = scanAttempts,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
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

    private fun tapLabel(label: String) {
        composeTestRule.onNodeWithContentDescription(label).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory3_recreatingTheActivityKeepsPhotosGuideAndFlash() {
        showCamera()
        waitForLabel(TAKE_PHOTO)
        tapLabel(TAKE_PHOTO)
        waitForText("1 of 3 photos")
        tapLabel(TAKE_PHOTO)
        waitForText(TWO_PHOTOS)
        composeTestRule.onNodeWithText(LEAF).performClick()
        tapLabel(FLASH_OFF)
        waitForText(LEAF_HINT)
        waitForLabel(FLASH_ON)

        composeTestRule.activityRule.scenario.recreate()
        showCamera()

        waitForText(TWO_PHOTOS)
        composeTestRule.onNodeWithText(TWO_PHOTOS).assertIsDisplayed()
        composeTestRule.onNodeWithText(LEAF_HINT).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(FLASH_ON).assertIsDisplayed()
    }
}
