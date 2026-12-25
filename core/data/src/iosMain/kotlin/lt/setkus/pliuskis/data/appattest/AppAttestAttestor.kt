package lt.setkus.pliuskis.data.appattest

import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.integrity.IntegrityBackend
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private enum class Attestation { ATTESTED, INVALID_KEY, NO_PROOF }

@OptIn(ExperimentalEncodingApi::class)
internal class AppAttestAttestor(
    private val service: AppAttestService,
    private val keyStore: AppAttestKeyStore,
) {
    suspend fun ensureAttested(
        backend: IntegrityBackend,
        stored: AppAttestKey?,
    ) {
        if (attest(backend, stored) == Attestation.INVALID_KEY) {
            keyStore.clear()
            if (attest(backend, null) == Attestation.INVALID_KEY) keyStore.clear()
        }
    }

    private suspend fun attest(
        backend: IntegrityBackend,
        stored: AppAttestKey?,
    ): Attestation {
        val keyId = stored?.keyId ?: generate()
        return if (keyId == null) Attestation.NO_PROOF else attestKey(backend, keyId)
    }

    private suspend fun generate(): String? =
        guarded(serverUnavailableIsNetwork = true) { service.generateKey() }
            .onRight { keyStore.write(AppAttestKey(it, attested = false)) }
            .getOrNull()

    private suspend fun attestKey(
        backend: IntegrityBackend,
        keyId: String,
    ): Attestation {
        val challenge = backend.fetchChallenge()
        return guarded(serverUnavailableIsNetwork = true) {
            service.attestKey(keyId, sha256(challenge.encodeToByteArray()))
        }.fold(
            { failure -> attestationFailed(failure) },
            { attestation -> submit(backend, keyId, challenge, Base64.encode(attestation)) },
        )
    }

    private fun attestationFailed(failure: Failure): Attestation =
        if (failure == Failure.INVALID_KEY) {
            Attestation.INVALID_KEY
        } else {
            keyStore.clear()
            Attestation.NO_PROOF
        }

    private suspend fun submit(
        backend: IntegrityBackend,
        keyId: String,
        challenge: String,
        attestation: String,
    ): Attestation =
        try {
            backend.submitAttestation(keyId, challenge, attestation)
            keyStore.write(AppAttestKey(keyId, attested = true))
            Attestation.ATTESTED
        } catch (expectedRefusal: AppNotGenuineException) {
            keyStore.clear()
            Attestation.NO_PROOF
        }
}
