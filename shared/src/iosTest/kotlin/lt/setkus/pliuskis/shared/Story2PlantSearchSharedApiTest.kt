package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchState
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchViewModel
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.stopKoin
import platform.Foundation.NSData
import kotlin.time.Duration.Companion.seconds

private val searchSettings =
    MqttSettings(
        clientId = "story2plantsearch",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private class NoSearchBrokerTransport : MqttTransport {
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
private fun runWithSharedPlantSearch(block: suspend TestScope.(PlantSearchViewModel) -> Unit) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    val store = ViewModelStore()
    try {
        initShared(searchSettings, NoSearchBrokerTransport())
        runTest(dispatcher, timeout = 60.seconds) {
            val viewModel =
                ViewModelProvider.create(
                    store,
                    viewModelFactory { addInitializer(PlantSearchViewModel::class) { createPlantSearchViewModel() } },
                )[PlantSearchViewModel::class]
            try {
                block(viewModel)
            } finally {
                store.clear()
            }
        }
    } finally {
        stopKoin()
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class Story2PlantSearchSharedApiTest :
    FunSpec({
        test("testStory2_factoryViewModelFindsMonsteraForATypoOverTheShippedList") {
            runWithSharedPlantSearch { viewModel ->
                viewModel.state.value shouldBe PlantSearchState.Empty

                viewModel.onQueryChange("monstrea")
                var state = viewModel.state.value
                var waitedMillis = 0
                while (state !is PlantSearchState.Suggestions && waitedMillis < 30_000) {
                    testScheduler.advanceUntilIdle()
                    withContext(Dispatchers.Default) { delay(50) }
                    waitedMillis += 50
                    state = viewModel.state.value
                }

                (state as PlantSearchState.Suggestions).rows.first().speciesId shouldBe "monstera-deliciosa"
            }
        }
    })
