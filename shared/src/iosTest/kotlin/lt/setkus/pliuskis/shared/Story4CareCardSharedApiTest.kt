@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.scan.applicationSupportPath
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import kotlin.time.Duration.Companion.seconds

private val careCardSettings = MqttSettings("story4carecard", "localhost", 1883, TlsMode.NONE)

private val TARGET = CareCardTarget("monstera-deliciosa", "Monstera", "Monstera deliciosa", basicCareOnly = false)

private class NoCareCardBrokerTransport : MqttTransport {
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

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithShared(block: suspend TestScope.() -> Unit) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(careCardSettings, NoCareCardBrokerTransport())
        runTest(dispatcher, timeout = 60.seconds, testBody = block)
    } finally {
        stopKoin()
        Dispatchers.resetMain()
    }
}

class Story4CareCardSharedApiTest :
    FunSpec({
        test("testStory4_theFactoryViewModelGoesFromLoadingToAnErrorWithoutASession") {
            runWithShared {
                val store = ViewModelStore()
                val viewModel =
                    ViewModelProvider.create(
                        store,
                        viewModelFactory {
                            addInitializer(
                                CareCardViewModel::class,
                            ) { createCareCardViewModel(TARGET) }
                        },
                    )[CareCardViewModel::class]
                try {
                    viewModel.target shouldBe TARGET
                    viewModel.state.test(timeout = 30.seconds) {
                        awaitItem() shouldBe CareCardState.Loading
                        awaitItem().shouldBeInstanceOf<CareCardState.Error>()
                        cancelAndIgnoreRemainingEvents()
                    }
                } finally {
                    store.clear()
                }
            }
        }

        test("testStory4_removingTheStoredSessionDeletesTheKeptCards") {
            runWithShared {
                val files = NSFileManager.defaultManager
                val session = KoinPlatform.getKoin().get<TokenStore>()
                val folder = "${applicationSupportPath()}/care-cards"
                files.createDirectoryAtPath(folder, true, null, null)
                files.createFileAtPath("$folder/kept.json", null, null) shouldBe true

                runCatching { session.clear() }

                files.contentsOfDirectoryAtPath(folder, null).orEmpty() shouldBe emptyList<Any?>()
            }
        }
    })
