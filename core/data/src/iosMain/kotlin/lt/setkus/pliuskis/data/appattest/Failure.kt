package lt.setkus.pliuskis.data.appattest

import arrow.core.Either
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

internal enum class Failure { INVALID_KEY, NO_PROOF }

internal suspend fun <T> guarded(
    serverUnavailableIsNetwork: Boolean,
    call: suspend () -> T,
): Either<Failure, T> =
    try {
        Either.Right(call())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: DeviceCheckException) {
        when {
            failure.isServerUnavailable && serverUnavailableIsNetwork ->
                throw IOException("Apple's App Attest server could not be reached", failure)

            failure.isInvalidKey -> Either.Left(Failure.INVALID_KEY)
            else -> Either.Left(Failure.NO_PROOF)
        }
    } catch (expectedFailure: Exception) {
        Either.Left(Failure.NO_PROOF)
    }
