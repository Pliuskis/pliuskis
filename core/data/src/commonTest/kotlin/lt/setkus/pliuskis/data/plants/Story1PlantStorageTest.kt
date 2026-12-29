package lt.setkus.pliuskis.data.plants

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotBeBlank

private const val SCAN_KEPT_AT = 1_699_999_000_000L

class Story1PlantStorageTest :
    FunSpec({
        test("testStory1_aNewStorageOverTheSameFolderReturnsThePlantWithExactlyTheSavedValues") {
            plantTest {
                open().saved(MONSTERA_PLANT.copy(nickname = "Monty", room = "Kitchen"))

                val plant = open().plants().single()

                plant.id.shouldNotBeBlank()
                plant.speciesId shouldBe "monstera-deliciosa"
                plant.commonName shouldBe "Monstera"
                plant.latinName shouldBe "Monstera deliciosa"
                plant.basicCareOnly shouldBe false
                plant.nickname shouldBe "Monty"
                plant.room shouldBe "Kitchen"
                plant.createdAtMillis shouldBe SAVE_TIME
                plant.updatedAtMillis shouldBe SAVE_TIME
            }
        }

        test("testStory1_aNullCommonNameAndBasicCareOnlyAreReturnedAsSaved") {
            plantTest {
                open().saved(MONSTERA_PLANT.copy(commonName = null, basicCareOnly = true))

                val plant = open().plants().single()

                plant.commonName.shouldBeNull()
                plant.basicCareOnly shouldBe true
            }
        }

        test("testStory1_theSavedPlantReturnedBySaveIsTheStoredOne") {
            plantTest {
                val returned = open().saved(MONSTERA_PLANT.copy(nickname = " Monty ", photo = PHOTO))

                val reopened = open()
                reopened.comparable(reopened.plants().single()) shouldBe reopened.comparable(returned)
                reopened.photoOf(returned)?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testStory1_thePhotoReturnsTheSameBytesAfterTheKeptScanIsDeleted") {
            plantTest {
                val keptScans = openKeptScanStore("$folder/kept-scan-source")
                val scan = keptScans.add(listOf(PHOTO), SCAN_KEPT_AT)
                open().saved(MONSTERA_PLANT.copy(photo = scan.photos.first()))

                keptScans.delete(scan.id)

                val reopened = open()
                reopened.photoOf(reopened.plants().single())?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testStory1_aPlantSavedWithoutAPhotoHasNone") {
            plantTest {
                open().saved(MONSTERA_PLANT.copy(photo = null))

                val reopened = open()
                reopened.photoOf(reopened.plants().single()).shouldBeNull()
            }
        }

        listOf("  Monty " to "Monty", "" to null, "   " to null).forEachIndexed { index, (typed, stored) ->
            test("testStory1_theNicknameIsTrimmedAndBlankMeansNone_$index") {
                plantTest {
                    open().saved(MONSTERA_PLANT.copy(nickname = typed))

                    open().plants().single().nickname shouldBe stored
                }
            }
        }

        listOf(" Hallway " to "Hallway", "" to null, "   " to null).forEachIndexed { index, (typed, stored) ->
            test("testStory1_theRoomIsTrimmedAndBlankMeansNone_$index") {
                plantTest {
                    open().saved(MONSTERA_PLANT.copy(room = typed))

                    open().plants().single().room shouldBe stored
                }
            }
        }

        test("testStory1_savingTheSameSpeciesTwiceGivesTwoPlantsWithDifferentIds") {
            plantTest {
                val storage = open()
                storage.saved(MONSTERA_PLANT)
                storage.saved(MONSTERA_PLANT)

                val plants = open().plants()

                plants.size shouldBe 2
                plants[0].id shouldNotBe plants[1].id
            }
        }

        test("testStory1_observingPlantsEmitsTheCurrentListAndThenEverySave") {
            plantTest {
                open().saved(MONSTERA_PLANT.copy(nickname = "First"))
                val storage = open()

                storage.observe(Unit).test {
                    awaitItem().getOrNull()?.map { it.nickname } shouldBe listOf("First")
                    clock.now += 1_000
                    storage.saved(MONSTERA_PLANT.copy(nickname = "Second"))
                    awaitItem().getOrNull()?.map { it.nickname } shouldBe listOf("Second", "First")
                    clock.now += 1_000
                    storage.saved(MONSTERA_PLANT.copy(nickname = "Third"))
                    awaitItem().getOrNull()?.map { it.nickname } shouldBe listOf("Third", "Second", "First")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

        test("testStory1_plantsAreNewestFirstByCreatedTimeNotByTheOrderOfSaving") {
            plantTest {
                val storage = open()
                listOf("Newest" to 3_000L, "Oldest" to 1_000L, "Middle" to 2_000L).forEach { (name, time) ->
                    clock.now = time
                    storage.saved(MONSTERA_PLANT.copy(nickname = name))
                }

                open().plants().map { it.nickname } shouldBe listOf("Newest", "Middle", "Oldest")
            }
        }

        test("testStory1_plantsWithTheSameCreatedTimeKeepTheSameOrderOnEveryRead") {
            plantTest {
                val storage = open()
                repeat(6) { storage.saved(MONSTERA_PLANT.copy(nickname = "Twin $it")) }
                val first = storage.plants().map { it.id }

                val reads = List(3) { open().plants().map { it.id } } + listOf(storage.plants().map { it.id })

                first.size shouldBe 6
                reads.forEach { it shouldBe first }
            }
        }

        test("testStory1_observingThePlantsReadsNoPhotoFile") {
            plantTest {
                open().saved(MONSTERA_PLANT.copy(nickname = "First", photo = PHOTO))
                val storage = open()

                storage.observe(Unit).test {
                    awaitItem().getOrNull()?.map { it.nickname } shouldBe listOf("First")
                    clock.now += 1_000
                    storage.saved(MONSTERA_PLANT.copy(nickname = "Second", photo = OTHER_PHOTO))
                    awaitItem().getOrNull()?.map { it.nickname } shouldBe listOf("Second", "First")
                    cancelAndIgnoreRemainingEvents()
                }

                storage.reads.count { it.endsWith(".json") } shouldBe 3
                storage.reads.filterNot { it.endsWith(".json") }.shouldBeEmpty()
                storage.photoOf(storage.plants().first())?.toList() shouldBe OTHER_PHOTO.toList()
                storage.reads.count { it.endsWith(".jpg") } shouldBe 1
            }
        }

        test("testStory1_anEmptyStorageListsNoPlants") {
            plantTest {
                open().plants().shouldBeEmpty()
            }
        }

        test("testStory1_aStoredVersion1FixtureOpensWithAllPlantsAndFields") {
            plantTest {
                writeVersion1Fixture(folder)
                signIn("plant-fixture-account")

                val storage = open()
                val plants = storage.plants()

                plants.map { storage.comparable(it) } shouldBe
                    listOf(
                        listOf(
                            "11111111-1111-4111-8111-111111111111",
                            "monstera-deliciosa",
                            "Monstera",
                            "Monstera deliciosa",
                            false,
                            "Monty",
                            "Kitchen",
                            listOf<Byte>(-1, -40, -1, -32, 1, 2, 3),
                            1_700_000_900_000L,
                            1_700_000_900_000L,
                        ),
                        listOf(
                            "22222222-2222-4222-8222-222222222222",
                            "zamioculcas-zamiifolia",
                            null,
                            "Zamioculcas zamiifolia",
                            true,
                            null,
                            null,
                            null,
                            1_700_000_000_000L,
                            1_700_000_000_000L,
                        ),
                    )
            }
        }
    })
