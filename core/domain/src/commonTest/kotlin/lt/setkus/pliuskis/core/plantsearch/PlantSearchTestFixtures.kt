package lt.setkus.pliuskis.core.plantsearch

import kotlinx.coroutines.flow.toList

class FakePlantCatalogue(
    private val plants: List<Plant>,
) : PlantCatalogue {
    override suspend fun plants(): List<Plant> = plants
}

class ThrowingPlantCatalogue(
    private val error: Throwable,
) : PlantCatalogue {
    override suspend fun plants(): List<Plant> = throw error
}

fun plant(
    latinName: String,
    commonName: String? = null,
    otherNames: List<String> = emptyList(),
    oldLatinNames: List<String> = emptyList(),
): Plant =
    Plant(
        speciesId = latinName.lowercase().split(" ").joinToString("-"),
        latinName = latinName,
        commonName = commonName,
        otherNames = otherNames,
        oldLatinNames = oldLatinNames,
        reviewed = false,
        photoUrl = null,
    )

fun fixturePlants(): List<Plant> =
    listOf(
        plant(
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherNames = listOf("Swiss cheese plant", "Thai Constellation"),
        ),
        plant(latinName = "Monstera adansonii", commonName = "Swiss cheese vine"),
        plant(latinName = "Rhaphidophora tetrasperma", commonName = "Mini monstera"),
        plant(
            latinName = "Thaumatophyllum bipinnatifidum",
            commonName = "Split-leaf philodendron",
            oldLatinNames = listOf("Philodendron bipinnatifidum"),
        ),
        plant(
            latinName = "Dracaena trifasciata",
            commonName = "Snake plant",
            otherNames = listOf("Mother-in-law's tongue"),
            oldLatinNames = listOf("Sansevieria trifasciata"),
        ),
        plant(latinName = "Zamioculcas zamiifolia", commonName = "ZZ plant"),
        plant(latinName = "Ficus lyrata", commonName = "Fiddle-leaf fig"),
        plant(latinName = "Ficus elastica", commonName = "Rubber plant"),
        plant(
            latinName = "Epipremnum aureum",
            commonName = "Pothos",
            otherNames = listOf("Devil's ivy"),
            oldLatinNames = listOf("Scindapsus aureus"),
        ),
        plant(latinName = "Spathiphyllum wallisii", commonName = "Peace lily"),
    )

fun numberedTestPlants(): List<Plant> =
    (25 downTo 1).map { number ->
        val padded = number.toString().padStart(2, '0')
        plant(latinName = "Faux specimen $padded", commonName = "Test plant $padded")
    }

suspend fun searchedIds(
    catalogue: PlantCatalogue,
    query: String,
): List<String> =
    SearchPlantsByNameUseCase(catalogue)(query)
        .toList()
        .flatMap { either -> either.fold({ emptyList() }, { suggestions -> suggestions.map { it.speciesId } }) }
