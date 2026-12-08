package lt.setkus.pliuskis.feature.scan.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3PlantSearchShippedListTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule(useShippedList = true)

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    private val search = Story3SearchRobot(composeTestRule, harness)

    @After
    fun tearDown() {
        harness.clear()
    }

    @Test
    fun testStory3_shippedListFindsMonsteraForTypo() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        search.openFromNoPlant()

        search.type("monstrea")
        search.waitForRow("Monstera", "Monstera deliciosa")

        harness.assertNotShown(NO_MATCH_TITLE)
    }
}
