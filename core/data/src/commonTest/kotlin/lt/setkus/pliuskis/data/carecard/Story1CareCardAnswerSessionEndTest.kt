package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN

private class EndingAuthenticator(
    private val rejected: Boolean = false,
) : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensOf(SCAN_ID_TOKEN)

    override suspend fun refresh(refreshToken: String): AuthTokens =
        if (rejected) throw SessionRejectedException() else tokensOf("REFRESHED")

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

private class NotAnAppleUser :
    AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = error("Not an Apple user (test)")

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}

private class AnswersAtSessionEnd(
    val rig: AnswerFlowRig,
) {
    val session: TokenStore =
        CopyClearingTokenStore(
            delegate = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
            copies = CareCardCopies(MemoryCopyFolder(), Dispatchers.Default),
            answers = rig.store,
        )

    suspend fun recordTwoAnswersOffline() {
        rig.sender.start()
        rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, false, null, "Yellow")
        rig.sender.record(MONSTERA_SPECIES, "7", CareSection.EASE, true, null, null)
        rig.store.pending().size shouldBe 2
    }

    suspend fun checkNothingOfThemRemainsOrIsSent() {
        rig.store.pending().shouldBeEmpty()
        rig.reopenedStore().pending().shouldBeEmpty()
        rig.reopenedStore().answeredSections(MONSTERA_SPECIES, "7") shouldBe emptySet()
        rig.folder.files.size shouldBe 0
        rig.connectivity.set(true)
        stayQuiet()
        rig.backend.scanRequests.shouldBeEmpty()
    }
}

class Story1CareCardAnswerSessionEndTest :
    FunSpec({
        test("testStory1_signOutDeletesTheKeptAnswersAndTheMarksAndNothingIsSentAfterwards") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    val setup = AnswersAtSessionEnd(rig)
                    setup.recordTwoAnswersOffline()

                    SignOutUseCase(EndingAuthenticator(), setup.session)(Unit).first()

                    setup.checkNothingOfThemRemainsOrIsSent()
                }
            }
        }

        test("testStory1_accountDeletionDeletesTheKeptAnswersAndTheMarks") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    val setup = AnswersAtSessionEnd(rig)
                    setup.recordTwoAnswersOffline()

                    DeleteAccountUseCase(
                        EndingAuthenticator(),
                        setup.session,
                        NotAnAppleUser(),
                        NotAnAppleUser(),
                        AccountPlantsRemover {},
                    )(Unit).first()

                    setup.checkNothingOfThemRemainsOrIsSent()
                }
            }
        }

        test("testStory1_aRefusedRefreshTokenDeletesTheKeptAnswersAndAGoodOneKeepsThem") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    val setup = AnswersAtSessionEnd(rig)
                    setup.recordTwoAnswersOffline()

                    RestoreSessionUseCase(EndingAuthenticator(), setup.session)(Unit).first()
                    rig.store.pending().size shouldBe 2

                    RestoreSessionUseCase(EndingAuthenticator(rejected = true), setup.session)(Unit).first()

                    setup.checkNothingOfThemRemainsOrIsSent()
                }
            }
        }

        test("testStory1_aSectionAnsweredBeforeTheSessionEndedCanBeAnsweredAgainByTheNextIdentity") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    val setup = AnswersAtSessionEnd(rig)
                    setup.recordTwoAnswersOffline()
                    SignOutUseCase(EndingAuthenticator(), setup.session)(Unit).first()

                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, true, null, null) shouldBe true
                }
            }
        }
    })
