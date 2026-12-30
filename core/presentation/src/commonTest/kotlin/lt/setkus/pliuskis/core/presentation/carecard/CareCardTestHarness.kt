package lt.setkus.pliuskis.core.presentation.carecard

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CareGlance
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.SwitchableConnectivity

internal const val COPY_TIME = 1_000L
internal const val CHECK_TIME = 9_000L

internal val TARGET =
    CareCardTarget(
        speciesId = "calathea-orbifolia",
        commonName = "Round-leaf calathea",
        latinName = "Calathea orbifolia",
        basicCareOnly = true,
    )

internal fun card(
    version: String,
    advice: CareAdvice = CareAdvice.SPECIES,
    latinName: String? = "Goeppertia orbifolia",
    cats: SafetyLevel = SafetyLevel.SAFE,
): CareCard =
    CareCard(
        speciesId = TARGET.speciesId,
        version = version,
        advice = advice,
        cardId = latinName?.lowercase()?.replace(' ', '-'),
        latinName = latinName,
        draftedByAi = latinName != null,
        commonNames = emptyList(),
        safety = CareSafety(cats, SafetyLevel.SAFE, SafetyLevel.UNKNOWN, SafetyScope.SPECIES, null),
        glance = CareGlance(null, null, null, null),
        detail = CareDetail(null, null, null, null, null),
        deep = CareDeep(null, null, null, null),
        sources = emptyList(),
    )

internal fun noConnection(): Throwable = CareCardNetworkException()

internal fun backendFailure(): Throwable = CareCardUnavailableException(503)

internal class ScriptedCareCards(
    var copy: CheckedCareCard? = null,
) : CareCardRepository {
    var running = 0
        private set
    var mostAtOnce = 0
        private set
    val requests = mutableListOf<CompletableDeferred<CareCard>>()

    override suspend fun kept(speciesId: String): CheckedCareCard? = copy

    override suspend fun check(speciesId: String): CheckedCareCard {
        val request = CompletableDeferred<CareCard>().also { requests += it }
        running += 1
        mostAtOnce = maxOf(mostAtOnce, running)
        return try {
            CheckedCareCard(request.await(), CHECK_TIME).also { copy = it }
        } finally {
            running -= 1
        }
    }
}

internal class CareCardHarness(
    val cards: ScriptedCareCards,
    val connectivity: SwitchableConnectivity,
    private val scope: TestScope,
) {
    private val store = ViewModelStore()
    val answers = InMemoryCareCardAnswerStore()
    private val sender =
        CareCardAnswerSender(answers, HeldCareCardAnswerApi(), connectivity, TickingClock(), scope.backgroundScope)
    val states = mutableListOf<CareCardState>()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun open(): CareCardViewModel {
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(CareCardViewModel::class) {
                        CareCardViewModel(
                            TARGET,
                            OpenCareCardUseCase(cards, connectivity),
                            connectivity,
                            answers,
                            sender,
                        )
                    }
                },
            )[CareCardViewModel::class]
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { viewModel.state.toList(states) }
        settle()
        return viewModel
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settle() = scope.testScheduler.runCurrent()

    fun answer(card: CareCard) {
        cards.requests.last().complete(card)
        settle()
    }

    fun fail(failure: Throwable) {
        cards.requests.last().completeExceptionally(failure)
        settle()
    }

    fun setOnline(online: Boolean) {
        connectivity.set(online)
        settle()
    }

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runCareCardTest(
    copy: CareCard? = null,
    online: Boolean = true,
    block: suspend TestScope.(CareCardHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val cards = ScriptedCareCards(copy?.let { CheckedCareCard(it, COPY_TIME) })
            val harness = CareCardHarness(cards, SwitchableConnectivity(online), this)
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
