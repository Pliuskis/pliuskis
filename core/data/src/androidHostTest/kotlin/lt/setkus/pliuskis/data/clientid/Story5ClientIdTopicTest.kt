package lt.setkus.pliuskis.data.clientid

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import lt.setkus.pliuskis.data.mqttclient.HiveMqttClientManager
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.mqttclient.createMqttClient
import lt.setkus.pliuskis.data.systemstate.SubscribeSystemStatusTopic
import lt.setkus.pliuskis.data.wire.RecordingIotManager

/** The debug client (local broker, no TLS) that the debug build creates for [clientId]. */
private fun debugClient(clientId: String) = createMqttClient(MqttSettings(clientId, "10.0.2.2", 1883, TlsMode.NONE))

/**
 * STORY-5 AC22-AC23: the stored client ID is the identifier of the HiveMQ client, so `IotManager.getClientId()`
 * returns it, and it is the applicationId in the status topic `application/{clientId}/{deviceId}/status`.
 *
 * The chain under test: [ClientIdStore] -> [ClientIdProvider] -> [createMqttClient] -> [HiveMqttClientManager].
 * Building the HiveMQ client does not connect, so no broker is needed.
 */
class Story5ClientIdTopicTest :
    FunSpec({

        test("testStory5_iotManagerReturnsStoredClientId") {
            val clientId = ClientIdProvider(InMemoryClientIdStore("abc123")).clientId()

            val manager = HiveMqttClientManager(debugClient(clientId))

            manager.getClientId() shouldBe "abc123"
        }

        test("testStory5_iotManagerReturnsClientIdStoredOnFirstLaunch") {
            val store = InMemoryClientIdStore()
            val clientId = ClientIdProvider(store).clientId()

            val manager = HiveMqttClientManager(debugClient(clientId))

            manager.getClientId() shouldBe store.stored
        }

        test("testStory5_statusSubscriptionUsesStoredClientId") {
            val clientId = ClientIdProvider(InMemoryClientIdStore("abc123")).clientId()
            val appClientId = HiveMqttClientManager(debugClient(clientId)).getClientId()
            val recorder = RecordingIotManager(appClientId)

            SubscribeSystemStatusTopic(recorder).subscribeState("pico-1").toList()

            recorder.subscribed shouldBe listOf("application/abc123/pico-1/status")
        }
    })
