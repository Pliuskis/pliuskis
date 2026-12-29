package lt.setkus.pliuskis.feature.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.feature.scan.search.Story3SearchKoinRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story7LowConfidenceResultTest {
    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun assertRow(
        commonName: String,
        latinName: String,
        band: String,
    ) {
        composeTestRule
            .onNode(hasText(commonName) and hasText(latinName) and hasText(band) and hasClickAction())
            .assertExists("No tappable row $commonName / $latinName / $band")
    }

    @Test
    fun testStory7_lowConfidenceShowsThreeOptionsWithBandWordsWithoutPercent() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.lowConfidence))
        harness.waitForText("Is it one of these?")

        harness.assertShown(
            "Is it one of these?",
            "We're not sure. Pick the one that looks like your plant.",
            "Yours",
            "None of these",
        )
        assertRow("Monstera", "Monstera deliciosa", "Probably")
        assertRow("Mini monstera", "Rhaphidophora tetrasperma", "Not sure")
        assertRow("Split-leaf philodendron", "Thaumatophyllum bipinnatifidum", "Not sure")
        assertEquals(2, composeTestRule.onAllNodesWithText("Not sure").fetchSemanticsNodes().size)
        harness.assertNotShown("Very likely")
        harness.assertNoPercent()
    }

    @Test
    fun testStory7_tappingMiniMonsteraRowShowsItsCareCard() {
        harness.launch(Story7ScanAnswers.answering(Story7ScanAnswers.lowConfidence))
        harness.waitForText("Is it one of these?")

        harness.tap("Mini monstera")
        harness.waitForText("Unknown, treat as toxic")

        harness.assertShown("Mini monstera", "Rhaphidophora tetrasperma", "Unknown, treat as toxic")
        harness.assertNotShown("Is it one of these?", "Monstera deliciosa")
    }
}
