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
class Story7GardenPlantResultTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun launchGarden() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.gardenPlant))
        harness.waitForText("Save with basic care")
    }

    @Test
    fun testStory7_gardenPlantShowsGardenNoteAndBasicCareWithoutConfirm() {
        launchGarden()

        harness.assertShown(
            "Typical hydrangea",
            "Very likely",
            "Hydrangea",
            "Hydrangea macrophylla",
            "This looks like a garden plant",
            "It usually grows outdoors. Our care steps are written for plants indoors, so we can only show basic " +
                "care for it.",
            "Save with basic care",
            "Not my plant",
        )
        harness.assertNotShown("Yes, that's it", "Is this your plant?")
        harness.assertNoPercent()
    }

    @Test
    fun testStory7_saveWithBasicCareShowsBasicCareCard() {
        launchGarden()

        harness.tap("Save with basic care")
        harness.waitForText("General guidance")

        harness.assertShown("Hydrangea", "Hydrangea macrophylla", "General guidance", "Basic care only")
        harness.assertNotShown("This looks like a garden plant")
    }
}
