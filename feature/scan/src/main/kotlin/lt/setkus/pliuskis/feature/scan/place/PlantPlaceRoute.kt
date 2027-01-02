package lt.setkus.pliuskis.feature.scan.place

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceDraft
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceQuestion
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private val DraftSaver =
    listSaver<PlantPlaceDraft, Any?>(
        save = { listOf(it.question.name) + it.answers.toSaved() + it.confirmed.toSaved() },
        restore = { saved ->
            val answers = saved.drop(1)
            PlantPlaceDraft(
                question = PlantPlaceQuestion.valueOf(saved.first() as String),
                answers = answers.take(answers.size / 2).toPlace(),
                confirmed = answers.drop(answers.size / 2).toPlace(),
            )
        },
    )

private fun PlantPlace.toSaved(): List<Any?> =
    listOf(
        window?.name,
        distance?.name,
        warmth?.name,
        nearHeater,
        drainageHole?.name,
        home?.cats,
        home?.dogs,
        home?.children,
    )

private fun List<Any?>.toPlace(): PlantPlace {
    val values = iterator()
    return PlantPlace(
        window = (values.next() as String?)?.let(WindowDirection::valueOf),
        distance = (values.next() as String?)?.let(WindowDistance::valueOf),
        warmth = (values.next() as String?)?.let(RoomWarmth::valueOf),
        nearHeater = values.next() as Boolean?,
        drainageHole = (values.next() as String?)?.let(DrainageHole::valueOf),
        home =
            (values.next() as Boolean?)?.let { cats ->
                PlantHome(cats = cats, dogs = values.next() as Boolean, children = values.next() as Boolean)
            },
    )
}

@Composable
internal fun koinPlantPlaceViewModel(
    plantId: String,
    draft: PlantPlaceDraft,
): PlantPlaceViewModel = koinViewModel(key = "plant-place-$plantId", parameters = { parametersOf(plantId, draft) })

@Composable
internal fun PlantPlaceRoute(
    plantId: String,
    commonName: String?,
    plantPlaceViewModel: @Composable (String, PlantPlaceDraft) -> PlantPlaceViewModel,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by rememberSaveable(plantId, stateSaver = DraftSaver) { mutableStateOf(PlantPlaceDraft()) }
    val viewModel = plantPlaceViewModel(plantId, draft)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnFinished by rememberUpdatedState(onFinished)
    LaunchedEffect(state.question, state.answers) { draft = viewModel.draft }
    LaunchedEffect(state.finished) { if (state.finished) currentOnFinished() }
    BackHandler(onBack = viewModel::back)
    PlantPlaceScreen(
        commonName = commonName,
        state = state,
        actions =
            PlantPlaceActions(
                onWindow = viewModel::chooseWindow,
                onDistance = viewModel::chooseDistance,
                onWarmth = viewModel::chooseWarmth,
                onNearHeater = viewModel::setNearHeater,
                onDrainageHole = viewModel::chooseDrainageHole,
                onCats = viewModel::toggleCats,
                onDogs = viewModel::toggleDogs,
                onChildren = viewModel::toggleChildren,
                onNobody = viewModel::chooseNobodyAtHome,
                onNext = viewModel::next,
                onSkip = viewModel::skip,
                onBack = viewModel::back,
            ),
        modifier = modifier,
    )
}
