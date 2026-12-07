package lt.setkus.pliuskis

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SLOW_TITLE = "Taking longer than usual"
private const val TWO_PHOTOS_SAVED = "2 photos saved on your phone"

@RunWith(AndroidJUnit4::class)
class Story3ScanScreensRotationTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val harness = AppScanHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun testStory3_recreatingTheActivityOnTheSlowScreenKeepsItAndTheOneRunningScan() {
        harness.launch(online = true)
        harness.openCamera()
        harness.takePhotos(2)
        harness.identifyWithPhotos(2)
        harness.waitForRequests(1)
        harness.waitForText(SLOW_TITLE, SLOW_TIMEOUT_MILLIS)

        harness.recreate()
        harness.waitForText(SLOW_TITLE, RECREATED_TIMEOUT_MILLIS)

        harness.assertShown(SLOW_TITLE, "Try again", "Cancel")
        assertEquals(1, harness.repository.requestCount)
    }

    @Test
    fun testStory3_recreatingTheActivityOnTheKeptScreenKeepsIt() {
        harness.launch(online = false)
        harness.openCamera()
        harness.takePhotos(2)
        harness.identifyWithPhotos(2)
        harness.waitForText(TWO_PHOTOS_SAVED)

        harness.recreate()
        harness.waitForText(TWO_PHOTOS_SAVED, RECREATED_TIMEOUT_MILLIS)

        harness.assertShown(TWO_PHOTOS_SAVED, "Back to home")
        assertEquals(0, harness.repository.requestCount)
    }
}
