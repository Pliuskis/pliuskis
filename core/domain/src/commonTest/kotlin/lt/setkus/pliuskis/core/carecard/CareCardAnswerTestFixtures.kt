package lt.setkus.pliuskis.core.carecard

import kotlinx.coroutines.CompletableDeferred
import lt.setkus.pliuskis.core.scan.ScanClock

internal class FakeCareCardAnswerStore : CareCardAnswerStore {
    private val kept = mutableListOf<CareCardAnswer>()
    private val answered = mutableSetOf<Triple<String, String, CareSection>>()

    override suspend fun add(answer: CareCardAnswer): Boolean {
        val added = answered.add(Triple(answer.speciesId, answer.cardVersion, answer.section))
        if (added) kept += answer
        return added
    }

    override suspend fun answeredSections(
        speciesId: String,
        cardVersion: String,
    ): Set<CareSection> =
        answered
            .filter { it.first == speciesId && it.second == cardVersion }
            .map { it.third }
            .toSet()

    override suspend fun pending(): List<CareCardAnswer> = kept.sortedBy { it.recordedAtMillis }

    override suspend fun remove(id: String) {
        kept.removeAll { it.id == id }
    }

    override suspend fun clear() {
        kept.clear()
        answered.clear()
    }
}

internal class ScriptedAnswerCall(
    val answer: CareCardAnswer,
) {
    private val delivery = CompletableDeferred<CareCardAnswerDelivery>()

    fun settle() {
        delivery.complete(CareCardAnswerDelivery.SETTLED)
    }

    fun retryLater() {
        delivery.complete(CareCardAnswerDelivery.RETRY_LATER)
    }

    suspend fun await(): CareCardAnswerDelivery = delivery.await()
}

internal class ScriptedCareCardAnswerApi : CareCardAnswerApi {
    val calls = mutableListOf<ScriptedAnswerCall>()

    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery {
        val call = ScriptedAnswerCall(answer)
        calls += call
        return call.await()
    }
}

internal class SettableClock(
    var now: Long,
) : ScanClock {
    override fun nowMillis(): Long = now
}
