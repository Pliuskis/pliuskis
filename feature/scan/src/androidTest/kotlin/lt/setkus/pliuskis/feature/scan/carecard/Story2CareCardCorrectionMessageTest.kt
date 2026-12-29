package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareCardCorrectionMessageTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val monstera get() = Story1CareCardFixtures.monstera

    private val sent = "Thanks, report sent"

    private val failed = "Couldn't send the report."

    private val frameMillis = 100L

    @Before
    fun stopAutomaticClock() {
        composeTestRule.mainClock.autoAdvance = false
    }

    private fun isShown(message: String): Boolean =
        composeTestRule.onAllNodes(hasText(message)).fetchSemanticsNodes().isNotEmpty()

    private fun appearancesWithin(
        message: String,
        millis: Long,
        atElapsed: (Long) -> Unit = {},
    ): Int {
        var appearances = 0
        var wasShown = false
        var elapsed = 0L
        while (elapsed < millis) {
            atElapsed(elapsed)
            composeTestRule.mainClock.advanceTimeBy(frameMillis)
            elapsed += frameMillis
            val shown = isShown(message)
            if (shown && !wasShown) appearances++
            wasShown = shown
        }
        return appearances
    }

    private fun showWith(
        state: CareCardState,
        status: ReportStatus,
    ) {
        composeTestRule.showCareCardLive(monstera.target, state = { state }, correction = { status })
    }

    private val content get() = monstera.stateWith(CardFreshness.CURRENT)

    @Test
    fun testStory2_sentMessageAppearsInLoading() {
        showWith(CareCardState.Loading, ReportStatus.SENT)

        assertEquals(1, appearancesWithin(sent, SHORT_WINDOW))
    }

    @Test
    fun testStory2_sentMessageAppearsInContent() {
        showWith(content, ReportStatus.SENT)

        assertEquals(1, appearancesWithin(sent, SHORT_WINDOW))
    }

    @Test
    fun testStory2_sentMessageAppearsInTheOfflineError() {
        showWith(CareCardState.Error(CareCardError.OFFLINE), ReportStatus.SENT)

        assertEquals(1, appearancesWithin(sent, SHORT_WINDOW))
    }

    @Test
    fun testStory2_sentMessageAppearsInTheFailedError() {
        showWith(CareCardState.Error(CareCardError.FAILED), ReportStatus.SENT)

        assertEquals(1, appearancesWithin(sent, SHORT_WINDOW))
    }

    @Test
    fun testStory2_failedMessageAppearsInLoading() {
        showWith(CareCardState.Loading, ReportStatus.FAILED)

        assertEquals(1, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_failedMessageAppearsInContent() {
        showWith(content, ReportStatus.FAILED)

        assertEquals(1, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_failedMessageAppearsInTheOfflineError() {
        showWith(CareCardState.Error(CareCardError.OFFLINE), ReportStatus.FAILED)

        assertEquals(1, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_failedMessageAppearsInTheFailedError() {
        showWith(CareCardState.Error(CareCardError.FAILED), ReportStatus.FAILED)

        assertEquals(1, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_sentShowsOnlyTheSentMessage() {
        showWith(content, ReportStatus.SENT)

        assertEquals(0, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_failedShowsOnlyTheFailedMessage() {
        showWith(content, ReportStatus.FAILED)

        assertEquals(0, appearancesWithin(sent, SHORT_WINDOW))
    }

    @Test
    fun testStory2_idleShowsNoMessage() {
        showWith(content, ReportStatus.IDLE)

        assertEquals(0, appearancesWithin(sent, SHORT_WINDOW))
        assertEquals(0, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_sendingShowsNoMessage() {
        showWith(content, ReportStatus.SENDING)

        assertEquals(0, appearancesWithin(sent, SHORT_WINDOW))
        assertEquals(0, appearancesWithin(failed, SHORT_WINDOW))
    }

    @Test
    fun testStory2_changeFromLoadingToContentDoesNotShowTheSentMessageAgain() {
        val state = mutableStateOf<CareCardState>(CareCardState.Loading)
        composeTestRule.showCareCardLive(
            monstera.target,
            state = { state.value },
            correction = { ReportStatus.SENT },
        )

        val appearances =
            appearancesWithin(sent, LONG_WINDOW) { elapsed ->
                if (elapsed == SWAP_AT) state.value = content
            }

        assertEquals(1, appearances)
        assertFalse(isShown(sent))
    }

    @Test
    fun testStory2_changeFromLoadingToContentDoesNotShowTheFailedMessageAgain() {
        val state = mutableStateOf<CareCardState>(CareCardState.Loading)
        composeTestRule.showCareCardLive(
            monstera.target,
            state = { state.value },
            correction = { ReportStatus.FAILED },
        )

        val appearances =
            appearancesWithin(failed, LONG_WINDOW) { elapsed ->
                if (elapsed == SWAP_AT) state.value = content
            }

        assertEquals(1, appearances)
    }

    private companion object {
        const val SHORT_WINDOW = 1_000L
        const val LONG_WINDOW = 10_000L
        const val SWAP_AT = 1_000L
    }
}
