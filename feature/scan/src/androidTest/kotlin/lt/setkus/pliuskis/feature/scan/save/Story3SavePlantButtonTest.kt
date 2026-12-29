package lt.setkus.pliuskis.feature.scan.save

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.carecard.AnyText
import lt.setkus.pliuskis.feature.scan.carecard.Story1CareCardFixtures
import lt.setkus.pliuskis.feature.scan.carecard.areaBounds
import lt.setkus.pliuskis.feature.scan.carecard.bounds
import lt.setkus.pliuskis.feature.scan.carecard.isCutOff
import lt.setkus.pliuskis.feature.scan.carecard.isInside
import lt.setkus.pliuskis.feature.scan.carecard.showCareCard
import lt.setkus.pliuskis.feature.scan.carecard.showCareCardLive
import lt.setkus.pliuskis.feature.scan.carecard.stateWith
import lt.setkus.pliuskis.feature.scan.carecard.textLayout
import lt.setkus.pliuskis.feature.scan.carecard.unclippedBounds
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3SavePlantButtonTest {
    @get:Rule(order = 0)
    val koin = Story3SavePlantKoinRule()

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness by lazy { Story3SavePlantHarness(composeTestRule, koin) }

    private val monstera get() = Story1CareCardFixtures.monstera

    @After
    fun tearDown() = harness.clear()

    private fun button() = composeTestRule.onNodeWithTag(SAVE_BUTTON_TAG)

    private fun assertButtonPinnedAtTheBottom(): Rect {
        button().assertIsDisplayed()
        composeTestRule.onNode(hasTestTag(SAVE_BUTTON_TAG) and hasText(SHEET_TITLE)).assertIsDisplayed()
        val area = composeTestRule.areaBounds()
        val bounds = button().bounds()
        assertTrue("Button $bounds is outside $area", bounds.isInside(area))
        assertTrue("Button $bounds is not at the bottom of $area", area.bottom - bounds.bottom < area.height / 8)
        return bounds
    }

    private fun assertTheEndScrollsAboveTheButton() {
        val before = assertButtonPinnedAtTheBottom()
        composeTestRule
            .onNode(hasScrollAction())
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        composeTestRule.waitForIdle()
        val after = button().bounds()
        assertEquals("The button moved with the card", before, after)
        val lowest =
            composeTestRule
                .onAllNodes(AnyText and hasAnyAncestor(hasScrollAction()), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .maxOf { it.unclippedBounds().bottom }
        assertTrue("Content ends at $lowest, under the button at ${after.top}", lowest <= after.top + 1f)
    }

    @Test
    fun testStory3_theButtonIsPinnedAndTheCardScrollsFullyAboveIt() {
        composeTestRule.showCareCard(monstera, widthDp = 320, heightDp = 640)

        assertTheEndScrollsAboveTheButton()
    }

    @Test
    fun testStory3_theButtonHidesNoContentAndIsNotCutOffAtFontScale200() {
        composeTestRule.showCareCard(monstera, widthDp = 320, heightDp = 640, fontScale = 2f)

        assertTheEndScrollsAboveTheButton()
        val label =
            composeTestRule
                .onAllNodes(hasText(SHEET_TITLE) and AnyText, useUnmergedTree = true)[0]
                .fetchSemanticsNode()
                .textLayout()
        assertFalse(checkNotNull(label).isCutOff())
    }

    private fun assertMessageLeavesTheButtonFree(
        status: ReportStatus,
        message: String,
    ) {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.showCareCardLive(
            monstera.target,
            state = { monstera.state },
            correction = { status },
            widthDp = 320,
            heightDp = 640,
        )
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        val text = composeTestRule.onAllNodes(hasText(message))[0].bounds()
        val bounds = button().bounds()
        assertFalse("'$message' $text covers the button $bounds", text.overlaps(bounds))
        assertTrue(text.isInside(composeTestRule.areaBounds()))
    }

    @Test
    fun testStory3_theSentMessageDoesNotCoverTheButton() {
        assertMessageLeavesTheButtonFree(ReportStatus.SENT, "Thanks, report sent")
    }

    @Test
    fun testStory3_theFailedMessageDoesNotCoverTheButton() {
        assertMessageLeavesTheButtonFree(ReportStatus.FAILED, "Couldn't send the report.")
    }

    @Test
    fun testStory3_theButtonIsShownForEveryFreshness() {
        val state = mutableStateOf(monstera.stateWith(CardFreshness.entries.first()))
        composeTestRule.showCareCardLive(monstera.target, state = { state.value })

        CardFreshness.entries.forEach { freshness ->
            composeTestRule.runOnIdle { state.value = monstera.stateWith(freshness) }

            assertButtonPinnedAtTheBottom()
        }
    }

    private fun assertSheetOpens() {
        button().assertIsDisplayed()
        harness.openSheet()
        composeTestRule.onNodeWithTag(SHEET_TAG).assertIsDisplayed()
    }

    @Test
    fun testStory3_theSheetOpensWhileTheCardLoads() {
        koin.careCards.holdEveryCheck()
        harness.launch()
        harness.openCareCard()

        assertSheetOpens()
    }

    @Test
    fun testStory3_theSheetOpensOverAShownCard() {
        harness.launch()
        harness.openCareCard()
        harness.waitForText("Toxic to cats and dogs")

        assertSheetOpens()
    }

    @Test
    fun testStory3_theSheetOpensOverTheFailedError() {
        koin.careCards.failFirstChecks(Int.MAX_VALUE)
        harness.launch()
        harness.openCareCard()
        harness.waitForText("We couldn't open this care card")

        assertSheetOpens()
    }

    @Test
    fun testStory3_theSheetOpensOverTheOfflineError() {
        koin.careCards.holdEveryCheck()
        harness.launch()
        harness.waitForText("Yes, that's it")
        koin.connectivity.isOnline.value = false
        harness.openCareCard()
        harness.waitForText("This care card opens when you're back online.")

        assertSheetOpens()
    }

    @Test
    fun testStory3_theSheetOpensForAPlantWithBasicCareOnly() {
        harness.launch(Story7ScanAnswers.gardenPlant)
        harness.waitForText("Save with basic care")
        harness.tapText("Save with basic care")
        harness.waitForTag(SAVE_BUTTON_TAG)

        assertSheetOpens()
    }

    @Test
    fun testStory3_theSheetOpensForAPlantFromTheSearch() {
        harness.launch(Story7ScanAnswers.noPlant)
        harness.openCareCardFromSearch()

        assertSheetOpens()
    }
}
