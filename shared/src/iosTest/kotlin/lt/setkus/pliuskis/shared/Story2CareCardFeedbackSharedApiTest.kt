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
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CareGlance
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.stopKoin
import platform.Foundation.NSData
import kotlin.time.Duration.Companion.seconds

private val feedbackSettings = MqttSettings("story2carecardfeedback", "localhost", 1883, TlsMode.NONE)

private val TARGET = CareCardTarget("monstera-deliciosa", "Monstera", "Monstera deliciosa", basicCareOnly = false)

private val ALL_ASKING = CareSection.entries.associateWith { CareFeedbackStep.ASKING }

private class NoFeedbackBrokerTransport : MqttTransport {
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

private fun monsteraCard(version: String): CareCard =
    CareCard(
        speciesId = TARGET.speciesId,
        version = version,
        advice = CareAdvice.SPECIES,
        cardId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        draftedByAi = true,
        commonNames = emptyList(),
        safety = CareSafety(SafetyLevel.SAFE, SafetyLevel.SAFE, SafetyLevel.UNKNOWN, SafetyScope.SPECIES, null),
        glance = CareGlance(null, null, null, null),
        detail = CareDetail(null, null, null, null, null),
        deep = CareDeep(null, null, null, null),
        sources = emptyList(),
    )

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithShared(block: suspend TestScope.() -> Unit) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(feedbackSettings, NoFeedbackBrokerTransport())
        runTest(dispatcher, timeout = 60.seconds, testBody = block)
    } finally {
        stopKoin()
        Dispatchers.resetMain()
    }
}

class Story2CareCardFeedbackSharedApiTest :
    FunSpec({
        test("testStory2_theFactoryViewModelExposesAnEmptyFeedbackStateWithoutACard") {
            runWithShared {
                val store = ViewModelStore()
                val viewModel =
                    ViewModelProvider.create(
                        store,
                        viewModelFactory {
                            addInitializer(CareCardViewModel::class) { createCareCardViewModel(TARGET) }
                        },
                    )[CareCardViewModel::class]
                try {
                    viewModel.feedback.test(timeout = 30.seconds) {
                        awaitItem() shouldBe emptyMap()
                        cancelAndIgnoreRemainingEvents()
                    }
                    viewModel.state.test(timeout = 30.seconds) {
                        var latest = awaitItem()
                        while (latest !is CareCardState.Error) latest = awaitItem()
                        cancelAndIgnoreRemainingEvents()
                    }
                    viewModel.feedback.value shouldBe emptyMap()
                    viewModel.answerYes(CareSection.WATER)
                    viewModel.feedback.value shouldBe emptyMap()
                } finally {
                    store.clear()
                }
            }
        }

        test("testStory2_aScriptedCardAsksEachSectionAndTheActionsMoveTheState") {
            runWithShared {
                val cards = ScriptedCareCards(online = true) {}
                cards.keep(monsteraCard("7"))
                cards.answer(listOf(monsteraCard("7")))
                val store = ViewModelStore()
                val viewModel =
                    ViewModelProvider.create(
                        store,
                        viewModelFactory {
                            addInitializer(CareCardViewModel::class) { cards.createViewModel(TARGET) }
                        },
                    )[CareCardViewModel::class]
                try {
                    viewModel.feedback.test(timeout = 30.seconds) {
                        var latest = awaitItem()
                        while (latest != ALL_ASKING) latest = awaitItem()

                        viewModel.answerNo(CareSection.WATER)
                        latest = awaitItem()
                        latest[CareSection.WATER] shouldBe CareFeedbackStep.REASON

                        viewModel.skipReason(CareSection.WATER)
                        latest = awaitItem()
                        latest[CareSection.WATER] shouldBe CareFeedbackStep.THANKED

                        viewModel.answerYes(CareSection.EASE)
                        latest = awaitItem()
                        latest[CareSection.EASE] shouldBe CareFeedbackStep.THANKED
                        latest[CareSection.PLACEMENT] shouldBe CareFeedbackStep.ASKING
                        viewModel.answerNo(CareSection.PLACEMENT)
                        latest = awaitItem()
                        latest[CareSection.PLACEMENT] shouldBe CareFeedbackStep.REASON

                        viewModel.answerNo(CareSection.WHAT_IT_IS)
                        expectNoEvents()

                        viewModel.sendReason(
                            CareSection.PLACEMENT,
                            CareReasonCode.DOESNT_FIT_MY_HOME,
                            "My flat is cold in winter",
                        )
                        latest = awaitItem()
                        latest[CareSection.PLACEMENT] shouldBe CareFeedbackStep.THANKED

                        viewModel.answerNo(CareSection.WHAT_IT_IS)
                        latest = awaitItem()
                        latest[CareSection.WHAT_IT_IS] shouldBe CareFeedbackStep.REASON

                        viewModel.sendReason(CareSection.WHAT_IT_IS, null, "Too wordy")
                        latest = awaitItem()
                        latest[CareSection.WHAT_IT_IS] shouldBe CareFeedbackStep.THANKED
                        cancelAndIgnoreRemainingEvents()
                    }
                    cards.lastFeedback.test(timeout = 30.seconds) {
                        var latest = awaitItem()
                        while (!latest.contains("Too wordy")) latest = awaitItem()
                        latest.contains("doesnt_fit_my_home") shouldBe false
                        cancelAndIgnoreRemainingEvents()
                    }
                    viewModel.state.value.shouldBeInstanceOf<CareCardState.Content>()
                } finally {
                    store.clear()
                }
            }
        }
    })
