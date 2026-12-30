package lt.setkus.pliuskis.shared

import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

class PhotoTrainingSetting internal constructor(
    private val choice: PhotoTrainingChoice,
) {
    val allowed: StateFlow<Boolean> = choice.allowed

    fun set(allowed: Boolean) {
        choice.set(allowed)
    }
}
