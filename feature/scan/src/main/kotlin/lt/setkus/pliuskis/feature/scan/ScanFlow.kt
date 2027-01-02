package lt.setkus.pliuskis.feature.scan

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceDraft
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.SavePlantDraft
import lt.setkus.pliuskis.core.presentation.plants.SavePlantViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.WrongPlantReportState
import lt.setkus.pliuskis.feature.scan.carecard.CareCardRoute
import lt.setkus.pliuskis.feature.scan.carecard.koinCareCardViewModel
import lt.setkus.pliuskis.feature.scan.place.PlantPlaceRoute
import lt.setkus.pliuskis.feature.scan.place.koinPlantPlaceViewModel
import lt.setkus.pliuskis.feature.scan.save.SavePlantRoute
import lt.setkus.pliuskis.feature.scan.save.koinSavePlantViewModel
import lt.setkus.pliuskis.feature.scan.search.PlantSearchRoute

private sealed interface ScanDestination {
    data object Result : ScanDestination

    data class CareCard(
        val target: CareCardTarget,
    ) : ScanDestination

    data object SearchByName : ScanDestination

    data class WhereItLives(
        val plantId: String,
        val savedName: String,
        val commonName: String?,
    ) : ScanDestination
}

private const val RESULT = "result"
private const val CARE_CARD = "careCard"
private const val SEARCH_BY_NAME = "searchByName"
private const val WHERE_IT_LIVES = "whereItLives"

private val DestinationSaver =
    listSaver<ScanDestination, Any?>(
        save = { destination ->
            when (destination) {
                ScanDestination.Result -> listOf(RESULT)
                ScanDestination.SearchByName -> listOf(SEARCH_BY_NAME)
                is ScanDestination.WhereItLives ->
                    with(destination) { listOf(WHERE_IT_LIVES, plantId, savedName, commonName) }
                is ScanDestination.CareCard ->
                    with(destination.target) {
                        listOf(CARE_CARD, speciesId, commonName, latinName, basicCareOnly)
                    }
            }
        },
        restore = { saved ->
            when (saved.first()) {
                SEARCH_BY_NAME -> ScanDestination.SearchByName
                WHERE_IT_LIVES ->
                    ScanDestination.WhereItLives(
                        plantId = saved[1] as String,
                        savedName = saved[2] as String,
                        commonName = saved[3] as String?,
                    )
                CARE_CARD ->
                    ScanDestination.CareCard(
                        CareCardTarget(
                            speciesId = saved[1] as String,
                            commonName = saved[2] as String?,
                            latinName = saved[3] as String,
                            basicCareOnly = saved[4] as Boolean,
                        ),
                    )
                else -> ScanDestination.Result
            }
        },
    )

@Stable
private class SaveSheet(
    shownState: MutableState<Boolean>,
    sessionState: MutableIntState,
) {
    var shown by shownState
        private set
    var session by sessionState
        private set

    fun open() {
        session += 1
        shown = true
    }

    fun close() {
        shown = false
    }
}

@Stable
@Suppress("LongParameterList")
private class ScanFlowNavigation(
    destinationState: MutableState<ScanDestination>,
    sheetShownState: MutableState<Boolean>,
    searchOpenedFromSheetState: MutableState<Boolean>,
    careCardOpenedFromSearchState: MutableState<Boolean>,
    searchSessionState: MutableIntState,
    careCardSessionState: MutableIntState,
    val saveSheet: SaveSheet,
) {
    var destination by destinationState
    var sheetShown by sheetShownState
    var searchSession by searchSessionState
    var careCardSession by careCardSessionState
    var searchOpenedFromSheet by searchOpenedFromSheetState
        private set
    var careCardOpenedFromSearch by careCardOpenedFromSearchState
        private set

    fun reset() {
        sheetShown = false
        saveSheet.close()
        searchOpenedFromSheet = false
        careCardOpenedFromSearch = false
        destination = ScanDestination.Result
    }

    fun openCareCard(target: CareCardTarget?) {
        if (target != null) {
            careCardOpenedFromSearch = false
            careCardSession += 1
            destination = ScanDestination.CareCard(target)
        }
    }

    fun openCareCardFromSearch(target: CareCardTarget) {
        careCardOpenedFromSearch = true
        careCardSession += 1
        destination = ScanDestination.CareCard(target)
    }

    fun openSearchByName() {
        searchOpenedFromSheet = sheetShown
        sheetShown = false
        searchSession += 1
        destination = ScanDestination.SearchByName
    }

    fun askWhereItLives(
        plantId: String,
        savedName: String,
    ) {
        val shown = destination
        saveSheet.close()
        if (shown is ScanDestination.CareCard) {
            destination = ScanDestination.WhereItLives(plantId, savedName, shown.target.commonName)
        }
    }

    fun back() {
        saveSheet.close()
        val shown = destination
        if (shown is ScanDestination.CareCard && careCardOpenedFromSearch) {
            destination = ScanDestination.SearchByName
        } else {
            if (shown == ScanDestination.SearchByName) sheetShown = searchOpenedFromSheet
            destination = ScanDestination.Result
        }
    }
}

