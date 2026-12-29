package lt.setkus.pliuskis.core.analytics

import kotlinx.coroutines.flow.StateFlow

enum class ConsentAnswer {
    UNKNOWN,
    GRANTED,
    DENIED,
}

interface AnalyticsConsent {
    val answer: StateFlow<ConsentAnswer>

    fun set(answer: ConsentAnswer)
}
