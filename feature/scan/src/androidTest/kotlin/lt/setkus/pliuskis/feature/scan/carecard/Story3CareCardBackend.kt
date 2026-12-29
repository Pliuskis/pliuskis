package lt.setkus.pliuskis.feature.scan.carecard

import kotlinx.coroutines.CompletableDeferred
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

internal const val STORY3_MONSTERA_ID = "monstera-deliciosa"
internal const val STORY3_MINI_ID = "rhaphidophora-tetrasperma"
internal const val STORY3_POTHOS_ID = "epipremnum-aureum"
internal const val STORY3_HYDRANGEA_ID = "hydrangea-macrophylla"

internal const val STORY3_TOXIC_HEADLINE = "Toxic to cats and dogs"
internal const val STORY3_UNKNOWN_HEADLINE = "Unknown, treat as toxic"
internal const val STORY3_GENERAL_GUIDANCE = "General guidance"
internal const val STORY3_BASIC_CARE_ONLY = "Basic care only"
internal const val STORY3_ERROR_TITLE = "We couldn't open this care card"
internal const val STORY3_TRY_AGAIN = "Try again"
internal const val STORY3_CHANGED_DESCRIPTION = "A changed description from the check."
internal const val STORY3_KEPT_DESCRIPTION = "A climbing plant with split leaves."

internal object Story3Cards {
    private val distinctSources =
        listOf(
            CareSource("Own care page", "Example Garden", "https://example.invalid/own-care-page"),
        )

    private fun checked(card: CareCard) = CheckedCareCard(card, STORY2_CHECKED_AT_MILLIS)

    val monstera: CheckedCareCard = checked(Story1CareCardFixtures.monstera.card)

    val monsteraChanged: CheckedCareCard =
        checked(
            Story1CareCardFixtures.monstera.card.let { card ->
                card.copy(version = "2", glance = card.glance.copy(whatItIs = STORY3_CHANGED_DESCRIPTION))
            },
        )

    val mini: CheckedCareCard = checked(Story1CareCardFixtures.mini.card.copy(sources = distinctSources))

    val hydrangea: CheckedCareCard = checked(Story1CareCardFixtures.hydrangea.card)

    fun answerFor(speciesId: String): CheckedCareCard =
        when (speciesId) {
            STORY3_MONSTERA_ID -> monstera
            STORY3_MINI_ID -> mini
            STORY3_HYDRANGEA_ID -> hydrangea
            else ->
                checked(
                    Story1CareCardFixtures.monstera.card.copy(speciesId = speciesId, sources = distinctSources),
                )
        }
}

class Story3Gate {
    private val result = CompletableDeferred<CheckedCareCard>()

    suspend fun await(): CheckedCareCard = result.await()

    fun answer(card: CheckedCareCard) {
        result.complete(card)
    }
}

class Story3CareCardRepository : CareCardRepository {
    private val keptCopies = ConcurrentHashMap<String, CheckedCareCard>()

    private val recordedChecks = CopyOnWriteArrayList<String>()

    @Volatile
    var answer: suspend (requestNumber: Int, speciesId: String) -> CheckedCareCard =
        { _, speciesId -> Story3Cards.answerFor(speciesId) }

    val checks: List<String>
        get() = recordedChecks.toList()

    fun keep(
        speciesId: String,
        copy: CheckedCareCard,
    ) {
        keptCopies[speciesId] = copy
    }

    fun holdEveryCheck(): Story3Gate {
        val gate = Story3Gate()
        answer = { _, _ -> gate.await() }
        return gate
    }

    fun failFirstChecks(count: Int) {
        answer = { requestNumber, speciesId ->
            check(requestNumber > count) { "care card check $requestNumber failed" }
            Story3Cards.answerFor(speciesId)
        }
    }

    override suspend fun kept(speciesId: String): CheckedCareCard? = keptCopies[speciesId]

    override suspend fun check(speciesId: String): CheckedCareCard {
        recordedChecks += speciesId
        return answer(recordedChecks.size, speciesId)
    }
}
