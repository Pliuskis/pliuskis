package lt.setkus.pliuskis.core.carecard

data class CheckedCareCard(
    val card: CareCard,
    val checkedAtMillis: Long,
)

interface CareCardRepository {
    suspend fun kept(speciesId: String): CheckedCareCard?

    suspend fun check(speciesId: String): CheckedCareCard
}
