package lt.setkus.pliuskis.data.analytics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import platform.Foundation.NSUserDefaults

private const val CONSENT_KEY = "lt.setkus.pliuskis.analytics.consent"

class UserDefaultsAnalyticsConsent(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults,
) : AnalyticsConsent {
    private val state = MutableStateFlow(read())

    override val answer: StateFlow<ConsentAnswer> = state.asStateFlow()

    override fun set(answer: ConsentAnswer) {
        defaults.setObject(answer.name, forKey = CONSENT_KEY)
        state.value = answer
    }

    private fun read(): ConsentAnswer =
        ConsentAnswer.entries
            .firstOrNull { it.name == defaults.stringForKey(CONSENT_KEY) }
            ?: ConsentAnswer.UNKNOWN
}
