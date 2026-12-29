package lt.setkus.pliuskis.core.presentation.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private fun MyPlantsState.ids(): List<String> = (this as? MyPlantsState.Content)?.plants.orEmpty().map { it.id }

private fun MyPlantsState.lines(): List<Pair<String, String?>> =
    shouldBeInstanceOf<MyPlantsState.Content>().plants.map { it.name to it.secondLine }

class Story2MyPlantsViewModelTest :
    FunSpec({
        test("testStory2_loadsUntilThePlantsAreReadThenShowsThemInStorageOrder") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("newest"), plant("oldest"))
                harness.plants.holdReads(ACCOUNT_A)

                harness.open()
                harness.states shouldBe listOf(MyPlantsState.Loading)
                harness.plants.release(ACCOUNT_A)
                harness.settle()

                harness.states.last().ids() shouldBe listOf("newest", "oldest")
            }
        }

        test("testStory2_aPlantSavedWhileTheListIsOpenAppears") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("first"))
                val viewModel = harness.open()

                harness.plants.put(ACCOUNT_A, plant("second"), plant("first"))
                harness.settle()

                viewModel.state.value.ids() shouldBe listOf("second", "first")
            }
        }

        test("testStory2_namesEachPlantByNicknameThenCommonNameThenLatinName") {
            runMyPlantsTest { harness ->
                harness.plants.put(
                    ACCOUNT_A,
                    plant("1", nickname = "Monty"),
                    plant("2"),
                    plant("3", commonName = null),
                    plant("4", commonName = null, nickname = "Monty"),
                )

                val viewModel = harness.open()

                viewModel.state.value.lines() shouldBe
                    listOf(
                        "Monty" to "Monstera",
                        "Monstera" to "Monstera deliciosa",
                        "Monstera deliciosa" to null,
                        "Monty" to "Monstera deliciosa",
                    )
            }
        }

        test("testStory2_aFailedReadIsAnErrorAndTryAgainReadsAgain") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("first"))
                harness.plants.failingReads = true

                val viewModel = harness.open()
                viewModel.state.value shouldBe MyPlantsState.Error
                harness.plants.failingReads = false
                viewModel.retry()
                harness.settle()

                viewModel.state.value.ids() shouldBe listOf("first")
            }
        }

        test("testStory2_tryAgainThatFailsAgainStaysAnErrorAndCanBeRepeated") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("first"))
                harness.plants.failingReads = true
                val viewModel = harness.open()

                viewModel.retry()
                harness.settle()
                viewModel.state.value shouldBe MyPlantsState.Error
                harness.plants.failingReads = false
                viewModel.retry()
                harness.settle()

                viewModel.state.value.ids() shouldBe listOf("first")
            }
        }

        test("testStory2_readsThePhotoOfOnePlant") {
            runMyPlantsTest { harness ->
                harness.plants.photos["$ACCOUNT_A/first"] = byteArrayOf(1, 2, 3)
                val viewModel = harness.open()

                viewModel.photo("first")?.toList() shouldBe listOf<Byte>(1, 2, 3)
                viewModel.photo("without-photo") shouldBe null
            }
        }

        test("testStory2_aPhotoThatCannotBeReadIsNoPhoto") {
            runMyPlantsTest { harness ->
                val viewModel = harness.open()
                harness.plants.failingReads = true

                viewModel.photo("first") shouldBe null
            }
        }

        test("testStory2_anotherAccountNeverSeesThePreviousPlantsWhileItsOwnAreStillLoading") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("of-a"))
                harness.plants.put(ACCOUNT_B, plant("of-b"))
                harness.plants.holdReads(ACCOUNT_B)
                val viewModel = harness.open()
                viewModel.state.value.ids() shouldBe listOf("of-a")

                harness.signOut()
                val before = harness.states.size
                harness.signIn(ACCOUNT_B)

                viewModel.state.value.ids() shouldNotContain "of-a"
                harness.plants.release(ACCOUNT_B)
                harness.settle()
                harness.states.drop(before).flatMap { it.ids() } shouldNotContain "of-a"
                viewModel.state.value.ids() shouldBe listOf("of-b")
            }
        }

        test("testStory2_anAccountThatReplacesAnotherHidesThePreviousPlantsAtOnce") {
            runMyPlantsTest { harness ->
                harness.plants.put(ACCOUNT_A, plant("of-a"))
                harness.plants.holdReads(ACCOUNT_B)
                val viewModel = harness.open()
                viewModel.state.value.ids() shouldBe listOf("of-a")

                harness.signIn(ACCOUNT_B)

                viewModel.state.value.ids() shouldNotContain "of-a"
            }
        }
    })
