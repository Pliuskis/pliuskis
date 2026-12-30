package lt.setkus.pliuskis.data.di

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.analytics.NoOpAnalyticsSink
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
import lt.setkus.pliuskis.data.analytics.AnalyticsTransport
import lt.setkus.pliuskis.data.analytics.IosAnalyticsSink
import lt.setkus.pliuskis.data.analytics.UserDefaultsAnalyticsConsent
import lt.setkus.pliuskis.data.appattest.AppAttestKeyStore
import lt.setkus.pliuskis.data.appattest.AppAttestService
import lt.setkus.pliuskis.data.appattest.AppAttestWarmUp
import lt.setkus.pliuskis.data.appattest.DeviceCheckAppAttestService
import lt.setkus.pliuskis.data.appattest.IosAppAttestProof
import lt.setkus.pliuskis.data.appattest.KeyDroppingTokenStore
import lt.setkus.pliuskis.data.appattest.KeychainAppAttestKeyStore
import lt.setkus.pliuskis.data.auth.AppleRevokeClient
import lt.setkus.pliuskis.data.auth.AuthorizationBrowser
import lt.setkus.pliuskis.data.auth.CognitoAuthenticator
import lt.setkus.pliuskis.data.auth.KeychainSessionStorage
import lt.setkus.pliuskis.data.auth.LambdaAppleTokenRevoker
import lt.setkus.pliuskis.data.auth.NativeAppleAuthorization
import lt.setkus.pliuskis.data.auth.SignInSettings
import lt.setkus.pliuskis.data.auth.StoredSessionTokenStore
import lt.setkus.pliuskis.data.auth.WebAuthenticationBrowser
import lt.setkus.pliuskis.data.auth.cognitoHttpClient
import lt.setkus.pliuskis.data.aws.AwsIotCredentialsCache
import lt.setkus.pliuskis.data.aws.AwsIotSettings
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.carecard.CARE_CARD_TIMEOUT_MILLIS
import lt.setkus.pliuskis.data.carecard.CopyClearingTokenStore
import lt.setkus.pliuskis.data.carecard.careCardAnswerBindings
import lt.setkus.pliuskis.data.carecard.careCardAnswerDirectory
import lt.setkus.pliuskis.data.carecard.careCardBindings
import lt.setkus.pliuskis.data.carecard.careCardDirectory
import lt.setkus.pliuskis.data.carecard.fileCareCardAnswerStore
import lt.setkus.pliuskis.data.carecard.fileCareCardCopies
import lt.setkus.pliuskis.data.mqttclient.IosMqttClientManager
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.plants.filePlantRepository
import lt.setkus.pliuskis.data.plants.plantDirectory
import lt.setkus.pliuskis.data.privacy.PhotoTrainingResettingTokenStore
import lt.setkus.pliuskis.data.privacy.UserDefaultsPhotoTrainingChoice
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import lt.setkus.pliuskis.data.scan.NetworkScanConnectivity
import lt.setkus.pliuskis.data.scan.ScanApiRepository
import lt.setkus.pliuskis.data.scan.SystemScanClock
import lt.setkus.pliuskis.data.scan.applicationSupportPath
import lt.setkus.pliuskis.data.scan.keptScanDirectory
import lt.setkus.pliuskis.data.scan.scanHttpClient
import lt.setkus.pliuskis.data.util.IosNetworkConnectivity
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.data.util.NetworkPathSource
import lt.setkus.pliuskis.data.util.NwPathMonitorPathSource
import lt.setkus.pliuskis.data.wrongplant.WrongPlantReportApiSender
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose

fun iosDataModule(
    transport: MqttTransport,
    pathSource: NetworkPathSource = NwPathMonitorPathSource(),
    awsIot: AwsIotSettings? = null,
    analyticsTransport: AnalyticsTransport? = null,
): Module = iosDataModuleWith(transport, pathSource, awsIot, scanEngine = null, analyticsTransport = analyticsTransport)

