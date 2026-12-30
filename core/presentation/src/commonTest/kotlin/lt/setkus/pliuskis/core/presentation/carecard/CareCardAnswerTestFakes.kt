package lt.setkus.pliuskis.core.presentation.carecard

import kotlinx.coroutines.CompletableDeferred
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.scan.ScanClock

internal class InMemoryCareCardAnswerStore : CareCardAnswerStore {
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

internal class HeldCareCardAnswerApi : CareCardAnswerApi {
    private val never = CompletableDeferred<CareCardAnswerDelivery>()

    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery = never.await()
}

internal class TickingClock : ScanClock {
    private var now = 10_000L

    override fun nowMillis(): Long = now++
}
