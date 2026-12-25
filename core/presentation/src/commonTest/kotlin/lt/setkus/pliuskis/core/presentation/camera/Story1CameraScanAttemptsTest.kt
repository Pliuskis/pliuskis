package lt.setkus.pliuskis.core.presentation.camera

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class Story1CameraScanAttemptsTest :
    FunSpec({

        test("testStory1_oneFailedScanHidesTipsAndASecondInARowShowsThem") {
            runCameraTest { harness ->
                val camera = harness.open()

                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)

                camera.state.tipsVisible shouldBe false

                harness.record(ScanAttemptOutcome.FAILED)

                camera.state.tipsVisible shouldBe true
            }
        }

        test("testStory1_identifiedBetweenFailedScansResetsTheCount") {
            runCameraTest { harness ->
                val camera = harness.open()

                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)
                harness.record(ScanAttemptOutcome.IDENTIFIED)
                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)

                camera.state.tipsVisible shouldBe false
            }
        }

        test("testStory1_offlineBetweenFailedScansLeavesTheCountSoTipsShow") {
            runCameraTest { harness ->
                val camera = harness.open()

                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)
                harness.record(ScanAttemptOutcome.OFFLINE)

                camera.state.tipsVisible shouldBe false

                harness.record(ScanAttemptOutcome.FAILED)

                camera.state.tipsVisible shouldBe true
            }
        }

        test("testStory1_identifiedAfterTwoFailedScansHidesTips") {
            runCameraTest { harness ->
                val camera = harness.open()

                harness.record(ScanAttemptOutcome.FAILED)
                harness.record(ScanAttemptOutcome.FAILED)

                camera.state.tipsVisible shouldBe true

                harness.record(ScanAttemptOutcome.IDENTIFIED)

                camera.state.tipsVisible shouldBe false
            }
        }

        test("testStory1_tryAgainHidesTipsUntilTheNextFailedScan") {
            runCameraTest { harness ->
                val camera = harness.open()
                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)
                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)
                camera.state.tipsVisible shouldBe true

                camera.dismissTips()

                camera.state.tipsVisible shouldBe false

                harness.record(ScanAttemptOutcome.OFFLINE)

                camera.state.tipsVisible shouldBe false

                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)

                camera.state.tipsVisible shouldBe true

                harness.record(ScanAttemptOutcome.IDENTIFIED)

                camera.state.tipsVisible shouldBe false

                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)

                camera.state.tipsVisible shouldBe false
            }
        }

        test("testStory1_offlineKeepsThePhotos") {
            runCameraTest { harness ->
                val camera = harness.open()
                camera.addPhoto(PHOTO_A)
                camera.addPhoto(PHOTO_B)

                harness.record(ScanAttemptOutcome.OFFLINE)

                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_B)
            }
        }

        listOf(
            ScanAttemptOutcome.IDENTIFIED,
            ScanAttemptOutcome.NO_PLANT_FOUND,
            ScanAttemptOutcome.FAILED,
        ).forEach { outcome ->
            test("testStory1_${outcome.name}ClearsThePhotos") {
                runCameraTest { harness ->
                    val camera = harness.open()
                    camera.addPhoto(PHOTO_A)
                    camera.addPhoto(PHOTO_B)

                    harness.record(outcome)

                    camera.state.photos.shouldBeEmpty()
                    camera.state.canIdentify shouldBe false
                }
            }
        }

        test("testStory1_tipsWaitingOutliveTheCameraUntilDismissed") {
            runCameraTest { harness ->
                val first = harness.open()
                harness.record(ScanAttemptOutcome.NO_PLANT_FOUND)
                harness.record(ScanAttemptOutcome.FAILED)
                first.close()

                val second = harness.open()

                second.state.tipsVisible shouldBe true

                second.dismissTips()
                second.close()

                val third = harness.open()

                third.state.tipsVisible shouldBe false
            }
        }
    })
