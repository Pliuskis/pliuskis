package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import lt.setkus.pliuskis.feature.scan.search.Story3SearchRobot
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3OpenCareCardTest {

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

    @Test
    fun testStory3_yesThatsItRequestsTheMonsteraCardOnceAndShowsItsSafety() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
        robot.assertChecks()

        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)

        robot.assertChecks(STORY3_MONSTERA_ID)
        harness.assertShown("Monstera", "Monstera deliciosa", STORY3_TOXIC_HEADLINE)
        harness.assertNotShown("Is this your plant?", STORY3_BASIC_CARE_ONLY)
    }

    @Test
    fun testStory3_choosingMiniMonsteraRequestsItsCardAndShowsItsSafety() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.lowConfidence))
        harness.waitForText("Is it one of these?")
        robot.assertChecks()

        harness.tap("Mini monstera")
        harness.waitForText(STORY3_UNKNOWN_HEADLINE)

        robot.assertChecks(STORY3_MINI_ID)
        harness.assertShown("Mini monstera", "Rhaphidophora tetrasperma", STORY3_UNKNOWN_HEADLINE)
        harness.assertNotShown("Is it one of these?", STORY3_TOXIC_HEADLINE)
    }

    @Test
    fun testStory3_choosingPothosInTheSearchRequestsThePothosCardOnce() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        search.openFromNoPlant()
        search.type("pothos")
        search.waitForRow("Pothos", "Epipremnum aureum")
        robot.assertChecks()

        search.tapRow("Pothos", "Epipremnum aureum")
        harness.waitForText(STORY3_TOXIC_HEADLINE)

        robot.assertChecks(STORY3_POTHOS_ID)
        harness.assertShown("Pothos", "Epipremnum aureum")
    }

    @Test
    fun testStory3_saveWithBasicCareRequestsTheHydrangeaCardAndShowsBasicCareOnly() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.gardenPlant))
        harness.waitForText("Save with basic care")
        robot.assertChecks()

        harness.tap("Save with basic care")
        harness.waitForText(STORY3_GENERAL_GUIDANCE)

        robot.assertChecks(STORY3_HYDRANGEA_ID)
        harness.assertShown("Hydrangea", "Hydrangea macrophylla", STORY3_BASIC_CARE_ONLY, STORY3_GENERAL_GUIDANCE)
        harness.assertNotShown("This looks like a garden plant")
    }
}
