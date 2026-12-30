package lt.setkus.pliuskis.data.di

import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client
import io.ktor.client.engine.android.Android
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.data.IotManager
import lt.setkus.pliuskis.data.analytics.SharedPreferencesAnalyticsConsent
import lt.setkus.pliuskis.data.analytics.firebaseAnalyticsSink
import lt.setkus.pliuskis.data.auth.AppleRevokeClient
import lt.setkus.pliuskis.data.auth.AppleWebAuthorization
import lt.setkus.pliuskis.data.auth.AuthorizationBrowser
import lt.setkus.pliuskis.data.auth.CognitoAuthenticator
import lt.setkus.pliuskis.data.auth.CustomTabsAuthorizationBrowser
import lt.setkus.pliuskis.data.auth.KeystoreSessionStorage
import lt.setkus.pliuskis.data.auth.LambdaAppleTokenRevoker
import lt.setkus.pliuskis.data.auth.SignInSettings
import lt.setkus.pliuskis.data.auth.StoredSessionTokenStore
import lt.setkus.pliuskis.data.auth.cognitoHttpClient
import lt.setkus.pliuskis.data.aws.AwsIotCredentialsCache
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.carecard.CARE_CARD_TIMEOUT_MILLIS
import lt.setkus.pliuskis.data.carecard.CopyClearingTokenStore
import lt.setkus.pliuskis.data.carecard.careCardAnswerBindings
import lt.setkus.pliuskis.data.carecard.careCardAnswerDirectory
import lt.setkus.pliuskis.data.carecard.careCardBindings
import lt.setkus.pliuskis.data.carecard.careCardDirectory
import lt.setkus.pliuskis.data.carecard.fileCareCardAnswerStore
import lt.setkus.pliuskis.data.carecard.fileCareCardCopies
import lt.setkus.pliuskis.data.clientid.ClientIdStore
import lt.setkus.pliuskis.data.clientid.SharedPreferencesClientIdStore
import lt.setkus.pliuskis.data.integrity.PlayIntegrityProof
import lt.setkus.pliuskis.data.integrity.PlayIntegritySettings
import lt.setkus.pliuskis.data.mqttclient.AwsIotMqttClientManager
import lt.setkus.pliuskis.data.mqttclient.AwsIotWebSocketTarget
import lt.setkus.pliuskis.data.mqttclient.HiveMqttClientManager
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.mqttclient.createMqttClient
import lt.setkus.pliuskis.data.plants.filePlantRepository
import lt.setkus.pliuskis.data.plants.plantDirectory
import lt.setkus.pliuskis.data.privacy.PhotoTrainingResettingTokenStore
import lt.setkus.pliuskis.data.privacy.SharedPreferencesPhotoTrainingChoice
import lt.setkus.pliuskis.data.scan.AndroidScanConnectivity
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import lt.setkus.pliuskis.data.scan.ScanApiRepository
import lt.setkus.pliuskis.data.scan.SystemScanClock
import lt.setkus.pliuskis.data.scan.keptScanDirectory
import lt.setkus.pliuskis.data.scan.scanHttpClient
import lt.setkus.pliuskis.data.util.AndroidConnectivityManager
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.data.wrongplant.WrongPlantReportApiSender
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidDataModule =
    module {
        single<ClientIdStore> { SharedPreferencesClientIdStore(androidContext()) }

        single<AnalyticsConsent> { SharedPreferencesAnalyticsConsent(androidContext()) }
        single<AnalyticsSink> {
            firebaseAnalyticsSink(androidContext(), get(), get(), CoroutineScope(SupervisorJob() + Dispatchers.Default))
        }

        single<Mqtt3Client> { createMqttClient(get()) }

        single<IotManager> {
            val settings: MqttSettings = get()
            if (settings.tlsMode == TlsMode.WEBSOCKET_SIGV4) {
                AwsIotMqttClientManager(
                    settings = settings,
                    credentials = get(),
                    target = get(),
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                )
            } else {
                HiveMqttClientManager(get())
            }
        }

        single { AwsIotWebSocketTarget.of(get()) }
        single {
            AwsIotCredentialsCache(
                settings = get(),
                identity = CognitoIdentityClient(get(), get<SignInSettings>().userPoolId, cognitoHttpClient(Android)),
                tokenStore = get(),
                authenticator = get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }

        single<NetworkConnectivity> { AndroidConnectivityManager(androidContext()) }

        careCardBindings(http = { scanHttpClient(Android, CARE_CARD_TIMEOUT_MILLIS) }) {
            fileCareCardCopies(careCardDirectory(androidContext().noBackupFilesDir))
        }
        careCardAnswerBindings(http = { scanHttpClient(Android) }) {
            fileCareCardAnswerStore(careCardAnswerDirectory(androidContext().noBackupFilesDir))
        }
        single<PhotoTrainingChoice> { SharedPreferencesPhotoTrainingChoice(androidContext()) }
        single<TokenStore> {
            PhotoTrainingResettingTokenStore(
                delegate =
                    CopyClearingTokenStore(
                        delegate = StoredSessionTokenStore(KeystoreSessionStorage(androidContext()), Dispatchers.IO),
                        copies = get(),
                        answers = get(),
                    ),
                choice = get(),
            )
        }
        single<AuthorizationBrowser> { CustomTabsAuthorizationBrowser(androidContext()) }
        single<Authenticator> { CognitoAuthenticator(get(), get(), cognitoHttpClient(Android)) }

        single<AppleAuthorization> { AppleWebAuthorization(get(), get(), get()) }
        single<AppleTokenRevoker> {
            LambdaAppleTokenRevoker(get(), AppleRevokeClient.SERVICES_ID, cognitoHttpClient(Android))
        }

        single {
            PlayIntegrityProof(
                manager = IntegrityManagerFactory.createStandard(androidContext()),
                cloudProjectNumber = get<PlayIntegritySettings>().cloudProjectNumber,
                dispatcher = Dispatchers.IO,
            )
        }

        single<ScanRepository> {
            ScanApiRepository(
                settings = get(),
                http = scanHttpClient(Android),
                tokenStore = get(),
                authenticator = get(),
                integrity = get<PlayIntegrityProof>(),
                photoTraining = get(),
            )
        }
        single<WrongPlantReportSender> {
            WrongPlantReportApiSender(
                settings = get(),
                http = scanHttpClient(Android),
                tokenStore = get(),
                authenticator = get(),
            )
        }
        single<PlantRepository> { filePlantRepository(plantDirectory(androidContext().noBackupFilesDir)) }
        single<KeptScanStore> { FileKeptScanStore(keptScanDirectory(androidContext().noBackupFilesDir)) }
        single<ScanConnectivity> { AndroidScanConnectivity(androidContext(), get()) }
        single<ScanClock> { SystemScanClock }
    }
