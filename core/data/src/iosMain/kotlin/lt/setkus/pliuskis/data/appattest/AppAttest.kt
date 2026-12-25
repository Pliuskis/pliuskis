package lt.setkus.pliuskis.data.appattest

internal class AppAttestKey(
    val keyId: String,
    val attested: Boolean,
) {
    override fun equals(other: Any?): Boolean =
        other is AppAttestKey && other.keyId == keyId && other.attested == attested

    override fun hashCode(): Int = 31 * keyId.hashCode() + attested.hashCode()

    override fun toString(): String = "AppAttestKey(keyId=$keyId, attested=$attested)"
}

internal interface AppAttestService {
    val isSupported: Boolean

    suspend fun generateKey(): String

    suspend fun attestKey(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray

    suspend fun generateAssertion(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray
}

internal interface AppAttestKeyStore {
    fun read(): AppAttestKey?

    fun write(key: AppAttestKey)

    fun clear()
}
