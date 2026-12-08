package lt.setkus.pliuskis.feature.scan.wrongplant

import androidx.activity.ComponentActivity
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3WrongPlantSheetTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story3WrongPlantHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun assertSheetWithReportSection() {
        harness.assertShown(
            SHEET_TITLE,
            "Retake photo",
            "Search by name",
            REPORT_TITLE,
            REPORT_MESSAGE,
            KEEP_PHOTO_LABEL,
            KEEP_PHOTO_HELP,
            SEND_REPORT,
        )
        harness.assertKeepPhotoRowIsOneToggle(ToggleableState.Off)
    }

    @Test
    fun testStory3_confidentNotMyPlantSheetShowsReportSectionBoxOff() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")

        assertSheetWithReportSection()
    }

    @Test
    fun testStory3_lowConfidenceNoneOfTheseSheetShowsReportSectionBoxOff() {
        harness.openSheet(Story3WrongPlantAnswers.lowConfidence, LOW_READY, "None of these")

        assertSheetWithReportSection()
    }

    @Test
    fun testStory3_gardenNotMyPlantSheetShowsReportSectionBoxOff() {
        harness.openSheet(Story3WrongPlantAnswers.gardenPlant, GARDEN_READY, "Not my plant")

        assertSheetWithReportSection()
    }

    @Test
    fun testStory3_sendReportWithoutTickingRecordsReportWithoutPhotos() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")

        harness.tap(SEND_REPORT)
        harness.waitForText(THANKS)

        harness.assertRecordedReports(1)
        val report = harness.sender.reports.single()
        assertEquals(CONFIDENT_SCAN_ID, report.scanId)
        assertFalse(report.keepPhotos)
        assertEquals(0, report.photos.size)
        assertNull(report.correction)
        harness.assertNotShown(SEND_REPORT)
        harness.assertShown("Retake photo", "Search by name")
    }

    @Test
    fun testStory3_sendReportAfterTickingRecordsKeepPhotosAndBothPhotos() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")

        harness.tapKeepPhotoRow()
        harness.assertKeepPhotoRowIsOneToggle(ToggleableState.On)
        harness.tap(SEND_REPORT)
        harness.waitForText(THANKS)

        harness.assertRecordedReports(1)
        val report = harness.sender.reports.single()
        assertEquals(CONFIDENT_SCAN_ID, report.scanId)
        assertTrue(report.keepPhotos)
        assertEquals(2, report.photos.size)
        assertNull(report.correction)
    }

    @Test
    fun testStory3_tickThenUntickSendsNoPhotos() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")

        harness.tapKeepPhotoRow()
        harness.tapKeepPhotoRow()
        harness.tap(SEND_REPORT)
        harness.waitForText(THANKS)

        val report = harness.sender.reports.single()
        assertFalse(report.keepPhotos)
        assertEquals(0, report.photos.size)
    }

    @Test
    fun testStory3_failedSendKeepsBoxTickedAndRetrySucceeds() {
        harness.sender.succeeds = false
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")

        harness.tapKeepPhotoRow()
        harness.tap(SEND_REPORT)
        harness.waitForText(SHEET_FAILED)

        harness.assertShown(SHEET_FAILED, SEND_REPORT)
        harness.assertNotShown(THANKS)
        harness.assertKeepPhotoRowIsOneToggle(ToggleableState.On)

        harness.sender.succeeds = true
        harness.tap(SEND_REPORT)
        harness.waitForText(THANKS)

        harness.assertShown(THANKS)
        harness.assertNotShown(SEND_REPORT, SHEET_FAILED)
    }

    @Test
    fun testStory3_sentReportStillShownWhenSheetOpensAgain() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")
        harness.tap(SEND_REPORT)
        harness.waitForText(THANKS)

        Espresso.pressBack()
        harness.waitForNoText(SHEET_TITLE)
        harness.tap("Not my plant")
        harness.waitForText(SHEET_TITLE)

        harness.assertShown(THANKS)
        harness.assertNotShown(SEND_REPORT)
        harness.assertRecordedReports(1)
    }

    @Test
    fun testStory3_tickedBoxSurvivesRecreation() {
        val restoration = StateRestorationTester(composeTestRule)
        harness.launch(
            result = Story3WrongPlantAnswers.confident,
            setContent = { content -> restoration.setContent(content) },
        )
        harness.waitForText(CONFIDENT_READY)
        harness.tap("Not my plant")
        harness.waitForText(SHEET_TITLE)
        harness.tapKeepPhotoRow()

        restoration.emulateSavedInstanceStateRestore()
        harness.waitForText(SHEET_TITLE)

        harness.assertKeepPhotoRowIsOneToggle(ToggleableState.On)
        harness.assertNotShown(THANKS)
    }
}
