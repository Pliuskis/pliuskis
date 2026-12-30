package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val THIRTY_DAYS_MILLIS = 2_592_000_000L

private const val KEPT_AT = 1_000_000L

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story1KeptScanExpiryTest :
    FunSpec({
        test("testStory1_openingAnExpiredReadyScanByIdShowsNothingSendsNoEventAndDeletesIt") {
            runKeptTest { harness ->
                val expired = harness.keepReady(PHOTOS, KEPT_AT, confidentFixture().asAnswer())
                harness.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS + 1

                val viewModel = harness.newViewModel()
                viewModel.openReady(expired.id)
                harness.settle()

                viewModel.state.value shouldBe ScanState.Capturing
                harness.analytics.sent.shouldBeEmpty()
                harness.store.all().shouldBeEmpty()
            }
        }

        test("testStory1_openingTheOldestReadyScanWhenItIsExpiredShowsNothingSendsNoEventAndDeletesIt") {
            runKeptTest { harness ->
                harness.keepReady(PHOTOS, KEPT_AT, confidentFixture().asAnswer())
                harness.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS + 1

                val viewModel = harness.newViewModel()
                viewModel.openOldestReady()
                harness.settle()

                viewModel.state.value shouldBe ScanState.Capturing
                harness.analytics.sent.shouldBeEmpty()
                harness.store.all().shouldBeEmpty()
            }
        }

        test("testStory1_theOldestReadyScanThatIsExpiredIsSkippedAndTheNextUnexpiredOneOpens") {
            runKeptTest { harness ->
                harness.keepReady(PHOTOS, KEPT_AT, confidentFixture().asAnswer())
                val fresh = harness.keepReady(listOf(PHOTO_3), KEPT_AT + 10_000, noPlantFixture().asAnswer())
                harness.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS + 1

                val viewModel = harness.newViewModel()
                viewModel.openOldestReady()
                harness.settle()

                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.NoPlantFound>()
                    .userPhoto
                    .toList() shouldBe
                    PHOTO_3.toList()
                val remaining = harness.store.all()
                remaining.map { it.id }.contains(fresh.id) shouldBe false
            }
        }

        test("testStory1_aReadyScanExactlyThirtyDaysOldStillOpens") {
            runKeptTest { harness ->
                val boundary = harness.keepReady(PHOTOS, KEPT_AT, confidentFixture().asAnswer())
                harness.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS

                val viewModel = harness.newViewModel()
                viewModel.openReady(boundary.id)
                harness.settle()

                viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
            }
        }

        test("testStory1_aReadyScanKeptInTheFutureBecauseTheClockWasSetBackStillOpens") {
            runKeptTest { harness ->
                val future = harness.keepReady(PHOTOS, KEPT_AT, confidentFixture().asAnswer())
                harness.nowMillis = KEPT_AT - 40 * 24 * 60 * 60 * 1_000L

                val viewModel = harness.newViewModel()
                viewModel.openReady(future.id)
                harness.settle()

                viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
            }
        }
    })
