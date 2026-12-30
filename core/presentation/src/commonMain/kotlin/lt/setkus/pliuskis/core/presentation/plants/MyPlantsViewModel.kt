package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plants.Plant
import kotlin.coroutines.cancellation.CancellationException
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

class MyPlantsViewModel internal constructor(
    private val observePlants: BaseUseCase<Unit, List<Plant>>,
    private val readPlantPhoto: BaseUseCase<String, ByteArray?>,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<MyPlantsState> =
        attempt
            .flatMapLatest {
                observePlants(Unit)
                    .map { result -> result.toState() }
                    .onStart { emit(MyPlantsState.Loading) }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, MyPlantsState.Loading)

    fun retry() {
        if (state.value == MyPlantsState.Error) attempt.update { it + 1 }
    }

    @Throws(CancellationException::class)
    suspend fun photo(plantId: String): ByteArray? = readPlantPhoto(plantId).first().getOrNull()
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newMyPlantsViewModel(
    observePlants: BaseUseCase<Unit, List<Plant>>,
    readPlantPhoto: BaseUseCase<String, ByteArray?>,
): MyPlantsViewModel = MyPlantsViewModel(observePlants, readPlantPhoto)

private fun Either<Throwable, List<Plant>>.toState(): MyPlantsState =
    fold(
        ifLeft = { MyPlantsState.Error },
        ifRight = { plants -> MyPlantsState.Content(plants.map { it.toListItem() }) },
    )

private fun Plant.toListItem(): PlantListItem {
    val name = nickname ?: commonName ?: latinName
    val secondLine =
        when {
            nickname != null -> commonName ?: latinName
            commonName != null -> latinName
            else -> null
        }
    return PlantListItem(id = id, name = name, secondLine = secondLine)
}
