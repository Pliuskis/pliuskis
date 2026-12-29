package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.feature.scan.search.SEARCH_HELP_TEXT
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BACK_TO_CAMERA = "Back to camera"

@RunWith(AndroidJUnit4::class)
class Story7ScanBackNavigationTest {
    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun backToCameraRunsOnRetakeOnce(
        result: ScanResult,
        readyText: String,
    ) {
        harness.launch(Story7ScanAnswers.answering(result))
        harness.waitForText(readyText)

        composeTestRule.onNodeWithContentDescription(BACK_TO_CAMERA).performClick()
        composeTestRule.waitForIdle()

        harness.assertRetakenOnce()
    }

    private fun pressBack() {
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory7_backToCameraOnConfidentRunsOnRetakeOnce() {
        backToCameraRunsOnRetakeOnce(Story7ScanAnswers.confident, readyText = "Yes, that's it")
    }

    @Test
    fun testStory7_backToCameraOnLowConfidenceRunsOnRetakeOnce() {
        backToCameraRunsOnRetakeOnce(Story7ScanAnswers.lowConfidence, readyText = "Is it one of these?")
    }

    @Test
    fun testStory7_backToCameraOnNoPlantRunsOnRetakeOnce() {
        backToCameraRunsOnRetakeOnce(Story7ScanAnswers.noPlant, readyText = "We couldn't find a plant in this photo")
    }

    @Test
    fun testStory7_backToCameraOnGardenPlantRunsOnRetakeOnce() {
        backToCameraRunsOnRetakeOnce(Story7ScanAnswers.gardenPlant, readyText = "Save with basic care")
    }

    @Test
    fun testStory7_backFromCareCardReturnsToConfidentResult() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
        harness.tap("Yes, that's it")
        harness.waitForText("Toxic to cats and dogs")

        pressBack()
        harness.waitForText("Is this your plant?")

        harness.assertShown("Is this your plant?", "Yes, that's it")
        harness.assertNotShown("Toxic to cats and dogs")
        harness.assertRetakenNever()
    }

    @Test
    fun testStory7_backFromChosenOptionCareCardReturnsToList() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.lowConfidence))
        harness.waitForText("Is it one of these?")
        harness.tap("Mini monstera")
        harness.waitForText("Unknown, treat as toxic")

        pressBack()
        harness.waitForText("Is it one of these?")

        harness.assertShown("Is it one of these?", "None of these")
        harness.assertNotShown("Unknown, treat as toxic")
        harness.assertRetakenNever()
    }

    @Test
    fun testStory7_backFromSearchReturnsToNoPlantResult() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        harness.waitForText("We couldn't find a plant in this photo")
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        pressBack()
        harness.waitForText("We couldn't find a plant in this photo")

        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory7_backFromSearchOpenedInSheetReturnsToSheetOverResult() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
        harness.tap("Not my plant")
        harness.waitForText("Not your plant?")
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        pressBack()
        harness.waitForText("Not your plant?")

        harness.assertShown("Not your plant?", "Is this your plant?", "Yes, that's it")
        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }
}
