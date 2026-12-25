package lt.setkus.pliuskis.feature.camera

import android.graphics.Color
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptOutcome
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.data.photo.AndroidPhotoProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

private const val WHOLE_PLANT = "Whole plant"
private const val LEAF = "Leaf"
private const val WHOLE_PLANT_HINT = "Fit the whole plant in the frame"
private const val LEAF_HINT = "Fill the frame with one leaf"
private const val TAKE_PHOTO = "Take photo"
private const val CHOOSE_FROM_GALLERY = "Choose from gallery"
private const val FLASH_OFF = "Flash off"
private const val FLASH_ON = "Flash on"
private const val IDENTIFY_ONE = "Identify (1 photo)"
private const val IDENTIFY_TWO = "Identify (2 photos)"
private const val IDENTIFY_THREE = "Identify (3 photos)"
private const val TIPS_TITLE = "Tips for a clearer photo"
private const val TIPS_TEXT = "We couldn't find a plant in your last 2 photos. These help most:"
private const val MORE_LIGHT = "More light"
private const val STEP_CLOSER = "Step closer"
private const val ONE_PLANT = "One plant per photo"
private const val TRY_AGAIN = "Try again"
private const val CAMERA_OFF = "The camera is off"
private const val CAMERA_OFF_TEXT = "You can still choose photos from your gallery."
private const val TIMEOUT_MILLIS = 10_000L

private fun counter(count: Int): String = "$count of 3 photos"

private fun removePhoto(position: Int): String = "Remove photo $position"

