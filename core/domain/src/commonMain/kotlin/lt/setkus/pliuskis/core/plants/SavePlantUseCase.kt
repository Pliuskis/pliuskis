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

class SavePlantUseCase(
    private val repository: PlantRepository,
    private val tokenStore: TokenStore,
    private val clock: ScanClock,
) : BaseUseCase<NewPlant, Plant> {
    override fun invoke(param: NewPlant): Flow<Either<Throwable, Plant>> =
        flow {
            emit(Either.catch { save(param) })
        }

    private suspend fun save(plant: NewPlant): Plant {
        val accountId = checkNotNull(signedInAccount()) { "No account to save the plant for" }
        val trimmed = plant.copy(nickname = plant.nickname.trimmedOrNull(), room = plant.room.trimmedOrNull())
        return plantWrites.withLock {
            check(signedInAccount() == accountId) { "The account was signed out before the plant was saved" }
            repository.add(accountId, trimmed, clock.nowMillis())
        }
    }

    private suspend fun signedInAccount(): String? = tokenStore.observe().first()?.accountId()

    private fun String?.trimmedOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
