package lt.setkus.pliuskis.feature.scan.integrity

import androidx.compose.material3.Surface
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.feature.scan.ScanScreen
import lt.setkus.pliuskis.feature.scan.ScanScreenActions
import lt.setkus.pliuskis.feature.scan.Story7ScanFixtures
import org.junit.Rule
import org.junit.Test

class Story3UnavailableOnDeviceSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi()

    @Test
    fun testStory3_errorUnavailableOnDevice() {
        val state =
            ScanState.Error(
                photos = Story7ScanFixtures.photos,
                reason = ScanError.UNAVAILABLE_ON_DEVICE,
            )
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                Surface { ScanScreen(state = state, actions = ScanScreenActions()) }
            }
        }
    }
}
