package lt.setkus.pliuskis.core.analytics

class ConsentGatedAnalyticsTracker(
    private val consent: AnalyticsConsent,
    private val sink: AnalyticsTracker,
) : AnalyticsTracker {
    override fun track(event: AnalyticsEvent) {
        if (consent.answer.value == ConsentAnswer.GRANTED) sink.track(event)
    }
}
