package lt.setkus.pliuskis.core.scan

import kotlinx.coroutines.flow.StateFlow

interface PhotoTrainingChoice {
    val allowed: StateFlow<Boolean>

    fun set(allowed: Boolean)
}
