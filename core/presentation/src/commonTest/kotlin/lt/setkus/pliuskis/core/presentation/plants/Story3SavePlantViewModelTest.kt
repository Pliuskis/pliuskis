package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.scan.ScanClock

private val SUGGESTIONS = listOf("Living room", "Bedroom", "Kitchen", "Bathroom", "Office")
private val MONSTERA = CareCardTarget("monstera-deliciosa", "Monstera", "Monstera deliciosa", false)
private val UNNAMED = CareCardTarget("zamioculcas-zamiifolia", null, "Zamioculcas zamiifolia", true)
private val PHOTO_BYTES = byteArrayOf(1, 2, 3, 4)

private class SavingPlants : PlantRepository {
    private val accounts = mutableMapOf<String, MutableStateFlow<List<Plant>>>()
    val added = mutableListOf<Pair<String, NewPlant>>()
    var gate: CompletableDeferred<Unit>? = null
    var failing = false
    var attempts = 0

    fun put(
        account: String,
        vararg rooms: String?,
    ) {
        of(account).value = rooms.mapIndexed { index, room -> plant("$account-$index").copy(room = room) }
    }

    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant {
        attempts += 1
        gate?.await()
        check(!failing) { "disk-full" }
        added += accountId to plant
        return Plant(
            id = "saved-${added.size}",
            speciesId = plant.speciesId,
            commonName = plant.commonName,
            latinName = plant.latinName,
            basicCareOnly = plant.basicCareOnly,
            nickname = plant.nickname,
            room = plant.room,
            createdAtMillis = savedAtMillis,
            updatedAtMillis = savedAtMillis,
        )
    }

    override fun observe(accountId: String): Flow<List<Plant>> = of(accountId)

    override suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray? = null

    override suspend fun setPlace(
        accountId: String,
        plantId: String,
        place: PlantPlace,
        changedAtMillis: Long,
    ): Plant = error("The sheet stores no answers")

    override suspend fun deleteAll(accountId: String) = error("The sheet deletes nothing")

    private fun of(account: String) = accounts.getOrPut(account) { MutableStateFlow(emptyList()) }
}

private class SheetHarness(
    private val scope: TestScope,
) {
    val plants = SavingPlants()
    val session = SessionTokens(ACCOUNT_A)
    private val store = ViewModelStore()
    private var opened = 0

    fun open(
        target: CareCardTarget = MONSTERA,
        photo: ByteArray? = PHOTO_BYTES,
        draft: SavePlantDraft = SavePlantDraft(),
    ): SavePlantViewModel {
        opened += 1
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(SavePlantViewModel::class) {
                        SavePlantViewModel(
                            target,
                            photo,
                            SavePlantUseCase(plants, session, ScanClock { 42L }),
                            ObservePlantsUseCase(plants, session),
                            draft,
                        )
                    }
                },
            )["sheet-$opened", SavePlantViewModel::class]
        settle()
        return viewModel
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settle() = scope.testScheduler.runCurrent()

    fun save(viewModel: SavePlantViewModel) {
        viewModel.save()
        settle()
    }

    fun stored(): NewPlant = plants.added.single().second

    fun close() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runSheetTest(block: suspend SheetHarness.() -> Unit) =
    runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val harness = SheetHarness(this)
        try {
            harness.block()
        } finally {
            harness.close()
            Dispatchers.resetMain()
        }
    }

private val SavePlantViewModel.now: SavePlantState get() = state.value

private fun SavePlantViewModel.typeRoom(text: String) {
    openNewRoom()
    setNewRoom(text)
}

