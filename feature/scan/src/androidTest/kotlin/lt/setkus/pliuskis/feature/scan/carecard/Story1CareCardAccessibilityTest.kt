package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story1CareCardAccessibilityTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val hasContentDescription = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)

    @Test
    fun testStory1_safetyTileIsOneMergedNodeWithLabelAndLinesInOrder() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        assertEquals(
            listOf(
                "Pets and children",
                "Toxic to cats and dogs",
                "Keep it out of their reach.",
                "Unknown for children, treat as toxic.",
            ),
            composeTestRule.tile("Pets and children").texts(),
        )
    }

    @Test
    fun testStory1_waterTileIsOneMergedNodeWithLabelAndAllLinesInOrder() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        assertEquals(
            listOf(
                "Water",
                "Water when the top 3 cm of soil is dry.",
                "To check, feel the soil 3 cm down.",
                "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
            ),
            composeTestRule.tile("Water").texts(),
        )
    }

    @Test
    fun testStory1_otherAnswerTilesAreMergedNodes() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        assertEquals(
            listOf("What it is", "A climbing plant with split leaves."),
            composeTestRule.tile("What it is").texts(),
        )
        assertEquals(
            listOf("Where to put it", "Bright light, no midday sun."),
            composeTestRule.tile("Where to put it").texts(),
        )
        assertEquals(
            listOf("How easy it is", "Easy", "Forgives a missed watering."),
            composeTestRule.tile("How easy it is").texts(),
        )
    }

    @Test
    fun testStory1_adviceNoticeIsOneMergedNodeWithTitleAndText() {
        val body =
            "We don't have advice for this exact plant yet. " +
                "This is advice for its genus, so check your plant more often at first."
        composeTestRule.showCareCard(Story1CareCardFixtures.calathea)

        assertEquals(listOf("Advice for Goeppertia plants", body), composeTestRule.tile(body).texts())
    }

    @Test
    fun testStory1_plantNameIsAHeading() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        composeTestRule.onAllNodes(hasText("Monstera") and IsHeading).assertCountEquals(1)
    }

    @Test
    fun testStory1_onlyClickableElementsCarryADescription() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        val described = composeTestRule.onAllNodes(hasContentDescription).fetchSemanticsNodes()
        val unclickable = described.filter { it.config.getOrNull(SemanticsActions.OnClick) == null }
        assertTrue("descriptions on non-clickable nodes: ${unclickable.map { it.config }}", unclickable.isEmpty())
    }

    @Test
    fun testStory1_safetyTileOfSafeCardHasNoIconDescription() {
        composeTestRule.showCareCard(Story1CareCardFixtures.spider)

        val node = composeTestRule.tile("Pets and children").fetchSemanticsNode()
        assertEquals(null, node.config.getOrNull(SemanticsProperties.ContentDescription))
    }

    @Test
    fun testStory1_safetyTileOfWarningCardHasNoIconDescription() {
        composeTestRule.showCareCard(Story1CareCardFixtures.mini)

        val node = composeTestRule.tile("Pets and children").fetchSemanticsNode()
        assertEquals(null, node.config.getOrNull(SemanticsProperties.ContentDescription))
    }

    private fun assertNoPercent(card: Story1TestCard) {
        composeTestRule.showCareCard(card)
        val texts =
            composeTestRule
                .unmergedTexts()
                .fetchSemanticsNodes()
                .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                .map { it.text }
        assertTrue(texts.isNotEmpty())
        assertTrue("percent sign in $texts", texts.none { '%' in it })
    }

    @Test
    fun testStory1_monsteraTextsHaveNoPercentSign() {
        assertNoPercent(Story1CareCardFixtures.monstera)
    }

    @Test
    fun testStory1_hydrangeaTextsHaveNoPercentSign() {
        assertNoPercent(Story1CareCardFixtures.hydrangea)
    }

    @Test
    fun testStory1_calatheaTextsHaveNoPercentSign() {
        assertNoPercent(Story1CareCardFixtures.calathea)
    }
}
