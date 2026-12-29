package lt.setkus.pliuskis.data.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first

private suspend fun PlantRig.checkAFailedSaveLeavesTheListAndNoPhoto(fault: PlantFault) {
    open().saved(MONSTERA_PLANT.copy(nickname = "Before", photo = OTHER_PHOTO))
    val failing = open(fault)
    clock.now += 1_000

    val result = failing.save(MONSTERA_PLANT.copy(nickname = "Failed", photo = PHOTO)).first()

    result.isLeft() shouldBe true
    failing.plants().map { it.nickname } shouldBe listOf("Before")
    open().plants().map { it.nickname } shouldBe listOf("Before")
    filesHolding(PHOTO).shouldBeEmpty()
    filesHolding(OTHER_PHOTO).size shouldBe 1
}

private suspend fun PlantRig.checkTheOtherPlantIsUnaffectedBy(damage: (String) -> Unit) {
    val storage = open()
    storage.saved(MONSTERA_PLANT.copy(nickname = "Intact", photo = OTHER_PHOTO))
    clock.now += 1_000
    storage.saved(MONSTERA_PLANT.copy(nickname = "Damaged", photo = PHOTO))

    damage(filesHolding(PHOTO).single())

    val reopened = open()
    val plants = reopened.plants()
    plants.map { it.nickname } shouldBe listOf("Damaged", "Intact")
    reopened.photoOf(plants[0]).shouldBeNull()
    reopened.photoOf(plants[1])?.toList() shouldBe OTHER_PHOTO.toList()
}

class Story1PlantFailureTest :
    FunSpec({
        test("testStory1_aFailedPhotoWriteStoresNothing") {
            plantTest { checkAFailedSaveLeavesTheListAndNoPhoto(PlantFault.PHOTO_WRITE) }
        }

        test("testStory1_aFailedPlantWriteStoresNothingAndLeavesNoPhotoFile") {
            plantTest { checkAFailedSaveLeavesTheListAndNoPhoto(PlantFault.PLANT_WRITE) }
        }

        test("testStory1_aPlantWithAMissingPhotoFileIsListedWithoutAPhoto") {
            plantTest { checkTheOtherPlantIsUnaffectedBy(::removePlantFile) }
        }

        test("testStory1_aPlantWithAnUnreadablePhotoFileIsListedWithoutAPhoto") {
            plantTest { checkTheOtherPlantIsUnaffectedBy(::makePlantFileUnreadable) }
        }
    })
