package lt.setkus.pliuskis.shared

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlaceChange
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsViewModel
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.SavePlantViewModel
import lt.setkus.pliuskis.core.presentation.plants.newMyPlantsViewModel
import lt.setkus.pliuskis.core.presentation.plants.newPlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.newSavePlantViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget

class ScriptedPlants {
    private val plants = MutableStateFlow<List<ScriptedPlant>>(emptyList())
    private val saving = MutableStateFlow(ScriptedAnswer.WORKS)
    private val listing = MutableStateFlow(ScriptedAnswer.WORKS)
    private val placing = MutableStateFlow(ScriptedAnswer.WORKS)

    private val savePlant =
        object : BaseUseCase<NewPlant, Plant> {
            override fun invoke(param: NewPlant): Flow<Either<Throwable, Plant>> =
                flow {
                    val answer = saving.first { it != ScriptedAnswer.WAITS }
                    emit(Either.catch { store(answer, param) })
                }
        }

    private val setPlantPlace =
        object : BaseUseCase<PlantPlaceChange, Plant> {
            override fun invoke(param: PlantPlaceChange): Flow<Either<Throwable, Plant>> =
                flow {
                    val answer = placing.first { it != ScriptedAnswer.WAITS }
                    emit(Either.catch { place(answer, param) })
                }
        }

    private val observePlants =
        object : BaseUseCase<Unit, List<Plant>> {
            override fun invoke(param: Unit): Flow<Either<Throwable, List<Plant>>> =
                flow {
                    val answer = listing.first { it != ScriptedAnswer.WAITS }
                    if (answer == ScriptedAnswer.FAILS) {
                        emit(Either.Left(IllegalStateException("Scripted failure")))
                    } else {
                        plants.collect { saved -> emit(Either.Right(saved.map { it.plant })) }
                    }
                }
        }

    private val readPhoto =
        object : BaseUseCase<String, ByteArray?> {
            override fun invoke(param: String): Flow<Either<Throwable, ByteArray?>> =
                plants.map { saved -> Either.Right(saved.firstOrNull { it.plant.id == param }?.photo) }
        }

    fun createSavePlantViewModel(
        target: CareCardTarget,
        photo: ByteArray?,
    ): SavePlantViewModel = newSavePlantViewModel(target, photo, savePlant, observePlants)

    fun createPlantPlaceViewModel(plantId: String): PlantPlaceViewModel =
        newPlantPlaceViewModel(plantId, setPlantPlace, observePlants)

    fun createMyPlantsViewModel(): MyPlantsViewModel = newMyPlantsViewModel(observePlants, readPhoto)

    fun add(
        target: CareCardTarget,
        nickname: String?,
        room: String?,
        photo: ByteArray?,
    ) {
        add(
            NewPlant(
                speciesId = target.speciesId,
                commonName = target.commonName,
                latinName = target.latinName,
                basicCareOnly = target.basicCareOnly,
                nickname = nickname,
                room = room,
                photo = photo,
            ),
        )
    }

    fun answerSaves(answer: ScriptedAnswer) {
        saving.value = answer
    }

    fun answerPlaces(answer: ScriptedAnswer) {
        placing.value = answer
    }

    fun answerLists(answer: ScriptedAnswer) {
        listing.value = answer
    }

    private fun place(
        answer: ScriptedAnswer,
        change: PlantPlaceChange,
    ): Plant {
        check(answer == ScriptedAnswer.WORKS) { "Scripted failure" }
        plants.update { all ->
            all.map { if (it.plant.id == change.plantId) it.placedAt(change) else it }
        }
        return plants.value.first { it.plant.id == change.plantId }.plant
    }

    private fun store(
        answer: ScriptedAnswer,
        plant: NewPlant,
    ): Plant {
        check(answer == ScriptedAnswer.WORKS) { "Scripted failure" }
        return add(plant)
    }

    private fun add(plant: NewPlant): Plant {
        val number = plants.value.size + 1
        val saved =
            Plant(
                id = "scripted-$number",
                speciesId = plant.speciesId,
                commonName = plant.commonName,
                latinName = plant.latinName,
                basicCareOnly = plant.basicCareOnly,
                nickname = plant.nickname,
                room = plant.room,
                createdAtMillis = number.toLong(),
                updatedAtMillis = number.toLong(),
            )
        plants.update { listOf(ScriptedPlant(saved, plant.photo)) + it }
        return saved
    }
}

enum class ScriptedAnswer {
    WORKS,
    WAITS,
    FAILS,
}

private class ScriptedPlant(
    val plant: Plant,
    val photo: ByteArray?,
) {
    fun placedAt(change: PlantPlaceChange): ScriptedPlant = ScriptedPlant(plant.copy(place = change.place), photo)
}
