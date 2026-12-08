package lt.setkus.pliuskis.feature.scan.wrongplant

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import lt.setkus.pliuskis.core.presentation.scan.WrongPlantReportState
import lt.setkus.pliuskis.feature.scan.NotMyPlantSheetContent
import org.junit.Rule
import org.junit.Test

class Story3WrongPlantSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snapshotSheet(state: WrongPlantReportState) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground { Sheet(state) }
            }
        }
    }

    @Composable
    private fun Sheet(state: WrongPlantReportState) {
        NotMyPlantSheetContent(
            onRetake = {},
            onSearchByName = {},
            reportState = state,
            onKeepPhotosChange = {},
            onSendReport = {},
        )
    }

    @Test
    fun testStory3_sheetReportNotSentBoxUnticked() {
        snapshotSheet(WrongPlantReportState(keepPhotos = false, report = ReportStatus.IDLE))
    }

    @Test
    fun testStory3_sheetReportNotSentBoxTicked() {
        snapshotSheet(WrongPlantReportState(keepPhotos = true, report = ReportStatus.IDLE))
    }

    @Test
    fun testStory3_sheetReportSending() {
        snapshotSheet(WrongPlantReportState(keepPhotos = true, report = ReportStatus.SENDING))
    }

    @Test
    fun testStory3_sheetReportSent() {
        snapshotSheet(WrongPlantReportState(keepPhotos = true, report = ReportStatus.SENT))
    }

    @Test
    fun testStory3_sheetReportFailed() {
        snapshotSheet(WrongPlantReportState(keepPhotos = true, report = ReportStatus.FAILED))
    }
}
