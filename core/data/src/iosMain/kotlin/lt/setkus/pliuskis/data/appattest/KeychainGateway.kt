package lt.setkus.pliuskis.data.appattest

internal enum class KeychainItemClass { GENERIC_PASSWORD }

internal enum class KeychainAccessibility { AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY }

internal data class KeychainQuery(
    val itemClass: KeychainItemClass,
    val service: String,
    val account: String,
)

internal interface KeychainGateway {
    fun add(
        query: KeychainQuery,
        data: ByteArray,
        accessibility: KeychainAccessibility,
    ): Boolean

    fun delete(query: KeychainQuery)

    fun copyMatching(query: KeychainQuery): ByteArray?
}
