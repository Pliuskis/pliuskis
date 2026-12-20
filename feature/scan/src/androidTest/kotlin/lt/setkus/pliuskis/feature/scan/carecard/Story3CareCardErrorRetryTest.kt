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
class Story3CareCardErrorRetryTest {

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

    private fun launchConfident() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")
    }

    @Test
    fun testStory3_aFailingRepositoryShowsTheErrorAndTryAgainSendsOneMoreRequest() {
        koinRule.careCards.failFirstChecks(1)
        launchConfident()

        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_ERROR_TITLE)

        robot.assertChecks(STORY3_MONSTERA_ID)
        harness.assertShown(STORY3_ERROR_TITLE, "Please try again.", STORY3_TRY_AGAIN)
        harness.assertNotShown(STORY3_TOXIC_HEADLINE)

        harness.tap(STORY3_TRY_AGAIN)
        harness.waitForText(STORY3_TOXIC_HEADLINE)

        robot.assertChecks(STORY3_MONSTERA_ID, STORY3_MONSTERA_ID)
        harness.assertNotShown(STORY3_ERROR_TITLE)
    }

    @Test
    fun testStory3_openingTheSamePlantAgainAfterBackFromTheErrorSendsANewRequest() {
        koinRule.careCards.failFirstChecks(1)
        launchConfident()
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_ERROR_TITLE)
        robot.assertChecks(STORY3_MONSTERA_ID)

        robot.pressSystemBack()
        harness.waitForText("Is this your plant?")
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)

        robot.assertChecks(STORY3_MONSTERA_ID, STORY3_MONSTERA_ID)
        harness.assertNotShown(STORY3_ERROR_TITLE)
    }
}
