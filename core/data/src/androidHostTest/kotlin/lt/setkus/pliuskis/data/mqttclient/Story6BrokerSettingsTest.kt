package lt.setkus.pliuskis.data.mqttclient

import com.hivemq.client.mqtt.mqtt3.Mqtt3Client
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.data.di.androidDataModule
import lt.setkus.pliuskis.data.di.dataModule
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module

private const val DEBUG_HOST = "10.0.2.2"
private const val DEBUG_PORT = 1883

/** Resolves the MQTT client from [dataModule] with the settings that `app` would declare. */
private fun clientFrom(appModule: Module): Mqtt3Client {
    val koin = koinApplication { modules(dataModule, androidDataModule, appModule) }
    val client = koin.koin.get<Mqtt3Client>()
    koin.close()
    return client
}

/**
 * STORY-6 AC27-AC28: `app` passes [MqttSettings] through Koin, and [dataModule] builds the HiveMQ client from them,
 * with no BuildConfig. Building the client does not connect, so no broker is needed; the test reads the client's
 * configuration. The release build's client (AWS IoT over a SigV4-signed WebSocket, no client certificate since
 * STORY-3 of kmp_cognito_login) is Story2AndroidAwsIotClientTest.
 */
class Story6BrokerSettingsTest : FunSpec({

    // AC28 (debug)
    // GIVEN debug settings: host 10.0.2.2, port 1883, no TLS, and no TLS setup declared
    // WHEN dataModule creates the MQTT client
    // THEN the client targets 10.0.2.2:1883 without TLS
    test("testStory6_debugSettingsCreateClientForDebugBrokerWithoutTls") {
        val settings = MqttSettings(
            clientId = "abc123",
            host = DEBUG_HOST,
            port = DEBUG_PORT,
            tlsMode = TlsMode.NONE,
        )

        val config = clientFrom(module { single { settings } }).config

        config.serverHost shouldBe DEBUG_HOST
        config.serverPort shouldBe DEBUG_PORT
        config.sslConfig.isPresent.shouldBeFalse()
    }

    // AC27
    // GIVEN settings with client ID abc123
    // WHEN dataModule creates the MQTT client
    // THEN the client's identifier is the settings' client ID
    test("testStory6_settingsClientIdIsClientIdentifier") {
        val settings = MqttSettings(
            clientId = "abc123",
            host = DEBUG_HOST,
            port = DEBUG_PORT,
            tlsMode = TlsMode.NONE,
        )

        val config = clientFrom(module { single { settings } }).config

        config.clientIdentifier.get().toString() shouldBe "abc123"
    }
})
