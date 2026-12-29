package lt.setkus.pliuskis.data.scan

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

class InMemoryPhotoTrainingChoice(
    initial: Boolean = false,
) : PhotoTrainingChoice {
    private val state = MutableStateFlow(initial)

    override val allowed: StateFlow<Boolean> = state

    override fun set(allowed: Boolean) {
        state.value = allowed
    }
}

internal fun checkAFreshInstallIsOff(open: () -> PhotoTrainingChoice) {
    open().allowed.value shouldBe false
}

internal fun checkTheChoiceSurvivesANewInstance(open: () -> PhotoTrainingChoice) {
    open().set(true)
    open().allowed.value shouldBe true

    open().set(false)
    open().allowed.value shouldBe false
}

internal suspend fun checkTheChoiceEmitsWithoutARestart(open: () -> PhotoTrainingChoice) {
    val choice = open()
    choice.allowed.test {
        awaitItem() shouldBe false
        choice.set(true)
        awaitItem() shouldBe true
        cancelAndIgnoreRemainingEvents()
    }
}
