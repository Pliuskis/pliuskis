package lt.setkus.pliuskis.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.data.analytics.AnalyticsTransport
import org.koin.mp.KoinPlatform

internal var registeredAnalyticsTransport: AnalyticsTransport? = null

fun registerAnalyticsTransport(transport: AnalyticsTransport) {
    registeredAnalyticsTransport = transport
}

fun createAnalyticsConsent(): AnalyticsConsentSetting = AnalyticsConsentSetting(KoinPlatform.getKoin().get())

fun createInMemoryAnalyticsConsent(initial: ConsentAnswer): AnalyticsConsentSetting =
    AnalyticsConsentSetting(InMemoryAnalyticsConsent(initial))

class AnalyticsConsentSetting internal constructor(
    private val consent: AnalyticsConsent,
) {
    val answer: StateFlow<ConsentAnswer> = consent.answer

    fun set(answer: ConsentAnswer) {
        consent.set(answer)
    }
}

private class InMemoryAnalyticsConsent(
    initial: ConsentAnswer,
) : AnalyticsConsent {
    private val state = MutableStateFlow(initial)

    override val answer: StateFlow<ConsentAnswer> = state

    override fun set(answer: ConsentAnswer) {
        state.value = answer
    }
}
