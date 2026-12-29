package lt.setkus.pliuskis.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

internal class InMemoryPhotoTrainingChoice(
    initial: Boolean,
) : PhotoTrainingChoice {
    private val state = MutableStateFlow(initial)

    override val allowed: StateFlow<Boolean> = state

    override fun set(allowed: Boolean) {
        state.value = allowed
    }
}
