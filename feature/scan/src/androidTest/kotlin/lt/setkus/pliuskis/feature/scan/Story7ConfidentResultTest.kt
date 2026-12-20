package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story7ConfidentResultTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    @Test
    fun testStory7_confidentResultShowsNamesBandAndQuestionWithoutPercent() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")

        harness.assertShown(
            "Your photo",
            "Typical monstera",
            "Very likely",
            "Monstera",
            "Monstera deliciosa",
            "Also called Swiss cheese plant",
            "Is this your plant?",
            "Yes, that's it",
            "Not my plant",
        )
        harness.assertNoPercent()
    }

    @Test
    fun testStory7_yesThatsItShowsTheCareCard() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.confident))
        harness.waitForText("Yes, that's it")

        harness.tap("Yes, that's it")
        harness.waitForText("Toxic to cats and dogs")

        harness.assertShown("Monstera", "Monstera deliciosa", "Toxic to cats and dogs")
        harness.assertNotShown("Is this your plant?", "Basic care only")
    }
}