@RunWith(AndroidJUnit4::class)
class Story3CameraScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = FakePhotoPickerRegistry()
    private val scanAttempts = ScanAttempts()
    private val identified: MutableList<List<ByteArray>> = CopyOnWriteArrayList()

    private fun launch(
        camera: CameraCapture = FakeCameraCapture(),
        startingPhoto: Uri? = null,
    ) {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = registry
            }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                PliuskisTheme(darkTheme = false) {
                    CameraRoute(
                        onIdentify = { photos -> identified += photos },
                        onClose = {},
                        startingPhoto = startingPhoto,
                        camera = camera,
                        photoProcessor = AndroidPhotoProcessor(),
                        scanAttempts = scanAttempts,
                    )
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

    private fun waitUntilTextIsGone(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun tapText(text: String) {
        composeTestRule.onNodeWithText(text).performClick()
        composeTestRule.waitForIdle()
    }

    private fun tapLabel(label: String) {
        composeTestRule.onNodeWithContentDescription(label).performClick()
        composeTestRule.waitForIdle()
    }

    private fun takePhoto(expectedCount: Int) {
        tapLabel(TAKE_PHOTO)
        waitForText(counter(expectedCount))
    }

    private fun assertTextShown(text: String) {
        composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }

    private fun assertLabelShown(label: String) {
        composeTestRule.onNodeWithContentDescription(label).assertIsDisplayed()
    }

    private fun assertNoLabel(label: String) {
        assertTrue(
            "expected no node labelled \"$label\"",
            composeTestRule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun testStory3_guideSwitchChangesTheHint() {
        launch()

        assertTextShown(WHOLE_PLANT_HINT)
        composeTestRule.onNodeWithText(WHOLE_PLANT).assertIsSelected()

        tapText(LEAF)

        assertTextShown(LEAF_HINT)
        composeTestRule.onNodeWithText(LEAF).assertIsSelected()
        composeTestRule.onNodeWithText(WHOLE_PLANT_HINT).assertDoesNotExist()

        tapText(WHOLE_PLANT)

        assertTextShown(WHOLE_PLANT_HINT)
        composeTestRule.onNodeWithText(WHOLE_PLANT).assertIsSelected()
        composeTestRule.onNodeWithText(LEAF_HINT).assertDoesNotExist()
    }

    @Test
    fun testStory3_threePhotosFillTheCameraAndDisableTheAddButtons() {
        launch()

        takePhoto(expectedCount = 1)
        takePhoto(expectedCount = 2)
        takePhoto(expectedCount = 3)

        assertLabelShown(removePhoto(1))
        assertLabelShown(removePhoto(2))
        assertLabelShown(removePhoto(3))
        assertTextShown(counter(3))
        assertTextShown(IDENTIFY_THREE)
        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(CHOOSE_FROM_GALLERY).assertIsNotEnabled()
    }

    @Test
    fun testStory3_removingPhotoTwoLeavesTwoAndEnablesTheShutter() {
        launch()
        takePhoto(expectedCount = 1)
        takePhoto(expectedCount = 2)
        takePhoto(expectedCount = 3)

        tapLabel(removePhoto(2))
        waitForText(counter(2))

        assertTextShown(IDENTIFY_TWO)
        assertLabelShown(removePhoto(1))
        assertLabelShown(removePhoto(2))
        assertNoLabel(removePhoto(3))
        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).assertIsEnabled()
    }

    @Test
    fun testStory3_galleryPhotoIsAddedAsAThumbnail() {
        registry.answer = fixtureUri(Color.GREEN)
        launch()
        assertTextShown(counter(0))

        tapLabel(CHOOSE_FROM_GALLERY)
        waitForText(counter(1))

        assertEquals(1, registry.pickerRequests.size)
        assertLabelShown(removePhoto(1))
        assertTextShown(IDENTIFY_ONE)
    }

    @Test
    fun testStory3_cancelledGalleryPickAddsNothing() {
        registry.answer = null
        launch()

        tapLabel(CHOOSE_FROM_GALLERY)

        assertEquals(1, registry.pickerRequests.size)
        assertTextShown(counter(0))
        assertNoLabel(removePhoto(1))
    }

    @Test
    fun testStory3_flashButtonSwitchesAndEachPhotoUsesTheFlashOfItsMoment() {
        val camera = FakeCameraCapture()
        launch(camera = camera)

        assertLabelShown(FLASH_OFF)
        tapLabel(FLASH_OFF)
        assertLabelShown(FLASH_ON)
        assertNoLabel(FLASH_OFF)

        takePhoto(expectedCount = 1)
        tapLabel(FLASH_ON)
        assertLabelShown(FLASH_OFF)
        takePhoto(expectedCount = 2)

        assertEquals(listOf(FlashMode.ON, FlashMode.OFF), camera.flashModes.toList())
    }

    @Test
    fun testStory3_identifyHandsOverTwoProcessedPhotosWithoutExifInThumbnailOrder() {
        val red = fixtureJpeg(Color.RED, withGps = true)
        val blue = fixtureJpeg(Color.BLUE, withGps = true)
        assertTrue("the fixture must carry EXIF", red.containsExifHeader())
        assertTrue("the fixture must carry a location", red.hasLocation())
        launch(camera = FakeCameraCapture(photos = listOf(red, blue)))
        takePhoto(expectedCount = 1)
        takePhoto(expectedCount = 2)

        tapText(IDENTIFY_TWO)
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { identified.isNotEmpty() }
        composeTestRule.waitForIdle()

        assertEquals(1, identified.size)
        val photos = identified.single()
        assertEquals(2, photos.size)
        photos.forEachIndexed { index, photo ->
            assertTrue("photo ${index + 1} must start with FF D8 FF", photo.startsWithJpegSignature())
            assertFalse("photo ${index + 1} must not contain Exif\\0\\0", photo.containsExifHeader())
        }
        assertTrue("photo 1 must be the first photo taken (red)", photos[0].centerIsRed())
        assertTrue("photo 2 must be the second photo taken (blue)", photos[1].centerIsBlue())
    }

    @Test
    fun testStory3_twoFailedScansShowTipsAndTryAgainHidesThem() {
        launch()

        composeTestRule.runOnIdle {
            scanAttempts.record(ScanAttemptOutcome.NO_PLANT_FOUND)
            scanAttempts.record(ScanAttemptOutcome.FAILED)
        }
        waitForText(TIPS_TITLE)

        assertTextShown(TIPS_TEXT)
        assertTextShown(MORE_LIGHT)
        assertTextShown(STEP_CLOSER)
        assertTextShown(ONE_PLANT)

        tapText(TRY_AGAIN)
        waitUntilTextIsGone(TIPS_TITLE)

        composeTestRule.onNodeWithText(TIPS_TEXT).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).assertIsEnabled()
    }

    @Test
    fun testStory3_oneFailedScanShowsNoTips() {
        launch()

        composeTestRule.runOnIdle { scanAttempts.record(ScanAttemptOutcome.NO_PLANT_FOUND) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(TIPS_TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).assertIsEnabled()
    }

    @Test
    fun testStory3_cameraWithoutPermissionShowsUnavailableStateWithTheStartingPhoto() {
        registry.answer = fixtureUri(Color.BLUE)
        launch(camera = CameraXCapture(), startingPhoto = fixtureUri(Color.GREEN))
        waitForText(counter(1))

        assertTextShown(CAMERA_OFF)
        assertTextShown(CAMERA_OFF_TEXT)
        assertTextShown(IDENTIFY_ONE)
        assertNoLabel(TAKE_PHOTO)
        assertNoLabel(FLASH_OFF)
        assertNoLabel(FLASH_ON)

        tapLabel(CHOOSE_FROM_GALLERY)
        waitForText(counter(2))

        assertLabelShown(removePhoto(2))
    }
}
