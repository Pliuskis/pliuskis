package lt.setkus.pliuskis.feature.scan

import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import org.junit.Rule
import org.junit.Test

class Story3ScanScreensSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi()

    private fun snapshotState(state: ScanState) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground { ScanScreen(state = state, actions = ScanScreenActions()) }
            }
        }
    }

    @Test
    fun testStory3_analysingUploadingPhotos() {
        snapshotState(Story3ScanScreensFixtures.uploading())
    }

    @Test
    fun testStory3_analysingFindingMatches() {
        snapshotState(Story3ScanScreensFixtures.findingMatches())
    }

    @Test
    fun testStory3_analysingCheckingCare() {
        snapshotState(Story3ScanScreensFixtures.checkingCare())
    }

    @Test
    fun testStory3_analysingSlow() {
        snapshotState(Story3ScanScreensFixtures.slow())
    }

    @Test
    fun testStory3_keptScanOffline() {
        snapshotState(Story3ScanScreensFixtures.keptOffline())
    }

    @Test
    fun testStory3_keptScanUnavailable() {
        snapshotState(Story3ScanScreensFixtures.keptUnavailable())
    }
}
