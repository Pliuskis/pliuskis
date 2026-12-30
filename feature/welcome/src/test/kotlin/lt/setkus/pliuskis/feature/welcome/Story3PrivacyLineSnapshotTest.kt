package lt.setkus.pliuskis.feature.welcome

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Rule
import org.junit.Test

class Story3PrivacyLineSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snapshot(
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = darkTheme) {
                PliuskisBackground { content() }
            }
        }
    }

    @Test
    fun testStory3_homePrivacyLineLight() {
        snapshot(darkTheme = false) { WelcomeScreen(onScanPlant = {}) }
    }

    @Test
    fun testStory3_homePrivacyLineDark() {
        snapshot(darkTheme = true) { WelcomeScreen(onScanPlant = {}) }
    }

    @Test
    fun testStory3_explainerPrivacyLineLight() {
        snapshot(darkTheme = false) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }

    @Test
    fun testStory3_explainerPrivacyLineDark() {
        snapshot(darkTheme = true) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }
}

class Story3PrivacyLineLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(fontScale = 2f))

    @Test
    fun testStory3_homePrivacyLineFontScale200() {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) { PliuskisBackground { WelcomeScreen(onScanPlant = {}) } }
        }
    }
}
