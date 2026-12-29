package lt.setkus.pliuskis.core.presentation.plantsearch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plantsearch.PlantSuggestion
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

private const val MIN_SEARCH_CHARACTERS = 2

@OptIn(ExperimentalCoroutinesApi::class)
class PlantSearchViewModel internal constructor(
    private val search: BaseUseCase<String, List<PlantSuggestion>>,
    searchDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _text = MutableStateFlow("")

    val text: StateFlow<String> = _text

    val state: StateFlow<PlantSearchState> =
        _text
            .mapLatest { query -> stateFor(query) }
            .flowOn(searchDispatcher)
            .stateIn(viewModelScope, SharingStarted.Eagerly, PlantSearchState.Empty)

    fun onQueryChange(text: String) {
        _text.value = text
    }

    fun choose(speciesId: String): CareCardTarget? =
        (state.value as? PlantSearchState.Suggestions)
            ?.rows
            ?.firstOrNull { it.speciesId == speciesId }
            ?.let { CareCardTarget(it.speciesId, it.commonName, it.latinName, basicCareOnly = false) }

    private suspend fun stateFor(query: String): PlantSearchState =
        if (query.count { it.isLetterOrDigit() } < MIN_SEARCH_CHARACTERS) {
            PlantSearchState.Empty
        } else {
            search(query).first().fold({ emptyList() }, { it }).toState()
        }

    private fun List<PlantSuggestion>.toState(): PlantSearchState =
        if (isEmpty()) {
            PlantSearchState.NoMatch
        } else {
            PlantSearchState.Suggestions(map(PlantSuggestion::toRow))
        }
}

private fun PlantSuggestion.toRow() = PlantSuggestionRow(speciesId, commonName, latinName, photoUrl)

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newPlantSearchViewModel(
    search: BaseUseCase<String, List<PlantSuggestion>>,
    searchDispatcher: CoroutineDispatcher = Dispatchers.Default,
): PlantSearchViewModel = PlantSearchViewModel(search, searchDispatcher)
