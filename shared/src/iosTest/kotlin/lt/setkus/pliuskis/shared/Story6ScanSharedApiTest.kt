package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.stopKoin
import platform.Foundation.NSData
import kotlin.time.Duration.Companion.seconds

private val scanSettings =
    MqttSettings(
        clientId = "story6scan",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private val SWIFT_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

private class NoScanBrokerTransport : MqttTransport {
    override var listener: MqttTransportListener? = null

    override fun connect(
        host: String,
        port: Int,
        clientId: String,
    ) {
        listener?.onDisconnected()
    }

    override fun disconnect() = Unit

    override fun subscribe(topicFilter: String) = Unit

    override fun unsubscribe(topicFilter: String) = Unit

    override fun publish(
        topic: String,
        payload: NSData,
    ): Int = -1
}

private class ScanSharedHarness {
    private val store = ViewModelStore()

    fun scanViewModel(): ScanViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory { addInitializer(ScanViewModel::class) { createScanViewModel() } },
        )[ScanViewModel::class]

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithSharedScan(block: suspend TestScope.(ScanSharedHarness) -> Unit) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(scanSettings, NoScanBrokerTransport())
        runTest(dispatcher, timeout = 60.seconds) {
            val harness = ScanSharedHarness()
            try {
                block(harness)
            } finally {
                harness.clear()
            }
        }
    } finally {
        stopKoin()
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class Story6ScanSharedApiTest :
    FunSpec({
        test("testStory6_scanViewModelFromFactoryStartsCapturing") {
            runWithSharedScan { harness ->
                harness.scanViewModel().state.value shouldBe ScanState.Capturing
            }
        }

        test("testStory6_scanWithoutAReachableScanApiEndsOfflineOrInError") {
            runWithSharedScan { harness ->
                val viewModel = harness.scanViewModel()

                viewModel.state.test(timeout = 30.seconds) {
                    awaitItem() shouldBe ScanState.Capturing
                    viewModel.scan(listOf(SWIFT_PHOTO))
                    var state = awaitItem()
                    while (state is ScanState.Analysing) state = awaitItem()
                    (state is ScanState.Kept || state is ScanState.Error).shouldBeTrue()
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }
    })
