package lt.setkus.pliuskis.data.mqttclient

import com.hivemq.client.mqtt.MqttClientState
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient
import com.hivemq.client.mqtt.mqtt3.Mqtt3BlockingClient
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client
import com.hivemq.client.mqtt.mqtt3.Mqtt3ClientConfig
import com.hivemq.client.mqtt.mqtt3.Mqtt3RxClient
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAck
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAckReturnCode
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.util.concurrent.CompletableFuture

private const val JUST_BEFORE_TIMEOUT_MILLIS = 9_900L
private const val PAST_TIMEOUT_MILLIS = 10_200L
private const val ATTEMPT_FINISHES_AFTER_MILLIS = 3_000L
private const val SECOND_CALL_LIMIT_MILLIS = 10_000L
private const val FIRST_CALL_LIMIT_MILLIS = 10_000L

private class UnreachableBrokerClient(
    var currentState: MqttClientState,
    private val connectResult: CompletableFuture<Mqtt3ConnAck>,
    private val stateAfterConnect: MqttClientState
) : Mqtt3Client {
    var connectCalls = 0
        private set

    private val async = mockk<Mqtt3AsyncClient>(relaxed = true)

    init {
        every { async.connect() } answers {
            connectCalls++
            currentState = stateAfterConnect
            connectResult
        }
    }

    override fun getState(): MqttClientState = currentState

    override fun toAsync(): Mqtt3AsyncClient = async

    override fun toBlocking(): Mqtt3BlockingClient = error("the connect must use the async client")

    override fun toRx(): Mqtt3RxClient = error("the connect must use the async client")

    override fun getConfig(): Mqtt3ClientConfig = error("config is not used by the connect path")
}

private fun connAck(code: Mqtt3ConnAckReturnCode): Mqtt3ConnAck {
    val ack = mockk<Mqtt3ConnAck>()
    every { ack.returnCode } returns code
    return ack
}

@OptIn(ExperimentalCoroutinesApi::class)
class TestPlius38UnreachableBrokerConnectTest : FunSpec({

    // AC1
    test("plius38_GIVEN a broker that never answers WHEN connecting THEN FAILED only after the 10 s limit") {
        runTest {
            val client = UnreachableBrokerClient(
                MqttClientState.DISCONNECTED,
                CompletableFuture(),
                MqttClientState.CONNECTING_RECONNECT
            )
            var result: MqttConnectionState? = null
            val call = async { result = HiveMqttClientManager(client).connect() }

            advanceTimeBy(JUST_BEFORE_TIMEOUT_MILLIS)
            runCurrent()
            call.isCompleted.shouldBeFalse()

            advanceTimeBy(PAST_TIMEOUT_MILLIS - JUST_BEFORE_TIMEOUT_MILLIS)
            runCurrent()
            call.isCompleted.shouldBeTrue()
            result shouldBe MqttConnectionState.FAILED
            currentTime shouldBeLessThan PAST_TIMEOUT_MILLIS + 1
        }
    }

    // AC2
    listOf(
        MqttClientState.CONNECTING,
        MqttClientState.CONNECTING_RECONNECT,
        MqttClientState.DISCONNECTED_RECONNECT
    ).forEach { backgroundState ->
        test("plius38_GIVEN a failed first connect still running as $backgroundState WHEN connecting again THEN waits, one CONNECT") {
            runTest {
                val client = UnreachableBrokerClient(MqttClientState.DISCONNECTED, CompletableFuture(), backgroundState)
                val manager = HiveMqttClientManager(client)

                val first = async { manager.connect() }
                advanceTimeBy(FIRST_CALL_LIMIT_MILLIS + 200)
                runCurrent()
                first.await() shouldBe MqttConnectionState.FAILED

                val startedAt = currentTime
                val second = async { manager.connect() }
                val connectsLater = async {
                    delay(ATTEMPT_FINISHES_AFTER_MILLIS)
                    client.currentState = MqttClientState.CONNECTED
                }
                second.await() shouldBe MqttConnectionState.CONNECTED
                connectsLater.await()
                (currentTime - startedAt) shouldBeLessThan SECOND_CALL_LIMIT_MILLIS
                client.connectCalls shouldBe 1
            }
        }
    }

    // AC3
    test("plius38_GIVEN a SUCCESS CONNACK at once WHEN connecting THEN CONNECTED") {
        runTest {
            val client = UnreachableBrokerClient(
                MqttClientState.DISCONNECTED,
                CompletableFuture.completedFuture(connAck(Mqtt3ConnAckReturnCode.SUCCESS)),
                MqttClientState.CONNECTED
            )

            HiveMqttClientManager(client).connect() shouldBe MqttConnectionState.CONNECTED
            client.connectCalls shouldBe 1
        }
    }

    Mqtt3ConnAckReturnCode.entries.filter { it != Mqtt3ConnAckReturnCode.SUCCESS }.forEach { code ->
        test("plius38_GIVEN a $code CONNACK WHEN connecting THEN FAILED at once") {
            runTest {
                val client = UnreachableBrokerClient(
                    MqttClientState.DISCONNECTED,
                    CompletableFuture.completedFuture(connAck(code)),
                    MqttClientState.DISCONNECTED
                )

                HiveMqttClientManager(client).connect() shouldBe MqttConnectionState.FAILED
                currentTime shouldBe 0L
            }
        }
    }
})
