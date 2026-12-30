package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val AI_LINE = "Pliuškis uses AI to name plants from your photos and to help draft care advice."
private const val SAVE_BAR_TAG = "saveToMyPlants"

@RunWith(AndroidJUnit4::class)
class Story3CareCardAiLineTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private fun assertAiLineIsLastText(card: Story1TestCard) {
        composeTestRule.showCareCard(card, heightDp = 1200)

        val aiLine = composeTestRule.onAllNodes(hasText(AI_LINE), useUnmergedTree = true)
        aiLine.assertCountEquals(1)
        aiLine[0].performScrollTo()
        val aiTop = aiLine[0].bounds().top
        composeTestRule.onNodeWithTag(SAVE_BAR_TAG).assertExists()
        val allTexts =
            composeTestRule
                .onAllNodes(AnyText and !hasAnyAncestor(hasTestTag(SAVE_BAR_TAG)), useUnmergedTree = true)
                .fetchSemanticsNodes()
        val others = allTexts.filterNot { it.nodeTexts().contains(AI_LINE) }
        val belowOrLevel = others.filter { it.unclippedBounds().bottom > aiTop + 1f }
        assertEquals(emptyList<String>(), belowOrLevel.map { it.nodeTexts().joinToString() })
        composeTestRule.firstText("Sources")
    }

    private fun SemanticsNode.nodeTexts(): List<String> =
        config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }

    private fun assertNoAiLine(
        card: Story1TestCard,
        state: CareCardState,
    ) {
        composeTestRule.showCareCard(card, state = state, heightDp = 1200)

        composeTestRule.assertAbsentContaining("uses AI")
        composeTestRule.assertAbsent(AI_LINE)
    }

    @Test
    fun testStory3_aiDraftedContentCardEndsWithTheAiLineAfterSources() {
        assertAiLineIsLastText(monstera.withDraftedByAi(true))
    }

    @Test
    fun testStory3_notAiDraftedContentCardEndsWithTheAiLineAfterSources() {
        assertAiLineIsLastText(monstera.withDraftedByAi(false))
    }

    @Test
    fun testStory3_generalGuidanceContentCardEndsWithTheAiLine() {
        assertAiLineIsLastText(Story1CareCardFixtures.hydrangea)
    }

    @Test
    fun testStory3_loadingCardShowsNoAiLine() {
        assertNoAiLine(monstera, CareCardState.Loading)
    }

    @Test
    fun testStory3_offlineErrorCardShowsNoAiLine() {
        assertNoAiLine(monstera, CareCardState.Error(CareCardError.OFFLINE))
    }

    @Test
    fun testStory3_failedErrorCardShowsNoAiLine() {
        assertNoAiLine(monstera, CareCardState.Error(CareCardError.FAILED))
    }
}
