package lt.setkus.pliuskis.core.wrongplant

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.BaseUseCase

class SendWrongPlantReportUseCase(
    private val sender: WrongPlantReportSender,
) : BaseUseCase<WrongPlantReport, Unit> {
    override fun invoke(param: WrongPlantReport): Flow<Either<Throwable, Unit>> =
        flow {
            val consented =
                if (param.keepPhotos) {
                    param
                } else {
                    WrongPlantReport(
                        scanId = param.scanId,
                        provider = param.provider,
                        suggestions = param.suggestions,
                        correction = param.correction,
                        keepPhotos = false,
                        photos = emptyList(),
                    )
                }
            emit(Either.catch { sender.send(consented) })
        }
}
