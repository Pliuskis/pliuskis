package lt.setkus.pliuskis.core.plants

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.auth.accountId

class ReadPlantPhotoUseCase(
    private val repository: PlantRepository,
    private val tokenStore: TokenStore,
) : BaseUseCase<String, ByteArray?> {
    override fun invoke(param: String): Flow<Either<Throwable, ByteArray?>> =
        flow {
            emit(Either.catch { read(param) })
        }

    private suspend fun read(plantId: String): ByteArray? =
        tokenStore
            .observe()
            .first()
            ?.accountId()
            ?.let { repository.photo(it, plantId) }
}
