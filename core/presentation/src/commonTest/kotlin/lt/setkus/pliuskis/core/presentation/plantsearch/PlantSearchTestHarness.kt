@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.plantsearch

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import arrow.core.Either
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plantsearch.Plant
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue
import lt.setkus.pliuskis.core.plantsearch.PlantSuggestion
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase

internal class FakePlantCatalogue(
    private val plants: List<Plant>,
) : PlantCatalogue {
    override suspend fun plants(): List<Plant> = plants
}

internal class DelayedSearch(
    private val delegate: BaseUseCase<String, List<PlantSuggestion>>,
    private val delaysMillis: Map<String, Long>,
) : BaseUseCase<String, List<PlantSuggestion>> {
    override fun invoke(param: String): Flow<Either<Throwable, List<PlantSuggestion>>> =
        flow {
            delay(delaysMillis[param] ?: 0L)
            emitAll(delegate(param))
        }
}

internal class FailingSearch(
    private val error: Throwable,
) : BaseUseCase<String, List<PlantSuggestion>> {
    override fun invoke(param: String): Flow<Either<Throwable, List<PlantSuggestion>>> =
        flow {
            emit(Either.Left(error))
        }
}

internal fun plant(
    latinName: String,
    commonName: String? = null,
    otherNames: List<String> = emptyList(),
    oldLatinNames: List<String> = emptyList(),
    photoUrl: String? = null,
): Plant =
    Plant(
        speciesId = latinName.lowercase().split(" ").joinToString("-"),
        latinName = latinName,
        commonName = commonName,
        otherNames = otherNames,
        oldLatinNames = oldLatinNames,
        reviewed = false,
        photoUrl = photoUrl,
    )

internal fun fixturePlants(): List<Plant> =
    listOf(
        plant(
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherNames = listOf("Swiss cheese plant", "Thai Constellation"),
            photoUrl = "https://upload.wikimedia.org/monstera-deliciosa.jpg",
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

internal fun fixtureSearch(plants: List<Plant> = fixturePlants()): SearchPlantsByNameUseCase =
    SearchPlantsByNameUseCase(FakePlantCatalogue(plants))

internal class PlantSearchHarness(
    private val search: BaseUseCase<String, List<PlantSuggestion>>,
    private val dispatcher: CoroutineDispatcher,
) {
    private val store = ViewModelStore()

    fun viewModel(): PlantSearchViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory {
                addInitializer(PlantSearchViewModel::class) { newPlantSearchViewModel(search, dispatcher) }
            },
        )[PlantSearchViewModel::class]

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runPlantSearchTest(
    search: BaseUseCase<String, List<PlantSuggestion>> = fixtureSearch(),
    block: suspend TestScope.(PlantSearchHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness = PlantSearchHarness(search, dispatcher)
            try {
                block(harness)
            } finally {
                harness.clear()
            }
        }
    } finally {
        Dispatchers.resetMain()
    }
}
