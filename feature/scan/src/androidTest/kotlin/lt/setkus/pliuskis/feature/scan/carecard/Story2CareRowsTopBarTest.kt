package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareRowsTopBarTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story2CareRowsCards.allGeneral

    private fun show(state: CareCardState = monstera.state) {
        composeTestRule.showCareCard(monstera, state = state, widthDp = 320, heightDp = 640)
    }

    private fun backButtonCount(): Int =
        composeTestRule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size

    private fun nameShownInTheBar(name: String): Int {
        val back =
            composeTestRule
                .onAllNodesWithContentDescription("Back")
                .onFirst()
                .fetchSemanticsNode()
                .boundsInRoot
        return composeTestRule
            .onAllNodesWithText(name, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .count { node ->
                val visible = node.boundsInRoot
                !visible.isEmpty && visible.center.y >= back.top && visible.center.y <= back.bottom
            }
    }

    private fun shownOnScreen(text: String): Int =
        composeTestRule
            .onAllNodesWithText(text, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .count { node -> !node.boundsInRoot.isEmpty }

    private fun scrollToTop() {
        composeTestRule
            .onAllNodes(hasScrollAction())
            .onFirst()
            .performTouchInput { repeat(SWIPES) { swipeDown() } }
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory2_atTheTopTheBarHoldsOnlyTheBackButton() {
        show()

        assertEquals(1, backButtonCount())
        assertEquals(1, shownOnScreen("Monstera"))
        assertEquals(0, nameShownInTheBar("Monstera"))
    }

    @Test
    fun testStory2_afterScrollingToSourcesTheBarShowsTheNameAndScrollingBackRemovesIt() {
        show()

        composeTestRule.firstText("Sources").performScrollTo()
        composeTestRule.waitForIdle()

        assertEquals(1, backButtonCount())
        assertEquals(1, nameShownInTheBar("Monstera"))

        scrollToTop()

        assertEquals(0, nameShownInTheBar("Monstera"))
        assertEquals(1, shownOnScreen("Monstera"))
    }

    @Test
    fun testStory2_loadingBarHoldsOnlyTheBackButton() {
        show(CareCardState.Loading)

        assertEquals(1, backButtonCount())
        assertEquals(0, nameShownInTheBar("Monstera"))
    }
}

private const val SWIPES = 8
