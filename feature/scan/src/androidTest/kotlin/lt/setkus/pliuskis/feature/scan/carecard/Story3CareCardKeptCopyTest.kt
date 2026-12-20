package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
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
class Story3CareCardKeptCopyTest {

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

    @Test
    fun testStory3_aKeptCopyShowsAtOnceWithoutProgressWhileTheCheckHasNotAnswered() {
        koinRule.careCards.keep(STORY3_MONSTERA_ID, Story3Cards.monstera)
        val gate = koinRule.careCards.holdEveryCheck()
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")

        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)
        robot.waitForChecks(1)

        harness.assertShown(STORY3_TOXIC_HEADLINE, STORY3_KEPT_DESCRIPTION)
        robot.assertNoProgressIndicator()
        robot.assertChecks(STORY3_MONSTERA_ID)
        gate.answer(Story3Cards.monstera)
    }

    @Test
    fun testStory3_aChangedCardFromTheCheckReplacesTheKeptCopy() {
        koinRule.careCards.keep(STORY3_MONSTERA_ID, Story3Cards.monstera)
        val gate = koinRule.careCards.holdEveryCheck()
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_KEPT_DESCRIPTION)
        robot.waitForChecks(1)

        gate.answer(Story3Cards.monsteraChanged)
        harness.waitForText(STORY3_CHANGED_DESCRIPTION)

        harness.assertShown(STORY3_TOXIC_HEADLINE, STORY3_CHANGED_DESCRIPTION)
        harness.assertNotShown(STORY3_KEPT_DESCRIPTION)
        robot.assertNoProgressIndicator()
        robot.assertChecks(STORY3_MONSTERA_ID)
    }
}
