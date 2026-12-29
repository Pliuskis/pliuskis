package lt.setkus.pliuskis.core.carecard

import app.cash.turbine.test
import arrow.core.Either
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

private const val PLANT = "monstera-deliciosa"
private val OLD = CheckedCareCard(cardOf("1-a"), checkedAtMillis = 1_000L)
private val NEW = CheckedCareCard(cardOf("2-b"), checkedAtMillis = 2_000L)

class Story2OpenCareCardUseCaseTest :
    FunSpec({
        test("testStory2_theCopyIsEmittedBeforeTheBackendAnswers") {
            runTest {
                val answer = CompletableDeferred<CheckedCareCard>()
                val repository = FakeCareCardRepository(OLD) { answer.await() }

                OpenCareCardUseCase(repository, FixedConnectivity(true))(PLANT).test {
                    awaitItem() shouldBe Either.Right(CareCardUpdate(OLD.card, 1_000L, current = false))
                    expectNoEvents()
                    answer.complete(NEW)
                    awaitItem() shouldBe Either.Right(CareCardUpdate(NEW.card, 2_000L, current = true))
                    awaitComplete()
                }
            }
        }

        test("testStory2_withoutACopyOnlyTheAnswerIsEmitted") {
            runTest {
                val repository = FakeCareCardRepository { NEW }

                OpenCareCardUseCase(repository, FixedConnectivity(true))(PLANT).toList() shouldBe
                    listOf(Either.Right(CareCardUpdate(NEW.card, 2_000L, current = true)))
            }
        }

        test("testStory2_aFailureFollowsTheCopyAndKeepsItsKind") {
            runTest {
                val failure = CareCardUnavailableException(503)
                val repository = FakeCareCardRepository(OLD) { throw failure }

                OpenCareCardUseCase(repository, FixedConnectivity(true))(PLANT).toList() shouldBe
                    listOf(
                        Either.Right(CareCardUpdate(OLD.card, 1_000L, current = false)),
                        Either.Left(failure),
                    )
            }
        }

        test("testStory2_offlineNothingIsAskedAndTheFailureIsNoConnection") {
            runTest {
                val repository = FakeCareCardRepository(OLD) { NEW }

                val updates = OpenCareCardUseCase(repository, FixedConnectivity(false))(PLANT).toList()

                updates.size shouldBe 2
                updates.first() shouldBe Either.Right(CareCardUpdate(OLD.card, 1_000L, current = false))
                updates.last().leftOrNull().shouldBeInstanceOf<CareCardNetworkException>()
                repository.checks shouldBe 0
            }
        }
    })
