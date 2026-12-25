package lt.setkus.pliuskis.feature.scan

import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

internal typealias ScanComposeRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

internal const val STORY7_TIMEOUT_MILLIS = 5_000L

internal object Story7ScanAnswers {
    private const val GREEN_PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAIAAABLbSncAAAAEUlEQVR4nGOw6bHBihiGlgQAZj9BAfiTeIYAAAAASUVORK5CYII="

    val userPhoto: ByteArray = Base64.decode(GREEN_PNG_BASE64, Base64.DEFAULT)

    private val monstera =
        ScanCandidate(
            speciesId = "monstera-deliciosa",
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherCommonNames = listOf("Swiss cheese plant"),
            score = 0.92,
            gardenPlant = false,
            referencePhotos =
                listOf(
                    "https://example.invalid/m1.jpg",
                    "https://example.invalid/m2.jpg",
                    "https://example.invalid/m3.jpg",
                ),
        )

    private val miniMonstera =
        ScanCandidate(
            speciesId = "rhaphidophora-tetrasperma",
            latinName = "Rhaphidophora tetrasperma",
            commonName = "Mini monstera",
            otherCommonNames = emptyList(),
            score = 0.04,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/r1.jpg"),
        )

    private val splitLeaf =
        ScanCandidate(
            speciesId = "thaumatophyllum-bipinnatifidum",
            latinName = "Thaumatophyllum bipinnatifidum",
            commonName = "Split-leaf philodendron",
            otherCommonNames = emptyList(),
            score = 0.02,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/t1.jpg"),
        )

    private val hydrangea =
        ScanCandidate(
            speciesId = "hydrangea-macrophylla",
            latinName = "Hydrangea macrophylla",
            commonName = "Hydrangea",
            otherCommonNames = emptyList(),
            score = 0.88,
            gardenPlant = true,
            referencePhotos = listOf("https://example.invalid/h1.jpg"),
        )

    private fun identified(vararg candidates: ScanCandidate): ScanResult =
        ScanResult.Identified(
            scanId = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
            provider = IdentificationProvider.PLANT_ID,
            reranked = false,
            candidates = candidates.toList(),
        )

    val confident: ScanResult = identified(monstera, miniMonstera, splitLeaf)

    val lowConfidence: ScanResult =
        identified(
            monstera.copy(score = 0.55),
            miniMonstera.copy(score = 0.30),
            splitLeaf.copy(score = 0.10),
        )

    val gardenPlant: ScanResult = identified(hydrangea)

    val noPlant: ScanResult =
        ScanResult.NoPlant(
            scanId = "1c1c1c1c-2222-4333-8444-555566667777",
            provider = IdentificationProvider.PLANT_ID,
        )

    fun answering(result: ScanResult): suspend (() -> Unit) -> ScanResult =
        { photosSent ->
            photosSent()
            result
        }

    fun failing(failure: Throwable): suspend (() -> Unit) -> ScanResult = { throw failure }

    val uploadingForever: suspend (() -> Unit) -> ScanResult = { awaitCancellation() }

    val analysingForever: suspend (() -> Unit) -> ScanResult = { photosSent ->
        photosSent()
        awaitCancellation()
    }
}

internal class Story7FakeScanRepository(
    private val answer: suspend (photosSent: () -> Unit) -> ScanResult,
) : ScanRepository {
    var requests = 0
        private set

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        requests += 1
        return answer(onPhotosSent)
    }
}

internal class Story7KeptScans : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan =
        KeptScan("story7-${entries.size + 1}", photos, keptAtMillis, KeptScanState.Waiting).also {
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

internal object Story7Online : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(true)
}

internal class Story7ScanFlowHarness(
    private val rule: ScanComposeRule,
) {
    private val store = ViewModelStore()

    lateinit var repository: Story7FakeScanRepository
        private set

    lateinit var viewModel: ScanViewModel
        private set

    var retakes = 0
        private set

    fun launch(
        answer: suspend (photosSent: () -> Unit) -> ScanResult,
        setContent: (@Composable () -> Unit) -> Unit = { content -> rule.setContent(content) },
    ) {
        repository = Story7FakeScanRepository(answer)
        val scanRepository = repository
        viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(ScanViewModel::class) {
                        newScanViewModel(
                            identifyPlant = IdentifyPlantUseCase(scanRepository),
                            scanAttempts = ScanAttempts(),
                            keptScans = Story7KeptScans(),
                            connectivity = Story7Online,
                            clock = ScanClock { 0L },
                            sendWrongPlantReport = SendWrongPlantReportUseCase(Story7NoReportSender),
                        )
                    }
                },
            )[ScanViewModel::class]
        rule.runOnUiThread { viewModel.scan(listOf(Story7ScanAnswers.userPhoto)) }
        setContent {
            PliuskisTheme(darkTheme = false) {
                ScanFlow(viewModel = viewModel, onRetake = { retakes += 1 })
            }
        }
    }

    fun clear() {
        rule.runOnUiThread { store.clear() }
    }

    fun waitForText(text: String) {
        rule.waitUntil(STORY7_TIMEOUT_MILLIS) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    fun assertShown(vararg texts: String) {
        texts.forEach { text ->
            assertTrue(
                "Missing text: $text",
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty(),
            )
        }
    }

    fun assertNotShown(vararg texts: String) {
        texts.forEach { text ->
            assertTrue(
                "Unexpected text: $text",
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty(),
            )
        }
    }

    fun assertNoPercent() {
        rule.onAllNodes(hasText("%", substring = true)).assertCountEquals(0)
    }

    fun assertProgressIndicatorShown() {
        val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        assertTrue(
            "No progress indicator on screen",
            rule.onAllNodes(progress).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    fun tap(text: String) {
        val matcher = hasText(text) and hasClickAction()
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

    fun assertRetakenOnce() {
        assertEquals(1, retakes)
        assertEquals(ScanState.Capturing, viewModel.state.value)
    }

    fun assertRetakenNever() {
        assertEquals(0, retakes)
    }
}

private object Story7NoReportSender : WrongPlantReportSender {
    override suspend fun send(report: WrongPlantReport) = Unit
}
