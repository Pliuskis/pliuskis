package lt.setkus.pliuskis.feature.scan.wrongplant

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.feature.scan.ScanComposeRule
import lt.setkus.pliuskis.feature.scan.ScanFlow
import lt.setkus.pliuskis.feature.scan.Story7FakeScanRepository
import lt.setkus.pliuskis.feature.scan.Story7KeptScans
import lt.setkus.pliuskis.feature.scan.Story7Online
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

internal const val SHEET_TITLE = "Not your plant?"
internal const val REPORT_TITLE = "Report wrong plant"
internal const val REPORT_MESSAGE = "Let us know this match is wrong."
internal const val KEEP_PHOTO_LABEL = "Also keep my photo to improve plant matching"
internal const val KEEP_PHOTO_HELP = "Optional. If unticked, your photo isn't kept."
internal const val SEND_REPORT = "Send report"
internal const val SENDING = "Sending…"
internal const val THANKS = "Thanks, report sent"
internal const val SHEET_FAILED = "Couldn't send the report. Check your connection and try again."
internal const val CARE_CARD_FAILED = "Couldn't send the report."
internal const val CONFIDENT_READY = "Yes, that's it"
internal const val LOW_READY = "Is it one of these?"
internal const val GARDEN_READY = "Save with basic care"

internal const val CONFIDENT_SCAN_ID = "scan-confident"

internal class Story3RecordingSender : WrongPlantReportSender {
    val reports = mutableListOf<WrongPlantReport>()

    @Volatile
    var succeeds = true

    override suspend fun send(report: WrongPlantReport) {
        reports += report
        check(succeeds) { "report not sent" }
    }
}

internal object Story3WrongPlantAnswers {
    val firstPhoto: ByteArray = Story7ScanAnswers.userPhoto

    val secondPhoto: ByteArray = Story7ScanAnswers.userPhoto.reversedArray()

    val photos: List<ByteArray> = listOf(firstPhoto, secondPhoto)

    private fun withScanId(
        result: ScanResult,
        scanId: String,
    ): ScanResult =
        when (result) {
            is ScanResult.Identified -> result.copy(scanId = scanId)
            is ScanResult.NoPlant -> result.copy(scanId = scanId)
        }

    val confident: ScanResult = withScanId(Story7ScanAnswers.confident, CONFIDENT_SCAN_ID)

    val lowConfidence: ScanResult = withScanId(Story7ScanAnswers.lowConfidence, "scan-low")

    val gardenPlant: ScanResult = withScanId(Story7ScanAnswers.gardenPlant, "scan-garden")

    val noPlant: ScanResult = withScanId(Story7ScanAnswers.noPlant, "scan-none")
}

internal class Story3WrongPlantHarness(
    private val rule: ScanComposeRule,
) {
    private val store = ViewModelStore()

    val sender = Story3RecordingSender()

    lateinit var viewModel: ScanViewModel
        private set

    fun launch(
        result: ScanResult,
        setContent: (@Composable () -> Unit) -> Unit = { content -> rule.setContent(content) },
    ) {
        val repository = Story7FakeScanRepository(Story7ScanAnswers.answering(result))
        val recordingSender = sender
        viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(ScanViewModel::class) {
                        newScanViewModel(
                            identifyPlant = IdentifyPlantUseCase(repository),
                            scanAttempts = ScanAttempts(),
                            keptScans = Story7KeptScans(),
                            connectivity = Story7Online,
                            clock = ScanClock { 0L },
                            sendWrongPlantReport = SendWrongPlantReportUseCase(recordingSender),
                        )
                    }
                },
            )[ScanViewModel::class]
        rule.runOnUiThread { viewModel.scan(Story3WrongPlantAnswers.photos) }
        setContent {
            PliuskisTheme(darkTheme = false) {
                ScanFlow(viewModel = viewModel, onRetake = {})
            }
        }
    }

    fun clear() {
        rule.runOnUiThread { store.clear() }
    }

    fun waitForText(text: String) {
        rule.waitUntil(WAIT_MILLIS) { isShown(text) }
    }

    fun waitForNoText(text: String) {
        rule.waitUntil(WAIT_MILLIS) { !isShown(text) }
    }

    fun isShown(text: String): Boolean = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    fun assertShown(vararg texts: String) {
        texts.forEach { assertTrue("Missing text: $it", isShown(it)) }
    }

    fun assertNotShown(vararg texts: String) {
        texts.forEach { assertTrue("Unexpected text: $it", !isShown(it)) }
    }

    fun openSheet(
        result: ScanResult,
        readyText: String,
        opener: String,
    ) {
        launch(result)
        waitForText(readyText)
        tap(opener)
        waitForText(SHEET_TITLE)
    }

    fun tap(text: String) {
        click(hasText(text) and hasClickAction())
    }

    fun tapKeepPhotoRow() {
        click(keepPhotoRow())
    }

    private fun click(matcher: SemanticsMatcher) {
        val inScrollingParent =
            rule
                .onAllNodes(matcher and hasAnyAncestor(hasScrollAction()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        val node = rule.onNode(matcher)
        if (inScrollingParent) node.performScrollTo()
        node.performClick()
        rule.waitForIdle()
    }

    fun keepPhotoRow(): SemanticsMatcher =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState) and
            hasText(KEEP_PHOTO_LABEL)

    fun keepPhotoRowState(): ToggleableState {
        val node = rule.onNode(keepPhotoRow()).fetchSemanticsNode()
        return node.config[SemanticsProperties.ToggleableState]
    }

    fun assertKeepPhotoRowIsOneToggle(expected: ToggleableState) {
        assertEquals(1, rule.onAllNodes(keepPhotoRow()).fetchSemanticsNodes().size)
        assertEquals(expected, keepPhotoRowState())
    }

    fun assertRecordedReports(count: Int) {
        rule.waitForIdle()
        assertEquals(count, sender.reports.size)
    }

    fun waitForRecordedReports(count: Int) {
        rule.waitUntil(WAIT_MILLIS) { sender.reports.size >= count }
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}
