package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantPlaceChange
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

@Suppress("TooManyFunctions")
class PlantPlaceViewModel internal constructor(
    private val plantId: String,
    private val setPlantPlace: BaseUseCase<PlantPlaceChange, Plant>,
    private val observePlants: BaseUseCase<Unit, List<Plant>>,
    draft: PlantPlaceDraft,
) : ViewModel() {
    private var confirmed = draft.confirmed
    private var homeAnswered = draft.answers.home != null

    private val _state = MutableStateFlow(PlantPlaceState(question = draft.question, answers = draft.answers))

    val state: StateFlow<PlantPlaceState> = _state.asStateFlow()

    @OptIn(ExperimentalObjCRefinement::class)
    @HiddenFromObjC
    val draft: PlantPlaceDraft
        get() = PlantPlaceDraft(_state.value.question, _state.value.answers, confirmed)

    init {
        viewModelScope.launch { fillInHome() }
    }

    fun chooseWindow(window: WindowDirection) = answer { it.copy(window = window) }

    fun chooseDistance(distance: WindowDistance) = answer { it.copy(distance = distance) }

    fun chooseWarmth(warmth: RoomWarmth) = answer { it.copy(warmth = warmth) }

    fun setNearHeater(near: Boolean) = answer { it.copy(nearHeater = near) }

    fun chooseDrainageHole(hole: DrainageHole) = answer { it.copy(drainageHole = hole) }

    fun toggleCats() = toggleHome { it.copy(cats = !it.cats) }

    fun toggleDogs() = toggleHome { it.copy(dogs = !it.dogs) }

    fun toggleChildren() = toggleHome { it.copy(children = !it.children) }

    fun chooseNobodyAtHome() {
        homeAnswered = true
        answer { it.copy(home = PlantHome()) }
    }

    fun next() {
        if (isOpen()) {
            val shown = _state.value
            confirmed = confirmed.withAnswerTo(shown.question, shown.answers)
            val following = PlantPlaceQuestion.entries.getOrNull(shown.question.ordinal + 1)
            if (following == null) {
                store(finishesOnFailure = false)
            } else {
                _state.update { it.copy(question = following) }
            }
        }
    }

    fun skip() {
        if (_state.value.failed) {
            _state.update { it.copy(failed = false, finished = true) }
        } else if (isOpen()) {
            homeAnswered = homeAnswered || _state.value.question == PlantPlaceQuestion.HOME
            answer { it.withAnswerTo(_state.value.question, PlantPlace()) }
            next()
        }
    }

    fun back() {
        if (isOpen()) {
            val previous = PlantPlaceQuestion.entries.getOrNull(_state.value.question.ordinal - 1)
            if (previous == null) {
                store(finishesOnFailure = true)
            } else {
                _state.update { it.copy(question = previous, failed = false) }
            }
        }
    }

    private fun isOpen(): Boolean = !_state.value.saving && !_state.value.finished

    private fun answer(change: (PlantPlace) -> PlantPlace) {
        if (isOpen()) _state.update { it.copy(answers = change(it.answers)) }
    }

    private fun toggleHome(change: (PlantHome) -> PlantHome) {
        homeAnswered = true
        answer { answers ->
            val home = change(answers.home ?: PlantHome())
            answers.copy(home = home.takeIf { it != PlantHome() })
        }
    }

    private suspend fun fillInHome() {
        val plants = observePlants(Unit).first().getOrNull().orEmpty()
        val remembered =
            plants
                .filter { it.place.home != null }
                .maxByOrNull { it.updatedAtMillis }
                ?.place
                ?.home
        if (!homeAnswered && remembered != null) {
            _state.update { it.copy(answers = it.answers.copy(home = remembered)) }
        }
    }

    private fun store(finishesOnFailure: Boolean) {
        if (confirmed == PlantPlace()) {
            _state.update { it.copy(finished = true) }
        } else {
            _state.update { it.copy(saving = true, failed = false) }
            viewModelScope.launch {
                val stored = setPlantPlace(PlantPlaceChange(plantId, confirmed)).first().isRight()
                val finished = stored || finishesOnFailure
                _state.update { it.copy(saving = false, failed = !finished, finished = finished) }
            }
        }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newPlantPlaceViewModel(
    plantId: String,
    setPlantPlace: BaseUseCase<PlantPlaceChange, Plant>,
    observePlants: BaseUseCase<Unit, List<Plant>>,
    draft: PlantPlaceDraft = PlantPlaceDraft(),
): PlantPlaceViewModel = PlantPlaceViewModel(plantId, setPlantPlace, observePlants, draft)

private fun PlantPlace.withAnswerTo(
    question: PlantPlaceQuestion,
    given: PlantPlace,
): PlantPlace =
    when (question) {
        PlantPlaceQuestion.WINDOW -> copy(window = given.window, distance = given.distance)
        PlantPlaceQuestion.WARMTH -> copy(warmth = given.warmth, nearHeater = given.heaterAnswer())
        PlantPlaceQuestion.DRAINAGE -> copy(drainageHole = given.drainageHole)
        PlantPlaceQuestion.HOME -> copy(home = given.home)
    }

private fun PlantPlace.heaterAnswer(): Boolean? = (nearHeater == true).takeIf { near -> near || warmth != null }
