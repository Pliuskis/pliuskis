package lt.setkus.pliuskis.feature.welcome

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Rule
import org.junit.Test

/**
 * STORY-1 (first_launch_scan, PLIUS-93), AC1, AC3, AC5: screenshots of the welcome, camera explainer and camera
 * denied screens on the app canvas, light and dark, on a phone the size of the Figma frames.
 * Record with `./gradlew feature:welcome:recordPaparazziDebug`, verify with `verifyPaparazziDebug`. The new goldens
 * are listed for review in the pull request.
 */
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

    // AC1
    @Test
    fun testStory1_welcomeLight() {
        snapshot(darkTheme = false) { WelcomeScreen(onScanPlant = {}, onSignIn = {}) }
    }

    // AC1
    @Test
    fun testStory1_welcomeDark() {
        snapshot(darkTheme = true) { WelcomeScreen(onScanPlant = {}, onSignIn = {}) }
    }

    // AC3
    @Test
    fun testStory1_cameraExplainerLight() {
        snapshot(darkTheme = false) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }

    // AC3
    @Test
    fun testStory1_cameraExplainerDark() {
        snapshot(darkTheme = true) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }
    }

    // AC5
    @Test
    fun testStory1_cameraDeniedLight() {
        snapshot(darkTheme = false) {
            CameraDeniedScreen(onChooseFromGallery = {}, onOpenSettings = {}, onBack = {})
        }
    }

    // AC5
    @Test
    fun testStory1_cameraDeniedDark() {
        snapshot(darkTheme = true) {
            CameraDeniedScreen(onChooseFromGallery = {}, onOpenSettings = {}, onBack = {})
        }
    }
}
