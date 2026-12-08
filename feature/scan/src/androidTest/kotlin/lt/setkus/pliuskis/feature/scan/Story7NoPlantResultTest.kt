package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.search.SEARCH_HELP_TEXT
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story7NoPlantResultTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun launchNoPlant() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.noPlant))
        harness.waitForText("We couldn't find a plant in this photo")
    }

    @Test
    fun testStory7_noPlantShowsTipsRetakeAndSearch() {
        launchNoPlant()

        harness.assertShown(
            "We couldn't find a plant in this photo",
            "Try again with these tips:",
            "Good light, near a window",
            "Step back to fit the whole plant",
            "One plant per photo",
            "Retake photo",
            "Search by name",
        )
        harness.assertNoPercent()
    }

    @Test
    fun testStory7_noPlantRetakePhotoRunsOnRetakeOnce() {
        launchNoPlant()

        harness.tap("Retake photo")

        harness.assertRetakenOnce()
    }

    @Test
    fun testStory7_noPlantSearchByNameShowsSearchScreen() {
        launchNoPlant()

        harness.tap("Search by name")
        harness.waitForText(SEARCH_HELP_TEXT)

        harness.assertShown("Search by name", SEARCH_HELP_TEXT)
        harness.assertNotShown("Coming soon", "We couldn't find a plant in this photo")
    }
}
