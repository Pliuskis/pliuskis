package lt.setkus.pliuskis.core.presentation.scan

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanResult

@OptIn(ExperimentalCoroutinesApi::class)
class Story6ScanViewModelFlowTest :
    FunSpec({
        test("testStory6_newScanViewModelStartsCapturing") {
            runScanTest { harness ->
                harness.viewModel().state.value shouldBe ScanState.Capturing
            }
        }

        test("testStory6_scanGoesCapturingUploadingAnalysingResult") {
            val sent = CompletableDeferred<Unit>()
            val answer = CompletableDeferred<ScanResult>()
            val repository =
                FakeScanRepository(
                    onIdentify = { photosSent ->
                        sent.await()
                        photosSent()
                        answer.await()
                    },
                )
            runScanTest(repository) { harness ->
                val viewModel = harness.viewModel()
                val photos = listOf(PHOTO_1, PHOTO_2, PHOTO_3)

                viewModel.state.test {
                    awaitItem() shouldBe ScanState.Capturing
                    viewModel.scan(photos)
                    val uploading = awaitItem().shouldBeInstanceOf<ScanState.Analysing>()
                    uploading.photos.contents() shouldBe photos.contents()
                    uploading.steps.upload shouldBe StepStatus.ACTIVE

                    testScheduler.runCurrent()
                    expectNoEvents()

                    sent.complete(Unit)
                    val analysing = awaitItem().shouldBeInstanceOf<ScanState.Analysing>()
                    analysing.photos.contents() shouldBe photos.contents()
                    analysing.steps.matches shouldBe StepStatus.ACTIVE

                    answer.complete(confidentFixture())
                    awaitItem().shouldBeInstanceOf<ScanState.Analysing>().steps.care shouldBe StepStatus.ACTIVE
                    awaitItem().shouldBeInstanceOf<ScanState.Identified>()
                    cancelAndIgnoreRemainingEvents()
                }
                repository.requests.single().contents() shouldBe photos.contents()
            }
        }

        test("testStory6_everyResultStateKeepsThePhotosWithTheFirstAsUserPhoto") {
            runScanTest { harness ->
                val identified =
                    scannedViewModel(harness, confidentFixture(), photos = listOf(PHOTO_1))
                        .state.value
                        .shouldBeInstanceOf<ScanState.Identified>()
                identified.photos.contents() shouldBe listOf(PHOTO_1).contents()
                identified.userPhoto.toList() shouldBe PHOTO_1.toList()

                val low =
                    scannedViewModel(harness, lowConfidenceFixture(), photos = listOf(PHOTO_2, PHOTO_3))
                        .state.value
                        .shouldBeInstanceOf<ScanState.LowConfidence>()
                low.photos.contents() shouldBe listOf(PHOTO_2, PHOTO_3).contents()
                low.userPhoto.toList() shouldBe PHOTO_2.toList()

                val noPlant =
                    scannedViewModel(harness, noPlantFixture(), photos = listOf(PHOTO_3, PHOTO_1, PHOTO_2))
                        .state.value
                        .shouldBeInstanceOf<ScanState.NoPlantFound>()
                noPlant.photos.contents() shouldBe listOf(PHOTO_3, PHOTO_1, PHOTO_2).contents()
                noPlant.userPhoto.toList() shouldBe PHOTO_3.toList()
            }
        }

        test("testStory6_secondScanOrRetryWhileUploadingDoesNotCallTheRepository") {
            val hold = CompletableDeferred<ScanResult>()
            val repository = FakeScanRepository(onIdentify = { hold.await() })
            runScanTest(repository) { harness ->
                val viewModel = harness.viewModel()
                viewModel.scan(listOf(PHOTO_1))
                testScheduler.advanceUntilIdle()

                viewModel.scan(listOf(PHOTO_2))
                viewModel.retry()
                testScheduler.advanceUntilIdle()

                repository.requests.size shouldBe 1
                val uploading = viewModel.state.value.shouldBeInstanceOf<ScanState.Analysing>()
                uploading.photos.contents() shouldBe listOf(PHOTO_1).contents()
                uploading.steps.upload shouldBe StepStatus.ACTIVE
            }
        }

        test("testStory6_secondScanOrRetryWhileAnalysingDoesNotCallTheRepository") {
            val hold = CompletableDeferred<ScanResult>()
            val repository =
                FakeScanRepository(
                    onIdentify = { photosSent ->
                        photosSent()
                        hold.await()
                    },
                )
            runScanTest(repository) { harness ->
                val viewModel = harness.viewModel()
                viewModel.scan(listOf(PHOTO_1))
                testScheduler.advanceUntilIdle()
                viewModel.state.value.shouldBeInstanceOf<ScanState.Analysing>()

                viewModel.scan(listOf(PHOTO_2))
                viewModel.retry()
                testScheduler.advanceUntilIdle()

                repository.requests.size shouldBe 1
                viewModel.state.value.shouldBeInstanceOf<ScanState.Analysing>()
            }
        }

        test("testStory6_scanWithZeroOrFourPhotosIsIgnored") {
            runScanTest { harness ->
                val viewModel = harness.viewModel()

                viewModel.scan(emptyList())
                testScheduler.advanceUntilIdle()
                viewModel.state.value shouldBe ScanState.Capturing

                viewModel.scan(listOf(PHOTO_1, PHOTO_2, PHOTO_3, PHOTO_4))
                testScheduler.advanceUntilIdle()
                viewModel.state.value shouldBe ScanState.Capturing

                harness.repository.requests.size shouldBe 0
            }
        }

        test("testStory6_retakeFromAnyResultErrorOrOfflineStateReturnsToCapturing") {
            runScanTest { harness ->
                val settled =
                    listOf(
                        scannedViewModel(harness, confidentFixture()),
                        scannedViewModel(harness, lowConfidenceFixture()),
                        scannedViewModel(harness, noPlantFixture()),
                        failedViewModel(harness, PhotoTooLargeException()),
                        failedViewModel(harness, IdentificationUnavailableException()),
                    )
                settled.map { it.state.value::class } shouldBe
                    listOf(
                        ScanState.Identified::class,
                        ScanState.LowConfidence::class,
                        ScanState.NoPlantFound::class,
                        ScanState.Error::class,
                        ScanState.Kept::class,
                    )

                settled.forEach { viewModel ->
                    viewModel.retake()
                    testScheduler.advanceUntilIdle()
                    viewModel.state.value shouldBe ScanState.Capturing
                }
            }
        }
    })
