package lt.setkus.pliuskis.core.presentation.carecard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardUpdate
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

class CareCardViewModel internal constructor(
    val target: CareCardTarget,
    private val openCareCard: BaseUseCase<String, CareCardUpdate>,
    private val connectivity: ScanConnectivity,
) : ViewModel() {
    private val _state = MutableStateFlow<CareCardState>(CareCardState.Loading)

    val state: StateFlow<CareCardState> = _state.asStateFlow()

    private var checkJob: Job? = null

    private var backOnlineDuringCheck = false

    init {
        check()
        viewModelScope.launch {
            connectivity.isOnline
                .distinctUntilChanged()
                .drop(1)
                .filter { it }
                .collect { onBackOnline() }
        }
    }

    fun retry() {
        if (!isChecking() && _state.value.canCheckAgain()) check()
    }

    private fun onBackOnline() {
        if (isChecking()) backOnlineDuringCheck = true else retry()
    }

    private fun isChecking(): Boolean = checkJob?.isActive == true

    private fun check() {
        checkJob =
            viewModelScope.launch {
                do {
                    backOnlineDuringCheck = false
                    _state.update { it.whileChecking() }
                    openCareCard(target.speciesId).collect { result -> _state.update { it.after(result) } }
                } while (backOnlineDuringCheck && _state.value.canCheckAgain())
            }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newCareCardViewModel(
    target: CareCardTarget,
    openCareCard: BaseUseCase<String, CareCardUpdate>,
    connectivity: ScanConnectivity,
): CareCardViewModel = CareCardViewModel(target, openCareCard, connectivity)

private fun CareCardState.canCheckAgain(): Boolean =
    when (this) {
        CareCardState.Loading -> false
        is CareCardState.Content -> freshness == CardFreshness.OFFLINE || freshness == CardFreshness.NOT_CHECKED
        is CareCardState.Error -> true
    }

private fun CareCardState.whileChecking(): CareCardState =
    when (this) {
        is CareCardState.Content -> copy(freshness = CardFreshness.CHECKING)
        else -> CareCardState.Loading
    }

private fun CareCardState.after(result: Either<Throwable, CareCardUpdate>): CareCardState =
    result.fold(
        ifLeft = { failure -> afterFailure(offline = failure is CareCardNetworkException) },
        ifRight = { update ->
            CareCardState.Content(
                card = update.card,
                freshness = if (update.current) CardFreshness.CURRENT else CardFreshness.CHECKING,
                checkedAtMillis = update.checkedAtMillis,
            )
        },
    )

private fun CareCardState.afterFailure(offline: Boolean): CareCardState =
    when (this) {
        is CareCardState.Content -> copy(freshness = if (offline) CardFreshness.OFFLINE else CardFreshness.NOT_CHECKED)
        else -> CareCardState.Error(if (offline) CareCardError.OFFLINE else CareCardError.FAILED)
    }
