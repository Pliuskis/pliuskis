package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareCardSizesTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val hydrangea get() = Story1CareCardFixtures.hydrangea

    private fun showLarge(
        card: Story1TestCard,
        state: CareCardState,
    ) {
        composeTestRule.showCareCard(
            card,
            state = state,
            widthDp = 360,
            heightDp = 568,
            fontScale = 2f,
            checkedAtFormatter = story2Formatter(STORY2_NEXT_DAY_MILLIS),
        )
    }

    @Test
    fun testStory2_offlineErrorTextsAndButtonScrollIntoViewUnclippedAtLargeText() {
        showLarge(hydrangea, CareCardState.Error(CareCardError.OFFLINE))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 5)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 2)
    }

    @Test
    fun testStory2_failedErrorTextsAndButtonScrollIntoViewUnclippedAtLargeText() {
        showLarge(hydrangea, CareCardState.Error(CareCardError.FAILED))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 5)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 2)
    }

    @Test
    fun testStory2_offlineNoteScrollsIntoViewUnclippedAtLargeText() {
        showLarge(monstera, monstera.stateWith(CardFreshness.OFFLINE))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 14)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 4)
    }

    @Test
    fun testStory2_notCheckedNoteAndButtonScrollIntoViewUnclippedAtLargeText() {
        showLarge(monstera, monstera.stateWith(CardFreshness.NOT_CHECKED))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 14)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 5)
    }

    @Test
    fun testStory2_sourceRowsScrollIntoViewUnclippedAtLargeText() {
        showLarge(monstera, monstera.stateWith(CardFreshness.CURRENT))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 14)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 4)
    }

    @Test
    fun testStory2_longSourceRowsScrollIntoViewUnclippedAtLargeText() {
        val longSources =
            listOf(
                CareSource(
                    "A very long source title that needs several lines at large text size",
                    "A publisher with a rather long name as well",
                    "https://example.invalid/long-one",
                ),
                CareSource("Pt", "Pb", "https://example.invalid/short"),
            )
        val card = monstera.withSources(longSources)
        showLarge(card, card.stateWith(CardFreshness.CURRENT))

        composeTestRule.assertEverythingReachableUnclipped(minTexts = 14)
        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 4)
    }

    @Test
    fun testStory2_everyButtonAndSourceRowIsAtLeastFortyEightDpHighAtNormalText() {
        composeTestRule.showCareCard(
            monstera,
            state = monstera.stateWith(CardFreshness.NOT_CHECKED),
            heightDp = 800,
            checkedAtFormatter = story2Formatter(),
        )

        composeTestRule.assertButtonsReachableAndTallEnough(minButtons = 5)
    }
}
