package lt.setkus.pliuskis

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val IDENTIFYING = "Identifying your plant…"
private const val OFFLINE_TITLE = "You're offline"
private const val OFFLINE_TEXT = "We'll identify it when you're back and let you know."
private const val UNAVAILABLE_TITLE = "We can't identify plants right now"
private const val UNAVAILABLE_TEXT = "We'll identify it as soon as we can and let you know."
private const val WAITING = "Waiting to identify"
private const val TWO_PHOTOS_SAVED = "2 photos saved on your phone"
private const val OLD_OFFLINE_TEXT = "Check your connection and try again."
private const val WELCOME_ACTION = "Scan a plant"

@RunWith(AndroidJUnit4::class)
class Story3ScanScreensKeptTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val harness = AppScanHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.close()
    }

    private fun identifyOfflineWithTwoPhotos() {
        harness.launch(online = false)
        harness.openCamera()
        harness.takePhotos(2)
        harness.identifyWithPhotos(2)
        harness.waitForText(OFFLINE_TITLE)
    }

    private fun assertOfflineKeptScreen() {
        harness.assertShown(OFFLINE_TITLE, OFFLINE_TEXT, WAITING, TWO_PHOTOS_SAVED, "Back to home")
        harness.assertNotShown(IDENTIFYING, OLD_OFFLINE_TEXT)
        assertEquals(0, harness.repository.requestCount)
    }

    private fun assertWelcomeShown() {
        harness.waitForText(WELCOME_ACTION)
        harness.assertShown(WELCOME_ACTION)
        harness.assertCameraGone()
    }

    @Test
    fun testStory3_identifyWithNoConnectionShowsTheOfflineKeptScreenAndSendsNothing() {
        identifyOfflineWithTwoPhotos()

        assertOfflineKeptScreen()
    }

    @Test
    fun testStory3_backToHomeFromTheKeptScreenShowsTheWelcomeScreen() {
        identifyOfflineWithTwoPhotos()

        harness.tapText("Back to home")

        assertWelcomeShown()
    }

    @Test
    fun testStory3_systemBackFromTheKeptScreenShowsTheWelcomeScreen() {
        identifyOfflineWithTwoPhotos()

        harness.pressSystemBack()

        assertWelcomeShown()
    }

    @Test
    fun testStory3_anUnavailableAnswerShowsTheUnavailableKeptScreen() {
        harness.launch(online = true)
        harness.openCamera()
        harness.takePhotos(2)
        harness.identifyWithPhotos(2)
        harness.waitForRequests(1)

        harness.repository.fail(IdentificationUnavailableException())
        harness.waitForText(UNAVAILABLE_TITLE)

        harness.assertShown(UNAVAILABLE_TITLE, UNAVAILABLE_TEXT, WAITING, TWO_PHOTOS_SAVED, "Back to home")
        harness.assertNotShown(OLD_OFFLINE_TEXT, OFFLINE_TITLE)
    }
}
