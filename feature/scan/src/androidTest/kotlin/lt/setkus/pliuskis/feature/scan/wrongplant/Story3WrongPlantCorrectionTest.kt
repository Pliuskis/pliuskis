package lt.setkus.pliuskis.feature.scan.wrongplant

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.search.SEARCH_HELP_TEXT
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
class Story3WrongPlantCorrectionTest {
    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story3WrongPlantHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun searchFromConfidentSheet() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)
    }

    private fun typeAndChoose(
        query: String,
        heading: String,
        latinName: String,
    ) {
        composeTestRule.onNode(hasSetTextAction()).performTextInput(query)
        composeTestRule.waitForIdle()
        val row =
            hasClickAction() and (
                hasContentDescription("$heading, $latinName") or (hasText(heading) and hasText(latinName))
            )
        composeTestRule.waitUntil(WAIT_MILLIS) { composeTestRule.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        composeTestRule.onAllNodes(row).onFirst().performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertPothosCareCard() {
        harness.waitForText("Epipremnum aureum")
        harness.assertShown("Pothos", "Epipremnum aureum")
    }

    @Test
    fun testStory3_choosingPothosFromSheetSearchSendsCorrectionAndThanksOnCareCard() {
        searchFromConfidentSheet()

        typeAndChoose("pothos", "Pothos", "Epipremnum aureum")

        assertPothosCareCard()
        harness.waitForRecordedReports(1)
        harness.assertRecordedReports(1)
        val report = harness.sender.reports.single()
        assertEquals(CONFIDENT_SCAN_ID, report.scanId)
        assertEquals("epipremnum-aureum", report.correction?.speciesId)
        assertFalse(report.keepPhotos)
        harness.waitForText(THANKS)
    }

    @Test
    fun testStory3_failingSenderShowsCouldntSendOnCareCardAndCareCardStays() {
        harness.sender.succeeds = false
        searchFromConfidentSheet()

        typeAndChoose("pothos", "Pothos", "Epipremnum aureum")

        assertPothosCareCard()
        harness.waitForText(CARE_CARD_FAILED)
        harness.assertShown("Pothos", "Epipremnum aureum", CARE_CARD_FAILED)
        harness.assertNotShown(THANKS)
        harness.assertRecordedReports(1)
    }

    @Test
    fun testStory3_correctionKeepsTickedPhotoChoice() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")
        harness.tapKeepPhotoRow()
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        typeAndChoose("pothos", "Pothos", "Epipremnum aureum")

        harness.waitForRecordedReports(1)
        val report = harness.sender.reports.single()
        assertNotNull(report.correction)
        assertTrue(report.keepPhotos)
        assertEquals(2, report.photos.size)
    }

    @Test
    fun testStory3_choosingTheSuggestedPlantFromSheetSearchSendsNothing() {
        searchFromConfidentSheet()

        typeAndChoose("monstera", "Monstera", "Monstera deliciosa")

        harness.waitForText("Monstera deliciosa")
        harness.assertShown("Monstera", "Monstera deliciosa")
        harness.assertNotShown(THANKS, CARE_CARD_FAILED)
        harness.assertRecordedReports(0)
    }

    @Test
    fun testStory3_choosingFromSearchOpenedOnNoPlantFoundSendsNothing() {
        harness.launch(Story3WrongPlantAnswers.noPlant)
        harness.waitForText("We couldn't find a plant in this photo")
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        typeAndChoose("pothos", "Pothos", "Epipremnum aureum")

        assertPothosCareCard()
        harness.assertNotShown(THANKS, CARE_CARD_FAILED)
        harness.assertRecordedReports(0)
    }
}
