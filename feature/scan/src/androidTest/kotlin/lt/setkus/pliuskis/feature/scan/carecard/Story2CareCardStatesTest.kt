package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareCardStatesTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val hydrangea get() = Story1CareCardFixtures.hydrangea

    private val tileLabels = arrayOf("Pets and children", "What it is", "Water", "Where to put it", "How easy it is")

    private val hasProgress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun show(
        card: Story1TestCard,
        state: CareCardState,
        onRetry: () -> Unit = {},
    ) {
        composeTestRule.showCareCard(card, state = state, heightDp = 1200, onRetry = onRetry)
    }

    private fun assertNamesAndBackShown(card: Story1TestCard) {
        composeTestRule.onNode(hasContentDescription("Back") and hasClickAction()).assertExists()
        composeTestRule.heading(card.target.commonName.orEmpty()).assertExists()
        composeTestRule.onAllNodes(hasText(card.target.latinName)).assertCountEquals(1)
    }

    @Test
    fun testStory2_loadingShowsBackNamesAndProgressDescribedAsOpening() {
        show(monstera, CareCardState.Loading)

        assertNamesAndBackShown(monstera)
        composeTestRule
            .onNode(hasContentDescription("Opening the care card…") and hasProgress)
            .assertExists()
    }

    @Test
    fun testStory2_loadingShowsNoTileNoSourcesAndNoButton() {
        show(monstera, CareCardState.Loading)

        composeTestRule.assertAllAbsent(*tileLabels, "Sources", "Try again", "General guidance")
        composeTestRule.assertAbsentContaining("Last checked")
    }

    @Test
    fun testStory2_offlineErrorShowsBackNamesTitleMessageAndButton() {
        show(monstera, CareCardState.Error(CareCardError.OFFLINE))

        assertNamesAndBackShown(monstera)
        composeTestRule.onNode(hasText("You're offline")).assertExists()
        composeTestRule.onNode(hasText("This care card opens when you're back online.")).assertExists()
        composeTestRule.onAllNodes(hasText("Try again") and hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun testStory2_failedErrorShowsBackNamesTitleMessageAndButton() {
        show(monstera, CareCardState.Error(CareCardError.FAILED))

        assertNamesAndBackShown(monstera)
        composeTestRule.onNode(hasText("We couldn't open this care card")).assertExists()
        composeTestRule.onNode(hasText("Please try again.")).assertExists()
        composeTestRule.onAllNodes(hasText("Try again") and hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun testStory2_offlineErrorDoesNotShowTheFailedTexts() {
        show(monstera, CareCardState.Error(CareCardError.OFFLINE))

        composeTestRule.assertAllAbsent("We couldn't open this care card", "Please try again.")
    }

    @Test
    fun testStory2_failedErrorDoesNotShowTheOfflineTexts() {
        show(monstera, CareCardState.Error(CareCardError.FAILED))

        composeTestRule.assertAllAbsent("You're offline", "This care card opens when you're back online.")
    }

    @Test
    fun testStory2_oneTapOnTryAgainInTheOfflineErrorCallsOnRetryOnce() {
        var retries = 0
        show(monstera, CareCardState.Error(CareCardError.OFFLINE)) { retries++ }

        composeTestRule.onNode(hasText("Try again") and hasClickAction()).performClick()

        assertEquals(1, retries)
    }

    @Test
    fun testStory2_oneTapOnTryAgainInTheFailedErrorCallsOnRetryOnce() {
        var retries = 0
        show(monstera, CareCardState.Error(CareCardError.FAILED)) { retries++ }

        composeTestRule.onNode(hasText("Try again") and hasClickAction()).performClick()

        assertEquals(1, retries)
    }

    private fun assertErrorSaysNothingAboutSafetyAdviceOrExceptions(reason: CareCardError) {
        show(monstera, CareCardState.Error(reason))

        composeTestRule.assertAllAbsent(*tileLabels, "General guidance", "Sources", "Basic care only")
        composeTestRule.assertAbsentContaining("xception")
        composeTestRule.assertAbsentContaining("Toxic")
        composeTestRule.assertAbsentContaining("Safe")
    }

    @Test
    fun testStory2_offlineErrorSaysNothingAboutSafetyAdviceOrExceptions() {
        assertErrorSaysNothingAboutSafetyAdviceOrExceptions(CareCardError.OFFLINE)
    }

    @Test
    fun testStory2_failedErrorSaysNothingAboutSafetyAdviceOrExceptions() {
        assertErrorSaysNothingAboutSafetyAdviceOrExceptions(CareCardError.FAILED)
    }

    @Test
    fun testStory2_basicCareChipIsShownInLoading() {
        show(hydrangea, CareCardState.Loading)

        composeTestRule.onNode(hasText("Basic care only")).assertExists()
    }

    @Test
    fun testStory2_basicCareChipIsShownInTheOfflineError() {
        show(hydrangea, CareCardState.Error(CareCardError.OFFLINE))

        composeTestRule.onNode(hasText("Basic care only")).assertExists()
    }

    @Test
    fun testStory2_basicCareChipIsShownInTheFailedError() {
        show(hydrangea, CareCardState.Error(CareCardError.FAILED))

        composeTestRule.onNode(hasText("Basic care only")).assertExists()
    }

    @Test
    fun testStory2_noChipInLoadingOrErrorsWhenTheTargetIsNotBasicCareOnly() {
        show(monstera, CareCardState.Loading)

        composeTestRule.assertAbsent("Basic care only")
    }

    @Test
    fun testStory2_noChipInTheFailedErrorWhenTheTargetIsNotBasicCareOnly() {
        show(monstera, CareCardState.Error(CareCardError.FAILED))

        composeTestRule.assertAbsent("Basic care only")
    }
}
