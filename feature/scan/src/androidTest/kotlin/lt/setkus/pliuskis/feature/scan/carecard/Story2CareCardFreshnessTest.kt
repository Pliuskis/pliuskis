package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareCardFreshnessTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val careRow = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)

    private val noteOrControl =
        hasClickAction() and !HasOpenSourceClick and !hasContentDescription("Back") and !careRow and
            !hasTestTag("saveToMyPlants")

    private fun show(
        card: Story1TestCard,
        freshness: CardFreshness,
        nowMillis: Long = STORY2_SAME_DAY_MILLIS,
        onRetry: () -> Unit = {},
    ) {
        composeTestRule.showCareCard(
            card,
            state = card.stateWith(freshness),
            heightDp = 800,
            onRetry = onRetry,
            checkedAtFormatter = story2Formatter(nowMillis),
        )
    }

    @Test
    fun testStory2_offlineNoteShowsTheTimeOfADayCheckedToday() {
        show(monstera, CardFreshness.OFFLINE)

        composeTestRule.onNode(hasText("You're offline. Last checked: 12:00")).assertExists()
    }

    @Test
    fun testStory2_offlineNoteShowsDateAndTimeOfAnotherDay() {
        show(monstera, CardFreshness.OFFLINE, STORY2_NEXT_DAY_MILLIS)

        composeTestRule.onNode(hasText("You're offline. Last checked: Dec 19, 12:00")).assertExists()
    }

    @Test
    fun testStory2_offlineNoteShowsDateAndYearOfAnotherYear() {
        show(monstera, CardFreshness.OFFLINE, STORY2_OTHER_YEAR_MILLIS)

        composeTestRule.onNode(hasText("You're offline. Last checked: Dec 19, 2026")).assertExists()
    }

    @Test
    fun testStory2_offlineNoteHasNoButton() {
        show(monstera, CardFreshness.OFFLINE)

        composeTestRule.assertAbsent("Try again")
        composeTestRule.onAllNodes(noteOrControl).assertCountEquals(0)
    }

    @Test
    fun testStory2_offlineNoteSitsBelowTheSafetyTileAndAboveTheFirstTile() {
        show(monstera, CardFreshness.OFFLINE)

        val note = composeTestRule.onNode(hasText("You're offline. Last checked: 12:00")).fetchSemanticsNode()
        composeTestRule.assertTopsInOrder(
            "Pets and children" to composeTestRule.tile("Pets and children").fetchSemanticsNode(),
            "offline note" to note,
            "What it is" to composeTestRule.tile("What it is").fetchSemanticsNode(),
        )
    }

    @Test
    fun testStory2_offlineNoteIsAPoliteLiveRegion() {
        show(monstera, CardFreshness.OFFLINE)

        val note = composeTestRule.onNode(hasText("You're offline. Last checked: 12:00")).fetchSemanticsNode()
        assertEquals(LiveRegionMode.Polite, note.liveRegionMode())
    }

    @Test
    fun testStory2_notCheckedNoteShowsTheTimeAndATryAgainButton() {
        show(monstera, CardFreshness.NOT_CHECKED)

        composeTestRule.onNode(hasText("We couldn't check for changes. Last checked: 12:00")).assertExists()
        composeTestRule.onAllNodes(hasText("Try again") and hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun testStory2_notCheckedNoteShowsDateAndTimeOfAnotherDay() {
        show(monstera, CardFreshness.NOT_CHECKED, STORY2_NEXT_DAY_MILLIS)

        composeTestRule.onNode(hasText("We couldn't check for changes. Last checked: Dec 19, 12:00")).assertExists()
    }

    @Test
    fun testStory2_notCheckedNoteSitsBelowTheSafetyTileAndAboveTheFirstTile() {
        show(monstera, CardFreshness.NOT_CHECKED)

        composeTestRule.assertTopsInOrder(
            "Pets and children" to composeTestRule.tile("Pets and children").fetchSemanticsNode(),
            "note" to
                composeTestRule
                    .onNode(hasText("We couldn't check for changes. Last checked: 12:00"))
                    .fetchSemanticsNode(),
            "What it is" to composeTestRule.tile("What it is").fetchSemanticsNode(),
        )
    }

    @Test
    fun testStory2_oneTapOnTryAgainCallsOnRetryOnce() {
        var retries = 0
        show(monstera, CardFreshness.NOT_CHECKED, onRetry = { retries++ })

        composeTestRule.onNode(hasText("Try again") and hasClickAction()).performClick()

        assertEquals(1, retries)
    }

    @Test
    fun testStory2_notCheckedNoteIsAPoliteLiveRegion() {
        show(monstera, CardFreshness.NOT_CHECKED)

        val note =
            composeTestRule
                .onNode(hasText("We couldn't check for changes. Last checked: 12:00"))
                .fetchSemanticsNode()
        assertEquals(LiveRegionMode.Polite, note.liveRegionMode())
    }

    @Test
    fun testStory2_checkingShowsNoFreshnessNote() {
        show(monstera, CardFreshness.CHECKING)

        composeTestRule.assertAbsentContaining("Last checked")
        composeTestRule.assertAllAbsent("Try again")
        composeTestRule.onAllNodes(noteOrControl).assertCountEquals(0)
    }

    @Test
    fun testStory2_currentShowsNoFreshnessNote() {
        show(monstera, CardFreshness.CURRENT)

        composeTestRule.assertAbsentContaining("Last checked")
        composeTestRule.assertAllAbsent("Try again")
        composeTestRule.onAllNodes(noteOrControl).assertCountEquals(0)
    }

    @Test
    fun testStory2_offlineHydrangeaOrdersNoteChipNoticeAndFirstTile() {
        val body =
            "We don't have sourced advice for this plant yet. " +
                "These tips are for houseplants in general, so check your plant more often at first."
        show(Story1CareCardFixtures.hydrangea, CardFreshness.OFFLINE)

        composeTestRule.assertTopsInOrder(
            "Pets and children" to composeTestRule.tile("Pets and children").fetchSemanticsNode(),
            "freshness note" to
                composeTestRule
                    .onNode(hasText("You're offline. Last checked: 12:00"))
                    .fetchSemanticsNode(),
            "Basic care only" to composeTestRule.onNode(hasText("Basic care only")).fetchSemanticsNode(),
            "General guidance notice" to composeTestRule.onNode(hasText(body)).fetchSemanticsNode(),
            "What it is" to composeTestRule.tile("What it is").fetchSemanticsNode(),
        )
    }
}
