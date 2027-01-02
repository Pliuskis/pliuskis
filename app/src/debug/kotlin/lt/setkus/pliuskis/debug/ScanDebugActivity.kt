package lt.setkus.pliuskis.debug

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.plants.SetPlantPlaceUseCase
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.carecard.newCareCardViewModel
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceDraft
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.SavePlantDraft
import lt.setkus.pliuskis.core.presentation.plants.SavePlantViewModel
import lt.setkus.pliuskis.core.presentation.plants.newPlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.newSavePlantViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.feature.scan.navigation.SCAN_ROUTE
import lt.setkus.pliuskis.feature.scan.navigation.scanGraph
import org.koin.android.ext.android.get

private const val SCENARIO_EXTRA = "scenario"

class ScanDebugActivity : ComponentActivity() {
    private val scenario by lazy { DebugScanScenario.of(intent.getStringExtra(SCENARIO_EXTRA)) }

    private val scanViewModel: ScanViewModel by viewModels {
        viewModelFactory {
            initializer {
                newScanViewModel(
                    identifyPlant = identifyPlant(),
                    scanAttempts = ScanAttempts(),
                    keptScans = keptScans(),
                    connectivity = connectivity(),
                    clock = get(),
                    sendWrongPlantReport = sendWrongPlantReport(),
                )
            }
        }
    }

    private val debugPlants = DebugPlants()

    private val debugSession = DebugSession()

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia(), ::onPhotoPicked)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) startScan()
        setContent {
            PliuskisTheme(darkTheme = isSystemInDarkTheme()) {
                PliuskisBackground {
                    NavHost(navController = rememberNavController(), startDestination = SCAN_ROUTE) {
                        scanGraph(
                            onRetake = ::onRetake,
                            onBackToHome = ::finish,
                            scanViewModel = { scanViewModel },
                            careCardViewModel = { target, session ->
                                viewModel(key = "debug-care-card-$session") { newDebugCareCardViewModel(target) }
                            },
                            savePlantViewModel = { target, photo, draft, session ->
                                viewModel(key = "debug-save-plant-$session") {
                                    newDebugSavePlantViewModel(target, photo, draft)
                                }
                            },
                            plantPlaceViewModel = { plantId, draft ->
                                viewModel(key = "debug-plant-place-$plantId") {
                                    newDebugPlantPlaceViewModel(plantId, draft)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    private fun identifyPlant(): IdentifyPlantUseCase =
        if (scenario == DebugScanScenario.LIVE) {
            get()
        } else {
            IdentifyPlantUseCase(DebugScanRepository(scenario))
        }

    private fun newDebugCareCardViewModel(target: CareCardTarget): CareCardViewModel =
        newCareCardViewModel(
            target = target,
            openCareCard = openCareCard(),
            connectivity = connectivity(),
            answers = careCardAnswers,
            sender = careCardAnswerSender,
        )

    private val careCardAnswers: CareCardAnswerStore by lazy {
        if (scenario == DebugScanScenario.LIVE) get() else DebugCareCardAnswerStore()
    }

    private val careCardAnswerSender: CareCardAnswerSender by lazy {
        if (scenario == DebugScanScenario.LIVE) get() else debugCareCardAnswerSender(careCardAnswers, connectivity())
    }

    private fun newDebugSavePlantViewModel(
        target: CareCardTarget,
        photo: ByteArray?,
        draft: SavePlantDraft,
    ): SavePlantViewModel =
        newSavePlantViewModel(
            target = target,
            photo = photo,
            savePlant = SavePlantUseCase(debugPlants, debugSession, get()),
            observePlants = ObservePlantsUseCase(debugPlants, debugSession),
            draft = draft,
        )

    private fun newDebugPlantPlaceViewModel(
        plantId: String,
        draft: PlantPlaceDraft,
    ): PlantPlaceViewModel =
        newPlantPlaceViewModel(
            plantId = plantId,
            setPlantPlace = SetPlantPlaceUseCase(debugPlants, debugSession, get()),
            observePlants = ObservePlantsUseCase(debugPlants, debugSession),
            draft = draft,
        )

    private fun openCareCard(): OpenCareCardUseCase =
        if (scenario == DebugScanScenario.LIVE) {
            get()
        } else {
            OpenCareCardUseCase(DebugCareCardRepository(), DebugOnline)
        }

    private fun keptScans(): KeptScanStore = if (scenario == DebugScanScenario.LIVE) get() else DebugKeptScanStore()

    private fun sendWrongPlantReport(): SendWrongPlantReportUseCase =
        if (scenario == DebugScanScenario.LIVE) {
            get()
        } else {
            SendWrongPlantReportUseCase(DebugReportSender())
        }

    private fun connectivity(): ScanConnectivity = if (scenario == DebugScanScenario.LIVE) get() else DebugOnline

    private fun startScan() {
        if (scenario == DebugScanScenario.LIVE) {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            scanViewModel.scan(listOf(debugSamplePhoto()))
        }
    }

    private fun onRetake() {
        if (scenario == DebugScanScenario.LIVE) startScan() else finish()
    }

    private fun onPhotoPicked(uri: Uri?) {
        if (uri == null) {
            finish()
        } else {
            lifecycleScope.launch {
                val photo = withContext(Dispatchers.IO) { readScanPhoto(contentResolver, uri) }
                if (photo == null) finish() else scanViewModel.scan(listOf(photo))
            }
        }
    }
}
