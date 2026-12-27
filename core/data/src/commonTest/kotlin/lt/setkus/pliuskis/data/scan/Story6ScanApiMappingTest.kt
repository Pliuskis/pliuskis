package lt.setkus.pliuskis.data.scan

import arrow.core.Either
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.scan.BadScanRequestException
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private suspend fun scanOnce(backend: FakeScanBackend): Either<Throwable, ScanResult> {
    val repository = testScanRepository(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))
    return IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()
}

class Story6ScanApiMappingTest :
    FunSpec({
        test("testStory6_identifiedBodyMapsToIdentifiedResultWithEveryCandidateField") {
            runTest {
                val result = scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(200, IDENTIFIED_BODY)))

                val identified = result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                identified.provider shouldBe IdentificationProvider.PLANT_ID
                identified.reranked shouldBe true
                identified.candidates shouldBe
                    listOf(
                        ScanCandidate(
                            speciesId = "monstera-deliciosa",
                            latinName = "Monstera deliciosa",
                            commonName = "Monstera",
                            otherCommonNames = listOf("Swiss cheese plant"),
                            score = 0.92,
                            gardenPlant = false,
                            referencePhotos =
                                listOf(
                                    "https://example.invalid/m1.jpg",
                                    "https://example.invalid/m2.jpg",
                                    "https://example.invalid/m3.jpg",
                                ),
                        ),
                        ScanCandidate(
                            speciesId = "rhaphidophora-tetrasperma",
                            latinName = "Rhaphidophora tetrasperma",
                            commonName = "Mini monstera",
                            otherCommonNames = emptyList(),
                            score = 0.04,
                            gardenPlant = false,
                            referencePhotos = listOf("https://example.invalid/r1.jpg"),
                        ),
                        ScanCandidate(
                            speciesId = "thaumatophyllum-bipinnatifidum",
                            latinName = "Thaumatophyllum bipinnatifidum",
                            commonName = "Split-leaf philodendron",
                            otherCommonNames = emptyList(),
                            score = 0.02,
                            gardenPlant = false,
                            referencePhotos = emptyList(),
                        ),
                    )
            }
        }

        test("testStory6_nullCommonNameMapsToNoCommonName") {
            runTest {
                val result = scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(200, NULL_COMMON_NAME_BODY)))

                val identified = result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                identified.reranked shouldBe false
                identified.candidates.size shouldBe 1
                identified.candidates
                    .first()
                    .commonName
                    .shouldBeNull()
                identified.candidates.first().latinName shouldBe "Thaumatophyllum bipinnatifidum"
                identified.candidates.first().score shouldBe 0.81
            }
        }

        test("testStory6_noPlantBodyMapsToNoPlantResult") {
            runTest {
                val result = scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(200, NO_PLANT_BODY)))

                result.getOrNull().shouldBeInstanceOf<ScanResult.NoPlant>()
            }
        }

        test("testStory6_errorStatusesMapToFourDistinctExceptions") {
            runTest {
                val tooLarge =
                    scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(413, """{"error":"photo_too_large"}""")))
                val unsupported =
                    scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(415, """{"error":"unsupported_photo"}""")))
                val unavailable =
                    scanOnce(
                        FakeScanBackend(scanAnswer = ScanAnswer(503, """{"error":"identification_unavailable"}""")),
                    )
                val badRequest = scanOnce(FakeScanBackend(scanAnswer = ScanAnswer(400, """{"error":"bad_request"}""")))

                val errors = listOf(tooLarge, unsupported, unavailable, badRequest).map { it.leftOrNull() }
                errors[0].shouldBeInstanceOf<PhotoTooLargeException>()
                errors[1].shouldBeInstanceOf<UnsupportedPhotoException>()
                errors[2].shouldBeInstanceOf<IdentificationUnavailableException>()
                errors[3].shouldBeInstanceOf<BadScanRequestException>()
                errors.map { it?.let { error -> error::class } }.toSet().size shouldBe 4
            }
        }

        test("testStory6_ioErrorOnScanRequestIsNetworkUnavailable") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { IOException("No network (test)") }

                scanOnce(backend).leftOrNull().shouldBeInstanceOf<ScanNetworkException>()
            }
        }

        test("testStory6_timeoutOnScanRequestIsNetworkUnavailable") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { request -> HttpRequestTimeoutException(request) }

                scanOnce(backend).leftOrNull().shouldBeInstanceOf<ScanNetworkException>()
            }
        }

        test("testStory6_ioErrorOnIdentityPoolIsNetworkUnavailable") {
            runTest {
                val backend = FakeScanBackend()
                backend.poolFailure = { IOException("No network (test)") }
                backend.scanFailure = { IOException("No network (test)") }

                scanOnce(backend).leftOrNull().shouldBeInstanceOf<ScanNetworkException>()
            }
        }
    })
