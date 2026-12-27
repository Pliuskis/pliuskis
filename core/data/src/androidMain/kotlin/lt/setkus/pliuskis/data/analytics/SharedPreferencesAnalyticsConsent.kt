package lt.setkus.pliuskis.data.analytics

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer

private const val FILE_NAME = "analytics_consent"
private const val KEY_ANSWER = "answer"

class SharedPreferencesAnalyticsConsent(
    private val preferences: SharedPreferences,
) : AnalyticsConsent {
    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(read())

    override val answer: StateFlow<ConsentAnswer> = state.asStateFlow()

    override fun set(answer: ConsentAnswer) {
        preferences.edit().putString(KEY_ANSWER, answer.name).apply()
        state.value = answer
    }

    private fun read(): ConsentAnswer =
        ConsentAnswer.entries
            .firstOrNull { it.name == preferences.getString(KEY_ANSWER, null) }
            ?: ConsentAnswer.UNKNOWN
}
