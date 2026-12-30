package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareFeedbackTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val waterReason get() = feedbackOf(water = CareFeedbackStep.REASON)

    private fun checkMarks(): Int =
        composeTestRule
            .onAllNodes(hasTestTag(CHIP_CHECK_TAG), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .size

    private fun showWaterSheet(
        probe: FeedbackProbe = FeedbackProbe(),
        followLikeViewModel: Boolean = true,
    ) = composeTestRule.showFeedbackCard(
        monstera,
        probe,
        initial = waterReason,
        followLikeViewModel = followLikeViewModel,
    )

    @Test
    fun testStory3_everyAdviceTileEndsWithTheQuestionAndYesAndNo() {
        composeTestRule.showFeedbackCard(monstera)

        composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION)).assertCountEquals(4)
        assertEquals(4, composeTestRule.buttons("Yes").size)
        assertEquals(4, composeTestRule.buttons("No").size)
    }

    @Test
    fun testStory3_theQuestionYesAndNoShareOneRowInOrderUnderTheTileLabel() {
        composeTestRule.showFeedbackCard(monstera, heightDp = 3000)

        val waterTile = composeTestRule.tile("Water").bounds()
        val waterTop = waterTile.top
        val nextTileTop = composeTestRule.tile("Where to put it").bounds().top
        val question = composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION))[1].bounds()
        val yes = composeTestRule.buttons("Yes")[1].bounds()
        val no = composeTestRule.buttons("No")[1].bounds()

        assertTrue(question.right <= yes.left)
        assertTrue(yes.right <= no.left)
        assertTrue(question.top >= waterTop)
        assertTrue(no.bottom <= nextTileTop)
        assertTrue(Math.abs(yes.center.y - no.center.y) < yes.height)
        assertTrue(no.right <= waterTile.right + 1f)
    }

    @Test
    fun testStory3_theQuestionIsAlsoShownOnAKeptOfflineCopy() {
        composeTestRule.showFeedbackCard(monstera, state = monstera.stateWith(CardFreshness.OFFLINE))

        composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION)).assertCountEquals(4)
    }

    @Test
    fun testStory3_aTileShowingGeneralGuidanceStillAsksTheQuestion() {
        composeTestRule.showFeedbackCard(monstera.withoutPlacement())

        composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION)).assertCountEquals(4)
    }

    @Test
    fun testStory3_theSafetyTileAndSourcesHaveNoQuestion() {
        composeTestRule.showFeedbackCard(monstera, heightDp = 3000)

        val questions = composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION)).fetchSemanticsNodes()
        val safetyTop =
            composeTestRule
                .tile("Pets and children")
                .fetchSemanticsNode()
                .unclippedBounds()
                .top
        val sourcesTop =
            composeTestRule
                .heading("Sources")
                .fetchSemanticsNode()
                .unclippedBounds()
                .top
        assertEquals(4, questions.size)
        assertTrue(questions.none { it.unclippedBounds().top < safetyTop })
        assertTrue(questions.none { it.unclippedBounds().top > sourcesTop })
    }

    @Test
    fun testStory3_loadingShowsNoQuestion() {
        composeTestRule.showFeedbackCard(monstera, state = CareCardState.Loading)

        composeTestRule.assertAbsent(FEEDBACK_QUESTION)
    }

    @Test
    fun testStory3_errorShowsNoQuestion() {
        composeTestRule.showFeedbackCard(monstera, state = CareCardState.Error(CareCardError.FAILED))

        composeTestRule.assertAbsent(FEEDBACK_QUESTION)
    }

    @Test
    fun testStory3_yesUnderWaterCallsYesForWaterOnce() {
        val probe = FeedbackProbe()
        composeTestRule.showFeedbackCard(monstera, probe)

        composeTestRule.buttonOfSection("Yes", CareSection.WATER).performClick()

        assertEquals(listOf(CareSection.WATER), probe.yes)
        assertEquals(emptyList<CareSection>(), probe.no)
    }

    @Test
    fun testStory3_noUnderWaterCallsNoForWaterOnce() {
        val probe = FeedbackProbe()
        composeTestRule.showFeedbackCard(monstera, probe)

        composeTestRule.buttonOfSection("No", CareSection.WATER).performClick()

        assertEquals(listOf(CareSection.WATER), probe.no)
        assertEquals(emptyList<CareSection>(), probe.yes)
    }

    @Test
    fun testStory3_yesUnderEachTileCallsYesForThatSection() {
        val probe = FeedbackProbe()
        composeTestRule.showFeedbackCard(monstera, probe, followLikeViewModel = true)

        FEEDBACK_SECTIONS.forEach { section ->
            composeTestRule.onAllNodes(hasText("Yes") and hasClickAction())[0].performScrollTo().performClick()
            assertEquals(section, probe.yes.last())
        }

        assertEquals(FEEDBACK_SECTIONS, probe.yes)
    }

    @Test
    fun testStory3_aDoubleTapOnYesCallsYesOnce() {
        val probe = FeedbackProbe()
        composeTestRule.showFeedbackCard(monstera, probe, followLikeViewModel = true)

        composeTestRule.buttonOfSection("Yes", CareSection.WATER).performTouchInput { doubleClick() }
        composeTestRule.waitForIdle()

        assertEquals(listOf(CareSection.WATER), probe.yes)
    }

    @Test
    fun testStory3_aDoubleTapOnNoCallsNoOnce() {
        val probe = FeedbackProbe()
        composeTestRule.showFeedbackCard(monstera, probe, followLikeViewModel = true)

        composeTestRule.buttonOfSection("No", CareSection.WATER).performTouchInput { doubleClick() }
        composeTestRule.waitForIdle()

        assertEquals(listOf(CareSection.WATER), probe.no)
    }

    @Test
    fun testStory3_noOpensTheSheetAndTheNoPillOfThatTileShowsSelected() {
        composeTestRule.showFeedbackCard(monstera, followLikeViewModel = true)
        assertFalse(composeTestRule.sheetIsShown())

        composeTestRule.buttonOfSection("No", CareSection.WATER).performClick()
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.sheetIsShown())
        composeTestRule.buttonOfSection("No", CareSection.WATER).assertIsSelected()
        composeTestRule.buttonOfSection("No", CareSection.WHAT_IT_IS).assertIsNotSelected()
    }

    @Test
    fun testStory3_theSheetShowsTitleSubtitleChipsFieldSendAndSkip() {
        showWaterSheet()

        composeTestRule.onNode(hasText(SHEET_TITLE)).assertExists()
        composeTestRule.onNode(hasText(sheetSubtitle(CareSection.WATER))).assertExists()
        REASON_CHIPS.forEach { (_, label) -> composeTestRule.chip(label).assertIsNotSelected() }
        composeTestRule.onAllNodes(hasText(SHEET_TEXT_LABEL), useUnmergedTree = true).assertCountEquals(1)
        composeTestRule.onNode(hasText(SHEET_PLACEHOLDER)).assertExists()
        composeTestRule.sheetField().assertExists()
        composeTestRule.sheetButton("Send").assertExists()
        composeTestRule.sheetButton("Skip").assertExists()
        assertEquals(0, checkMarks())
    }

    @Test
    fun testStory3_theChipsAppearInTheDesignOrder() {
        showWaterSheet()

        val tops =
            REASON_CHIPS.map { (_, label) ->
                composeTestRule
                    .chip(label)
                    .fetchSemanticsNode()
                    .unclippedBounds()
            }
        val readingOrder = tops.sortedWith(compareBy({ it.top }, { it.left }))

        assertEquals(tops, readingOrder)
    }

    private fun assertSubtitleFor(section: CareSection) {
        composeTestRule.showFeedbackCard(
            monstera,
            initial = feedbackOf().plus(section to CareFeedbackStep.REASON),
            followLikeViewModel = true,
        )

        composeTestRule.onNode(hasText(sheetSubtitle(section))).assertExists()
    }

    @Test
    fun testStory3_theSubtitleNamesTheWhatItIsSection() = assertSubtitleFor(CareSection.WHAT_IT_IS)

    @Test
    fun testStory3_theSubtitleNamesTheWaterSection() = assertSubtitleFor(CareSection.WATER)

    @Test
    fun testStory3_theSubtitleNamesThePlacementSection() = assertSubtitleFor(CareSection.PLACEMENT)

    @Test
    fun testStory3_theSubtitleNamesTheEaseSection() = assertSubtitleFor(CareSection.EASE)

    @Test
    fun testStory3_aChipSelectsMovesAndClears() {
        showWaterSheet()

        composeTestRule.chip("Doesn't fit my home").performClick()
        composeTestRule.chip("Doesn't fit my home").assertIsSelected()
        assertEquals(1, checkMarks())

        composeTestRule.chip("Seems wrong").performClick()
        composeTestRule.chip("Seems wrong").assertIsSelected()
        composeTestRule.chip("Doesn't fit my home").assertIsNotSelected()
        assertEquals(1, checkMarks())

        composeTestRule.chip("Seems wrong").performClick()
        REASON_CHIPS.forEach { (_, label) -> composeTestRule.chip(label).assertIsNotSelected() }
        assertEquals(0, checkMarks())
    }

    @Test
    fun testStory3_theTextFieldKeepsAtMost200Characters() {
        showWaterSheet()

        composeTestRule.sheetField().performTextInput("a".repeat(250))

        assertEquals(MAX_REASON_CHARACTERS, composeTestRule.sheetField().editableText().length)
    }

    @Test
    fun testStory3_sendPassesTheChosenReasonAndTheTypedText() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)
        composeTestRule.chip("Doesn't fit my home").performClick()
        composeTestRule.sheetField().performTextInput("My flat is cold in winter")

        composeTestRule.sheetButton("Send").performClick()
        composeTestRule.waitForIdle()

        assertEquals(
            listOf(SentReason(CareSection.WATER, CareReasonCode.DOESNT_FIT_MY_HOME, "My flat is cold in winter")),
            probe.sent,
        )
        assertEquals(emptyList<CareSection>(), probe.skipped)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_sendWithNoChipAndNoTextPassesNoCodeAndEmptyText() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)

        composeTestRule.sheetButton("Send").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(SentReason(CareSection.WATER, null, "")), probe.sent)
        assertEquals(emptyList<CareSection>(), probe.skipped)
    }

    @Test
    fun testStory3_aDoubleTapOnSendSendsOnce() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)
        composeTestRule.chip("Too long").performClick()

        composeTestRule.sheetButton("Send").performTouchInput { doubleClick() }
        composeTestRule.waitForIdle()

        assertEquals(1, probe.sent.size)
        assertEquals(emptyList<CareSection>(), probe.skipped)
    }

    @Test
    fun testStory3_skipDropsTheChipAndTheTextAndSkipsOnce() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)
        composeTestRule.chip("Seems wrong").performClick()
        composeTestRule.sheetField().performTextInput("typed but skipped")

        composeTestRule.sheetButton("Skip").performTouchInput { doubleClick() }
        composeTestRule.waitForIdle()

        assertEquals(listOf(CareSection.WATER), probe.skipped)
        assertEquals(emptyList<SentReason>(), probe.sent)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_systemBackDismissesTheSheetAsASkip() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)
        composeTestRule.chip("Seems wrong").performClick()

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertEquals(listOf(CareSection.WATER), probe.skipped)
        assertEquals(emptyList<SentReason>(), probe.sent)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_draggingTheSheetDownDismissesItAsASkip() {
        val probe = FeedbackProbe()
        showWaterSheet(probe)

        composeTestRule.onNode(hasText(SHEET_TITLE)).performTouchInput {
            swipe(start = center, end = Offset(center.x, center.y + DRAG_DOWN_PX), durationMillis = DRAG_MILLIS)
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(CareSection.WATER), probe.skipped)
        assertEquals(emptyList<SentReason>(), probe.sent)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_aThankedSectionShowsTheThankYouInPlaceOfTheQuestionAndNoSheet() {
        composeTestRule.showFeedbackCard(monstera, initial = feedbackOf(water = CareFeedbackStep.THANKED))

        composeTestRule.onAllNodes(hasText(FEEDBACK_THANKS)).assertCountEquals(1)
        composeTestRule.onAllNodes(hasText(FEEDBACK_QUESTION)).assertCountEquals(3)
        assertEquals(3, composeTestRule.buttons("Yes").size)
        assertEquals(3, composeTestRule.buttons("No").size)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_afterYesTheThankYouReplacesTheQuestionOfThatSection() {
        composeTestRule.showFeedbackCard(monstera, followLikeViewModel = true)

        composeTestRule.buttonOfSection("Yes", CareSection.WATER).performClick()

        composeTestRule.onAllNodes(hasText(FEEDBACK_THANKS)).assertCountEquals(1)
        assertEquals(3, composeTestRule.buttons("Yes").size)
    }

    @Test
    fun testStory3_afterSendTheSheetClosesAndTheThankYouShows() {
        showWaterSheet()

        composeTestRule.sheetButton("Send").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasText(FEEDBACK_THANKS)).assertCountEquals(1)
        assertFalse(composeTestRule.sheetIsShown())
    }

    @Test
    fun testStory3_theThankYouIsAnnouncedThroughALiveRegion() {
        composeTestRule.showFeedbackCard(monstera, initial = feedbackOf(water = CareFeedbackStep.THANKED))

        val node = composeTestRule.onNode(hasText(FEEDBACK_THANKS)).fetchSemanticsNode()

        assertNotNull(node.liveRegionMode())
    }

    @Test
    fun testStory3_theQuestionAndEachPillAreSeparateNodesFromTheTileText() {
        composeTestRule.showFeedbackCard(monstera)

        val waterTexts =
            composeTestRule
                .tile("Water")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        val questionTexts =
            composeTestRule
                .onAllNodes(hasText(FEEDBACK_QUESTION))[0]
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }

        assertFalse(waterTexts.any { it == FEEDBACK_QUESTION || it == "Yes" || it == "No" })
        assertFalse(questionTexts.any { it == "Yes" || it == "No" })
        assertEquals(4, composeTestRule.buttons("Yes").size)
        assertEquals(4, composeTestRule.buttons("No").size)
    }

    @Test
    fun testStory3_eachSheetControlIsItsOwnNodeAndChipsExposeTheirSelectedState() {
        showWaterSheet()

        REASON_CHIPS.forEach { (_, label) ->
            val node = composeTestRule.chip(label).fetchSemanticsNode()
            assertNotNull(node.config.getOrNull(SemanticsProperties.Selected))
            assertEquals(
                listOf(label),
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text },
            )
        }
        composeTestRule.sheetField().assertExists()
        assertEquals(1, composeTestRule.onAllNodes(hasText("Send") and hasClickAction()).fetchSemanticsNodes().size)
        assertEquals(1, composeTestRule.onAllNodes(hasText("Skip") and hasClickAction()).fetchSemanticsNodes().size)
    }

    @Test
    fun testStory3_pillsChipsSendAndSkipAreAtLeast48DpTall() {
        showWaterSheet()

        listOf("Yes", "No").forEach { label ->
            composeTestRule.buttons(label).forEach { it.performScrollTo().assertHeightIsAtLeast(48.dp) }
        }
        (REASON_CHIPS.map { it.second } + listOf("Send", "Skip")).forEach { label ->
            composeTestRule.onNode(hasText(label) and hasClickAction()).performScrollTo().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun testStory3_theSheetItsChipAndTheTypedTextSurviveARestoreOfTheSavedState() {
        val tester = StateRestorationTester(composeTestRule)
        tester.setContent {
            Story3FeedbackContent(
                card = monstera,
                state = monstera.state,
                initial = waterReason,
                probe = FeedbackProbe(),
                followLikeViewModel = true,
            )
        }
        composeTestRule.chip("Seems wrong").performClick()
        composeTestRule.sheetField().performTextInput("Leaves went yellow")

        tester.emulateSavedInstanceStateRestore()

        assertTrue(composeTestRule.sheetIsShown())
        composeTestRule.chip("Seems wrong").assertIsSelected()
        assertEquals("Leaves went yellow", composeTestRule.sheetField().editableText())
    }

    private companion object {
        const val DRAG_DOWN_PX = 1500f
        const val DRAG_MILLIS = 300L
    }
}
