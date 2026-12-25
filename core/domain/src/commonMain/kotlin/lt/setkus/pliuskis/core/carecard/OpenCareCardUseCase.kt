package lt.setkus.pliuskis.core.carecard

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.scan.ScanConnectivity

data class CareCardUpdate(
    val card: CareCard,
    val checkedAtMillis: Long,
    val current: Boolean,
)

class OpenCareCardUseCase(
    private val repository: CareCardRepository,
    private val connectivity: ScanConnectivity,
) : BaseUseCase<String, CareCardUpdate> {
    override fun invoke(param: String): Flow<Either<Throwable, CareCardUpdate>> =
        flow {
            repository.kept(param)?.let { emit(Either.Right(it.toUpdate(current = false))) }
            emit(Either.catch { check(param) })
        }

    private suspend fun check(speciesId: String): CareCardUpdate {
        if (!connectivity.isOnline.first()) throw CareCardNetworkException()
        return repository.check(speciesId).toUpdate(current = true)
    }

    private fun CheckedCareCard.toUpdate(current: Boolean) = CareCardUpdate(card, checkedAtMillis, current)
}
