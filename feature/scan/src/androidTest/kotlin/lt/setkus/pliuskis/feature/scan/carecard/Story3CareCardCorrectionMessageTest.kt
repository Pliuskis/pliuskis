package lt.setkus.pliuskis.feature.scan.carecard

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
import lt.setkus.pliuskis.feature.scan.wrongplant.CARE_CARD_FAILED
import lt.setkus.pliuskis.feature.scan.wrongplant.CONFIDENT_READY
import lt.setkus.pliuskis.feature.scan.wrongplant.Story3WrongPlantAnswers
import lt.setkus.pliuskis.feature.scan.wrongplant.Story3WrongPlantHarness
import lt.setkus.pliuskis.feature.scan.wrongplant.THANKS
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
class Story3CareCardCorrectionMessageTest {
    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story3WrongPlantHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun choosePothosInTheSearchOfTheSheet() {
        harness.openSheet(Story3WrongPlantAnswers.confident, CONFIDENT_READY, "Not my plant")
        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)
        composeTestRule.onNode(hasSetTextAction()).performTextInput("pothos")
        composeTestRule.waitForIdle()
        val row =
            hasClickAction() and (
                hasContentDescription("Pothos, Epipremnum aureum") or
                    (hasText("Pothos") and hasText("Epipremnum aureum"))
            )
        composeTestRule.waitUntil(WAIT_MILLIS) { composeTestRule.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        composeTestRule.onAllNodes(row).onFirst().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory3_aSentCorrectionShowsThanksOnTheRealCardAndTheCardStays() {
        choosePothosInTheSearchOfTheSheet()

        harness.waitForText(STORY3_TOXIC_HEADLINE)
        harness.waitForText(THANKS)

        harness.assertShown("Pothos", "Epipremnum aureum", STORY3_TOXIC_HEADLINE, THANKS)
        harness.assertNotShown(CARE_CARD_FAILED)
        harness.assertRecordedReports(1)
    }

    @Test
    fun testStory3_aFailedCorrectionShowsCouldntSendOnTheRealCardAndTheCardStays() {
        harness.sender.succeeds = false
        choosePothosInTheSearchOfTheSheet()

        harness.waitForText(STORY3_TOXIC_HEADLINE)
        harness.waitForText(CARE_CARD_FAILED)

        harness.assertShown("Pothos", "Epipremnum aureum", STORY3_TOXIC_HEADLINE, CARE_CARD_FAILED)
        harness.assertNotShown(THANKS)
        harness.assertRecordedReports(1)
    }

    @Test
    fun testStory3_theMessageLiesOverTheCardWhileItIsStillOpening() {
        val gate = koinRule.careCards.holdEveryCheck()
        choosePothosInTheSearchOfTheSheet()

        harness.waitForText(THANKS)

        harness.assertShown("Pothos", "Epipremnum aureum", THANKS)
        harness.assertNotShown(STORY3_TOXIC_HEADLINE)
        gate.answer(Story3Cards.answerFor(STORY3_POTHOS_ID))
        harness.waitForText(STORY3_TOXIC_HEADLINE)
    }
}
