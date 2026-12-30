package lt.setkus.pliuskis.core.presentation.carecard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardUpdate
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

class CareCardViewModel internal constructor(
    val target: CareCardTarget,
    private val openCareCard: BaseUseCase<String, CareCardUpdate>,
    private val connectivity: ScanConnectivity,
    private val answers: CareCardAnswerStore,
    private val sender: CareCardAnswerSender,
) : ViewModel() {
    private val _state = MutableStateFlow<CareCardState>(CareCardState.Loading)

    val state: StateFlow<CareCardState> = _state.asStateFlow()

    private val _feedback = MutableStateFlow<Map<CareSection, CareFeedbackStep>>(emptyMap())

    val feedback: StateFlow<Map<CareSection, CareFeedbackStep>> = _feedback.asStateFlow()

    private val recordings = Channel<Recording>(Channel.UNLIMITED)

    private var feedbackKey: Pair<String, String>? = null

    private var checkJob: Job? = null

    private var backOnlineDuringCheck = false

    init {
        check()
        viewModelScope.launch { state.collect { followFeedback(it) } }
        viewModelScope.launch {
            for (recording in recordings) {
                sender.record(
                    recording.speciesId,
                    recording.cardVersion,
                    recording.section,
                    recording.answer.helped,
                    recording.answer.reasonCode,
                    recording.answer.reason,
                )
            }
        }
        viewModelScope.launch {
            connectivity.isOnline
                .distinctUntilChanged()
                .drop(1)
                .filter { it }
                .collect { onBackOnline() }
        }
    }

    fun retry() {
        if (!isChecking() && _state.value.canCheckAgain()) check()
    }

    fun answerYes(section: CareSection) {
        answer(section, CareFeedbackStep.ASKING, CareFeedbackStep.THANKED, Answer(helped = true))
    }

    fun answerNo(section: CareSection) {
        answer(section, CareFeedbackStep.ASKING, CareFeedbackStep.REASON, null, exclusive = true)
    }

    fun sendReason(
        section: CareSection,
        reasonCode: CareReasonCode?,
        text: String,
    ) {
        answer(section, CareFeedbackStep.REASON, CareFeedbackStep.THANKED, Answer(false, reasonCode, text))
    }

    fun skipReason(section: CareSection) {
        answer(section, CareFeedbackStep.REASON, CareFeedbackStep.THANKED, Answer(helped = false))
    }

    private suspend fun followFeedback(current: CareCardState) {
        val card = (current as? CareCardState.Content)?.card
        val key = card?.let { it.speciesId to it.version }
        if (key != feedbackKey) {
            feedbackKey = key
            _feedback.value =
                if (key == null) {
                    emptyMap()
                } else {
                    val marked = answers.answeredSections(key.first, key.second)
                    CareSection.entries.associateWith {
                        if (it in marked) CareFeedbackStep.THANKED else CareFeedbackStep.ASKING
                    }
                }
        }
    }

    private fun answer(
        section: CareSection,
        from: CareFeedbackStep,
        to: CareFeedbackStep,
        answer: Answer?,
        exclusive: Boolean = false,
    ) {
        var moved = false
        _feedback.update {
            val blocked = exclusive && it.containsValue(CareFeedbackStep.REASON)
            moved = it[section] == from && !blocked
            if (moved) it + (section to to) else it
        }
        val card: CareCard? = (_state.value as? CareCardState.Content)?.card
        if (moved && answer != null && card != null) {
            recordings.trySend(Recording(card.speciesId, card.version, section, answer))
        }
    }

    private class Answer(
        val helped: Boolean,
        val reasonCode: CareReasonCode? = null,
        val reason: String? = null,
    )

    private class Recording(
        val speciesId: String,
        val cardVersion: String,
        val section: CareSection,
        val answer: Answer,
    )

    private fun onBackOnline() {
        if (isChecking()) backOnlineDuringCheck = true else retry()
    }

    private fun isChecking(): Boolean = checkJob?.isActive == true

    private fun check() {
        checkJob =
            viewModelScope.launch {
                do {
                    backOnlineDuringCheck = false
                    _state.update { it.whileChecking() }
                    openCareCard(target.speciesId).collect { result -> _state.update { it.after(result) } }
                } while (backOnlineDuringCheck && _state.value.canCheckAgain())
            }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newCareCardViewModel(
    target: CareCardTarget,
    openCareCard: BaseUseCase<String, CareCardUpdate>,
    connectivity: ScanConnectivity,
    answers: CareCardAnswerStore,
    sender: CareCardAnswerSender,
): CareCardViewModel = CareCardViewModel(target, openCareCard, connectivity, answers, sender)

private fun CareCardState.canCheckAgain(): Boolean =
    when (this) {
        CareCardState.Loading -> false
        is CareCardState.Content -> freshness == CardFreshness.OFFLINE || freshness == CardFreshness.NOT_CHECKED
        is CareCardState.Error -> true
    }

private fun CareCardState.whileChecking(): CareCardState =
    when (this) {
        is CareCardState.Content -> copy(freshness = CardFreshness.CHECKING)
        else -> CareCardState.Loading
    }

private fun CareCardState.after(result: Either<Throwable, CareCardUpdate>): CareCardState =
    result.fold(
        ifLeft = { failure -> afterFailure(offline = failure is CareCardNetworkException) },
        ifRight = { update ->
            CareCardState.Content(
                card = update.card,
                freshness = if (update.current) CardFreshness.CURRENT else CardFreshness.CHECKING,
                checkedAtMillis = update.checkedAtMillis,
            )
        },
    )

private fun CareCardState.afterFailure(offline: Boolean): CareCardState =
    when (this) {
        is CareCardState.Content -> copy(freshness = if (offline) CardFreshness.OFFLINE else CardFreshness.NOT_CHECKED)
        else -> CareCardState.Error(if (offline) CareCardError.OFFLINE else CareCardError.FAILED)
    }
