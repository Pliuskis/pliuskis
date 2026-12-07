package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.StepStatus
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val IDENTIFYING = "Identifying your plant…"

@RunWith(AndroidJUnit4::class)
class Story7InterimScanStatesTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun assertIdentifyingShown() {
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithText(IDENTIFYING).assertExists()
        harness.assertProgressIndicatorShown()
    }

    @Test
    fun testStory7_uploadingShowsIdentifyingWithProgress() {
        composeTestRule.mainClock.autoAdvance = false
        harness.launch(Story7ScanAnswers.uploadingForever)

        assertTrue((harness.viewModel.state.value as? ScanState.Analysing)?.steps?.upload == StepStatus.ACTIVE)
        assertIdentifyingShown()
    }

    @Test
    fun testStory7_analysingShowsIdentifyingWithProgress() {
        composeTestRule.mainClock.autoAdvance = false
        harness.launch(Story7ScanAnswers.analysingForever)

        assertTrue(harness.viewModel.state.value is ScanState.Analysing)
        assertIdentifyingShown()
    }

    @Test
    fun testStory7_keptOfflineShowsTheKeptScanCopyAndBackToHome() {
        harness.launch(Story7ScanAnswers.failing(ScanNetworkException()))
        harness.waitForText("You're offline")

        harness.assertShown(
            "You're offline",
            "We'll identify it when you're back and let you know.",
            "Waiting to identify",
            "1 photo saved on your phone",
            "Back to home",
        )
        harness.assertNotShown("Check your connection and try again.", "Try again", "Retake photo")
    }

    @Test
    fun testStory7_keptUnavailableShowsTheUnavailableCopyAndBackToHome() {
        harness.launch(Story7ScanAnswers.failing(IdentificationUnavailableException()))
        harness.waitForText("We can't identify plants right now")

        harness.assertShown(
            "We can't identify plants right now",
            "We'll identify it as soon as we can and let you know.",
            "Waiting to identify",
            "1 photo saved on your phone",
            "Back to home",
        )
        harness.assertNotShown("Check your connection and try again.", "Try again", "Retake photo")
    }

    @Test
    fun testStory7_photoTooLargeShowsItsCopyAndRetake() {
        harness.launch(Story7ScanAnswers.failing(PhotoTooLargeException()))
        harness.waitForText("This photo is too large")

        harness.assertShown("This photo is too large", "Try a smaller photo.", "Retake photo")
        harness.tap("Retake photo")
        harness.assertRetakenOnce()
    }

    @Test
    fun testStory7_unsupportedPhotoShowsItsCopyAndRetake() {
        harness.launch(Story7ScanAnswers.failing(UnsupportedPhotoException()))
        harness.waitForText("We can't read this photo")

        harness.assertShown("We can't read this photo", "Try a JPEG or PNG photo.", "Retake photo")
        harness.tap("Retake photo")
        harness.assertRetakenOnce()
    }

    @Test
    fun testStory7_failedShowsItsCopyWithTryAgainAndRetake() {
        harness.launch(Story7ScanAnswers.failing(IllegalStateException("scan failed")))
        harness.waitForText("Something went wrong")

        harness.assertShown("Something went wrong", "Please try again.", "Try again", "Retake photo")
    }

    @Test
    fun testStory7_failedTryAgainSendsThePhotosOnceMore() {
        harness.launch(Story7ScanAnswers.failing(IllegalStateException("scan failed")))
        harness.waitForText("Something went wrong")

        harness.tap("Try again")
        harness.waitForText("Something went wrong")

        assertEquals(2, harness.repository.requests)
        assertEquals(0, harness.retakes)
    }

    @Test
    fun testStory7_failedRetakePhotoRunsOnRetakeOnce() {
        harness.launch(Story7ScanAnswers.failing(IllegalStateException("scan failed")))
        harness.waitForText("Something went wrong")

        harness.tap("Retake photo")

        harness.assertRetakenOnce()
    }
}
