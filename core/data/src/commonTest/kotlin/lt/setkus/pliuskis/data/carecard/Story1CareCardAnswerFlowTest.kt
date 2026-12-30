package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.ScanAnswer

private const val RECEIVED = """{"status":"received"}"""

private fun lastBody(backend: FakeScanBackend) =
    Json
        .parseToJsonElement(
            backend.scanRequests
                .last()
                .body
                .decodeToString(),
        ).jsonObject

class Story1CareCardAnswerFlowTest :
    FunSpec({
        test("testStory1_aSentAnswerIsRemovedFromTheKeptAnswersButStaysMarkedAnswered") {
            runTest {
                AnswerFlowRig(
                    online = true,
                    backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED)),
                ).use { rig ->
                    rig.sender.start()

                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, true, null, null) shouldBe true
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    awaitUntil { rig.store.pending().isEmpty() }

                    rig.reopenedStore().answeredSections(MONSTERA_SPECIES, "7") shouldBe setOf(CareSection.WATER)
                }
            }
        }

        listOf(400, 403, 413, 500).forEach { status ->
            test("testStory1_aFinalAnswerOfHttp${status}RemovesTheKeptAnswer") {
                runTest {
                    val backend = FakeScanBackend(scanAnswer = ScanAnswer(status, """{"error":"final"}"""))
                    AnswerFlowRig(online = true, backend = backend).use { rig ->
                        rig.sender.start()

                        rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, false, null, "Yellow")
                        awaitUntil { rig.backend.scanRequests.size == 1 }
                        awaitUntil { rig.store.pending().isEmpty() }

                        stayQuiet()
                        rig.backend.scanRequests.size shouldBe 1
                    }
                }
            }
        }

        test("testStory1_anAnswerThatEndsWith503StaysKeptAcrossAStoreRestart") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(503, """{"error":"feedback_unavailable"}"""))
                AnswerFlowRig(online = true, backend = backend).use { rig ->
                    rig.sender.start()

                    rig.sender.record(
                        MONSTERA_SPECIES,
                        "7",
                        CareSection.WATER,
                        false,
                        CareReasonCode.SEEMS_WRONG,
                        "Yellow",
                    )
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    stayQuiet()

                    val kept = rig.reopenedStore().pending()
                    kept.size shouldBe 1
                    kept.single().reason shouldBe "Yellow"
                    kept.single().reasonCode shouldBe CareReasonCode.SEEMS_WRONG
                    kept.single().helped shouldBe false
                    rig.backend.scanRequests.size shouldBe 1
                }
            }
        }

        test("testStory1_anAnswerCutOffByNoConnectionStaysKept") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { throw IOException("No connection (test)") }
                AnswerFlowRig(online = true, backend = backend).use { rig ->
                    rig.sender.start()

                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.EASE, true, null, null)
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    stayQuiet()

                    rig.reopenedStore().pending().size shouldBe 1
                }
            }
        }

        test("testStory1_anAnswerRecordedOfflineIsSentAfterAnAppStartOnline") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))
                val folder = MemoryCopyFolder()
                AnswerFlowRig(online = false, backend = backend, folder = folder).use { offline ->
                    offline.sender.start()
                    offline.sender.record(
                        MONSTERA_SPECIES,
                        "7",
                        CareSection.PLACEMENT,
                        false,
                        CareReasonCode.DOESNT_FIT_MY_HOME,
                        "Too dark",
                    )
                    stayQuiet()
                    backend.scanRequests.shouldBeEmpty()
                }

                AnswerFlowRig(online = true, backend = backend, folder = folder).use { restarted ->
                    restarted.sender.start()

                    awaitUntil { backend.scanRequests.size == 1 }
                    lastBody(backend)["section"]?.jsonPrimitive?.content shouldBe "placement"
                    lastBody(backend)["reasonCode"]?.jsonPrimitive?.content shouldBe "doesnt_fit_my_home"
                    lastBody(backend)["reason"]?.jsonPrimitive?.content shouldBe "Too dark"
                    awaitUntil { restarted.store.pending().isEmpty() }
                }
            }
        }

        test("testStory1_aSecondAnswerForTheSameSectionIsNotKeptAndNotSent") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    rig.sender.start()

                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, true, null, null) shouldBe true
                    rig.sender.record(
                        MONSTERA_SPECIES,
                        "7",
                        CareSection.WATER,
                        false,
                        null,
                        "Changed my mind",
                    ) shouldBe false

                    rig.reopenedStore().pending().size shouldBe 1
                    rig.connectivity.set(true)
                    awaitUntil { rig.backend.scanRequests.isNotEmpty() }
                    stayQuiet()
                    rig.backend.scanRequests.size shouldBe 1
                    lastBody(rig.backend)["helped"]?.jsonPrimitive?.content shouldBe "true"
                }
            }
        }

        test("testStory1_aReasonOf250CharactersIsKeptAndSentAsItsFirst200") {
            runTest {
                val reason = (1..250).joinToString("") { ('a' + it % 26).toString() }
                AnswerFlowRig(online = false).use { rig ->
                    rig.sender.start()

                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, false, CareReasonCode.TOO_LONG, reason)

                    rig
                        .reopenedStore()
                        .pending()
                        .single()
                        .reason shouldBe reason.take(200)
                    rig.connectivity.set(true)
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    lastBody(rig.backend)["reasonCode"]?.jsonPrimitive?.content shouldBe "too_long"
                    lastBody(rig.backend)["reason"]?.jsonPrimitive?.content shouldBe reason.take(200)
                }
            }
        }

        test("testStory1_aReasonOfOnlySpacesIsKeptAndSentAsNull") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    rig.sender.start()

                    rig.sender.record(
                        MONSTERA_SPECIES,
                        "7",
                        CareSection.WATER,
                        false,
                        CareReasonCode.SEEMS_WRONG,
                        "     ",
                    )

                    rig
                        .reopenedStore()
                        .pending()
                        .single()
                        .reason shouldBe null
                    rig
                        .reopenedStore()
                        .pending()
                        .single()
                        .reasonCode shouldBe CareReasonCode.SEEMS_WRONG
                    rig.connectivity.set(true)
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    lastBody(rig.backend)["reasonCode"]?.jsonPrimitive?.content shouldBe "seems_wrong"
                    lastBody(rig.backend)["reason"] shouldBe JsonNull
                }
            }
        }

        test("testStory1_leadingAndTrailingSpacesOfAReasonAreTrimmed") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    rig.sender.start()

                    rig.sender.record(
                        MONSTERA_SPECIES,
                        "7",
                        CareSection.WATER,
                        false,
                        null,
                        "   Leaves went yellow \n ",
                    )

                    rig
                        .reopenedStore()
                        .pending()
                        .single()
                        .reason shouldBe "Leaves went yellow"
                    rig.connectivity.set(true)
                    awaitUntil { rig.backend.scanRequests.size == 1 }
                    lastBody(rig.backend)["reason"]?.jsonPrimitive?.content shouldBe "Leaves went yellow"
                }
            }
        }

        test("testStory1_twoAnswersRecordedOfflineAreSentOldestFirst") {
            runTest {
                AnswerFlowRig(online = false).use { rig ->
                    rig.sender.start()
                    rig.nowMillis = 2_000
                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.EASE, true, null, null)
                    rig.nowMillis = 1_000
                    rig.sender.record(MONSTERA_SPECIES, "7", CareSection.WATER, true, null, null)

                    rig.connectivity.set(true)
                    awaitUntil { rig.backend.scanRequests.size == 2 }

                    rig.backend.scanRequests
                        .map {
                            Json
                                .parseToJsonElement(
                                    it.body.decodeToString(),
                                ).jsonObject["section"]
                                ?.jsonPrimitive
                                ?.content
                        }.shouldBe(listOf("water", "ease"))
                }
            }
        }
    })
