package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import lt.setkus.pliuskis.feature.scan.search.SEARCH_HELP_TEXT
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import lt.setkus.pliuskis.feature.scan.search.Story3SearchRobot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareCardBackNavigationTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    private val robot = Story3CareCardRobot(composeTestRule, harness, koinRule.careCards)

    private val search = Story3SearchRobot(composeTestRule, harness)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun openConfidentCareCard() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)
    }

    private fun openCareCardFromSearch() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        search.openFromNoPlant()
        search.type("monstrea")
        search.waitForRow("Monstera", "Monstera deliciosa")
        search.tapRow("Monstera", "Monstera deliciosa")
        harness.waitForText(STORY3_TOXIC_HEADLINE)
    }

    private fun assertBackOnSearchWithTextAndRows() {
        harness.waitForText(SEARCH_HELP_TEXT)
        search.waitForRow("Monstera", "Monstera deliciosa")
        assertEquals("monstrea", search.fieldText())
        harness.assertNotShown(STORY3_TOXIC_HEADLINE)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_backButtonOnTheCareCardReturnsToTheScanResult() {
        openConfidentCareCard()

        robot.tapBackButton()
        harness.waitForText("Is this your plant?")

        harness.assertShown("Is this your plant?", "Yes, that's it")
        harness.assertNotShown(STORY3_TOXIC_HEADLINE)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_systemBackOnTheCareCardReturnsToTheScanResult() {
        openConfidentCareCard()

        robot.pressSystemBack()
        harness.waitForText("Is this your plant?")

        harness.assertShown("Is this your plant?", "Yes, that's it")
        harness.assertNotShown(STORY3_TOXIC_HEADLINE)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_backButtonOnACareCardFromTheSearchReturnsToTheSearchWithTextAndRows() {
        openCareCardFromSearch()

        robot.tapBackButton()

        assertBackOnSearchWithTextAndRows()
    }

    @Test
    fun testStory3_systemBackOnACareCardFromTheSearchReturnsToTheSearchWithTextAndRows() {
        openCareCardFromSearch()

        robot.pressSystemBack()

        assertBackOnSearchWithTextAndRows()
    }
}
