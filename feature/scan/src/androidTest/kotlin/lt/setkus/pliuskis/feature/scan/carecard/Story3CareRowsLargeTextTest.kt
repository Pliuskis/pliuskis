package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareRowsLargeTextTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val allGeneral get() = Story2CareRowsCards.allGeneral

    private fun showLarge(card: Story1TestCard = allGeneral) {
        composeTestRule.showCareCard(card, widthDp = 320, heightDp = 640, fontScale = 2f)
    }

    private fun openEveryRow() {
        STORY2_ROW_TITLES.forEach { composeTestRule.openOrCloseRow(it) }
    }

    private fun overflowingTexts(): List<String> {
        val problems = mutableListOf<String>()
        var index = 0
        while (index < composeTestRule.unmergedTexts().fetchSemanticsNodes().size) {
            val interaction = composeTestRule.unmergedTexts()[index]
            runCatching { interaction.performScrollTo() }
            val node = composeTestRule.unmergedTexts()[index].fetchSemanticsNode()
            val layout = checkNotNull(node.textLayout()) { "text node $index has no text layout" }
            val text = layout.layoutInput.text.text
            val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            if (layout.isCutOff()) problems += "'$text' is cut off"
            if (ellipsized) problems += "'$text' is ellipsized"
            index++
        }
        return problems
    }

    @Test
    fun testStory3_everyTextOfTheOpenedRowsFitsAtLargestTextSize() {
        showLarge()
        openEveryRow()

        assertEquals(emptyList<String>(), overflowingTexts())
    }

    @Test
    fun testStory3_headingsTitlesTagsAndTipsAreAllShownAtLargestTextSize() {
        showLarge()
        openEveryRow()

        val expected =
            listOf(STORY2_DEEPER_HEADING, STORY2_WHEN_NEEDED_HEADING) +
                STORY2_ROW_TITLES +
                STORY2_GENERAL_TIPS.values +
                STORY2_GENERAL_PAIRS.flatMap { listOf(it.first, it.second) }
        val missing =
            expected.filter { text ->
                composeTestRule
                    .onAllNodesWithText(text, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            }

        assertEquals(emptyList<String>(), missing)
        assertTrue(composeTestRule.countOfText(STORY2_GENERAL_GUIDANCE) >= STORY2_ROW_TITLES.size)
    }

    @Test
    fun testStory3_sourcesScrollsIntoViewAfterOpeningEveryRow() {
        showLarge()
        openEveryRow()

        val sources = composeTestRule.firstText("Sources")
        sources.performScrollTo()
        composeTestRule.waitForIdle()

        val area = composeTestRule.areaBounds()
        assertTrue(
            "Sources ${sources.bounds()} is not wholly visible in $area",
            sources.fetchSemanticsNode().isWhollyVisibleIn(area),
        )
    }

    @Test
    fun testStory3_theBarsPlantNameHasNoVisualOverflowAtLargestTextSize() {
        val longName = "Black gold philodendron"
        val card = allGeneral.copy(target = allGeneral.target.copy(commonName = longName))
        showLarge(card)

        composeTestRule.firstText("Sources").performScrollTo()
        composeTestRule.waitForIdle()

        val back =
            composeTestRule
                .onAllNodesWithContentDescription("Back")
                .onFirst()
                .fetchSemanticsNode()
                .boundsInRoot
        val inBar =
            composeTestRule
                .onAllNodesWithText(longName, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .filter { node ->
                    val bounds = node.boundsInRoot
                    !bounds.isEmpty && bounds.center.y >= back.top && bounds.center.y <= back.bottom
                }

        assertEquals("the plant name is shown once in the bar", 1, inBar.size)
        val layout = checkNotNull(inBar.single().textLayout()) { "the bar name has no text layout" }
        assertTrue("the bar name has visual overflow", !layout.hasVisualOverflow)
        assertTrue(
            "the bar name is ellipsized",
            (0 until layout.lineCount).none { layout.isLineEllipsized(it) },
        )
    }
}
