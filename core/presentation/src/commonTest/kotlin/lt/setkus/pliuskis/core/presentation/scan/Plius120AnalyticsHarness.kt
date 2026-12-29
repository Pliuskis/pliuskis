@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.AnalyticsEvent
import lt.setkus.pliuskis.core.analytics.AnalyticsTracker
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.analytics.ConsentGatedAnalyticsTracker
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase

internal data class SentEvent(
    val name: String,
    val params: Map<String, Any>,
)

internal class RecordingSink : AnalyticsTracker {
    val sent = mutableListOf<SentEvent>()

    override fun track(event: AnalyticsEvent) {
        sent += SentEvent(event.name, event.params)
    }

    fun named(name: String): List<SentEvent> = sent.filter { it.name == name }
}

internal class FakeAnalyticsConsent(
    initial: ConsentAnswer,
) : AnalyticsConsent {
    private val state = MutableStateFlow(initial)

    override val answer: StateFlow<ConsentAnswer> = state

    override fun set(answer: ConsentAnswer) {
        state.value = answer
    }
}

internal class AnalyticsHarness(
    val repository: FakeScanRepository,
    val consent: FakeAnalyticsConsent,
    private val scope: TestScope,
) {
    val sink = RecordingSink()
    val keptScans = InMemoryKeptScanStore()

    private val store = ViewModelStore()
    private var created = 0

    @OptIn(ExperimentalCoroutinesApi::class)
    fun viewModel(): ScanViewModel {
        created += 1
        return ViewModelProvider.create(
            store,
            viewModelFactory {
                addInitializer(ScanViewModel::class) {
                    ScanViewModel(
                        identifyPlant = IdentifyPlantUseCase(repository),
                        scanAttempts = ScanAttempts(),
                        keptScans = keptScans,
                        connectivity = SwitchableConnectivity(online = true),
                        clock = ScanClock { KEPT_AT_MILLIS },
                        sendWrongPlantReport = SendWrongPlantReportUseCase(NoopReportSender),
                        analytics = ConsentGatedAnalyticsTracker(consent, sink),
                    )
                }
            },
        )["analyticsHarness$created", ScanViewModel::class]
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settle() = scope.testScheduler.advanceUntilIdle()

    suspend fun keepReady(result: ScanResult) {
        val scan = keptScans.add(listOf(PHOTO_1, PHOTO_2), KEPT_AT_MILLIS)
        keptScans.markReady(scan.id, KeptScanOutcome.Answer(result))
    }

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runAnalyticsTest(
    consent: ConsentAnswer = ConsentAnswer.GRANTED,
    repository: FakeScanRepository = FakeScanRepository(),
    block: suspend TestScope.(AnalyticsHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness = AnalyticsHarness(repository, FakeAnalyticsConsent(consent), this)
            try {
                block(harness)
            } finally {
                harness.clear()
            }
        }
    } finally {
        Dispatchers.resetMain()
    }
}

internal fun AnalyticsHarness.answering(result: ScanResult): ScanViewModel {
    repository.onIdentify = { photosSent ->
        photosSent()
        result
    }
    return viewModel()
}

internal fun resultWithFirstScore(score: Double): ScanResult =
    identified(
        MONSTERA.copy(score = score),
        MINI_MONSTERA.copy(score = 0.04),
        SPLIT_LEAF.copy(score = 0.02),
    )

internal fun ScanCandidate.identifiers(): List<String> = listOfNotNull(speciesId, latinName, commonName)
