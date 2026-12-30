package lt.setkus.pliuskis.core.carecard

enum class CareSection {
    WHAT_IT_IS,
    WATER,
    PLACEMENT,
    EASE,
}

enum class CareReasonCode {
    HARD_TO_UNDERSTAND,
    DOESNT_FIT_MY_HOME,
    SEEMS_WRONG,
    TOO_LONG,
    SOMETHING_MISSING,
}

data class CareCardAnswer(
    val id: String,
    val speciesId: String,
    val cardVersion: String,
    val section: CareSection,
    val helped: Boolean,
    val reason: String?,
    val recordedAtMillis: Long,
    val reasonCode: CareReasonCode? = null,
)

enum class CareCardAnswerDelivery {
    SETTLED,
    RETRY_LATER,
}

interface CareCardAnswerApi {
    suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery
}

interface CareCardAnswerStore {
    suspend fun add(answer: CareCardAnswer): Boolean

    suspend fun answeredSections(
        speciesId: String,
        cardVersion: String,
    ): Set<CareSection>

    suspend fun pending(): List<CareCardAnswer>

    suspend fun remove(id: String)

    suspend fun clear()
}
