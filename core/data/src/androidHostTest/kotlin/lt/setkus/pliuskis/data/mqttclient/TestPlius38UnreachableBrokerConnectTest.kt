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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val JUST_BEFORE_TIMEOUT_MILLIS = 9_900L
private const val PAST_TIMEOUT_MILLIS = 10_200L
private const val ATTEMPT_FINISHES_AFTER_MILLIS = 3_000L
private const val SECOND_CALL_LIMIT_MILLIS = 10_000L
private const val CONNECT_START_WAIT_SECONDS = 5L

private class UnreachableBrokerClient(
    initialState: MqttClientState,
    private val connAck: Mqtt3ConnAck?,
    private val stateAfterConnect: MqttClientState,
) : Mqtt3Client {
    @Volatile
    var currentState = initialState

    @Volatile
    var connectCalls = 0
        private set

    private val connectStarted = CountDownLatch(1)

    private val brokerAnswers = CountDownLatch(1)

    private val blocking = mockk<Mqtt3BlockingClient>(relaxed = true)

    init {
        every { blocking.connect() } answers {
            connectCalls++
            currentState = stateAfterConnect
            connectStarted.countDown()
            connAck ?: run {
                brokerAnswers.await()
                error("the broker never answered")
            }
        }
    }

    fun awaitConnectStarted() {
        connectStarted.await(CONNECT_START_WAIT_SECONDS, TimeUnit.SECONDS).shouldBeTrue()
    }

    fun stopConnecting() = brokerAnswers.countDown()

    override fun getState(): MqttClientState = currentState

    override fun toBlocking(): Mqtt3BlockingClient = blocking

    override fun toAsync(): Mqtt3AsyncClient = error("the connect must use the blocking client")

    override fun toRx(): Mqtt3RxClient = error("the connect must use the blocking client")

    override fun getConfig(): Mqtt3ClientConfig = error("config is not used by the connect path")
}

private fun connAck(code: Mqtt3ConnAckReturnCode): Mqtt3ConnAck {
    val ack = mockk<Mqtt3ConnAck>()
    every { ack.returnCode } returns code
    return ack
}

@OptIn(ExperimentalCoroutinesApi::class)
class TestPlius38UnreachableBrokerConnectTest :
    FunSpec({

        test("plius38_GIVEN a broker that never answers WHEN connecting THEN FAILED only after the 10 s limit") {
            val client =
                UnreachableBrokerClient(MqttClientState.DISCONNECTED, null, MqttClientState.CONNECTING_RECONNECT)
            try {
                runTest {
                    var result: MqttConnectionState? = null
                    val call = async { result = HiveMqttClientManager(client).connect() }
                    runCurrent()
                    client.awaitConnectStarted()

                    advanceTimeBy(JUST_BEFORE_TIMEOUT_MILLIS)
                    runCurrent()
                    call.isCompleted.shouldBeFalse()

                    advanceTimeBy(PAST_TIMEOUT_MILLIS - JUST_BEFORE_TIMEOUT_MILLIS)
                    runCurrent()
                    call.isCompleted.shouldBeTrue()
                    result shouldBe MqttConnectionState.FAILED
                    client.connectCalls shouldBe 1
                }
            } finally {
                client.stopConnecting()
            }
        }

        listOf(
            MqttClientState.CONNECTING,
            MqttClientState.CONNECTING_RECONNECT,
            MqttClientState.DISCONNECTED_RECONNECT,
        ).forEach { backgroundState ->
            test("plius38_GIVEN a first connect still running as $backgroundState WHEN reconnecting THEN one CONNECT") {
                val client = UnreachableBrokerClient(MqttClientState.DISCONNECTED, null, backgroundState)
                try {
                    runTest {
                        val manager = HiveMqttClientManager(client)

                        val first = async { manager.connect() }
                        runCurrent()
                        client.awaitConnectStarted()
                        advanceTimeBy(PAST_TIMEOUT_MILLIS)
                        runCurrent()
                        first.await() shouldBe MqttConnectionState.FAILED

                        val startedAt = currentTime
                        val second = async { manager.connect() }
                        val connectsLater =
                            async {
                                delay(ATTEMPT_FINISHES_AFTER_MILLIS)
                                client.currentState = MqttClientState.CONNECTED
                            }
                        second.await() shouldBe MqttConnectionState.CONNECTED
                        connectsLater.await()
                        (currentTime - startedAt) shouldBeLessThan SECOND_CALL_LIMIT_MILLIS
                        client.connectCalls shouldBe 1
                    }
                } finally {
                    client.stopConnecting()
                }
            }
        }

        test("plius38_GIVEN a SUCCESS CONNACK at once WHEN connecting THEN CONNECTED") {
            runTest {
                val client =
                    UnreachableBrokerClient(
                        MqttClientState.DISCONNECTED,
                        connAck(Mqtt3ConnAckReturnCode.SUCCESS),
                        MqttClientState.CONNECTED,
                    )

                val manager = HiveMqttClientManager(client, connectDispatcher = UnconfinedTestDispatcher(testScheduler))

                manager.connect() shouldBe MqttConnectionState.CONNECTED
                client.connectCalls shouldBe 1
            }
        }

        Mqtt3ConnAckReturnCode.entries.filter { it != Mqtt3ConnAckReturnCode.SUCCESS }.forEach { code ->
            test("plius38_GIVEN a $code CONNACK WHEN connecting THEN FAILED at once") {
                runTest {
                    val client =
                        UnreachableBrokerClient(
                            MqttClientState.DISCONNECTED,
                            connAck(code),
                            MqttClientState.DISCONNECTED,
                        )

                    val manager =
                        HiveMqttClientManager(client, connectDispatcher = UnconfinedTestDispatcher(testScheduler))

                    manager.connect() shouldBe MqttConnectionState.FAILED
                    currentTime shouldBe 0L
                }
            }
        }
    })