class Story3SavePlantViewModelTest :
    FunSpec({
        test("testStory3_theSheetStartsEmptyWithTheFiveRoomsAndNoneSelected") {
            runSheetTest {
                val viewModel = open()

                viewModel.now shouldBe SavePlantState(rooms = SUGGESTIONS)
                viewModel.now.nickname shouldBe ""
                viewModel.now.room.shouldBeNull()
                viewModel.now.newRoom.shouldBeNull()
                viewModel.photo?.toList() shouldBe PHOTO_BYTES.toList()
            }
        }

        test("testStory3_tappingARoomSelectsOnlyItAndTappingItAgainClears") {
            runSheetTest {
                val viewModel = open()

                viewModel.toggleRoom("Kitchen")
                viewModel.now.room shouldBe "Kitchen"
                viewModel.toggleRoom("Bedroom")
                viewModel.now.room shouldBe "Bedroom"
                viewModel.toggleRoom("Bedroom")
                viewModel.now.room.shouldBeNull()
            }
        }

        test("testStory3_savingNothingChosenStoresNoRoomAndNoNickname") {
            runSheetTest {
                val viewModel = open()
                viewModel.setNickname("   ")

                save(viewModel)

                stored().nickname.shouldBeNull()
                stored().room.shouldBeNull()
            }
        }

        test("testStory3_anAddedRoomIsShownAndSelected") {
            runSheetTest {
                val viewModel = open()

                viewModel.typeRoom("Hallway")
                viewModel.addRoom()
                settle()

                viewModel.now.rooms.take(5) shouldBe SUGGESTIONS
                viewModel.now.rooms shouldContain "Hallway"
                viewModel.now.room shouldBe "Hallway"
            }
        }

        test("testStory3_addingASuggestedNameInOtherCaseSelectsTheSuggestion") {
            runSheetTest {
                val viewModel = open()

                viewModel.typeRoom(" kitchen ")
                viewModel.addRoom()

                viewModel.now.room shouldBe "Kitchen"
                viewModel.now.rooms shouldBe SUGGESTIONS
            }
        }

        test("testStory3_addingBlankTextAddsNothing") {
            runSheetTest {
                val viewModel = open()
                viewModel.toggleRoom("Office")

                viewModel.typeRoom("   ")
                viewModel.addRoom()

                viewModel.now.rooms shouldBe SUGGESTIONS
                viewModel.now.room shouldBe "Office"
            }
        }

        test("testStory3_textLeftInTheRoomFieldIsSavedAsTheRoom") {
            runSheetTest {
                val viewModel = open()
                viewModel.toggleRoom("Office")
                viewModel.typeRoom("  Hallway ")

                save(viewModel)

                stored().room shouldBe "Hallway"
            }
        }

        test("testStory3_textLeftInTheRoomFieldThatMatchesASuggestionSavesTheSuggestion") {
            runSheetTest {
                val viewModel = open()
                viewModel.typeRoom("LIVING ROOM")

                save(viewModel)

                stored().room shouldBe "Living room"
            }
        }

        test("testStory3_blankTextInTheRoomFieldKeepsTheSelectedRoom") {
            runSheetTest {
                val viewModel = open()
                viewModel.toggleRoom("Office")
                viewModel.typeRoom("  ")

                save(viewModel)

                stored().room shouldBe "Office"
            }
        }

        test("testStory3_theAccountsOtherRoomsFollowOfficeAlphabeticallyAndOnce") {
            runSheetTest {
                plants.put(ACCOUNT_A, "Hallway", "attic", "Kitchen", null, "Hallway", "Cellar")
                plants.put(ACCOUNT_B, "Garage")

                val viewModel = open()

                viewModel.now.rooms shouldBe SUGGESTIONS + listOf("attic", "Cellar", "Hallway")
                viewModel.now.room.shouldBeNull()
            }
        }

        test("testStory3_addingARoomAPlantAlreadyUsesSelectsItWithoutRepeatingIt") {
            runSheetTest {
                plants.put(ACCOUNT_A, "Hallway")
                val viewModel = open()

                viewModel.typeRoom("hallway")
                viewModel.addRoom()

                viewModel.now.room shouldBe "Hallway"
                viewModel.now.rooms shouldBe SUGGESTIONS + "Hallway"
            }
        }

        test("testStory3_theNicknameIsCutAt40AndTheRoomAt30Characters") {
            runSheetTest {
                val viewModel = open()

                viewModel.setNickname("n".repeat(40))
                viewModel.now.nickname shouldBe "n".repeat(40)
                viewModel.setNickname("a".repeat(55))
                viewModel.now.nickname shouldBe "a".repeat(40)
                viewModel.typeRoom("r".repeat(31))

                viewModel.now.newRoom shouldBe "r".repeat(30)
            }
        }

        test("testStory3_saveStoresTheTargetTheTypedValuesAndThePhotoForTheAccount") {
            runSheetTest {
                val viewModel = open(target = UNNAMED)
                viewModel.setNickname("  Zed ")
                viewModel.toggleRoom("Bathroom")

                save(viewModel)

                val (account, plant) = plants.added.single()
                account shouldBe ACCOUNT_A
                plant.speciesId shouldBe "zamioculcas-zamiifolia"
                plant.commonName.shouldBeNull()
                plant.latinName shouldBe "Zamioculcas zamiifolia"
                plant.basicCareOnly shouldBe true
                plant.nickname shouldBe "Zed"
                plant.room shouldBe "Bathroom"
                plant.photo?.toList() shouldBe PHOTO_BYTES.toList()
                viewModel.now.savedName shouldBe "Zed"
            }
        }

        test("testStory3_theSavedNameIsTheCommonNameElseTheLatinName") {
            runSheetTest {
                val named = open()
                save(named)
                val unnamed = open(target = UNNAMED, photo = null)
                save(unnamed)

                named.now.savedName shouldBe "Monstera"
                unnamed.now.savedName shouldBe "Zamioculcas zamiifolia"
                plants.added
                    .last()
                    .second.photo
                    .shouldBeNull()
            }
        }

        test("testStory3_whileASaveRunsItIsSavingAndASecondSaveAddsNothing") {
            runSheetTest {
                plants.gate = CompletableDeferred()
                val viewModel = open()

                viewModel.save()
                viewModel.save()
                settle()
                viewModel.save()
                settle()

                viewModel.now.saving shouldBe true
                viewModel.now.savedName.shouldBeNull()
                plants.attempts shouldBe 1

                checkNotNull(plants.gate).complete(Unit)
                settle()
                viewModel.save()
                settle()

                viewModel.now.savedName shouldBe "Monstera"
                plants.added.size shouldBe 1
            }
        }

        test("testStory3_aFailedSaveKeepsTheValuesAndSaveTriesAgain") {
            runSheetTest {
                plants.failing = true
                val viewModel = open()
                viewModel.setNickname("Monty")
                viewModel.toggleRoom("Kitchen")

                save(viewModel)

                viewModel.now.failed shouldBe true
                viewModel.now.saving shouldBe false
                viewModel.now.savedName.shouldBeNull()
                viewModel.now.nickname shouldBe "Monty"
                viewModel.now.room shouldBe "Kitchen"
                viewModel.photo?.toList() shouldBe PHOTO_BYTES.toList()
                plants.added.shouldBeEmpty()

                plants.failing = false
                plants.gate = CompletableDeferred()
                save(viewModel)
                viewModel.now.failed shouldBe false
                checkNotNull(plants.gate).complete(Unit)
                settle()

                viewModel.now.savedName shouldBe "Monty"
                stored().photo?.toList() shouldBe PHOTO_BYTES.toList()
            }
        }

        test("testStory3_aDraftRestoresTheNicknameTheRoomAndTheRoomField") {
            runSheetTest {
                val viewModel = open(photo = null, draft = SavePlantDraft("Monty", "Hallway", "Att"))

                viewModel.now.nickname shouldBe "Monty"
                viewModel.now.room shouldBe "Hallway"
                viewModel.now.rooms shouldContain "Hallway"
                viewModel.now.newRoom shouldBe "Att"
                viewModel.photo.shouldBeNull()
            }
        }

        test("testStory3_aSaveWithoutASessionFailsAndStoresNothing") {
            runSheetTest {
                val viewModel = open()
                session.clear()

                save(viewModel)

                viewModel.now.failed shouldBe true
                viewModel.now.savedName.shouldBeNull()
                plants.added.shouldBeEmpty()
            }
        }
    })
