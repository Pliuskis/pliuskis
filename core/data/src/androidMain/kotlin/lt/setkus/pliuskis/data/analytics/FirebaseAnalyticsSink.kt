package lt.setkus.pliuskis.data.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.AnalyticsEvent
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.analytics.NoOpAnalyticsSink

class FirebaseAnalyticsSink(
    private val analytics: FirebaseAnalytics,
) : AnalyticsSink {
    override fun track(event: AnalyticsEvent) {
        analytics.logEvent(event.name, event.params.toBundle())
    }

    override fun reset() {
        analytics.resetAnalyticsData()
    }

    fun apply(answer: ConsentAnswer) {
        val granted = answer == ConsentAnswer.GRANTED
        analytics.setConsent(
            mapOf(
                FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE to
                    if (granted) FirebaseAnalytics.ConsentStatus.GRANTED else FirebaseAnalytics.ConsentStatus.DENIED,
            ),
        )
        analytics.setAnalyticsCollectionEnabled(granted)
    }
}

fun firebaseAnalyticsSink(
    context: Context,
    settings: FirebaseSettings,
    consent: AnalyticsConsent,
    scope: CoroutineScope,
): AnalyticsSink {
    val app = settings.takeIf { it.isConfigured }?.let { initializeApp(context, it) }
    return if (app == null) {
        NoOpAnalyticsSink
    } else {
        FirebaseAnalyticsSink(FirebaseAnalytics.getInstance(context)).also { sink ->
            scope.launch { consent.answer.collect { sink.apply(it) } }
        }
    }
}

private fun initializeApp(
    context: Context,
    settings: FirebaseSettings,
): FirebaseApp? {
    val options =
        FirebaseOptions
            .Builder()
            .setApiKey(settings.apiKey)
            .setApplicationId(settings.appId)
            .setProjectId(settings.projectId)
            .build()
    return FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context, options)
}

private fun Map<String, Any>.toBundle(): Bundle =
    Bundle().also { bundle ->
        forEach { (key, value) ->
            when (value) {
                is Int -> bundle.putLong(key, value.toLong())
                is Long -> bundle.putLong(key, value)
                is String -> bundle.putString(key, value)
            }
        }
    }
