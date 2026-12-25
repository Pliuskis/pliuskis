package lt.setkus.pliuskis.core.scan

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.BaseUseCase

class ScanRequest(
    val photos: List<ByteArray>,
    val onPhotosSent: () -> Unit = {},
)

class IdentifyPlantUseCase(
    private val repository: ScanRepository,
) : BaseUseCase<ScanRequest, ScanResult> {
    override fun invoke(param: ScanRequest): Flow<Either<Throwable, ScanResult>> =
        flow {
            emit(Either.catch { repository.identify(param.photos, param.onPhotosSent) })
        }
}
