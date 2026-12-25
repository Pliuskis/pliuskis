package lt.setkus.pliuskis.data.scan

class ScanApiSettings(
    val apiUrl: String,
    val region: String,
    val identityPoolId: String,
    val userPoolId: String,
) {
    val isComplete: Boolean
        get() =
            listOf(apiUrl, region, identityPoolId).none(String::isBlank) &&
                identityPoolId.contains(':') &&
                apiUrl.startsWith("https://")
}
