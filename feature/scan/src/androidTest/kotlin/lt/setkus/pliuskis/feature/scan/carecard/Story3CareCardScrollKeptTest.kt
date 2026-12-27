package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareCardScrollKeptTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun scrollValue(): Float =
        composeTestRule
            .onNode(verticalScroll)
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    private fun scrollMaxValue(): Float =
        composeTestRule
            .onNode(verticalScroll)
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .maxValue()

    private fun showAndScrollToWater(state: () -> CareCardState) {
        composeTestRule.showCareCardLive(
            target = monstera.target,
            state = state,
            heightDp = 400,
        )
        composeTestRule.tile("Water").performScrollTo()
        composeTestRule.waitForIdle()
        assertTrue("The page did not scroll", scrollValue() > 0f)
        assertTrue("The page is scrolled to its end", scrollValue() < scrollMaxValue())
    }

    @Test
    fun testStory3_theScrollPositionIsKeptWhenFreshnessGoesFromCheckingToCurrentWithTheSameContent() {
        val state = mutableStateOf<CareCardState>(monstera.stateWith(CardFreshness.CHECKING))
        showAndScrollToWater { state.value }
        val before = scrollValue()

        state.value = monstera.stateWith(CardFreshness.CURRENT)
        composeTestRule.waitForIdle()

        assertEquals(before, scrollValue(), 0f)
    }

    @Test
    fun testStory3_theScrollPositionIsKeptWhenNewContentReplacesTheOldWhileFreshnessBecomesCurrent() {
        val state = mutableStateOf<CareCardState>(monstera.stateWith(CardFreshness.CHECKING))
        showAndScrollToWater { state.value }
        val before = scrollValue()

        val changed =
            monstera.withCard { card ->
                card.copy(version = "2", glance = card.glance.copy(whatItIs = STORY3_CHANGED_DESCRIPTION))
            }
        state.value = changed.stateWith(CardFreshness.CURRENT)
        composeTestRule.waitForIdle()

        assertEquals(before, scrollValue(), 0f)
        composeTestRule.onNode(hasText(STORY3_CHANGED_DESCRIPTION)).assertExists()
    }
}
