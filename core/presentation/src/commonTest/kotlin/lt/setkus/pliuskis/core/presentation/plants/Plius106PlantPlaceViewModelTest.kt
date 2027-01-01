package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.SetPlantPlaceUseCase
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import lt.setkus.pliuskis.core.scan.ScanClock

private const val CHANGE_TIME = 42L

private class PlaceHarness(
    private val scope: TestScope,
) {
    val plants = ScriptedPlants().apply { put(ACCOUNT_A, plant("new")) }
    val session = SessionTokens(ACCOUNT_A)
    private val store = ViewModelStore()
    private var opened = 0

    fun open(draft: PlantPlaceDraft = PlantPlaceDraft()): PlantPlaceViewModel {
        opened += 1
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(PlantPlaceViewModel::class) {
                        PlantPlaceViewModel(
                            "new",
                            SetPlantPlaceUseCase(plants, session, ScanClock { CHANGE_TIME }),
                            ObservePlantsUseCase(plants, session),
                            draft,
                        )
                    }
                },
            )["place-$opened", PlantPlaceViewModel::class]
        settle()
        return viewModel
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settle() = scope.testScheduler.runCurrent()

    suspend fun stored(): PlantPlace =
        plants
            .observe(ACCOUNT_A)
            .first()
            .first { it.id == "new" }
            .place

    fun close() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runPlaceTest(block: suspend PlaceHarness.() -> Unit) =
    runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val harness = PlaceHarness(this)
        try {
            harness.block()
        } finally {
            harness.close()
            Dispatchers.resetMain()
        }
    }

private val PlantPlaceViewModel.now: PlantPlaceState get() = state.value

