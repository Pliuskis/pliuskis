package lt.setkus.pliuskis.data.mqttclient

import co.touchlab.kermit.Logger
import com.hivemq.client.mqtt.MqttClientState
import com.hivemq.client.mqtt.datatypes.MqttQos.AT_LEAST_ONCE
import com.hivemq.client.mqtt.exceptions.MqttClientStateException
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAck
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAckReturnCode
import com.hivemq.client.mqtt.mqtt3.message.publish.Mqtt3Publish
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeoutOrNull
import lt.setkus.pliuskis.data.IotManager
import java.nio.charset.Charset
import kotlin.jvm.optionals.getOrNull

private const val PENDING_CONNECTION_TIMEOUT_MILLIS = 10_000L
private const val PENDING_CONNECTION_POLL_MILLIS = 100L

class HiveMqttClientManager(
    private val client: Mqtt3Client,
    private val pendingConnectionTimeoutMillis: Long = PENDING_CONNECTION_TIMEOUT_MILLIS,
    private val pendingConnectionPollMillis: Long = PENDING_CONNECTION_POLL_MILLIS,
    connectDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : IotManager {
    private val log = Logger.withTag("HiveMqttClientManager")

    private val connectScope = CoroutineScope(SupervisorJob() + connectDispatcher)

    /** The number of open [subscribe] flows per topic filter. Guarded by itself. */
    private val openFlows = mutableMapOf<String, Int>()

    private fun mapMqtt3ConnAckCode(conn: Mqtt3ConnAck): MqttConnectionState =
        when (conn.returnCode) {
            Mqtt3ConnAckReturnCode.SUCCESS -> MqttConnectionState.CONNECTED
            else -> MqttConnectionState.FAILED
        }

    /**
     * Connects a disconnected client. A client that is already connecting or reconnecting is not
     * connected yet: wait for that attempt (HiveMQ throws [MqttClientStateException] on a second
     * connect) and report [MqttConnectionState.FAILED] if it doesn't succeed in time.
     */
    override suspend fun connect(): MqttConnectionState {
        val state =
            when (client.state) {
                MqttClientState.DISCONNECTED -> connectDisconnected()
                MqttClientState.CONNECTED -> MqttConnectionState.CONNECTED
                else -> awaitPendingConnection()
            }
        return state
    }

    private suspend fun connectDisconnected(): MqttConnectionState {
        val state =
            try {
                val attempt = connectScope.async { client.toBlocking().connect() }
                val connAck = withTimeoutOrNull(pendingConnectionTimeoutMillis) { attempt.await() }
                if (connAck != null) mapMqtt3ConnAckCode(connAck) else MqttConnectionState.FAILED
            } catch (alreadyConnecting: MqttClientStateException) {
                log.d("MQTT client is already connecting", alreadyConnecting)
                awaitPendingConnection()
            }
        return state
    }

    /**
     * Waits for an attempt someone else started (a first connect or HiveMQ's automatic reconnect). It only reads the
     * client state, suspending between reads, so the caller's thread is never blocked.
     */
    private suspend fun awaitPendingConnection(): MqttConnectionState {
        val connected =
            withTimeoutOrNull(pendingConnectionTimeoutMillis) {
                while (!client.state.isConnected) {
                    delay(pendingConnectionPollMillis)
                }
            }
        return if (connected != null) MqttConnectionState.CONNECTED else MqttConnectionState.FAILED
    }

    /** The client is always built with an identifier (the per-install ID), so it is never absent. */
    override fun getClientId(): String {
        val clientId = client.config.clientIdentifier.getOrNull()
        return checkNotNull(clientId) { "The MQTT client was built without a client identifier" }.toString()
    }

    override suspend fun publishString(
        message: String,
        topic: String,
    ) {
        client
            .toAsync()
            .publishWith()
            .topic(topic)
            .payload(message.toByteArray(Charset.defaultCharset()))
            .qos(AT_LEAST_ONCE)
            .send()
            .await()
    }

    /**
     * Subscribes to [topic] with QoS 1 for as long as the flow is collected. When the collector goes away, the client
     * sends UNSUBSCRIBE only if no other open flow uses the same filter, as on iOS: an MQTT subscription belongs to the
     * connection, not to one flow, so the UNSUBSCRIBE would also stop the other flow, and HiveMQ would not subscribe to
     * the filter again after its next reconnect. The SUBSCRIBE and UNSUBSCRIBE are queued under the same lock as the
     * count, so they reach the broker in the order the count changed.
     */
    override fun subscribe(topic: String): Flow<IotMessage> =
        callbackFlow {
            val listener: (Mqtt3Publish) -> Unit = { result: Mqtt3Publish ->
                val payload = result.payloadAsBytes.toString(Charset.defaultCharset())
                trySend(IotMessage(result.topic.toString(), payload))
            }

            synchronized(openFlows) {
                openFlows[topic] = (openFlows[topic] ?: 0) + 1
                client
                    .toAsync()
                    .subscribeWith()
                    .topicFilter(topic)
                    .qos(AT_LEAST_ONCE)
                    .callback(listener)
                    .send()
            }

            awaitClose {
                synchronized(openFlows) {
                    val stillOpen = (openFlows[topic] ?: 1) - 1
                    if (stillOpen > 0) {
                        openFlows[topic] = stillOpen
                    } else {
                        openFlows.remove(topic)
                        client
                            .toAsync()
                            .unsubscribeWith()
                            .topicFilter(topic)
                            .send()
                    }
                }
            }
        }

    /**
     * The reconnects reported by the [ReconnectListener] that [createMqttClient] adds to the client. A client built
     * without it (a test double) never reports a reconnect. The configuration is read here, not on construction, so
     * a test double without a configuration still works for the other calls.
     */
    override fun reconnects(): Flow<Unit> {
        val listener =
            client.config.connectedListeners
                .filterIsInstance<ReconnectListener>()
                .firstOrNull()
        return listener?.reconnects ?: emptyFlow()
    }
}
