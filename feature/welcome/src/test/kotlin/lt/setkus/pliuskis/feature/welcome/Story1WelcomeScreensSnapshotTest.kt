package lt.setkus.pliuskis.feature.welcome

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Rule
import org.junit.Test

class Story1WelcomeScreensSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snapshot(darkTheme: Boolean, content: @Composable () -> Unit) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = darkTheme) {
                PliuskisBackground { content() }
            }
        }
    }

    @Test
    fun testStory1_welcomeLight() {
        snapshot(darkTheme = false) { WelcomeScreen(onScanPlant = {}, onSignIn = {}) }
    }

    @Test
    fun testStory1_welcomeDark() {
        snapshot(darkTheme = true) { WelcomeScreen(onScanPlant = {}, onSignIn = {}) }
    }

    @Test
    fun testStory1_cameraExplainerLight() {
        snapshot(darkTheme = false) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }

    @Test
    fun testStory1_cameraExplainerDark() {
        snapshot(darkTheme = true) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }

    @Test
    fun testStory1_cameraDeniedLight() {
        snapshot(darkTheme = false) {
            CameraDeniedScreen(onChooseFromGallery = {}, onOpenSettings = {}, onBack = {})
        }
    }

    @Test
    fun testStory1_cameraDeniedDark() {
        snapshot(darkTheme = true) {
            CameraDeniedScreen(onChooseFromGallery = {}, onOpenSettings = {}, onBack = {})
        }
    }
}
