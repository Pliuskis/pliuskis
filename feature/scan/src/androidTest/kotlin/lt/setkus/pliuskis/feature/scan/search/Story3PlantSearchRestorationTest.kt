package lt.setkus.pliuskis.feature.scan.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3PlantSearchRestorationTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    private val search = Story3SearchRobot(composeTestRule, harness)

    @After
    fun tearDown() {
        harness.clear()
    }

    @Test
    fun testStory3_recreationKeepsTextAndRows() {
        val restoration = StateRestorationTester(composeTestRule)
        harness.launch(
            answer = Story7ScanAnswers.answering(Story7ScanAnswers.noPlant),
            setContent = { content -> restoration.setContent(content) },
        )
        search.openFromNoPlant()
        search.type("mo")
        search.waitForRow("Monstera", "Monstera deliciosa")

        restoration.emulateSavedInstanceStateRestore()
        harness.waitForText(SEARCH_HELP_TEXT)
        search.waitForRow("Monstera", "Monstera deliciosa")

        assertEquals("mo", search.fieldText())
        harness.assertNoPercent()
    }

    @Test
    fun testStory3_noPercentOnSearchScreens() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        search.openFromNoPlant()
        harness.assertNoPercent()

        search.type("mo")
        search.waitForRow("Monstera", "Monstera deliciosa")
        harness.assertNoPercent()

        search.replaceText("spiky tree")
        harness.waitForText(NO_MATCH_TITLE)
        harness.assertNoPercent()
    }
}
