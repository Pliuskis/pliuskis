package lt.setkus.pliuskis.core.presentation.plants

sealed interface MyPlantsState {
    data object Loading : MyPlantsState

    data class Content(
        val plants: List<PlantListItem>,
    ) : MyPlantsState

    data object Error : MyPlantsState
}

data class PlantListItem(
    val id: String,
    val name: String,
    val secondLine: String?,
)
