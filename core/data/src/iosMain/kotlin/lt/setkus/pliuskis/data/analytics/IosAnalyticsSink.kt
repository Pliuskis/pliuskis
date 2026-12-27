package lt.setkus.pliuskis.data.analytics

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.AnalyticsEvent
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.analytics.ConsentAnswer

internal class IosAnalyticsSink(
    private val transport: AnalyticsTransport,
    consent: AnalyticsConsent,
    scope: CoroutineScope,
) : AnalyticsSink {
    init {
        scope.launch { consent.answer.collect { transport.applyConsent(it == ConsentAnswer.GRANTED) } }
    }

    override fun track(event: AnalyticsEvent) {
        transport.logEvent(event.name, event.params)
    }

    override fun reset() {
        transport.resetAnalyticsData()
    }
}
