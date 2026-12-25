package lt.setkus.pliuskis.shared

import lt.setkus.pliuskis.core.plantsearch.Plant
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchViewModel
import lt.setkus.pliuskis.core.presentation.plantsearch.newPlantSearchViewModel

data class SearchablePlant(
    val speciesId: String,
    val latinName: String,
    val commonName: String?,
    val otherNames: List<String>,
    val oldLatinNames: List<String>,
    val reviewed: Boolean,
    val photoUrl: String?,
)

private class PlantListCatalogue(
    private val list: List<Plant>,
) : PlantCatalogue {
    override suspend fun plants(): List<Plant> = list
}

private fun SearchablePlant.toPlant() =
    Plant(
        speciesId = speciesId,
        latinName = latinName,
        commonName = commonName,
        otherNames = otherNames,
        oldLatinNames = oldLatinNames,
        reviewed = reviewed,
        photoUrl = photoUrl,
    )

fun createPlantSearchViewModel(plants: List<SearchablePlant>): PlantSearchViewModel =
    newPlantSearchViewModel(search = SearchPlantsByNameUseCase(PlantListCatalogue(plants.map { it.toPlant() })))