class Plius106PlantPlaceViewModelTest :
    FunSpec({
        test("testPlius106_theFourQuestionsComeInOrderAndTheirAnswersAreStoredWithThePlant") {
            runPlaceTest {
                val viewModel = open()

                viewModel.now.question shouldBe PlantPlaceQuestion.WINDOW
                viewModel.chooseWindow(WindowDirection.EAST)
                viewModel.chooseDistance(WindowDistance.FURTHER)
                viewModel.next()
                viewModel.now.question shouldBe PlantPlaceQuestion.WARMTH
                viewModel.chooseWarmth(RoomWarmth.WARM)
                viewModel.setNearHeater(true)
                viewModel.next()
                viewModel.now.question shouldBe PlantPlaceQuestion.DRAINAGE
                viewModel.chooseDrainageHole(DrainageHole.NOT_SURE)
                viewModel.next()
                viewModel.now.question shouldBe PlantPlaceQuestion.HOME
                viewModel.toggleCats()
                viewModel.toggleChildren()
                stored() shouldBe PlantPlace()
                viewModel.next()
                settle()

                viewModel.now.finished shouldBe true
                stored() shouldBe
                    PlantPlace(
                        window = WindowDirection.EAST,
                        distance = WindowDistance.FURTHER,
                        warmth = RoomWarmth.WARM,
                        nearHeater = true,
                        drainageHole = DrainageHole.NOT_SURE,
                        home = PlantHome(cats = true, children = true),
                    )
            }
        }

        test("testPlius106_skippingEveryQuestionFinishesAndStoresNothing") {
            runPlaceTest {
                plants.failingWrites = true
                val viewModel = open()

                repeat(4) { viewModel.skip() }

                viewModel.now.finished shouldBe true
                stored() shouldBe PlantPlace()
            }
        }

        test("testPlius106_aSkippedQuestionForgetsWhatWasChosenOnIt") {
            runPlaceTest {
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.SOUTH)
                viewModel.skip()
                viewModel.chooseWarmth(RoomWarmth.COOL)
                viewModel.next()
                viewModel.skip()
                viewModel.skip()
                settle()

                stored() shouldBe PlantPlace(warmth = RoomWarmth.COOL, nearHeater = false)
            }
        }

        test("testPlius106_nextWithoutAnAnswerLeavesItUnset") {
            runPlaceTest {
                val viewModel = open()

                repeat(4) { viewModel.next() }
                settle()

                viewModel.now.finished shouldBe true
                stored() shouldBe PlantPlace()
            }
        }

        test("testPlius106_backReturnsToTheQuestionWithItsAnswer") {
            runPlaceTest {
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.NORTH)
                viewModel.next()

                viewModel.back()

                viewModel.now.question shouldBe PlantPlaceQuestion.WINDOW
                viewModel.now.answers.window shouldBe WindowDirection.NORTH
                viewModel.now.finished shouldBe false
            }
        }

        test("testPlius106_closingTheFirstQuestionKeepsTheAnswersGivenWithNext") {
            runPlaceTest {
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.NORTH)
                viewModel.next()
                viewModel.chooseWarmth(RoomWarmth.WARM)
                viewModel.back()

                viewModel.back()
                settle()

                viewModel.now.finished shouldBe true
                stored() shouldBe PlantPlace(window = WindowDirection.NORTH)
            }
        }

        test("testPlius106_closingFinishesEvenWhenStoringFails") {
            runPlaceTest {
                plants.failingWrites = true
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.NORTH)
                viewModel.next()
                viewModel.back()

                viewModel.back()
                settle()

                viewModel.now.finished shouldBe true
            }
        }

        test("testPlius106_aFailedStoreIsSaidAndNextTriesAgain") {
            runPlaceTest {
                plants.failingWrites = true
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.WEST)
                viewModel.next()
                repeat(3) { viewModel.skip() }
                settle()

                viewModel.now.failed shouldBe true
                viewModel.now.finished shouldBe false
                viewModel.now.question shouldBe PlantPlaceQuestion.HOME

                plants.failingWrites = false
                viewModel.next()
                settle()

                viewModel.now.finished shouldBe true
                stored() shouldBe PlantPlace(window = WindowDirection.WEST)
            }
        }

        test("testPlius106_skippingAfterAFailedStoreFinishesWithoutTheAnswers") {
            runPlaceTest {
                plants.failingWrites = true
                val viewModel = open()
                viewModel.chooseWindow(WindowDirection.WEST)
                viewModel.next()
                repeat(3) { viewModel.skip() }
                settle()

                viewModel.skip()

                viewModel.now.finished shouldBe true
                viewModel.now.failed shouldBe false
            }
        }

        test("testPlius106_whoLivesAtHomeIsFilledInFromThePlantAnsweredLast") {
            runPlaceTest {
                plants.put(
                    ACCOUNT_A,
                    plant("new"),
                    plant("older").copy(updatedAtMillis = 2L, place = PlantPlace(home = PlantHome(dogs = true))),
                    plant("latest").copy(updatedAtMillis = 3L, place = PlantPlace(home = PlantHome(cats = true))),
                    plant("skipped").copy(updatedAtMillis = 4L),
                )
                val viewModel = open()

                viewModel.now.answers shouldBe PlantPlace(home = PlantHome(cats = true))
                repeat(3) { viewModel.skip() }
                viewModel.next()
                settle()

                stored() shouldBe PlantPlace(home = PlantHome(cats = true))
            }
        }

        test("testPlius106_nobodyAtHomeClearsTheOthersAndIsAnAnswer") {
            runPlaceTest {
                val viewModel = open()
                viewModel.toggleCats()
                viewModel.chooseNobodyAtHome()
                viewModel.now.answers.home shouldBe PlantHome()
                viewModel.toggleDogs()
                viewModel.now.answers.home shouldBe PlantHome(dogs = true)
                viewModel.toggleDogs()
                viewModel.now.answers.home shouldBe null
            }
        }

        test("testPlius106_aRestoredDraftContinuesWhereItWas") {
            runPlaceTest {
                val first = open()
                first.chooseWindow(WindowDirection.EAST)
                first.next()
                first.chooseWarmth(RoomWarmth.COOL)

                val restored = open(first.draft)

                restored.now shouldBe first.now
                restored.skip()
                restored.skip()
                restored.skip()
                settle()
                stored() shouldBe PlantPlace(window = WindowDirection.EAST)
            }
        }
    })