@Composable
private fun rememberScanFlowNavigation(): ScanFlowNavigation {
    val destination =
        rememberSaveable(stateSaver = DestinationSaver) {
            mutableStateOf<ScanDestination>(ScanDestination.Result)
        }
    val sheetShown = rememberSaveable { mutableStateOf(false) }
    val searchOpenedFromSheet = rememberSaveable { mutableStateOf(false) }
    val careCardOpenedFromSearch = rememberSaveable { mutableStateOf(false) }
    val searchSession = rememberSaveable { mutableIntStateOf(0) }
    val careCardSession = rememberSaveable { mutableIntStateOf(0) }
    val saveSheetShown = rememberSaveable { mutableStateOf(false) }
    val saveSession = rememberSaveable { mutableIntStateOf(0) }
    return remember {
        ScanFlowNavigation(
            destination,
            sheetShown,
            searchOpenedFromSheet,
            careCardOpenedFromSearch,
            searchSession,
            careCardSession,
            SaveSheet(saveSheetShown, saveSession),
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun ScanFlow(
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
    modifier: Modifier = Modifier,
    onBackToHome: () -> Unit = {},
    backGoesHome: () -> Boolean = { false },
    keptScanEffects: @Composable () -> Unit = {},
    careCardViewModel: @Composable (CareCardTarget, Int) -> CareCardViewModel = { target, session ->
        koinCareCardViewModel(target, session)
    },
    onPlantSaved: (name: String) -> Unit = {},
    savePlantViewModel: @Composable (CareCardTarget, ByteArray?, SavePlantDraft, Int) -> SavePlantViewModel =
        { target, photo, draft, session -> koinSavePlantViewModel(target, photo, draft, session) },
    plantPlaceViewModel: @Composable (String, PlantPlaceDraft) -> PlantPlaceViewModel =
        { plantId, draft -> koinPlantPlaceViewModel(plantId, draft) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reportState by viewModel.wrongPlantReport.collectAsStateWithLifecycle()
    val navigation = rememberScanFlowNavigation()
    val retake = {
        navigation.reset()
        viewModel.retake()
        onRetake()
    }

    ScanBackHandler(
        state = state,
        onBackToResult = navigation::back.takeIf { navigation.destination != ScanDestination.Result },
        onBackToHome = onBackToHome,
        backGoesHome = backGoesHome,
        onRetake = retake,
    )

    ScanDestinationContent(
        destination = navigation.destination,
        state = state,
        resultActions =
            viewModel.resultActions(
                retake = retake,
                openCareCard = navigation::openCareCard,
                showSheet = { navigation.sheetShown = true },
                openSearchByName = navigation::openSearchByName,
                onBackToHome = onBackToHome,
            ),
        searchSession = navigation.searchSession,
        careCardSession = navigation.careCardSession,
        careCardViewModel = careCardViewModel,
        correction = if (navigation.careCardOpenedFromSearch) reportState.correction else ReportStatus.IDLE,
        onChooseFromSearch = { target ->
            if (navigation.searchOpenedFromSheet) viewModel.reportCorrection(target)
            navigation.openCareCardFromSearch(target)
        },
        onRetake = retake,
        onBack = navigation::back,
        onSave = navigation.saveSheet::open,
        plantPlaceViewModel = plantPlaceViewModel,
        onPlantSaved = onPlantSaved,
        modifier = modifier,
    )

    SaveSheetHost(
        sheet = navigation.saveSheet,
        destination = navigation.destination,
        state = state,
        savePlantViewModel = savePlantViewModel,
        onSaved = navigation::askWhereItLives,
    )

    if (state is ScanState.Kept) keptScanEffects()

    NotMyPlantSheetHost(navigation, reportState, viewModel, retake)
}

@Composable
private fun NotMyPlantSheetHost(
    navigation: ScanFlowNavigation,
    reportState: WrongPlantReportState,
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
) {
    if (navigation.sheetShown && navigation.destination == ScanDestination.Result) {
        NotMyPlantSheet(
            reportState = reportState,
            onDismiss = { navigation.sheetShown = false },
            onRetake = onRetake,
            onSearchByName = navigation::openSearchByName,
            onKeepPhotosChange = viewModel::setKeepPhotos,
            onSendReport = viewModel::sendWrongPlantReport,
        )
    }
}

@Composable
private fun SaveSheetHost(
    sheet: SaveSheet,
    destination: ScanDestination,
    state: ScanState,
    savePlantViewModel: @Composable (CareCardTarget, ByteArray?, SavePlantDraft, Int) -> SavePlantViewModel,
    onSaved: (plantId: String, name: String) -> Unit,
) {
    if (sheet.shown && destination is ScanDestination.CareCard) {
        SavePlantRoute(
            target = destination.target,
            photo = state.firstPhoto(),
            session = sheet.session,
            savePlantViewModel = savePlantViewModel,
            onDismiss = sheet::close,
            onSaved = onSaved,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ScanDestinationContent(
    destination: ScanDestination,
    state: ScanState,
    resultActions: ScanScreenActions,
    searchSession: Int,
    careCardSession: Int,
    careCardViewModel: @Composable (CareCardTarget, Int) -> CareCardViewModel,
    correction: ReportStatus,
    onChooseFromSearch: (CareCardTarget) -> Unit,
    onRetake: () -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    plantPlaceViewModel: @Composable (String, PlantPlaceDraft) -> PlantPlaceViewModel,
    onPlantSaved: (name: String) -> Unit,
    modifier: Modifier,
) {
    when (destination) {
        ScanDestination.Result -> ScanScreen(state = state, actions = resultActions, modifier = modifier)
        is ScanDestination.CareCard ->
            CareCardRoute(
                target = destination.target,
                session = careCardSession,
                careCardViewModel = careCardViewModel,
                onBack = onBack,
                modifier = modifier,
                correction = correction,
                onSave = onSave,
            )
        is ScanDestination.WhereItLives ->
            PlantPlaceRoute(
                plantId = destination.plantId,
                commonName = destination.commonName,
                plantPlaceViewModel = plantPlaceViewModel,
                onFinished = { onPlantSaved(destination.savedName) },
                modifier = modifier,
            )
        ScanDestination.SearchByName ->
            PlantSearchRoute(
                session = searchSession,
                onChoose = onChooseFromSearch,
                onRetake = onRetake,
                onBack = onBack,
                modifier = modifier,
            )
    }
}

private fun ScanState.firstPhoto(): ByteArray? =
    when (this) {
        is ScanState.Identified -> userPhoto
        is ScanState.LowConfidence -> userPhoto
        is ScanState.NoPlantFound -> userPhoto
        else -> null
    }

private fun ScanViewModel.resultActions(
    retake: () -> Unit,
    openCareCard: (CareCardTarget?) -> Unit,
    showSheet: () -> Unit,
    openSearchByName: () -> Unit,
    onBackToHome: () -> Unit,
): ScanScreenActions =
    ScanScreenActions(
        onRetake = retake,
        onRetry = ::retry,
        onConfirm = { openCareCard(confirm()) },
        onChoose = { speciesId -> openCareCard(choose(speciesId)) },
        onNotMyPlant = showSheet,
        onSearchByName = openSearchByName,
        onCancel = retake,
        onTryAgain = ::tryAgain,
        onBackToHome = onBackToHome,
    )

@Composable
private fun ScanBackHandler(
    state: ScanState,
    onBackToResult: (() -> Unit)?,
    onBackToHome: () -> Unit,
    backGoesHome: () -> Boolean,
    onRetake: () -> Unit,
) {
    BackHandler(enabled = onBackToResult != null || state != ScanState.Capturing) {
        when {
            onBackToResult != null -> onBackToResult()
            state is ScanState.Kept || backGoesHome() -> onBackToHome()
            else -> onRetake()
        }
    }
}
