package lt.setkus.pliuskis.data.carecard

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.platformLogWriter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldNotBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException
import lt.setkus.pliuskis.core.scan.ScanSignInRequiredException
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.scanHttpClient

private class CollectingLogWriter : LogWriter() {
    val lines = mutableListOf<String>()

    override fun log(
        severity: Severity,
        message: String,
        tag: String,
        throwable: Throwable?,
    ) {
        lines += "$tag $message ${throwable?.message.orEmpty()}"
    }
}

class Story1CareCardFailureTest :
    FunSpec({
        listOf(400, 403, 404, 500, 503, 304, 204).forEach { status ->
            test("testStory1_status${status}WithoutAVersionIsAFailureAndNoCard") {
                runTest {
                    val backend = FakeCareCardBackend { CardAnswer(status) }

                    shouldThrow<CareCardUnavailableException> { careCardApi(backend).ask(MONSTERA_ID) }
                }
            }
        }

        test("testStory1_aLostConnectionIsANetworkFailure") {
            runTest {
                val backend = FakeCareCardBackend { throw IOException("No connection (test)") }

                shouldThrow<CareCardNetworkException> { careCardApi(backend).ask(MONSTERA_ID) }
            }
        }

        test("testStory1_anUnreachableIdentityPoolIsANetworkFailure") {
            runTest {
                val backend = FakeCareCardBackend()
                backend.poolFailure = IOException("No connection (test)")

                shouldThrow<CareCardNetworkException> { careCardApi(backend).ask(MONSTERA_ID) }
                backend.requests.size shouldBe 0
            }
        }

        test("testStory1_anAnswerSlowerThanTheLimitIsANetworkFailure") {
            runTest {
                val backend =
                    FakeCareCardBackend {
                        delay(5_000)
                        CardAnswer(200, monsteraBody())
                    }
                val http = scanHttpClient(backend.engine, requestTimeoutMillis = 100)

                shouldThrow<CareCardNetworkException> { careCardApi(backend, http = http).ask(MONSTERA_ID) }
                CARE_CARD_TIMEOUT_MILLIS shouldBe 10_000L
            }
        }

        test("testStory1_aMissingSessionIsAFailureWithoutARequest") {
            runTest {
                val backend = FakeCareCardBackend()

                shouldThrow<ScanSignInRequiredException> {
                    careCardApi(backend, tokenStore = InMemoryTokenStore(null)).ask(MONSTERA_ID)
                }
                backend.requests.size shouldBe 0
            }
        }

        test("testStory1_incompleteSettingsAreAFailureWithoutARequest") {
            runTest {
                val backend = FakeCareCardBackend()
                val settings = ScanApiSettings("", "eu-north-1", "eu-north-1:pool", "eu-north-1_POOL")

                shouldThrowAny { careCardApi(backend, settings = settings).ask(MONSTERA_ID) }
                    .shouldNotBeInstanceOf<CareCardNetworkException>()
                backend.requests.size shouldBe 0
            }
        }

        test("testStory1_aCardOfAnotherPlantIsAFailure") {
            runTest {
                val backend = FakeCareCardBackend { CardAnswer(200, generalBody("zamia-furfuracea")) }

                shouldThrowAny { careCardApi(backend).ask(MONSTERA_ID) }
                    .shouldNotBeInstanceOf<CareCardNetworkException>()
            }
        }

        test("testStory1_noFailureNamesThePlantOrASecretAndNothingIsLogged") {
            val logs = CollectingLogWriter()
            Logger.setLogWriters(logs)
            try {
                runTest {
                    val failures =
                        listOf<suspend () -> CardAnswer>(
                            { CardAnswer(200, monsteraBody()) },
                            { CardAnswer(503, monsteraBody()) },
                            { CardAnswer(200, generalBody("zamia-furfuracea")) },
                            { throw IOException("No connection (test)") },
                        ).map { answer ->
                            runCatching {
                                careCardApi(
                                    FakeCareCardBackend { answer() },
                                ).ask(MONSTERA_ID)
                            }.exceptionOrNull()
                        }

                    val text = (failures.map { it?.message.orEmpty() } + logs.lines).joinToString("\n")
                    listOf("monstera", "zamia", "climbing", CARD_SECRET, CARD_SESSION_TOKEN, CARD_ACCESS_KEY_ID)
                        .filter { text.contains(it, ignoreCase = true) } shouldBe emptyList()
                }
            } finally {
                Logger.setLogWriters(platformLogWriter())
            }
        }
    })
