package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareCardRecreationTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    private val robot = Story3CareCardRobot(composeTestRule, harness, koinRule.careCards)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun launchWithRestoration(): StateRestorationTester {
        val restoration = StateRestorationTester(composeTestRule)
        harness.launch(
            answer = Story7ScanAnswers.answering(Story7ScanAnswers.confident),
            setContent = { content -> restoration.setContent(content) },
        )
        harness.waitForText("Yes, that's it")
        return restoration
    }

    @Test
    fun testStory3_recreationKeepsTheOpenCardAndSendsNoSecondRequest() {
        val restoration = launchWithRestoration()
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)
        robot.assertChecks(STORY3_MONSTERA_ID)

        restoration.emulateSavedInstanceStateRestore()
        harness.waitForText(STORY3_TOXIC_HEADLINE)

        harness.assertShown("Monstera", "Monstera deliciosa", STORY3_TOXIC_HEADLINE)
        harness.assertNotShown("Is this your plant?")
        robot.assertNoProgressIndicator()
        robot.assertChecks(STORY3_MONSTERA_ID)
    }

    @Test
    fun testStory3_recreationWhileTheCheckIsWaitingKeepsTheSameRequestAndTakesItsAnswer() {
        val gate = koinRule.careCards.holdEveryCheck()
        val restoration = launchWithRestoration()
        harness.tap("Yes, that's it")
        robot.waitForChecks(1)

        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        robot.assertChecks(STORY3_MONSTERA_ID)
        harness.assertNotShown("Is this your plant?")
        gate.answer(Story3Cards.monstera)
        harness.waitForText(STORY3_TOXIC_HEADLINE)
        robot.assertChecks(STORY3_MONSTERA_ID)
    }
}
