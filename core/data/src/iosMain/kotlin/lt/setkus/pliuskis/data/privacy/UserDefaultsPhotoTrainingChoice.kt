package lt.setkus.pliuskis.data.privacy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import platform.Foundation.NSUserDefaults

private const val ALLOWED_KEY = "lt.setkus.pliuskis.privacy.photoTraining"

class UserDefaultsPhotoTrainingChoice(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults,
) : PhotoTrainingChoice {
    private val state = MutableStateFlow(defaults.boolForKey(ALLOWED_KEY))

    override val allowed: StateFlow<Boolean> = state.asStateFlow()

    override fun set(allowed: Boolean) {
        defaults.setBool(allowed, forKey = ALLOWED_KEY)
        state.value = allowed
    }
}
