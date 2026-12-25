package lt.setkus.pliuskis.core.presentation.plantsearch

data class PlantSuggestionRow(
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val photoUrl: String?,
)

sealed interface PlantSearchState {
    data object Empty : PlantSearchState

    data object NoMatch : PlantSearchState

    data class Suggestions(
        val rows: List<PlantSuggestionRow>,
    ) : PlantSearchState
}
