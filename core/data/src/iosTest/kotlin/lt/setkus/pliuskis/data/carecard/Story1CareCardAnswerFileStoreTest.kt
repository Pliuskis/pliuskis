@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.di.iosDataModule
import lt.setkus.pliuskis.data.mqttclient.FakeMqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.testScanApiSettings
import lt.setkus.pliuskis.data.util.FakeNetworkPathSource
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile

private fun withTemporaryFolder(block: suspend (String) -> Unit) =
    runTest {
        val folder = NSTemporaryDirectory() + "care-card-answers-" + NSUUID().UUIDString
        NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
        try {
            block(folder)
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(folder, null)
        }
    }

private fun filesIn(folder: String): List<String> =
    NSFileManager.defaultManager
        .contentsOfDirectoryAtPath(folder, null)
        .orEmpty()
        .filterIsInstance<String>()

private fun corruptEntriesOf(
    id: String,
    folder: String,
    text: String = "not a kept answer",
) {
    val subpaths =
        NSFileManager.defaultManager
            .subpathsAtPath(folder)
            .orEmpty()
            .filterIsInstance<String>()
    subpaths.filter { it.contains(id) }.forEach { subpath ->
        NSString
            .create(string = text)
            .writeToFile("$folder/$subpath", atomically = true, encoding = NSUTF8StringEncoding, error = null)
    }
}

private val offline =
    object : ScanConnectivity {
        override val isOnline = MutableStateFlow(false)
    }

private val unusedAuthenticator =
    object : Authenticator {
        override suspend fun signIn(provider: AuthProvider): AuthTokens = error("Not used (test)")

        override suspend fun refresh(refreshToken: String): AuthTokens = error("Not used (test)")

        override suspend fun revoke(refreshToken: String) = Unit

        override suspend fun deleteUser(accessToken: String) = Unit
    }

class Story1CareCardAnswerFileStoreTest :
    FunSpec({
        test("testStory1_keptAnswersSurviveANewStoreOverTheSameFolderOldestFirst") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkKeptAnswersSurviveANewInstanceOldestFirst {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_aRemovedAnswerStaysRemovedButItsSectionStaysAnswered") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkARemovedAnswerStaysRemovedButItsSectionStaysAnswered {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_answeredMarksBelongToOnePlantAndOneCardVersion") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAnsweredMarksAreScopedToPlantAndVersion {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_aSecondAnswerForAnAnsweredSectionIsNotKept") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkASecondAnswerForAnAnsweredSectionIsNotKept {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_anUnreadableAnswerFileIsSkippedAndTheOthersStillRead") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAnUnreadableAnswerFileIsSkipped(
                    open = { fileCareCardAnswerStore(folder) },
                    corrupt = { id -> corruptEntriesOf(id, folder) },
                )
            }
        }

        test("testStory1_aKeptReasonCodeSurvivesANewStore") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAKeptReasonCodeSurvivesANewInstance {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_everyReasonCodeSurvivesANewStore") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkEveryReasonCodeSurvivesANewInstance {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_aKeptAnswerWrittenWithoutAReasonCodeIsReadWithNone") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAKeptAnswerWithoutAReasonCodeIsReadWithNone(
                    open = { fileCareCardAnswerStore(folder) },
                    rewrite = { id, text -> corruptEntriesOf(id, folder, text) },
                )
            }
        }

        test("testStory1_clearDeletesTheAnswersAndTheMarks") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkClearDeletesTheAnswersAndTheMarks(
                    open = { fileCareCardAnswerStore(folder) },
                    fileNames = { filesIn(folder) },
                )
            }
        }

        test("testStory1_theAnswerFolderIsInsideApplicationSupportAndExcludedFromBackup") {
            withTemporaryFolder { applicationSupport ->
                val folder = careCardAnswerDirectory(applicationSupport)

                val excluded =
                    memScoped {
                        val value = alloc<ObjCObjectVar<Any?>>()
                        NSURL
                            .fileURLWithPath(folder)
                            .getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
                        (value.value as? NSNumber)?.boolValue
                    }
                folder.startsWith("$applicationSupport/") shouldBe true
                excluded shouldBe true
            }
        }

        test("testStory1_iosGraphResolvesTheAnswerStoreAndTheSender") {
            val settings = MqttSettings("story1graph", "localhost", 1883, TlsMode.NONE)
            val app =
                koinApplication {
                    modules(
                        module { single { settings } },
                        iosDataModule(FakeMqttTransport(), FakeNetworkPathSource()),
                        module {
                            single<ScanApiSettings> { testScanApiSettings() }
                            single<TokenStore> { InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)) }
                            single<Authenticator> { unusedAuthenticator }
                            single<ScanConnectivity> { offline }
                            single<ScanClock> { ScanClock { 1_000L } }
                        },
                    )
                }
            try {
                app.koin.get<CareCardAnswerStore>()
                app.koin.get<CareCardAnswerSender>()
            } finally {
                app.close()
            }
        }
    })
