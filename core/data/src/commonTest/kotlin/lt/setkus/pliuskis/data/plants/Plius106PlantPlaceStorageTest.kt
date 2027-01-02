package lt.setkus.pliuskis.data.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantPlaceChange
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance

private val ALL_ANSWERS =
    PlantPlace(
        window = WindowDirection.EAST,
        distance = WindowDistance.ONE_TO_TWO_METRES,
        warmth = RoomWarmth.COOL,
        nearHeater = true,
        drainageHole = DrainageHole.NO,
        home = PlantHome(cats = true, children = true),
    )

private suspend fun PlantStorage.place(
    plantId: String,
    place: PlantPlace,
) = setPlace(PlantPlaceChange(plantId, place)).first()

class Plius106PlantPlaceStorageTest :
    FunSpec({
        test("testPlius106_answersAreReadBackAfterTheAppRestartsAndNothingElseChanges") {
            plantTest {
                val plant = open().saved(MONSTERA_PLANT.copy(nickname = "Monty", room = "Kitchen", photo = PHOTO))
                clock.now = SAVE_TIME + 5

                open().place(plant.id, ALL_ANSWERS).isRight() shouldBe true

                val reopened = open()
                reopened.plants() shouldBe listOf(plant.copy(place = ALL_ANSWERS, updatedAtMillis = SAVE_TIME + 5))
                reopened.photoOf(plant)?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testPlius106_skippedAnswersStayUnset") {
            plantTest {
                val storage = open()
                val plant = storage.saved(MONSTERA_PLANT)
                plant.place shouldBe PlantPlace()
                val onlyWarmth = PlantPlace(warmth = RoomWarmth.WARM, nearHeater = false)

                storage.place(plant.id, onlyWarmth)

                open().plants().single().place shouldBe onlyWarmth
            }
        }

        test("testPlius106_plantsSavedBeforeTheQuestionsExistedHaveNoAnswersAndCanGetThem") {
            plantTest {
                writeVersion1Fixture(folder)
                signIn("plant-fixture-account")
                val storage = open()
                val old = storage.plants()
                old.map { it.place } shouldBe listOf(PlantPlace(), PlantPlace())

                storage.place(old.first().id, ALL_ANSWERS).isRight() shouldBe true

                storage.plants().map { it.place } shouldBe listOf(ALL_ANSWERS, PlantPlace())
            }
        }

        test("testPlius106_anotherAccountCannotChangeAPlant") {
            plantTest {
                val storage = open()
                val plant = storage.saved(MONSTERA_PLANT)
                signIn(ACCOUNT_B)

                storage.place(plant.id, ALL_ANSWERS).isLeft() shouldBe true

                storage.plants().shouldBeEmpty()
                signIn(ACCOUNT_A)
                storage.plants() shouldBe listOf(plant)
            }
        }

        test("testPlius106_answersAreNotStoredSignedOut") {
            plantTest {
                val storage = open()
                val plant = storage.saved(MONSTERA_PLANT)
                storage.session.clear()

                storage.place(plant.id, ALL_ANSWERS).isLeft() shouldBe true

                signIn(ACCOUNT_A)
                storage.plants() shouldBe listOf(plant)
            }
        }

        test("testPlius106_aFailedWriteKeepsThePlantAsItWas") {
            plantTest {
                val plant = open().saved(MONSTERA_PLANT)

                open(PlantFault.PLANT_WRITE).place(plant.id, ALL_ANSWERS).isLeft() shouldBe true

                open().plants() shouldBe listOf(plant)
            }
        }
    })
