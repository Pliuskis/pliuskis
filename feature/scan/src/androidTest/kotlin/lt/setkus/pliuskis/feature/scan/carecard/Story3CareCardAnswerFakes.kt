package lt.setkus.pliuskis.feature.scan.carecard

import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareSection
import java.util.concurrent.CopyOnWriteArrayList

internal class Story3MemoryAnswerStore : CareCardAnswerStore {
    private val kept = CopyOnWriteArrayList<CareCardAnswer>()
    private val answered = CopyOnWriteArrayList<Triple<String, String, CareSection>>()

    override suspend fun add(answer: CareCardAnswer): Boolean {
        val added = answered.addIfAbsent(Triple(answer.speciesId, answer.cardVersion, answer.section))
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

internal object Story3SettledAnswerApi : CareCardAnswerApi {
    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery = CareCardAnswerDelivery.SETTLED
}
