package lt.setkus.pliuskis.data.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.auth.SignInCancelledException
import kotlin.coroutines.cancellation.CancellationException

private suspend fun PlantRig.seedBothAccounts(): PlantStorage {
    val storage = open()
    signIn(ACCOUNT_B)
    storage.saved(MONSTERA_PLANT.copy(nickname = "Of B", photo = OTHER_PHOTO))
    signIn(ACCOUNT_A)
    storage.saved(MONSTERA_PLANT.copy(nickname = "Of A", photo = PHOTO))
    return storage
}

private suspend fun PlantRig.namesOf(account: String): List<String?> {
    signIn(account)
    return open().plants().map { it.nickname }
}

private suspend fun PlantRig.checkNothingWasDeleted() {
    namesOf(ACCOUNT_A) shouldBe listOf("Of A")
    val stored = open()
    stored.photoOf(stored.plants().single())?.toList() shouldBe PHOTO.toList()
    namesOf(ACCOUNT_B) shouldBe listOf("Of B")
}

class Story1PlantAccountDeletionTest :
    FunSpec({
        test("testStory1_accountDeletionDeletesThePlantsAndPhotosOfThatAccountOnly") {
            plantTest {
                val storage = seedBothAccounts()
                leaveInterruptedSavePhoto(folder, ACCOUNT_A, ORPHAN_PHOTO)
                filesHolding(ORPHAN_PHOTO).shouldNotBeEmpty()

                val result = storage.deleteAccount(PlantAuthenticator(), PlantApple(), PlantApple())(Unit).first()

                result.isRight() shouldBe true
                filesHolding(PHOTO).shouldBeEmpty()
                filesHolding(ORPHAN_PHOTO).shouldBeEmpty()
                filesHolding(OTHER_PHOTO).shouldNotBeEmpty()
                namesOf(ACCOUNT_A).shouldBeEmpty()
                namesOf(ACCOUNT_B) shouldBe listOf("Of B")
            }
        }

        test("testStory1_plantDeletionCompletesWhenTheScreenThatStartedItCloses") {
            plantTest {
                val storage = seedBothAccounts()
                var screen: Job? = null
                val closingDuringDeletion = PlantAuthenticator(onDelete = { screen?.cancel() })
                val deletion = storage.deleteAccount(closingDuringDeletion, PlantApple(), PlantApple())

                coroutineScope {
                    val started = launch(start = CoroutineStart.LAZY) { deletion(Unit).first() }
                    screen = started
                    started.join()
                }

                filesHolding(PHOTO).shouldBeEmpty()
                namesOf(ACCOUNT_A).shouldBeEmpty()
                namesOf(ACCOUNT_B) shouldBe listOf("Of B")
            }
        }

        test("testStory1_aFailedBackendDeletionDeletesNoPlant") {
            plantTest {
                val storage = seedBothAccounts()
                val failing = PlantAuthenticator(onDelete = { error("backend down (test)") })

                val result = storage.deleteAccount(failing, PlantApple(), PlantApple())(Unit).first()

                result.isLeft() shouldBe true
                checkNothingWasDeleted()
            }
        }

        test("testStory1_aCancelledBackendDeletionDeletesNoPlant") {
            plantTest {
                val storage = seedBothAccounts()
                val asked = CompletableDeferred<Unit>()
                val hanging =
                    PlantAuthenticator(
                        onDelete = {
                            asked.complete(Unit)
                            awaitCancellation()
                        },
                    )
                val deletion = storage.deleteAccount(hanging, PlantApple(), PlantApple())
                coroutineScope {
                    val screen = launch { deletion(Unit).first() }
                    asked.await()

                    screen.cancelAndJoin()
                }

                checkNothingWasDeleted()
            }
        }

        test("testStory1_aCancelledAppleConfirmationDeletesNoPlant") {
            plantTest {
                val storage = seedBothAccounts()
                tokens.replaceWith(appleTokensFor(ACCOUNT_A))
                val cancelled = PlantApple(onCode = { throw SignInCancelledException(CancellationException()) })

                val result = storage.deleteAccount(PlantAuthenticator(), cancelled, cancelled)(Unit).first()

                result.isLeft() shouldBe true
                checkNothingWasDeleted()
            }
        }

        test("testStory1_theUserIsSignedOutWhenDeletingThePlantsFails") {
            plantTest {
                seedBothAccounts()
                val failing = open(PlantFault.DELETE)

                failing.deleteAccount(PlantAuthenticator(), PlantApple(), PlantApple())(Unit).first()

                tokens.observe().first() shouldBe null
                namesOf(ACCOUNT_A) shouldBe listOf("Of A")
            }
        }
    })
