package lt.setkus.pliuskis.core.presentation.camera

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val FAILED_SCANS_BEFORE_TIPS = 2

enum class ScanAttemptOutcome {
    IDENTIFIED,
    NO_PLANT_FOUND,
    FAILED,
    OFFLINE,
}

class ScanAttempts {
    private val mutableState = MutableStateFlow(ScanAttemptsState())

    internal val state: StateFlow<ScanAttemptsState> = mutableState.asStateFlow()

    fun record(outcome: ScanAttemptOutcome) {
        mutableState.update { it.after(outcome) }
    }

    internal fun dismissTips() {
        mutableState.update { it.copy(tipsWaiting = false) }
    }
}

internal data class ScanAttemptsState(
    val failedInARow: Int = 0,
    val tipsWaiting: Boolean = false,
    val photoClears: Int = 0,
) {
    fun after(outcome: ScanAttemptOutcome): ScanAttemptsState =
        when (outcome) {
            ScanAttemptOutcome.IDENTIFIED -> ScanAttemptsState(photoClears = photoClears + 1)
            ScanAttemptOutcome.NO_PLANT_FOUND, ScanAttemptOutcome.FAILED -> failed()
            ScanAttemptOutcome.OFFLINE -> this
        }

    private fun failed(): ScanAttemptsState {
        val count = failedInARow + 1
        return ScanAttemptsState(
            failedInARow = count,
            tipsWaiting = count >= FAILED_SCANS_BEFORE_TIPS,
            photoClears = photoClears + 1,
        )
    }
}
