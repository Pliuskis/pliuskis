package lt.setkus.pliuskis.data.di

import android.content.Context
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.clientid.ClientIdStore
import lt.setkus.pliuskis.data.clientid.InMemoryClientIdStore
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.testScanApiSettings
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.io.File
import java.nio.file.Files

private val offline =
    object : ScanConnectivity {
        override val isOnline = MutableStateFlow(false)
    }

private fun withAnswerGraph(block: suspend (KoinApplication, File) -> Unit) =
    runTest {
        val noBackupFilesDir = Files.createTempDirectory("no-backup").toFile()
        val context = mockk<Context>(relaxed = true)
        every { context.noBackupFilesDir } returns noBackupFilesDir
        val appModule =
            module {
                single { MqttSettings("abc123", "10.0.2.2", 1883, TlsMode.NONE) }
                single<ClientIdStore> { InMemoryClientIdStore("abc123") }
                single<ScanApiSettings> { testScanApiSettings() }
                single<TokenStore> { InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)) }
                single<Authenticator> { mockk(relaxed = true) }
                single<ScanConnectivity> { offline }
                single<ScanClock> { ScanClock { 1_000L } }
            }
        val koinApp =
            koinApplication {
                androidContext(context)
                modules(dataModule, androidDataModule, appModule)
            }
        try {
            block(koinApp, noBackupFilesDir)
        } finally {
            koinApp.close()
            noBackupFilesDir.deleteRecursively()
        }
    }

class Story1CareCardAnswerKoinGraphTest :
    FunSpec({
        test("testStory1_androidGraphResolvesTheAnswerStoreAndTheSender") {
            withAnswerGraph { koinApp, _ ->
                koinApp.koin.get<CareCardAnswerStore>()
                koinApp.koin.get<CareCardAnswerSender>()
            }
        }

        test("testStory1_theResolvedAnswerStoreKeepsAnswersInsideTheNoBackupFilesFolder") {
            withAnswerGraph { koinApp, noBackupFilesDir ->
                val store = koinApp.koin.get<CareCardAnswerStore>()
                val answer =
                    CareCardAnswer(
                        id = "answer-a",
                        speciesId = "monstera-deliciosa",
                        cardVersion = "7",
                        section = CareSection.WATER,
                        helped = true,
                        reason = null,
                        recordedAtMillis = 1_000L,
                    )

                store.add(answer) shouldBe true

                noBackupFilesDir.walkTopDown().any { it.isFile } shouldBe true
                store.pending() shouldBe listOf(answer)
            }
        }
    })
