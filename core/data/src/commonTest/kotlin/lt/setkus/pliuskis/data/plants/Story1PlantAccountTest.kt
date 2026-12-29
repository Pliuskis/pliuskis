package lt.setkus.pliuskis.data.plants

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import arrow.core.Either
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.auth.RestoreSessionUseCase
import lt.setkus.pliuskis.core.auth.SessionRejectedException
import lt.setkus.pliuskis.core.auth.SignOutUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.data.aws.tokensOf

private suspend fun ReceiveTurbine<Either<Throwable, List<Plant>>>.awaitNames(
    expected: List<String>,
    allowed: Set<String>,
) {
    var names: List<String?>
    do {
        names = awaitItem().getOrNull().orEmpty().map { it.nickname }
        (names.toSet() - allowed) shouldBe emptySet()
    } while (names != expected)
}

private val UNREADABLE_ID_TOKENS =
    listOf(
        "not-a-jwt",
        "header.%%%.sig",
        idTokenWithClaims("""{"email":"someone@example.invalid"}"""),
        idTokenWithClaims("""{"sub":""}"""),
        idTokenWithClaims("not json"),
    )

class Story1PlantAccountTest :
    FunSpec({
        test("testStory1_anotherAccountSeesNoPlantsAndTheOwnerSeesThemAgain") {
            plantTest {
                val storage = open()
                storage.saved(MONSTERA_PLANT.copy(nickname = "Monty"))

                storage.session.clear()
                signIn(ACCOUNT_B)
                storage.plants().shouldBeEmpty()
                open().plants().shouldBeEmpty()

                signIn(ACCOUNT_A)
                open().plants().map { it.nickname } shouldBe listOf("Monty")
            }
        }

        test("testStory1_anActiveObserverFollowsTheSessionAndNeverShowsAnotherAccountsPlant") {
            plantTest {
                val storage = open()
                storage.saved(MONSTERA_PLANT.copy(nickname = "Of A"))

                storage.observe(Unit).test {
                    awaitNames(listOf("Of A"), setOf("Of A"))
                    signIn(ACCOUNT_B)
                    awaitNames(emptyList(), setOf("Of A"))
                    storage.saved(MONSTERA_PLANT.copy(nickname = "Of B"))
                    awaitNames(listOf("Of B"), setOf("Of B"))
                    signIn(ACCOUNT_A)
                    awaitNames(listOf("Of A"), setOf("Of A", "Of B"))
                    storage.session.clear()
                    awaitNames(emptyList(), setOf("Of A"))
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

        test("testStory1_signOutKeepsThePlantAndPhotoAndShowsNothingWithoutASession") {
            plantTest {
                val storage = open()
                storage.saved(MONSTERA_PLANT.copy(nickname = "Monty", photo = PHOTO))

                SignOutUseCase(PlantAuthenticator(), storage.session)(Unit).first()

                tokens.observe().first() shouldBe null
                storage.plants().shouldBeEmpty()
                signIn(ACCOUNT_A)
                val reopened = open()
                reopened.photoOf(reopened.plants().single())?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testStory1_aRefusedRefreshTokenKeepsThePlantAndPhoto") {
            plantTest {
                val storage = open()
                storage.saved(MONSTERA_PLANT.copy(nickname = "Monty", photo = PHOTO))
                val refusing = PlantAuthenticator(onRefresh = { throw SessionRejectedException() })

                RestoreSessionUseCase(refusing, storage.session)(Unit).first()

                tokens.observe().first() shouldBe null
                storage.plants().shouldBeEmpty()
                signIn(ACCOUNT_A)
                val reopened = open()
                reopened.photoOf(reopened.plants().single())?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testStory1_refreshedTokensOfTheSameAccountChangeNothingInTheList") {
            plantTest {
                val storage = open()
                val saved = storage.saved(MONSTERA_PLANT.copy(nickname = "Monty", photo = PHOTO))

                storage.observe(Unit).test {
                    awaitItem().getOrNull()?.map { storage.comparable(it) } shouldBe listOf(storage.comparable(saved))
                    storage.photoOf(saved)?.toList() shouldBe PHOTO.toList()
                    tokens.save(tokensFor(ACCOUNT_A, ""","exp":2000000000"""))
                    clock.now += 1_000
                    storage.saved(MONSTERA_PLANT.copy(nickname = "Second"))
                    var names: List<String?>
                    do {
                        names = awaitItem().getOrNull().orEmpty().map { it.nickname }
                        names.last() shouldBe "Monty"
                    } while (names != listOf("Second", "Monty"))
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

        UNREADABLE_ID_TOKENS.forEachIndexed { index, idToken ->
            test("testStory1_withoutAReadableSubASaveFailsNothingIsWrittenAndTheListIsEmpty_$index") {
                plantTest {
                    tokens.replaceWith(tokensOf(idToken))
                    val storage = open()

                    val result =
                        storage
                            .save(
                                MONSTERA_PLANT.copy(nickname = "Ownerless-nickname", photo = PHOTO),
                            ).first()

                    result.isLeft() shouldBe true
                    storage.plants().shouldBeEmpty()
                    filesHolding(PHOTO).shouldBeEmpty()
                    filesMentioning("Ownerless-nickname").shouldBeEmpty()
                    signIn(ACCOUNT_A)
                    open().plants().shouldBeEmpty()
                }
            }
        }

        test("testStory1_anotherAccountAndNoSessionGetNoPhotoForAPlantId") {
            plantTest {
                val storage = open()
                val plant = storage.saved(MONSTERA_PLANT.copy(photo = PHOTO))

                signIn(ACCOUNT_B)
                storage.saved(MONSTERA_PLANT.copy(photo = OTHER_PHOTO))
                storage.photoOf(plant).shouldBeNull()
                open().photoOf(plant).shouldBeNull()
                storage.session.clear()
                storage.photoOf(plant).shouldBeNull()

                signIn(ACCOUNT_A)
                storage.photoOf(plant)?.toList() shouldBe PHOTO.toList()
            }
        }

        test("testStory1_withNoSessionASaveFails") {
            plantTest {
                tokens.clear()

                val result = open().save(MONSTERA_PLANT.copy(photo = PHOTO)).first()

                result.isLeft() shouldBe true
                filesHolding(PHOTO).shouldBeEmpty()
            }
        }
    })
