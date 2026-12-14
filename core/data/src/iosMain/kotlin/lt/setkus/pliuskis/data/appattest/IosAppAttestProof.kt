package lt.setkus.pliuskis.data.appattest

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lt.setkus.pliuskis.data.integrity.IntegrityBackend
import lt.setkus.pliuskis.data.integrity.IntegrityKeyInvalidException
import lt.setkus.pliuskis.data.integrity.IntegrityProof
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
internal class IosAppAttestProof(
    private val service: AppAttestService,
    private val keyStore: AppAttestKeyStore,
) : IntegrityProof {
    private val lock = Mutex()

    private val scanLock = Mutex()

    private val attestor = AppAttestAttestor(service, keyStore)

    override val platform: String = IntegrityProof.PLATFORM_IOS

    override val keyId: String?
        get() = keyStore.read()?.takeIf { it.attested }?.keyId

    override suspend fun prepare(backend: IntegrityBackend) {
        if (service.isSupported) {
            lock.withLock {
                val stored = keyStore.read()
                if (stored == null || !stored.attested) attestor.ensureAttested(backend, stored)
            }
        }
    }

    override suspend fun tokenFor(requestHash: String): String? {
        val key = keyStore.read()?.takeIf { service.isSupported && it.attested }
        return if (key == null) {
            null
        } else {
            val hash = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).decode(requestHash)
            guarded(serverUnavailableIsNetwork = false) { service.generateAssertion(key.keyId, hash) }.fold(
                { failure -> assertionFailed(failure) },
                { assertion -> Base64.encode(assertion) },
            )
        }
    }

    override suspend fun <T> sequenced(block: suspend () -> T): T = scanLock.withLock { block() }

    override suspend fun onNotGenuine() {
        keyStore.clear()
    }

    private fun assertionFailed(failure: Failure): String? {
        if (failure == Failure.INVALID_KEY) {
            keyStore.clear()
            throw IntegrityKeyInvalidException("App Attest rejected the key")
        }
        return null
    }
}
