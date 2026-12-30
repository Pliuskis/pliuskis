package lt.setkus.pliuskis.shared

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.carecard.newCareCardViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.carecard.CareCardAnswer as KeptAnswer

private const val SCRIPTED_CHECKED_AT_MILLIS = 1_797_681_600_000L
private const val HTTP_UNAVAILABLE = 503
private const val HTTP_NOT_FOUND = 404

class ScriptedCareCards(
    online: Boolean,
    private val onRequest: (String) -> Unit,
) {
    private val connectivity = SwitchedConnectivity(online)
    private val kept = mutableMapOf<String, CareCard>()
    private val answers = ScriptedAnswerStore()

    val lastFeedback: StateFlow<String> = answers.lastFeedback

    val feedbackCount: StateFlow<Int> = answers.feedbackCount
    private val answer = MutableStateFlow<CareCardAnswer>(CareCardAnswer.Waiting)

    private val repository =
        object : CareCardRepository {
            override suspend fun kept(speciesId: String): CheckedCareCard? = kept[speciesId]?.checked()

            override suspend fun check(speciesId: String): CheckedCareCard {
                onRequest(speciesId)
                return cardFrom(answer.first { it != CareCardAnswer.Waiting }, speciesId).checked()
            }
        }

    fun createViewModel(target: CareCardTarget): CareCardViewModel =
        newCareCardViewModel(
            target,
            OpenCareCardUseCase(repository, connectivity),
            connectivity,
            answers,
            CareCardAnswerSender(
                store = answers,
                api = SettledAnswerApi,
                connectivity = connectivity,
                clock = { SCRIPTED_CHECKED_AT_MILLIS },
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ),
        )

    fun keep(card: CareCard) {
        kept[card.speciesId] = card
    }

    fun answer(cards: List<CareCard>) {
        answer.value = CareCardAnswer.Cards(cards.associateBy { it.speciesId })
    }

    fun markAnswered(
        card: CareCard,
        section: CareSection,
    ) {
        answers.markAnswered(card.speciesId, card.version, section)
    }

    fun fail() {
        answer.value = CareCardAnswer.Failing
    }

    fun goOnline() {
        connectivity.isOnline.value = true
    }
}

private sealed interface CareCardAnswer {
    data object Waiting : CareCardAnswer

    data object Failing : CareCardAnswer

    data class Cards(
        val bySpeciesId: Map<String, CareCard>,
    ) : CareCardAnswer
}

private class SwitchedConnectivity(
    online: Boolean,
) : ScanConnectivity {
    override val isOnline = MutableStateFlow(online)
}

private object SettledAnswerApi : CareCardAnswerApi {
    override suspend fun deliver(answer: KeptAnswer): CareCardAnswerDelivery = CareCardAnswerDelivery.SETTLED
}

private fun CareCard.checked() = CheckedCareCard(this, SCRIPTED_CHECKED_AT_MILLIS)

private fun cardFrom(
    answer: CareCardAnswer,
    speciesId: String,
): CareCard =
    when (answer) {
        is CareCardAnswer.Cards -> answer.bySpeciesId[speciesId] ?: throw CareCardUnavailableException(HTTP_NOT_FOUND)
        else -> throw CareCardUnavailableException(HTTP_UNAVAILABLE)
    }

private class ScriptedAnswerStore : CareCardAnswerStore {
    private val lock = Mutex()
    private val kept = mutableListOf<KeptAnswer>()
    private val answered = mutableSetOf<Triple<String, String, CareSection>>()
    private val _lastFeedback = MutableStateFlow("")
    private val _feedbackCount = MutableStateFlow(0)

    val lastFeedback: StateFlow<String> = _lastFeedback.asStateFlow()

    val feedbackCount: StateFlow<Int> = _feedbackCount.asStateFlow()

    fun markAnswered(
        speciesId: String,
        cardVersion: String,
        section: CareSection,
    ) {
        runBlocking { lock.withLock { answered.add(Triple(speciesId, cardVersion, section)) } }
    }

    override suspend fun add(answer: KeptAnswer): Boolean =
        lock.withLock {
            val added = answered.add(Triple(answer.speciesId, answer.cardVersion, answer.section))
            if (added) {
                kept += answer
                val code = answer.reasonCode?.id().orEmpty()
                _lastFeedback.value = "${answer.section.id()},${answer.helped},$code,${answer.reason.orEmpty()}"
                _feedbackCount.update { it + 1 }
            }
            added
        }

    override suspend fun answeredSections(
        speciesId: String,
        cardVersion: String,
    ): Set<CareSection> =
        lock.withLock {
            answered
                .filter { it.first == speciesId && it.second == cardVersion }
                .map { it.third }
                .toSet()
        }

    override suspend fun pending(): List<KeptAnswer> = lock.withLock { kept.sortedBy { it.recordedAtMillis } }

    override suspend fun remove(id: String) {
        lock.withLock { kept.removeAll { it.id == id } }
    }

    override suspend fun clear() {
        lock.withLock {
            kept.clear()
            answered.clear()
        }
    }
}

private fun CareSection.id(): String =
    when (this) {
        CareSection.WHAT_IT_IS -> "whatItIs"
        CareSection.WATER -> "water"
        CareSection.PLACEMENT -> "placement"
        CareSection.EASE -> "ease"
    }

private fun CareReasonCode.id(): String =
    when (this) {
        CareReasonCode.HARD_TO_UNDERSTAND -> "hard_to_understand"
        CareReasonCode.DOESNT_FIT_MY_HOME -> "doesnt_fit_my_home"
        CareReasonCode.SEEMS_WRONG -> "seems_wrong"
        CareReasonCode.TOO_LONG -> "too_long"
        CareReasonCode.SOMETHING_MISSING -> "something_missing"
    }
