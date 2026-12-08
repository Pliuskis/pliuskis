package lt.setkus.pliuskis.data.di

import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.data.IotManager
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
import lt.setkus.pliuskis.data.mqttclient.IosMqttClientManager
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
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

fun iosDataModule(
    transport: MqttTransport,
    pathSource: NetworkPathSource = NwPathMonitorPathSource(),
    awsIot: AwsIotSettings? = null,
): Module = module {
    if (awsIot == null) {
        single<IotManager> { IosMqttClientManager(transport, get()) }
    } else {
        single {
            AwsIotCredentialsCache(
                settings = awsIot,
                identity = CognitoIdentityClient(awsIot, get<SignInSettings>().userPoolId, cognitoHttpClient(Darwin)),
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
    single<TokenStore> { StoredSessionTokenStore(KeychainSessionStorage(), Dispatchers.Default) }
    single<AuthorizationBrowser> { WebAuthenticationBrowser() }
    single<Authenticator> { CognitoAuthenticator(get(), get(), cognitoHttpClient(Darwin)) }
    single<AppleAuthorization> { NativeAppleAuthorization() }
    single<AppleTokenRevoker> { LambdaAppleTokenRevoker(get(), AppleRevokeClient.APP_ID, cognitoHttpClient(Darwin)) }
    single<ScanRepository> {
        ScanApiRepository(
            settings = get(),
            http = scanHttpClient(Darwin),
            tokenStore = get(),
            authenticator = get(),
        )
    }
    single<WrongPlantReportSender> {
        WrongPlantReportApiSender(
            settings = get(),
            http = scanHttpClient(Darwin),
            tokenStore = get(),
            authenticator = get(),
        )
    }
    single<KeptScanStore> { FileKeptScanStore(keptScanDirectory(applicationSupportPath())) }
    single<ScanConnectivity> { NetworkScanConnectivity(get()) }
    single<ScanClock> { SystemScanClock }
}
