package lt.setkus.pliuskis.core.analytics

fun interface AnalyticsDataReset {
    fun reset()
}

object NoOpAnalyticsDataReset : AnalyticsDataReset {
    override fun reset() = Unit
}

interface AnalyticsSink :
    AnalyticsTracker,
    AnalyticsDataReset

object NoOpAnalyticsSink : AnalyticsSink {
    override fun track(event: AnalyticsEvent) = Unit

    override fun reset() = Unit
}
