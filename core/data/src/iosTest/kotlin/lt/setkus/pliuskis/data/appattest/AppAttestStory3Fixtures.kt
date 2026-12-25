package lt.setkus.pliuskis.data.appattest

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.epochSecondsNow
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.di.iosDataModuleWith
import lt.setkus.pliuskis.data.mqttclient.FakeMqttTransport
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.testScanApiSettings
import lt.setkus.pliuskis.data.util.FakeNetworkPathSource
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module

const val REAL_TIME_LIMIT_MILLIS = 10_000L
const val QUIET_PERIOD_MILLIS = 300L
const val POLL_MILLIS = 10L

internal class StaticAuthenticator : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensOf(SCAN_ID_TOKEN)

    override suspend fun refresh(refreshToken: String): AuthTokens = tokensOf(SCAN_ID_TOKEN)

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

internal class AppAttestGraph(
    val koin: Koin,
    val tokenStore: TokenStore,
    val authenticator: Authenticator,
)

internal suspend fun withAppAttestGraph(
    backend: AppAttestBackend,
    initialTokens: AuthTokens?,
    service: AppAttestService? = null,
    keyStore: AppAttestKeyStore? = null,
    block: suspend (AppAttestGraph) -> Unit,
) {
    backend.clock.epochSeconds = epochSecondsNow()
    val tokenStore = InMemoryTokenStore(initialTokens)
    val authenticator = StaticAuthenticator()
    val iosModule =
        if (service != null && keyStore != null) {
            iosDataModuleWith(
                transport = FakeMqttTransport(),
                pathSource = FakeNetworkPathSource(),
                awsIot = null,
                scanEngine = backend.engine,
                appAttestService = service,
                appAttestKeyStore = keyStore,
            )
        } else {
            iosDataModuleWith(
                transport = FakeMqttTransport(),
                pathSource = FakeNetworkPathSource(),
                awsIot = null,
                scanEngine = backend.engine,
            )
        }
    val app =
        koinApplication {
            modules(
                module { single { testScanApiSettings() } },
                iosModule,
                module {
                    single<TokenStore> { tokenStore }
                    single<Authenticator> { authenticator }
                },
            )
        }
    try {
        block(AppAttestGraph(app.koin, tokenStore, authenticator))
    } finally {
        app.close()
    }
}

internal suspend fun awaitAttested(keyStore: InMemoryAppAttestKeyStore) {
    withTimeout(REAL_TIME_LIMIT_MILLIS) {
        while (keyStore.stored?.attested != true) delay(POLL_MILLIS)
    }
}
