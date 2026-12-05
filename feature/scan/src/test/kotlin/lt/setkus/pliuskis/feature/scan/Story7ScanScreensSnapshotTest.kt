package lt.setkus.pliuskis.feature.scan

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import org.junit.Rule
import org.junit.Test

class Story7ScanScreensSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi()

    private fun snapshot(content: @Composable () -> Unit) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground { content() }
            }
        }
    }

    private fun snapshotState(state: ScanState) {
        snapshot { ScanScreen(state = state, actions = ScanScreenActions()) }
    }

    @Test
    fun testStory7_confidentResult() {
        snapshotState(Story7ScanFixtures.confident())
    }

    @Test
    fun testStory7_lowConfidenceResult() {
        snapshotState(Story7ScanFixtures.lowConfidence())
    }

    @Test
    fun testStory7_noPlantResult() {
        snapshotState(Story7ScanFixtures.noPlant())
    }

    @Test
    fun testStory7_gardenPlantResult() {
        snapshotState(Story7ScanFixtures.gardenPlant())
    }

    @Test
    fun testStory7_notMyPlantSheet() {
        snapshot { NotMyPlantSheetContent(onRetake = {}, onSearchByName = {}) }
    }

    @Test
    fun testStory7_careCardPlaceholder() {
        snapshot { CareCardPlaceholderScreen(target = Story7ScanFixtures.monsteraCareCard, onBack = {}) }
    }

    @Test
    fun testStory7_searchByNamePlaceholder() {
        snapshot { SearchByNamePlaceholderScreen(onBack = {}) }
    }

    @Test
    fun testStory7_identifyingYourPlant() {
        snapshotState(Story7ScanFixtures.identifying())
    }

    @Test
    fun testStory7_queuedOffline() {
        snapshotState(Story7ScanFixtures.queuedOffline())
    }

    @Test
    fun testStory7_errorPhotoTooLarge() {
        snapshotState(Story7ScanFixtures.error(ScanError.PHOTO_TOO_LARGE))
    }

    @Test
    fun testStory7_errorUnsupportedPhoto() {
        snapshotState(Story7ScanFixtures.error(ScanError.UNSUPPORTED_PHOTO))
    }

    @Test
    fun testStory7_errorFailed() {
        snapshotState(Story7ScanFixtures.error(ScanError.FAILED))
    }
}
