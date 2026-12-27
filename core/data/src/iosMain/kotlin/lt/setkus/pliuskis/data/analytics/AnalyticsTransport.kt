package lt.setkus.pliuskis.data.analytics

import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

@OptIn(ExperimentalObjCName::class)
@ObjCName("AnalyticsTransport", exact = true)
interface AnalyticsTransport {
    fun logEvent(
        name: String,
        parameters: Map<String, Any>,
    )

    fun applyConsent(analyticsStorageGranted: Boolean)

    fun resetAnalyticsData()
}
