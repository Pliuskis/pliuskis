package lt.setkus.pliuskis.core.plantsearch

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.BaseUseCase

class SearchPlantsByNameUseCase(
    private val catalogue: PlantCatalogue,
) : BaseUseCase<String, List<PlantSuggestion>> {
    override fun invoke(param: String): Flow<Either<Throwable, List<PlantSuggestion>>> =
        flow {
            emit(Either.catch { PlantNameMatcher.suggestions(catalogue.plants(), param) })
        }
}
