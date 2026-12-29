package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.feature.scan.search.SEARCH_HELP_TEXT
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story7NotMyPlantSheetTest {
    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun openSheet(
        result: ScanResult,
        readyText: String,
        opener: String,
    ) {
        harness.launch(Story7ScanAnswers.answering(result))
        harness.waitForText(readyText)
        harness.tap(opener)
        harness.waitForText("Not your plant?")
    }

    private fun assertSheetShown() {
        harness.assertShown(
            "Not your plant?",
            "Try another way to find it.",
            "Retake photo",
            "Try another angle, or one leaf up close",
            "Search by name",
            "If you know what it's called",
            "Report wrong plant",
        )
    }

    @Test
    fun testStory7_notMyPlantOnConfidentResultOpensSheet() {
        openSheet(Story7ScanAnswers.confident, readyText = "Yes, that's it", opener = "Not my plant")

        assertSheetShown()
    }

    @Test
    fun testStory7_notMyPlantOnGardenResultOpensSheet() {
        openSheet(Story7ScanAnswers.gardenPlant, readyText = "Save with basic care", opener = "Not my plant")

        assertSheetShown()
    }

    @Test
    fun testStory7_noneOfTheseOnLowConfidenceOpensSheet() {
        openSheet(Story7ScanAnswers.lowConfidence, readyText = "Is it one of these?", opener = "None of these")

        assertSheetShown()
    }

    @Test
    fun testStory7_searchByNameInSheetShowsSearchScreen() {
        openSheet(Story7ScanAnswers.confident, readyText = "Yes, that's it", opener = "Not my plant")

        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        harness.assertShown("Search by name", SEARCH_HELP_TEXT)
        harness.assertNotShown("Coming soon", "Not your plant?", "Is this your plant?")
    }

    @Test
    fun testStory7_retakePhotoInSheetLeavesResultOnce() {
        openSheet(Story7ScanAnswers.confident, readyText = "Yes, that's it", opener = "Not my plant")

        harness.tap("Retake photo")

        harness.assertRetakenOnce()
    }

    @Test
    fun testStory7_retakePhotoInSheetOverLowConfidenceLeavesResultOnce() {
        openSheet(Story7ScanAnswers.lowConfidence, readyText = "Is it one of these?", opener = "None of these")

        harness.tap("Retake photo")

        harness.assertRetakenOnce()
    }
}
