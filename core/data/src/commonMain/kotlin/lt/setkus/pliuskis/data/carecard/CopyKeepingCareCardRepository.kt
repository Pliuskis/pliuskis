package lt.setkus.pliuskis.data.carecard

import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.scan.ScanClock

internal class CopyKeepingCareCardRepository(
    private val api: CareCardApi,
    private val copies: CareCardCopies,
    private val clock: ScanClock,
) : CareCardRepository {
    override suspend fun kept(speciesId: String): CheckedCareCard? =
        copies.read(speciesId)?.let { CheckedCareCard(it.card, it.checkedAtMillis) }

    override suspend fun check(speciesId: String): CheckedCareCard {
        val clearings = copies.clearings()
        val copy = copies.read(speciesId)
        val answer = api.ask(speciesId, copy?.card?.version)
        val (card, body) =
            when (answer) {
                is CareCardAnswer.Changed -> answer.card to answer.body
                CareCardAnswer.Unchanged ->
                    checkNotNull(copy) { "An unchanged care card needs a copy" }
                        .let { it.card to it.body }
            }
        val checkedAtMillis = clock.nowMillis()
        copies.keep(speciesId, body, checkedAtMillis, clearings)
        return CheckedCareCard(card, checkedAtMillis)
    }
}
