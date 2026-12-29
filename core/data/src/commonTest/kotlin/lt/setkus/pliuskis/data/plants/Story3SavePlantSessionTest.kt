package lt.setkus.pliuskis.data.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore

private const val DELETION_HEAD_START_MILLIS = 2_000L

private class HeldFirstRead(
    private val real: TokenStore,
) : TokenStore by real {
    val asked = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    private var held = false

    override fun observe(): Flow<AuthTokens?> =
        flow {
            if (!held) {
                held = true
                val atSubscription = real.observe().first()
                asked.complete(Unit)
                release.await()
                emit(atSubscription)
            }
            emitAll(real.observe())
        }
}

private suspend fun PlantRig.saveWhile(meanwhile: suspend (PlantStorage) -> Unit) {
    val held = HeldFirstRead(tokens)
    val storage = openPlantStorage(folder, held, clock, null)
    try {
        coroutineScope {
            val saving = async { storage.save(MONSTERA_PLANT.copy(nickname = "Monty", photo = PHOTO)).first() }
            held.asked.await()
            val change = async { meanwhile(storage) }
            withContext(Dispatchers.Default) {
                withTimeoutOrNull(DELETION_HEAD_START_MILLIS) { change.join() }
            }
            held.release.complete(Unit)
            change.await()
            saving.await()
        }
    } finally {
        storage.close()
    }
}

private fun PlantRig.checkNothingIsStored() {
    filesHolding(PHOTO).shouldBeEmpty()
    filesMentioning("Monty").shouldBeEmpty()
}

private suspend fun PlantRig.checkASaveStoresNothing(storage: PlantStorage) {
    val result = storage.save(MONSTERA_PLANT.copy(nickname = "Monty", photo = PHOTO)).first()

    result.isLeft() shouldBe true
    checkNothingIsStored()
}

class Story3SavePlantSessionTest :
    FunSpec({
        test("testStory3_aSaveAfterTheSessionEndedStoresNothing") {
            plantTest {
                val storage = open()
                storage.session.clear()

                checkASaveStoresNothing(storage)
            }
        }

        test("testStory3_aSaveAfterTheAccountWasDeletedStoresNothing") {
            plantTest {
                val storage = open()
                storage.deleteAccount(PlantAuthenticator(), PlantApple(), PlantApple())(Unit).first()

                checkASaveStoresNothing(storage)
            }
        }

        test("testStory3_aSessionThatEndsWhileASaveRunsStoresNothing") {
            plantTest {
                saveWhile { it.session.clear() }

                checkNothingIsStored()
            }
        }

        test("testStory3_anotherAccountSigningInWhileASaveRunsGetsNoPlant") {
            plantTest {
                saveWhile {
                    it.session.clear()
                    signIn(ACCOUNT_B)
                }

                checkNothingIsStored()
                val storage = open()
                storage.plants().shouldBeEmpty()
            }
        }

        test("testStory3_anAccountDeletedWhileASaveRunsKeepsNoPlantOfIt") {
            plantTest {
                saveWhile { it.deleteAccount(PlantAuthenticator(), PlantApple(), PlantApple())(Unit).first() }

                checkNothingIsStored()
            }
        }
    })
