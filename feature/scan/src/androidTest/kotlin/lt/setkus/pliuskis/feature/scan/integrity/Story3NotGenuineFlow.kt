package lt.setkus.pliuskis.feature.scan.integrity

import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.feature.scan.ScanFlow

private const val WAIT_TIMEOUT_MILLIS = 5_000L

internal object Story3Photos {
    private const val GREEN_PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAIAAABLbSncAAAAEUlEQVR4nGOw6bHBihiGlgQAZj9BAfiTeIYAAAAASUVORK5CYII="

    val userPhoto: ByteArray = Base64.decode(GREEN_PNG_BASE64, Base64.DEFAULT)
}

internal object Story3Answers {
    private val monstera =
        ScanCandidate(
            speciesId = "monstera-deliciosa",
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherCommonNames = listOf("Swiss cheese plant"),
            score = 0.9,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/m1.jpg"),
        )

    private val confident: ScanResult =
        ScanResult.Identified(
            scanId = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
            provider = IdentificationProvider.PLANT_ID,
            reranked = false,
            candidates = listOf(monstera),
        )

    val notGenuineThenConfident: List<() -> ScanResult> =
        listOf(
            { throw AppNotGenuineException() },
            { confident },
        )
}

internal class Story3FakeScanRepository(
    private val answers: List<() -> ScanResult>,
) : ScanRepository {
    val photoRequests = mutableListOf<List<ByteArray>>()

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        photoRequests += photos
        val answer = answers[(photoRequests.size - 1).coerceAtMost(answers.lastIndex)]
        onPhotosSent()
        return answer()
    }
}

private class Story3KeptScans : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan =
        KeptScan("story3-${entries.size + 1}", photos, keptAtMillis, KeptScanState.Waiting).also {
            entries +=
                it
        }

    override suspend fun all(): List<KeptScan> = entries.toList()

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) = Unit

    override suspend fun delete(id: String) {
        entries.removeAll { it.id == id }
    }
}

private object Story3Online : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(true)
}

private object Story3NoReportSender : WrongPlantReportSender {
    override suspend fun send(report: WrongPlantReport) = Unit
}

internal class Story3NotGenuineFlow(
    private val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>,
) {
    private val store = ViewModelStore()

    lateinit var repository: Story3FakeScanRepository
        private set

    lateinit var viewModel: ScanViewModel
        private set

    var retakes = 0
        private set

    fun launch(answers: List<() -> ScanResult>) {
        repository = Story3FakeScanRepository(answers)
        val scanRepository = repository
        viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(ScanViewModel::class) {
                        newScanViewModel(
                            identifyPlant = IdentifyPlantUseCase(scanRepository),
                            scanAttempts = ScanAttempts(),
                            keptScans = Story3KeptScans(),
                            connectivity = Story3Online,
                            clock = ScanClock { 0L },
                            sendWrongPlantReport = SendWrongPlantReportUseCase(Story3NoReportSender),
                        )
                    }
                },
            )[ScanViewModel::class]
        rule.runOnUiThread { viewModel.scan(listOf(Story3Photos.userPhoto)) }
        rule.setContent {
            PliuskisTheme(darkTheme = false) {
                ScanFlow(viewModel = viewModel, onRetake = { retakes += 1 })
            }
        }
    }

    fun clear() {
        rule.runOnUiThread { store.clear() }
    }

    fun waitForText(text: String) {
        rule.waitUntil(WAIT_TIMEOUT_MILLIS) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
