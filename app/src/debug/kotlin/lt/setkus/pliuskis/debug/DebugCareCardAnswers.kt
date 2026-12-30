package lt.setkus.pliuskis.debug

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.scan.ScanConnectivity

internal class DebugCareCardAnswerStore : CareCardAnswerStore {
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

private object SettledCareCardAnswerApi : CareCardAnswerApi {
    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery = CareCardAnswerDelivery.SETTLED
}

internal fun debugCareCardAnswerSender(
    store: CareCardAnswerStore,
    connectivity: ScanConnectivity,
): CareCardAnswerSender =
    CareCardAnswerSender(
        store = store,
        api = SettledCareCardAnswerApi,
        connectivity = connectivity,
        clock = { System.currentTimeMillis() },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
