package lt.setkus.pliuskis.data.integrity

interface IntegrityBackend {
    suspend fun fetchChallenge(): String

    suspend fun submitAttestation(
        keyId: String,
        challenge: String,
        attestation: String,
    )
}

fun interface IntegrityProof {
    val platform: String get() = PLATFORM_ANDROID

    val keyId: String? get() = null

    suspend fun prepare(backend: IntegrityBackend) {
    }

    suspend fun tokenFor(requestHash: String): String?

    suspend fun <T> sequenced(block: suspend () -> T): T = block()

    suspend fun onNotGenuine() {
    }

    companion object {
        const val PLATFORM_ANDROID = "android"
        const val PLATFORM_IOS = "ios"
    }
}

class IntegrityKeyInvalidException(
    message: String,
) : Exception(message)
