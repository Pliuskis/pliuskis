package lt.setkus.pliuskis.feature.scan

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel

private sealed interface ScanDestination {
    data object Result : ScanDestination

    data class CareCard(val target: CareCardTarget) : ScanDestination

    data object SearchByName : ScanDestination
}

private const val RESULT = "result"
private const val CARE_CARD = "careCard"
private const val SEARCH_BY_NAME = "searchByName"

private val DestinationSaver = listSaver<ScanDestination, Any?>(
    save = { destination ->
        when (destination) {
            ScanDestination.Result -> listOf(RESULT)
            ScanDestination.SearchByName -> listOf(SEARCH_BY_NAME)
            is ScanDestination.CareCard -> with(destination.target) {
                listOf(CARE_CARD, speciesId, commonName, latinName, basicCareOnly)
            }
        }
    },
    restore = { saved ->
        when (saved.first()) {
            SEARCH_BY_NAME -> ScanDestination.SearchByName
            CARE_CARD -> ScanDestination.CareCard(
                CareCardTarget(
                    speciesId = saved[1] as String,
                    commonName = saved[2] as String?,
                    latinName = saved[3] as String,
                    basicCareOnly = saved[4] as Boolean,
                )
            )
            else -> ScanDestination.Result
        }
    }
)

@Suppress("LongParameterList")
@Composable
fun ScanFlow(
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
    modifier: Modifier = Modifier,
    onBackToHome: () -> Unit = {},
    backGoesHome: () -> Boolean = { false },
    keptScanEffects: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var destination by rememberSaveable(stateSaver = DestinationSaver) {
        mutableStateOf<ScanDestination>(ScanDestination.Result)
    }
    var sheetShown by rememberSaveable { mutableStateOf(false) }
    val retake = {
        sheetShown = false
        destination = ScanDestination.Result
        viewModel.retake()
        onRetake()
    }
    val openCareCard = { target: CareCardTarget? ->
        if (target != null) destination = ScanDestination.CareCard(target)
    }
    val openSearchByName = {
        sheetShown = false
        destination = ScanDestination.SearchByName
    }

    ScanBackHandler(
        state = state,
        onBackToResult = { destination = ScanDestination.Result }.takeIf { destination != ScanDestination.Result },
        onBackToHome = onBackToHome,
        backGoesHome = backGoesHome,
        onRetake = retake,
    )

    when (val shown = destination) {
        ScanDestination.Result -> ScanScreen(
            state = state,
            actions = viewModel.resultActions(
                retake = retake,
                openCareCard = openCareCard,
                showSheet = { sheetShown = true },
                openSearchByName = openSearchByName,
                onBackToHome = onBackToHome,
            ),
            modifier = modifier
        )
        is ScanDestination.CareCard -> CareCardPlaceholderScreen(
            target = shown.target,
            onBack = { destination = ScanDestination.Result },
            modifier = modifier
        )
        ScanDestination.SearchByName -> SearchByNamePlaceholderScreen(
            onBack = { destination = ScanDestination.Result },
            modifier = modifier
        )
    }

    if (state is ScanState.Kept) keptScanEffects()

    if (sheetShown && destination == ScanDestination.Result) {
        NotMyPlantSheet(
            onDismiss = { sheetShown = false },
            onRetake = retake,
            onSearchByName = openSearchByName
        )
    }
}

private fun ScanViewModel.resultActions(
    retake: () -> Unit,
    openCareCard: (CareCardTarget?) -> Unit,
    showSheet: () -> Unit,
    openSearchByName: () -> Unit,
    onBackToHome: () -> Unit,
): ScanScreenActions = ScanScreenActions(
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
