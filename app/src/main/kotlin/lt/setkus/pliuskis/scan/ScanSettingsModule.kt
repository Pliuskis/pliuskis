package lt.setkus.pliuskis.scan

import lt.setkus.pliuskis.BuildConfig
import lt.setkus.pliuskis.data.auth.SignInSettings
import lt.setkus.pliuskis.data.integrity.PlayIntegritySettings
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import org.koin.dsl.module

val scanSettingsModule =
    module {
        single {
            val userPoolId = get<SignInSettings>().userPoolId
            if (BuildConfig.DEBUG) {
                ScanApiSettings(
                    apiUrl = BuildConfig.DEBUG_SCAN_API_URL,
                    region = BuildConfig.DEBUG_AWS_REGION,
                    identityPoolId = BuildConfig.DEBUG_COGNITO_IDENTITY_POOL_ID,
                    userPoolId = userPoolId,
                )
            } else {
                ScanApiSettings(
                    apiUrl = BuildConfig.SCAN_API_URL,
                    region = BuildConfig.AWS_REGION,
                    identityPoolId = BuildConfig.COGNITO_IDENTITY_POOL_ID,
                    userPoolId = userPoolId,
                )
            }
        }
        single {
            PlayIntegritySettings(
                cloudProjectNumber = BuildConfig.PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER.trim().toLongOrNull() ?: 0L,
            )
        }
    }
