package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.RestoreSessionUseCase
import lt.setkus.pliuskis.core.auth.SessionRejectedException
import lt.setkus.pliuskis.core.auth.SignOutUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN

private class SessionAuthenticator(
    private val rejected: Boolean = false,
) : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensOf(SCAN_ID_TOKEN)

    override suspend fun refresh(refreshToken: String): AuthTokens =
        if (rejected) throw SessionRejectedException() else tokensOf("REFRESHED")

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

private class NoApple :
    AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = error("Not an Apple user (test)")

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}

private class SessionRig(
    val folder: MemoryCopyFolder = MemoryCopyFolder(),
) {
    private val inner = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN))
    val rig = CareCardRig(folder = folder, tokens = inner)
    val session: TokenStore = CopyClearingTokenStore(inner, rig.copies)
}

class Story2CareCardSessionEndTest :
    FunSpec({
        test("testStory2_signOutDeletesEveryCopyAndTheSession") {
            runTest {
                val setup = SessionRig()
                setup.rig.repository.check(MONSTERA_ID)

                SignOutUseCase(SessionAuthenticator(), setup.session)(Unit).first()

                setup.folder.files.size shouldBe 0
                setup.session
                    .observe()
                    .first()
                    .shouldBeNull()
            }
        }

        test("testStory2_accountDeletionDeletesEveryCopy") {
            runTest {
                val setup = SessionRig()
                setup.rig.repository.check(MONSTERA_ID)

                val noPlants = AccountPlantsRemover {}
                DeleteAccountUseCase(
                    SessionAuthenticator(),
                    setup.session,
                    NoApple(),
                    NoApple(),
                    noPlants,
                )(Unit).first()

                setup.folder.files.size shouldBe 0
            }
        }

        test("testStory2_aRefusedSessionDeletesEveryCopyAndARefreshedOneNone") {
            runTest {
                val setup = SessionRig()
                setup.rig.repository.check(MONSTERA_ID)

                RestoreSessionUseCase(SessionAuthenticator(), setup.session)(Unit).first()
                setup.folder.files.size shouldBe 1
                RestoreSessionUseCase(SessionAuthenticator(rejected = true), setup.session)(Unit).first()

                setup.folder.files.size shouldBe 0
            }
        }

        test("testStory2_theSessionEndsAlsoWhenTheCopiesCannotBeDeleted") {
            runTest {
                val folder =
                    object : MemoryCopyFolder() {
                        override fun names(): List<String> = throw IOException("Broken disk (test)")
                    }
                val setup = SessionRig(folder)

                SignOutUseCase(SessionAuthenticator(), setup.session)(Unit).first().isRight() shouldBe true

                setup.session
                    .observe()
                    .first()
                    .shouldBeNull()
            }
        }

        test("testStory2_anAnswerAfterTheSignOutIsNotKept") {
            runTest {
                val asked = CompletableDeferred<Unit>()
                val mayAnswer = CompletableDeferred<Unit>()
                val setup = SessionRig()
                setup.rig.backend.answer = {
                    asked.complete(Unit)
                    mayAnswer.await()
                    CardAnswer(200, monsteraBody())
                }
                val running = async { setup.rig.repository.check(MONSTERA_ID) }
                asked.await()

                setup.session.clear()
                mayAnswer.complete(Unit)
                running.await()

                setup.folder.files.size shouldBe 0
            }
        }

        test("testStory2_theCopiesAreDeletedAlsoWhenTheScreenThatSignsOutCloses") {
            runTest {
                val ending = CompletableDeferred<Unit>()
                val setup = SessionRig()
                setup.rig.repository.check(MONSTERA_ID)
                val closing =
                    object : TokenStore {
                        override fun observe(): Flow<AuthTokens?> = setup.session.observe()

                        override suspend fun save(tokens: AuthTokens) = Unit

                        override suspend fun clear() {
                            ending.complete(Unit)
                            CompletableDeferred<Unit>().await()
                        }
                    }
                val signOut = launch { CopyClearingTokenStore(closing, setup.rig.copies).clear() }
                ending.await()

                signOut.cancelAndJoin()

                setup.folder.files.size shouldBe 0
            }
        }
    })
