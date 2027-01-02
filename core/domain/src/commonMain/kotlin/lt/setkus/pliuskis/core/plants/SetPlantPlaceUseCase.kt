package lt.setkus.pliuskis.core.plants

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.withLock
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.auth.accountId
import lt.setkus.pliuskis.core.scan.ScanClock

data class PlantPlaceChange(
    val plantId: String,
    val place: PlantPlace,
)

class SetPlantPlaceUseCase(
    private val repository: PlantRepository,
    private val tokenStore: TokenStore,
    private val clock: ScanClock,
) : BaseUseCase<PlantPlaceChange, Plant> {
    override fun invoke(param: PlantPlaceChange): Flow<Either<Throwable, Plant>> =
        flow {
            emit(Either.catch { store(param) })
        }

    private suspend fun store(change: PlantPlaceChange): Plant =
        plantWrites.withLock {
            val accountId =
                checkNotNull(tokenStore.observe().first()?.accountId()) { "No account to store the answers for" }
            repository.setPlace(accountId, change.plantId, change.place, clock.nowMillis())
        }
}
