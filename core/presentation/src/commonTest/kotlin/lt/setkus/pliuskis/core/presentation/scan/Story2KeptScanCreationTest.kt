package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.ScanNetworkException

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story2KeptScanCreationTest :
    FunSpec({
        test("testStory2_identifyWithNoConnectionMakesNoRequestAndKeepsTheScanOnThePhone") {
            runKeptTest(online = false) { harness ->
                val viewModel = harness.newViewModel()

                viewModel.scan(PHOTOS)
                harness.settle()

                harness.repository.requests.shouldBeEmpty()
                val kept = viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
                kept.variant shouldBe KeptVariant.OFFLINE
                kept.photoCount shouldBe 2
                kept.firstPhoto.toList() shouldBe PHOTO_1.toList()
                val stored = harness.store.all().single()
                stored.state shouldBe KeptScanState.Waiting
                stored.photos.contents() shouldBe PHOTOS.contents()
                stored.keptAtMillis shouldBe KEPT_AT_MILLIS
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }

        test("testStory2_aScanWhoseRequestFailsWithNoConnectionIsKeptWithTheOfflineVariant") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()
                viewModel.scan(PHOTOS)
                harness.settle()

                harness.repository.requests
                    .last()
                    .fail(ScanNetworkException())
                harness.settle()

                val kept = viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
                kept.variant shouldBe KeptVariant.OFFLINE
                kept.photoCount shouldBe 2
                val stored = harness.store.all().single()
                stored.state shouldBe KeptScanState.Waiting
                stored.photos.contents() shouldBe PHOTOS.contents()
            }
        }

        test("testStory2_aScanThatTimesOutIsKeptWithTheOfflineVariant") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()
                viewModel.scan(PHOTOS)
                harness.settle()

                harness.repository.requests
                    .last()
                    .fail(ScanNetworkException(IllegalStateException("request timeout")))
                harness.settle()

                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.Kept>()
                    .variant shouldBe KeptVariant.OFFLINE
                harness.store
                    .all()
                    .single()
                    .state shouldBe KeptScanState.Waiting
            }
        }

        test("testStory2_aScanAnsweredWithIdentificationUnavailableIsKeptWithTheUnavailableVariant") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()
                viewModel.scan(listOf(PHOTO_3))
                harness.settle()

                harness.repository.requests
                    .last()
                    .fail(IdentificationUnavailableException())
                harness.settle()

                val kept = viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
                kept.variant shouldBe KeptVariant.UNAVAILABLE
                kept.photoCount shouldBe 1
                kept.firstPhoto.toList() shouldBe PHOTO_3.toList()
                val stored = harness.store.all().single()
                stored.state shouldBe KeptScanState.Waiting
                stored.photos.contents() shouldBe listOf(PHOTO_3).contents()
            }
        }

        test("testStory2_cancellingARunningScanLeavesTheStoreEmpty") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()
                viewModel.scan(PHOTOS)
                harness.settle()

                viewModel.cancel()
                harness.settle()

                viewModel.state.value shouldBe ScanState.Capturing
                harness.store.all().shouldBeEmpty()
            }
        }
    })
