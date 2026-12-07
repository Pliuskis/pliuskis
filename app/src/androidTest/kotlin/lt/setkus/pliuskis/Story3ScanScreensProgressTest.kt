package lt.setkus.pliuskis

import android.graphics.Color
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val IDENTIFYING = "Identifying your plant…"
private const val PLACEHOLDER_TEXT = "Pliuškis will name your plant here."
private const val TIPS_TITLE = "Tips for a clearer photo"
private const val NO_PLANT_TITLE = "We couldn't find a plant in this photo"

@RunWith(AndroidJUnit4::class)
class Story3ScanScreensProgressTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val harness = AppScanHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.close()
    }

    private fun startScanOfTwoPhotos() {
        harness.launch(online = true)
        harness.openCamera()
        harness.takePhotos(2)
        harness.identifyWithPhotos(2)
        harness.waitForText(IDENTIFYING)
        harness.waitForRequests(1)
    }

    private fun assertStepsAfterPhotosSent() {
        harness.repository.reportPhotosSent()
        harness.waitForText("Photos uploaded")
        harness.assertShown(IDENTIFYING, "Photos uploaded", "Finding matches…", "Checking care", "Cancel")
    }

    @Test
    fun testStory3_identifySendsOneRequestWithThePhotosInThumbnailOrder() {
        startScanOfTwoPhotos()

        assertEquals(1, harness.repository.requestCount)
        val sent = harness.repository.requests.single()
        assertEquals(2, sent.size)
        val first = appCenterPixel(sent[0])
        val second = appCenterPixel(sent[1])
        assertTrue("The first photo must be the red one", Color.red(first) > Color.blue(first))
        assertTrue("The second photo must be the blue one", Color.blue(second) > Color.red(second))
        harness.assertNotShown(PLACEHOLDER_TEXT)
    }

    @Test
    fun testStory3_identifyShowsTheStepsAndCancelReturnsToTheCameraWithBothPhotos() {
        startScanOfTwoPhotos()
        assertStepsAfterPhotosSent()

        harness.tapText("Cancel")
        harness.waitForText("2 of 3 photos")

        harness.assertShown("2 of 3 photos", "Identify (2 photos)")
        harness.assertNotShown(IDENTIFYING)
        assertEquals(1, harness.repository.requestCount)
    }

    @Test
    fun testStory3_systemBackFromTheScanReturnsToTheCameraWithBothPhotos() {
        startScanOfTwoPhotos()
        assertStepsAfterPhotosSent()

        harness.pressSystemBack()
        harness.waitForText("2 of 3 photos")

        harness.assertShown("2 of 3 photos", "Identify (2 photos)")
        harness.assertNotShown(IDENTIFYING)
        assertEquals(1, harness.repository.requestCount)
    }

    @Test
    fun testStory3_aScanThatNeverAnswersShowsTheSlowNoteAndTryAgainSendsTheSamePhotosOnceMore() {
        startScanOfTwoPhotos()

        harness.waitForText("Taking longer than usual", SLOW_TIMEOUT_MILLIS)

        harness.assertShown(
            "Taking longer than usual",
            "Your photos are saved. Try again, or keep waiting.",
            "Try again",
            "Cancel",
        )

        harness.tapText("Try again")
        harness.waitForRequests(2)

        harness.assertNotShown("Taking longer than usual", "Your photos are saved. Try again, or keep waiting.")
        val sent = harness.repository.requests
        assertEquals(2, sent.size)
        assertEquals(sent[0].size, sent[1].size)
        sent[0].indices.forEach { index -> assertTrue(sent[0][index].contentEquals(sent[1][index])) }
    }

    @Test
    fun testStory3_anIdentifiedAnswerShowsCheckingCareThenTheResultAndBackToCameraEmptiesTheCamera() {
        harness.launch(online = true)
        harness.openCamera()
        harness.takePhotos(1)
        harness.identifyWithPhotos(1)
        harness.waitForRequests(1)
        harness.repository.reportPhotosSent()
        harness.waitForText("Photos uploaded")

        harness.repository.answer(AppScanAnswers.identified)
        harness.waitForText("Checking care…")
        harness.waitForText("Yes, that's it")

        harness.tapBackToCamera()
        harness.waitForText("0 of 3 photos")

        harness.assertShown("0 of 3 photos")
        harness.assertNotShown("Yes, that's it")
    }

    @Test
    fun testStory3_twoNoPlantScansInARowShowTheTipsOnTheCamera() {
        harness.launch(online = true)
        harness.openCamera()

        repeat(2) { round ->
            harness.takePhotos(1)
            harness.identifyWithPhotos(1)
            harness.waitForRequests(round + 1)
            harness.repository.reportPhotosSent()
            harness.repository.answer(AppScanAnswers.noPlant)
            harness.waitForText(NO_PLANT_TITLE)
            harness.tapText("Retake photo")
            harness.waitForText("0 of 3 photos")
        }

        harness.waitForText(TIPS_TITLE)
        harness.assertShown(TIPS_TITLE)
    }
}