@Suppress("LongParameterList", "LongMethod")
internal fun iosDataModuleWith(
    transport: MqttTransport,
    pathSource: NetworkPathSource,
    awsIot: AwsIotSettings?,
    scanEngine: HttpClientEngine?,
    appAttestService: AppAttestService = DeviceCheckAppAttestService(),
    appAttestKeyStore: AppAttestKeyStore = KeychainAppAttestKeyStore(),
    analyticsTransport: AnalyticsTransport? = null,
): Module =
    module {
        analyticsBindings(analyticsTransport)
        val scanClient = { if (scanEngine == null) scanHttpClient(Darwin) else scanHttpClient(scanEngine) }
        if (awsIot == null) {
            single<IotManager> { IosMqttClientManager(transport, get()) }
        } else {
            single {
                AwsIotCredentialsCache(
                    settings = awsIot,
                    identity =
                        CognitoIdentityClient(
                            awsIot,
                            get<SignInSettings>().userPoolId,
                            cognitoHttpClient(Darwin),
                        ),
                    tokenStore = get(),
                    authenticator = get(),
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                )
            }
            single<IotManager> {
                val settings: MqttSettings = get()
                val credentials: AwsIotCredentialsCache = get()
                IosMqttClientManager(
                    transport = transport,
                    settings = settings,
                    clientIdForAttempt = { credentials.clientIdForAttempt(settings.clientId) },
                    onRefused = credentials::invalidateCredentials,
                ).also { manager -> credentials.onSignOut(manager::closeConnection) }
            }
        }
        single<NetworkConnectivity> { IosNetworkConnectivity(pathSource) }
        careCardBindings(
            { careCardClient(scanEngine) },
        ) { fileCareCardCopies(careCardDirectory(applicationSupportPath())) }
        careCardAnswerBindings({ scanClient() }) {
            fileCareCardAnswerStore(careCardAnswerDirectory(applicationSupportPath()))
        }
        single<PhotoTrainingChoice> { UserDefaultsPhotoTrainingChoice() }
        single<TokenStore> {
            PhotoTrainingResettingTokenStore(
                delegate = CopyClearingTokenStore(keychainSession(appAttestKeyStore), copies = get(), answers = get()),
                choice = get(),
            )
        }
        single<AuthorizationBrowser> { WebAuthenticationBrowser() }
        single<Authenticator> { CognitoAuthenticator(get(), get(), cognitoHttpClient(Darwin)) }
        single<AppleAuthorization> { NativeAppleAuthorization() }
        single<AppleTokenRevoker> {
            LambdaAppleTokenRevoker(
                get(),
                AppleRevokeClient.APP_ID,
                cognitoHttpClient(Darwin),
            )
        }
        single {
            ScanApiRepository(
                settings = get(),
                http = scanClient(),
                tokenStore = get(),
                authenticator = get(),
                integrity = IosAppAttestProof(appAttestService, appAttestKeyStore),
                photoTraining = get(),
            )
        }
        single<ScanRepository> { get<ScanApiRepository>() }
        single(createdAtStart = true) {
            AppAttestWarmUp(get(), { get<ScanApiRepository>() }, CoroutineScope(SupervisorJob() + Dispatchers.Default))
                .also { it.start() }
        } onClose { warmUp -> warmUp?.stop() }
        single<WrongPlantReportSender> {
            WrongPlantReportApiSender(
                settings = get(),
                http = scanClient(),
                tokenStore = get(),
                authenticator = get(),
            )
        }
        single<PlantRepository> { filePlantRepository(plantDirectory(applicationSupportPath())) }
        single<KeptScanStore> { FileKeptScanStore(keptScanDirectory(applicationSupportPath())) }
        single<ScanConnectivity> { NetworkScanConnectivity(get()) }
        single<ScanClock> { SystemScanClock }
    }

private fun Module.analyticsBindings(analyticsTransport: AnalyticsTransport?) {
    single<AnalyticsConsent> { UserDefaultsAnalyticsConsent() }
    single<AnalyticsSink>(createdAtStart = true) {
        analyticsTransport
            ?.let { IosAnalyticsSink(it, get(), CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
            ?: NoOpAnalyticsSink
    }
}

private fun careCardClient(engine: HttpClientEngine?): HttpClient =
    if (engine == null) {
        scanHttpClient(Darwin, CARE_CARD_TIMEOUT_MILLIS)
    } else {
        scanHttpClient(engine, CARE_CARD_TIMEOUT_MILLIS)
    }

private fun keychainSession(keyStore: AppAttestKeyStore): TokenStore =
    KeyDroppingTokenStore(StoredSessionTokenStore(KeychainSessionStorage(), Dispatchers.Default), keyStore)
