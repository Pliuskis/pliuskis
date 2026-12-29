package lt.setkus.pliuskis.data.integrity

import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import lt.setkus.pliuskis.core.scan.ScanNetworkException

class PlayIntegrityProof(
    private val manager: StandardIntegrityManager,
    private val cloudProjectNumber: Long,
    dispatcher: CoroutineDispatcher,
) : IntegrityProof {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val lock = Mutex()
    private var provider: StandardIntegrityTokenProvider? = null
    private var preparation: Deferred<Preparation>? = null

    suspend fun warmUp() {
        prepared()
    }

    override suspend fun tokenFor(requestHash: String): String? {
        val first = attempt(requestHash)
        val outcome =
            if (first is Attempt.ProviderInvalid) {
                invalidate(first.provider)
                attempt(requestHash)
            } else {
                first
            }
        return (outcome as? Attempt.Token)?.value
    }

    private suspend fun attempt(requestHash: String): Attempt {
        val result = prepared()
        return when (result) {
            is Preparation.Ready -> request(result.provider, requestHash)
            is Preparation.Failed -> noTokenOrNetworkFailure(result.cause)
        }
    }

    private suspend fun request(
        provider: StandardIntegrityTokenProvider,
        requestHash: String,
    ): Attempt {
        val outcome =
            try {
                val request = StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build()
                Attempt.Token(provider.request(request).await().token())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (expectedFailure: Exception) {
                if (expectedFailure.integrityCode() == StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID) {
                    Attempt.ProviderInvalid(provider)
                } else {
                    noTokenOrNetworkFailure(expectedFailure)
                }
            }
        return outcome
    }

    private fun noTokenOrNetworkFailure(cause: Throwable): Attempt {
        val network = cause.integrityCode() == StandardIntegrityErrorCode.NETWORK_ERROR
        return if (network) throw ScanNetworkException(cause) else Attempt.NoToken
    }

    private suspend fun invalidate(stale: StandardIntegrityTokenProvider) {
        lock.withLock {
            if (provider === stale) provider = null
        }
    }

    private suspend fun prepared(): Preparation {
        val running =
            lock.withLock {
                val ready = provider
                if (ready == null) {
                    Pending(preparation ?: startPreparation().also { preparation = it })
                } else {
                    Pending(null, ready)
                }
            }
        val ready = running.ready
        return if (ready != null) Preparation.Ready(ready) else checkNotNull(running.job).await()
    }

    private fun startPreparation(): Deferred<Preparation> =
        scope.async {
            val outcome =
                try {
                    val request =
                        PrepareIntegrityTokenRequest
                            .builder()
                            .setCloudProjectNumber(
                                cloudProjectNumber,
                            ).build()
                    Preparation.Ready(manager.prepareIntegrityToken(request).await())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (expectedFailure: Exception) {
                    Preparation.Failed(expectedFailure)
                }
            lock.withLock {
                if (outcome is Preparation.Ready) provider = outcome.provider
                preparation = null
            }
            outcome
        }

    private fun Throwable.integrityCode(): Int? = (this as? StandardIntegrityException)?.errorCode

    private class Pending(
        val job: Deferred<Preparation>?,
        val ready: StandardIntegrityTokenProvider? = null,
    )

    private sealed interface Preparation {
        class Ready(
            val provider: StandardIntegrityTokenProvider,
        ) : Preparation

        class Failed(
            val cause: Throwable,
        ) : Preparation
    }

    private sealed interface Attempt {
        class Token(
            val value: String,
        ) : Attempt

        class ProviderInvalid(
            val provider: StandardIntegrityTokenProvider,
        ) : Attempt

        data object NoToken : Attempt
    }
}
