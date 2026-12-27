package lt.setkus.pliuskis.data.analytics

private const val DUMMY = "dummy"

data class FirebaseSettings(
    val apiKey: String,
    val appId: String,
    val projectId: String,
) {
    val isConfigured: Boolean
        get() = listOf(apiKey, appId, projectId).none { it.isBlank() || it == DUMMY }
}
