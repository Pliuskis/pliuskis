package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanResult

private const val STARTED = "scan_started"
private const val SHOWN = "scan_result_shown"
private const val CONFIRMED = "scan_result_confirmed"

class Plius120ScanAnalyticsTest :
    FunSpec({
        test("plius120_scanSendsOneScanStartedWithThePhotoCountAndASecondScanSendsNothing") {
            val hold = CompletableDeferred<ScanResult>()
            runAnalyticsTest(repository = FakeScanRepository(onIdentify = { hold.await() })) { harness ->
                val viewModel = harness.viewModel()

                viewModel.scan(listOf(PHOTO_1, PHOTO_2))
                harness.settle()
                viewModel.scan(listOf(PHOTO_3))
                harness.settle()

                harness.sink.sent shouldBe listOf(SentEvent(STARTED, mapOf("photo_count" to 2)))
            }
        }

        test("plius120_scanStartedCarriesOneToThreePhotosAndIgnoredScansSendNothing") {
            runAnalyticsTest { harness ->
                val viewModel = harness.viewModel()
                viewModel.scan(emptyList())
                viewModel.scan(listOf(PHOTO_1, PHOTO_2, PHOTO_3, PHOTO_4))
                harness.settle()
                harness.sink.sent.shouldBeEmpty()

                viewModel.scan(listOf(PHOTO_1, PHOTO_2, PHOTO_3))
                harness.settle()
                harness.sink.named(STARTED) shouldBe listOf(SentEvent(STARTED, mapOf("photo_count" to 3)))
            }
        }

        test("plius120_retryAndTryAgainSendNoScanStarted") {
            runAnalyticsTest { harness ->
                harness.repository.onIdentify = { throw IllegalStateException("boom") }
                val viewModel = harness.viewModel()
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()
                harness.sink.named(STARTED).size shouldBe 1

                viewModel.retry()
                harness.settle()

                harness.sink.named(STARTED).size shouldBe 1
            }
        }

        test("plius120_resultShownReportsTheBandOfTheFirstCandidate") {
            val expected =
                listOf(
                    0.85 to "very_likely",
                    0.55 to "probably",
                    0.20 to "not_sure",
                )
            expected.forEach { (score, band) ->
                runAnalyticsTest { harness ->
                    val viewModel = harness.answering(resultWithFirstScore(score))
                    viewModel.scan(listOf(PHOTO_1))
                    harness.settle()

                    harness.sink.named(SHOWN) shouldBe listOf(SentEvent(SHOWN, mapOf("confidence" to band)))
                }
            }
        }

        test("plius120_noPlantAnswerSendsNoPlantConfidence") {
            runAnalyticsTest { harness ->
                harness.answering(noPlantFixture()).scan(listOf(PHOTO_1))
                harness.settle()

                harness.sink.named(SHOWN) shouldBe listOf(SentEvent(SHOWN, mapOf("confidence" to "no_plant")))
            }
        }

        test("plius120_errorKeptAndCancelledScansSendNoResultShown") {
            runAnalyticsTest { harness ->
                harness.repository.onIdentify = { throw PhotoTooLargeException() }
                harness.viewModel().scan(listOf(PHOTO_1))
                harness.settle()

                harness.repository.onIdentify = { throw IdentificationUnavailableException() }
                harness.viewModel().scan(listOf(PHOTO_1))
                harness.settle()

                val hold = CompletableDeferred<ScanResult>()
                harness.repository.onIdentify = { hold.await() }
                val cancelled = harness.viewModel()
                cancelled.scan(listOf(PHOTO_1))
                harness.settle()
                cancelled.cancel()
                hold.complete(confidentFixture())
                harness.settle()

                harness.sink.named(SHOWN).shouldBeEmpty()
            }
        }

        test("plius120_openingAKeptResultSendsResultShownOncePerOpening") {
            runAnalyticsTest { harness ->
                harness.keepReady(resultWithFirstScore(0.55))
                harness.keepReady(noPlantFixture())

                harness.viewModel().openOldestReady()
                harness.settle()
                harness.viewModel().openOldestReady()
                harness.settle()

                harness.sink.named(SHOWN) shouldBe
                    listOf(
                        SentEvent(SHOWN, mapOf("confidence" to "probably")),
                        SentEvent(SHOWN, mapOf("confidence" to "no_plant")),
                    )
                harness.sink.named(STARTED).shouldBeEmpty()
            }
        }

        test("plius120_openReadyByIdSendsResultShown") {
            runAnalyticsTest { harness ->
                harness.keepReady(resultWithFirstScore(0.85))

                harness.viewModel().openReady(
                    harness.keptScans
                        .all()
                        .first()
                        .id,
                )
                harness.settle()

                harness.sink.named(SHOWN) shouldBe listOf(SentEvent(SHOWN, mapOf("confidence" to "very_likely")))
            }
        }

        test("plius120_confirmOnAnIdentifiedResultSendsConfirmedWithItsBand") {
            runAnalyticsTest { harness ->
                val viewModel = harness.answering(resultWithFirstScore(0.85))
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()

                viewModel.confirm()

                harness.sink.named(CONFIRMED) shouldBe
                    listOf(SentEvent(CONFIRMED, mapOf("confidence" to "very_likely")))
            }
        }

        test("plius120_chooseOnALowConfidenceResultSendsConfirmedWithTheChosenBand") {
            runAnalyticsTest { harness ->
                val viewModel = harness.answering(lowConfidenceFixture())
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()

                viewModel.choose(MONSTERA.speciesId)
                viewModel.choose(MINI_MONSTERA.speciesId)

                harness.sink.named(CONFIRMED) shouldBe
                    listOf(
                        SentEvent(CONFIRMED, mapOf("confidence" to "probably")),
                        SentEvent(CONFIRMED, mapOf("confidence" to "not_sure")),
                    )
            }
        }

        test("plius120_confirmAndChooseThatReturnNoTargetSendNothing") {
            runAnalyticsTest { harness ->
                val viewModel = harness.answering(lowConfidenceFixture())
                viewModel.confirm()
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()
                viewModel.confirm()
                viewModel.choose("unknown-species")

                harness.sink.named(CONFIRMED).shouldBeEmpty()
            }
        }

        test("plius120_everyEventHasOnlyPhotoCountOrConfidenceAndNoScanAnswerValues") {
            runAnalyticsTest { harness ->
                val identified = harness.answering(confidentFixture())
                identified.scan(listOf(PHOTO_1, PHOTO_2))
                harness.settle()
                identified.confirm()

                val low = harness.answering(lowConfidenceFixture())
                low.scan(listOf(PHOTO_1))
                harness.settle()
                low.choose(MONSTERA.speciesId)

                val none = harness.answering(noPlantFixture())
                none.scan(listOf(PHOTO_1))
                harness.settle()

                harness.sink.sent
                    .map { it.name }
                    .toSet() shouldBe setOf(STARTED, SHOWN, CONFIRMED)
                val answers = listOf(confidentFixture(), lowConfidenceFixture(), noPlantFixture())
                val forbidden =
                    answers
                        .flatMap { answer ->
                            when (answer) {
                                is ScanResult.Identified ->
                                    answer.candidates.flatMap { it.identifiers() } +
                                        answer.scanId
                                is ScanResult.NoPlant -> listOf(answer.scanId)
                            }
                        }.toSet()
                harness.sink.sent.forEach { event ->
                    (event.params.keys - setOf("photo_count", "confidence")).shouldBeEmpty()
                    event.params.values.forEach { value ->
                        forbidden.forEach { identifier -> value.toString().contains(identifier) shouldBe false }
                    }
                }
            }
        }

        test("plius120_withConsentUnknownOrDeniedAFullScanSendsNothingToTheSink") {
            listOf(ConsentAnswer.UNKNOWN, ConsentAnswer.DENIED).forEach { answer ->
                runAnalyticsTest(consent = answer) { harness ->
                    val viewModel = harness.answering(confidentFixture())
                    viewModel.scan(listOf(PHOTO_1))
                    harness.settle()
                    viewModel.confirm()

                    harness.sink.sent.shouldBeEmpty()
                }
            }
        }

        test("plius120_afterConsentIsGrantedTheNextScanSendsScanStarted") {
            runAnalyticsTest(consent = ConsentAnswer.DENIED) { harness ->
                val viewModel = harness.answering(confidentFixture())
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()
                harness.sink.sent.shouldBeEmpty()

                harness.consent.set(ConsentAnswer.GRANTED)
                viewModel.retake()
                viewModel.scan(listOf(PHOTO_1, PHOTO_2))
                harness.settle()

                harness.sink.named(STARTED) shouldBe listOf(SentEvent(STARTED, mapOf("photo_count" to 2)))
            }
        }

        test("plius120_withdrawingConsentStopsEventsAtOnce") {
            runAnalyticsTest { harness ->
                val viewModel = harness.answering(confidentFixture())
                harness.consent.set(ConsentAnswer.DENIED)
                viewModel.scan(listOf(PHOTO_1))
                harness.settle()

                harness.sink.sent.shouldBeEmpty()
            }
        }
    })
