package lt.setkus.pliuskis.analytics

import lt.setkus.pliuskis.BuildConfig
import lt.setkus.pliuskis.data.analytics.FirebaseSettings
import org.koin.dsl.module

val analyticsSettingsModule =
    module {
        single {
            FirebaseSettings(
                apiKey = BuildConfig.FIREBASE_API_KEY,
                appId = BuildConfig.FIREBASE_APP_ID,
                projectId = BuildConfig.FIREBASE_PROJECT_ID,
            )
        }
    }
