package lt.setkus.pliuskis.data.appattest

internal class DeviceCheckException(
    val domain: String,
    val code: Long,
) : Exception("DeviceCheck failed with $domain code $code") {
    val isInvalidKey: Boolean get() = domain == DC_ERROR_DOMAIN && code == DC_CODE_INVALID_KEY

    val isServerUnavailable: Boolean get() = domain == DC_ERROR_DOMAIN && code == DC_CODE_SERVER_UNAVAILABLE

    private companion object {
        const val DC_ERROR_DOMAIN = "DCErrorDomain"
        const val DC_CODE_INVALID_KEY = 3L
        const val DC_CODE_SERVER_UNAVAILABLE = 4L
    }
}
