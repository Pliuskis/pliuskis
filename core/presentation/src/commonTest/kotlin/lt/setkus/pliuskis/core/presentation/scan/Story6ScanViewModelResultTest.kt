package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import lt.setkus.pliuskis.core.scan.BadScanRequestException
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException

private fun fiveLowCandidates(): ScanResult =
    identified(
        MONSTERA.copy(score = 0.50),
        MINI_MONSTERA.copy(score = 0.20),
        SPLIT_LEAF.copy(score = 0.10),
        HYDRANGEA.copy(score = 0.05, gardenPlant = false),
        MONSTERA.copy(speciesId = "monstera-adansonii", latinName = "Monstera adansonii", score = 0.04),
    )

@OptIn(ExperimentalCoroutinesApi::class)
class Story6ScanViewModelResultTest :
    FunSpec({
        test("testStory6_confidentFixtureIsIdentifiedVeryLikely") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, confidentFixture())
                        .state.value
                        .shouldBeInstanceOf<ScanState.Identified>()

                state.candidate shouldBe MONSTERA
                state.band shouldBe ConfidenceBand.VERY_LIKELY
                state.gardenPlant shouldBe false
            }
        }

        test("testStory6_firstScoreExactlySeventyIsIdentifiedVeryLikely") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, identified(MONSTERA.copy(score = 0.70), MINI_MONSTERA))
                        .state.value
                        .shouldBeInstanceOf<ScanState.Identified>()

                state.candidate shouldBe MONSTERA.copy(score = 0.70)
                state.band shouldBe ConfidenceBand.VERY_LIKELY
            }
        }

        test("testStory6_gardenFixtureIsIdentifiedWithGardenPlant") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, gardenFixture())
                        .state.value
                        .shouldBeInstanceOf<ScanState.Identified>()

                state.candidate shouldBe HYDRANGEA
                state.band shouldBe ConfidenceBand.VERY_LIKELY
                state.gardenPlant shouldBe true
            }
        }

        test("testStory6_lowConfidenceFixtureGivesThreeOptionsWithTheirBands") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, lowConfidenceFixture())
                        .state.value
                        .shouldBeInstanceOf<ScanState.LowConfidence>()

                state.options.map { it.candidate.speciesId } shouldBe
                    listOf(
                        "monstera-deliciosa",
                        "rhaphidophora-tetrasperma",
                        "thaumatophyllum-bipinnatifidum",
                    )
                state.options.map { it.band } shouldBe
                    listOf(
                        ConfidenceBand.PROBABLY,
                        ConfidenceBand.NOT_SURE,
                        ConfidenceBand.NOT_SURE,
                    )
            }
        }

        test("testStory6_scoresJustBelowSeventyAndExactlyFortyAreTwoProbablyOptions") {
            runScanTest { harness ->
                val result = identified(MONSTERA.copy(score = 0.6999), MINI_MONSTERA.copy(score = 0.40))
                val state = scannedViewModel(harness, result).state.value.shouldBeInstanceOf<ScanState.LowConfidence>()

                state.options.size shouldBe 2
                state.options.map { it.band } shouldBe listOf(ConfidenceBand.PROBABLY, ConfidenceBand.PROBABLY)
            }
        }

        test("testStory6_fiveLowCandidatesGiveExactlyTheFirstThreeOptions") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, fiveLowCandidates())
                        .state.value
                        .shouldBeInstanceOf<ScanState.LowConfidence>()

                state.options.map { it.candidate.speciesId } shouldBe
                    listOf(
                        "monstera-deliciosa",
                        "rhaphidophora-tetrasperma",
                        "thaumatophyllum-bipinnatifidum",
                    )
            }
        }

        test("testStory6_gardenPlantBelowSeventyIsLowConfidence") {
            runScanTest { harness ->
                val result = identified(HYDRANGEA.copy(score = 0.65), MINI_MONSTERA)
                val state = scannedViewModel(harness, result).state.value.shouldBeInstanceOf<ScanState.LowConfidence>()

                state.options
                    .first()
                    .candidate.speciesId shouldBe "hydrangea-macrophylla"
                state.options.first().band shouldBe ConfidenceBand.PROBABLY
            }
        }

        test("testStory6_noPlantResultIsNoPlantFoundWithTheUserPhoto") {
            runScanTest { harness ->
                val state =
                    scannedViewModel(harness, noPlantFixture(), photos = listOf(PHOTO_2))
                        .state.value
                        .shouldBeInstanceOf<ScanState.NoPlantFound>()

                state.userPhoto.toList() shouldBe PHOTO_2.toList()
            }
        }

        test("testStory6_networkOrIdentificationUnavailableIsKeptWithThePhotos") {
            runScanTest { harness ->
                val photos = listOf(PHOTO_1, PHOTO_3)
                listOf(ScanNetworkException(), IdentificationUnavailableException()).forEach { failure ->
                    val state =
                        failedViewModel(harness, failure, photos)
                            .state.value
                            .shouldBeInstanceOf<ScanState.Kept>()

                    state.photoCount shouldBe photos.size
                    state.firstPhoto.toList() shouldBe PHOTO_1.toList()
                }
                harness.keptScans.all().map { it.photos.contents() } shouldBe
                    listOf(photos.contents(), photos.contents())
            }
        }

        test("testStory6_retryFromAKeptScanSendsNothingBecauseTheKeptScanIsSentByItself") {
            runScanTest { harness ->
                val photos = listOf(PHOTO_1, PHOTO_2, PHOTO_3)
                val viewModel = failedViewModel(harness, ScanNetworkException(), photos)
                viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()

                viewModel.retry()
                testScheduler.advanceUntilIdle()

                harness.repository.requests.size shouldBe 1
                viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
            }
        }

        test("testStory6_failuresMapToErrorReasons") {
            runScanTest { harness ->
                val photos = listOf(PHOTO_1)
                val reasons =
                    listOf(
                        PhotoTooLargeException(),
                        UnsupportedPhotoException(),
                        BadScanRequestException(),
                        IllegalStateException("unexpected (test)"),
                    ).map { failure ->
                        val state =
                            failedViewModel(harness, failure, photos)
                                .state.value
                                .shouldBeInstanceOf<ScanState.Error>()
                        state.photos.contents() shouldBe photos.contents()
                        state.reason
                    }

                reasons shouldBe
                    listOf(
                        ScanError.PHOTO_TOO_LARGE,
                        ScanError.UNSUPPORTED_PHOTO,
                        ScanError.FAILED,
                        ScanError.FAILED,
                    )
            }
        }

        test("testStory6_retryFromFailedSendsTheSamePhotosAgain") {
            runScanTest { harness ->
                val photos = listOf(PHOTO_2, PHOTO_3)
                val viewModel = failedViewModel(harness, IllegalStateException("unexpected (test)"), photos)
                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.Error>()
                    .reason shouldBe ScanError.FAILED

                harness.repository.onIdentify = { photosSent ->
                    photosSent()
                    noPlantFixture()
                }
                viewModel.retry()
                testScheduler.advanceUntilIdle()

                harness.repository.requests.size shouldBe 2
                harness.repository.requests[1].contents() shouldBe photos.contents()
                viewModel.state.value.shouldBeInstanceOf<ScanState.NoPlantFound>()
            }
        }

        test("testStory6_confirmingIdentifiedExposesTheCareCardTarget") {
            runScanTest { harness ->
                val target = scannedViewModel(harness, confidentFixture()).confirm().shouldNotBeNull()

                target.speciesId shouldBe "monstera-deliciosa"
                target.commonName shouldBe "Monstera"
                target.latinName shouldBe "Monstera deliciosa"
                target.basicCareOnly shouldBe false
            }
        }

        test("testStory6_confirmingGardenPlantExposesBasicCareOnlyTarget") {
            runScanTest { harness ->
                val target = scannedViewModel(harness, gardenFixture()).confirm().shouldNotBeNull()

                target.speciesId shouldBe "hydrangea-macrophylla"
                target.commonName shouldBe "Hydrangea"
                target.latinName shouldBe "Hydrangea macrophylla"
                target.basicCareOnly shouldBe true
            }
        }

        test("testStory6_choosingAnOptionExposesItsCareCardTarget") {
            runScanTest { harness ->
                val target =
                    scannedViewModel(harness, lowConfidenceFixture())
                        .choose("rhaphidophora-tetrasperma")
                        .shouldNotBeNull()

                target.speciesId shouldBe "rhaphidophora-tetrasperma"
                target.commonName shouldBe "Mini monstera"
                target.latinName shouldBe "Rhaphidophora tetrasperma"
                target.basicCareOnly shouldBe false
            }
        }

        test("testStory6_choosingASpeciesNotAmongTheOptionsExposesNothing") {
            runScanTest { harness ->
                scannedViewModel(harness, lowConfidenceFixture()).choose("ficus-lyrata").shouldBeNull()
            }
        }
    })
