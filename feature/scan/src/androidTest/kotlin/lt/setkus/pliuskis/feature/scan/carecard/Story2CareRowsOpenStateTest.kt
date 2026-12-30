package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareRowsOpenStateTest {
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
    fun testStory2_openRowsStayOpenWhenANewVersionReplacesTheCopyAndAfterRecreationWithOneRequest() {
        koinRule.careCards.keep(STORY3_MONSTERA_ID, Story2CareRowsCards.keptVersion1)
        val gate = koinRule.careCards.holdEveryCheck()
        val restoration = StateRestorationTester(composeTestRule)
        harness.launch(
            answer = Story7ScanAnswers.answering(Story7ScanAnswers.confident),
            setContent = { content -> restoration.setContent(content) },
        )
        harness.waitForText("Yes, that's it")
        harness.tap("Yes, that's it")
        harness.waitForText(STORY3_TOXIC_HEADLINE)
        robot.waitForChecks(1)

        harness.tap("Feeding")
        harness.tap("Seasons")
        harness.assertShown(STORY2_FEEDING_FULL, STORY2_SEASONS_FULL)

        gate.answer(Story2CareRowsCards.newVersion2)
        harness.waitForText(STORY2_FEEDING_V2_FULL)

        harness.assertShown(STORY2_FEEDING_V2_FULL, STORY2_SEASONS_FULL)
        harness.assertNotShown(STORY2_FEEDING_FULL, STORY2_FEEDING_SUMMARY)
        assertEquals("expanded", composeTestRule.rowState("Feeding"))
        assertEquals("expanded", composeTestRule.rowState("Seasons"))

        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        harness.waitForText(STORY2_FEEDING_V2_FULL)

        harness.assertShown(STORY2_FEEDING_V2_FULL, STORY2_SEASONS_FULL)
        assertEquals("expanded", composeTestRule.rowState("Feeding"))
        assertEquals("expanded", composeTestRule.rowState("Seasons"))
        assertEquals("collapsed", composeTestRule.rowState("Humidity"))
        robot.assertChecks(STORY3_MONSTERA_ID)
    }
}
