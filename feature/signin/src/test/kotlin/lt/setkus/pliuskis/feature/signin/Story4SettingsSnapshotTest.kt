package lt.setkus.pliuskis.feature.signin

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import org.junit.Rule
import org.junit.Test

private class FixedPhotoTraining(
    allowedNow: Boolean,
) : PhotoTrainingChoice {
    override val allowed: StateFlow<Boolean> = MutableStateFlow(allowedNow)

    override fun set(allowed: Boolean) = Unit
}

class Story4SettingsSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snapshot(
        allowed: Boolean,
        darkTheme: Boolean,
    ) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = darkTheme) {
                PliuskisBackground { SettingsScreen(photoTraining = FixedPhotoTraining(allowed), onBack = {}) }
            }
        }
    }

    @Test
    fun testStory4_settingsSwitchOffLight() {
        snapshot(allowed = false, darkTheme = false)
    }

    @Test
    fun testStory4_settingsSwitchOffDark() {
        snapshot(allowed = false, darkTheme = true)
    }

    @Test
    fun testStory4_settingsSwitchOnLight() {
        snapshot(allowed = true, darkTheme = false)
    }

    @Test
    fun testStory4_settingsSwitchOnDark() {
        snapshot(allowed = true, darkTheme = true)
    }
}

class Story4SettingsLargeFontSnapshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1440, fontScale = 2f))

    @Test
    fun testStory4_settingsFontScale200() {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground { SettingsScreen(photoTraining = FixedPhotoTraining(false), onBack = {}) }
            }
        }
    }
}
