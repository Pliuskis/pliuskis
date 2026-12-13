package lt.setkus.pliuskis.data.appattest

private const val ACCOUNT = "key"
private const val ATTESTED_MARK = "attested"
private const val PENDING_MARK = "pending"
private const val SEPARATOR = "|"

internal class KeychainAppAttestKeyStore(
    private val service: String = DEFAULT_SERVICE,
    private val gateway: KeychainGateway = SecItemKeychainGateway(),
) : AppAttestKeyStore {

    private val query = KeychainQuery(KeychainItemClass.GENERIC_PASSWORD, service, ACCOUNT)

    override fun read(): AppAttestKey? =
        gateway.copyMatching(query)?.decodeToString()?.let(::decode)

    override fun write(key: AppAttestKey) {
        clear()
        val mark = if (key.attested) ATTESTED_MARK else PENDING_MARK
        gateway.add(
            query,
            "$mark$SEPARATOR${key.keyId}".encodeToByteArray(),
            KeychainAccessibility.AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY,
        )
    }

    override fun clear() {
        gateway.delete(query)
    }

    private fun decode(stored: String): AppAttestKey? {
        val mark = stored.substringBefore(SEPARATOR)
        val keyId = stored.substringAfter(SEPARATOR, "")
        return if (keyId.isNotEmpty() && (mark == ATTESTED_MARK || mark == PENDING_MARK)) {
            AppAttestKey(keyId, attested = mark == ATTESTED_MARK)
        } else {
            null
        }
    }

    companion object {
        const val DEFAULT_SERVICE = "lt.setkus.pliuskis.appattest"
    }
}
