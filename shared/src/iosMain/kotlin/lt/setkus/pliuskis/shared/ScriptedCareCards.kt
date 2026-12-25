package lt.setkus.pliuskis.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.carecard.newCareCardViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.scan.ScanConnectivity

private const val SCRIPTED_CHECKED_AT_MILLIS = 1_797_681_600_000L
private const val HTTP_UNAVAILABLE = 503
private const val HTTP_NOT_FOUND = 404

class ScriptedCareCards(
    online: Boolean,
    private val onRequest: (String) -> Unit,
) {
    private val connectivity = SwitchedConnectivity(online)
    private val kept = mutableMapOf<String, CareCard>()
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
        newCareCardViewModel(target, OpenCareCardUseCase(repository, connectivity), connectivity)

    fun keep(card: CareCard) {
        kept[card.speciesId] = card
    }

    fun answer(cards: List<CareCard>) {
        answer.value = CareCardAnswer.Cards(cards.associateBy { it.speciesId })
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

private fun CareCard.checked() = CheckedCareCard(this, SCRIPTED_CHECKED_AT_MILLIS)

private fun cardFrom(
    answer: CareCardAnswer,
    speciesId: String,
): CareCard =
    when (answer) {
        is CareCardAnswer.Cards -> answer.bySpeciesId[speciesId] ?: throw CareCardUnavailableException(HTTP_NOT_FOUND)
        else -> throw CareCardUnavailableException(HTTP_UNAVAILABLE)
    }
