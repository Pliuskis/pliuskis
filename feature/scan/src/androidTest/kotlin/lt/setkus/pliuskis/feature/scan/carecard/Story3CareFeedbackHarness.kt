package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep

internal const val FEEDBACK_QUESTION = "Did this help?"

internal const val FEEDBACK_THANKS = "Thanks for telling us."

internal const val SHEET_TITLE = "What didn't help?"

internal const val SHEET_TEXT_LABEL = "Anything else? (optional)"

internal const val SHEET_PLACEHOLDER = "For example: my flat is cold in winter"

internal const val CHIP_CHECK_TAG = "care_feedback_chip_check"

internal const val MAX_REASON_CHARACTERS = 200

internal val FEEDBACK_SECTIONS: List<CareSection> =
    listOf(CareSection.WHAT_IT_IS, CareSection.WATER, CareSection.PLACEMENT, CareSection.EASE)

internal val REASON_CHIPS: List<Pair<CareReasonCode, String>> =
    listOf(
        CareReasonCode.HARD_TO_UNDERSTAND to "Hard to understand",
        CareReasonCode.DOESNT_FIT_MY_HOME to "Doesn't fit my home",
        CareReasonCode.SEEMS_WRONG to "Seems wrong",
        CareReasonCode.TOO_LONG to "Too long",
        CareReasonCode.SOMETHING_MISSING to "Something's missing",
    )

internal val SECTION_NAMES: Map<CareSection, String> =
    mapOf(
        CareSection.WHAT_IT_IS to "What it is",
        CareSection.WATER to "Water",
        CareSection.PLACEMENT to "Where to put it",
        CareSection.EASE to "How easy it is",
    )

internal fun sheetSubtitle(section: CareSection): String =
    "Optional. It helps us improve the ${SECTION_NAMES.getValue(section)} section."

internal fun feedbackOf(
    what: CareFeedbackStep = CareFeedbackStep.ASKING,
    water: CareFeedbackStep = CareFeedbackStep.ASKING,
    placement: CareFeedbackStep = CareFeedbackStep.ASKING,
    ease: CareFeedbackStep = CareFeedbackStep.ASKING,
): Map<CareSection, CareFeedbackStep> =
    mapOf(
        CareSection.WHAT_IT_IS to what,
        CareSection.WATER to water,
        CareSection.PLACEMENT to placement,
        CareSection.EASE to ease,
    )

internal data class SentReason(
    val section: CareSection,
    val code: CareReasonCode?,
    val text: String,
)

internal class FeedbackProbe {
    val yes = mutableListOf<CareSection>()
    val no = mutableListOf<CareSection>()
    val sent = mutableListOf<SentReason>()
    val skipped = mutableListOf<CareSection>()
}

@Composable
@Suppress("LongParameterList")
internal fun Story3FeedbackContent(
    card: Story1TestCard,
    state: CareCardState,
    initial: Map<CareSection, CareFeedbackStep>,
    probe: FeedbackProbe,
    followLikeViewModel: Boolean,
    widthDp: Int = SMALL_WIDTH_DP,
    heightDp: Int = SMALL_HEIGHT_DP,
    darkTheme: Boolean = false,
    fontScale: Float = 1f,
) {
    var feedback by remember { mutableStateOf(initial) }

    fun move(
        section: CareSection,
        to: CareFeedbackStep,
    ) {
        if (followLikeViewModel) feedback = feedback + (section to to)
    }
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        PliuskisTheme(darkTheme = darkTheme) {
            PliuskisBackground {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.size(widthDp.dp, heightDp.dp)) {
                        CareCardScreen(
                            target = card.target,
                            state = state,
                            onBack = {},
                            onRetry = {},
                            modifier = Modifier.fillMaxSize(),
                            feedback = feedback,
                            onYes = {
                                probe.yes += it
                                move(it, CareFeedbackStep.THANKED)
                            },
                            onNo = {
                                probe.no += it
                                move(it, CareFeedbackStep.REASON)
                            },
                            onSendReason = { section, code, text ->
                                probe.sent += SentReason(section, code, text)
                                move(section, CareFeedbackStep.THANKED)
                            },
                            onSkipReason = {
                                probe.skipped += it
                                move(it, CareFeedbackStep.THANKED)
                            },
                        )
                    }
                }
            }
        }
    }
}

internal const val SMALL_WIDTH_DP = 320

internal const val SMALL_HEIGHT_DP = 640

@Suppress("LongParameterList")
internal fun ComposeContentTestRule.showFeedbackCard(
    card: Story1TestCard,
    probe: FeedbackProbe = FeedbackProbe(),
    state: CareCardState = card.state,
    initial: Map<CareSection, CareFeedbackStep> = feedbackOf(),
    followLikeViewModel: Boolean = false,
    heightDp: Int = SMALL_HEIGHT_DP,
    fontScale: Float = 1f,
) {
    setContent {
        Story3FeedbackContent(
            card = card,
            state = state,
            initial = initial,
            probe = probe,
            followLikeViewModel = followLikeViewModel,
            heightDp = heightDp,
            fontScale = fontScale,
        )
    }
}

internal fun ComposeContentTestRule.buttons(label: String): List<SemanticsNodeInteraction> {
    val all = onAllNodes(hasText(label) and hasClickAction())
    return (0 until all.fetchSemanticsNodes().size).map { all[it] }
}

internal fun ComposeContentTestRule.buttonOfSection(
    label: String,
    section: CareSection,
): SemanticsNodeInteraction = buttons(label)[FEEDBACK_SECTIONS.indexOf(section)].also { it.performScrollTo() }

internal fun ComposeContentTestRule.sheetButton(label: String): SemanticsNodeInteraction =
    onNode(hasText(label) and hasClickAction()).also { it.performScrollTo() }

internal fun ComposeContentTestRule.chip(label: String): SemanticsNodeInteraction =
    onNode(hasText(label) and hasClickAction()).also { it.performScrollTo() }

internal fun ComposeContentTestRule.sheetField(): SemanticsNodeInteraction =
    onNode(hasSetTextAction()).also { it.performScrollTo() }

internal fun ComposeContentTestRule.sheetIsShown(): Boolean =
    onAllNodes(hasText(SHEET_TITLE))
        .fetchSemanticsNodes()
        .isNotEmpty()

internal fun SemanticsNodeInteraction.editableText(): String =
    fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()
