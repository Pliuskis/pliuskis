package lt.setkus.pliuskis.core.analytics

sealed class AnalyticsEvent(
    val name: String,
    val params: Map<String, Any>,
) {
    data class ScanStarted(
        val photoCount: Int,
    ) : AnalyticsEvent(SCAN_STARTED, mapOf(PHOTO_COUNT to photoCount))

    data class ScanResultShown(
        val confidence: String,
    ) : AnalyticsEvent(SCAN_RESULT_SHOWN, mapOf(CONFIDENCE to confidence))

    data class ScanResultConfirmed(
        val confidence: String,
    ) : AnalyticsEvent(SCAN_RESULT_CONFIRMED, mapOf(CONFIDENCE to confidence))

    companion object {
        const val SCAN_STARTED = "scan_started"
        const val SCAN_RESULT_SHOWN = "scan_result_shown"
        const val SCAN_RESULT_CONFIRMED = "scan_result_confirmed"
        const val PHOTO_COUNT = "photo_count"
        const val CONFIDENCE = "confidence"
    }
}
