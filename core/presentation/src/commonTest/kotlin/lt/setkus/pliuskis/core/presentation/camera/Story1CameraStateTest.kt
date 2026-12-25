package lt.setkus.pliuskis.core.presentation.camera

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class Story1CameraStateTest :
    FunSpec({

        test("testStory1_newCameraStartsWithWholePlantGuideNoPhotosFlashOffAndNoIdentifyOrTips") {
            runCameraTest { harness ->
                val camera = harness.open()

                val state = camera.state
                state.guide shouldBe GuideMode.WHOLE_PLANT
                state.photos.shouldBeEmpty()
                state.capacity shouldBe 3
                state.canAddPhoto shouldBe true
                state.flash shouldBe FlashMode.OFF
                state.canIdentify shouldBe false
                state.tipsVisible shouldBe false
            }
        }

        test("testStory1_switchingGuideKeepsPhotosAndFlash") {
            runCameraTest { harness ->
                val camera = harness.open()
                camera.addPhoto(PHOTO_A)
                camera.toggleFlash()

                camera.selectGuide(GuideMode.LEAF)

                camera.state.guide shouldBe GuideMode.LEAF
                camera.photos shouldContainExactly contentsOf(PHOTO_A)
                camera.state.flash shouldBe FlashMode.ON

                camera.selectGuide(GuideMode.WHOLE_PLANT)

                camera.state.guide shouldBe GuideMode.WHOLE_PLANT
                camera.photos shouldContainExactly contentsOf(PHOTO_A)
                camera.state.flash shouldBe FlashMode.ON
            }
        }

        test("testStory1_threePhotosFillTheCameraAndAFourthIsIgnored") {
            runCameraTest { harness ->
                val camera = harness.open()

                camera.addPhoto(PHOTO_A)
                camera.addPhoto(PHOTO_B)
                camera.addPhoto(PHOTO_C)

                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_B, PHOTO_C)
                camera.state.canAddPhoto shouldBe false

                camera.addPhoto(PHOTO_D)

                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_B, PHOTO_C)
                camera.state.canAddPhoto shouldBe false
            }
        }

        test("testStory1_removingPhotosKeepsTheOrderIgnoresMissingPositionsAndEmptiesIdentify") {
            runCameraTest { harness ->
                val camera = harness.open()
                camera.addPhoto(PHOTO_A)
                camera.addPhoto(PHOTO_B)
                camera.addPhoto(PHOTO_C)

                camera.removePhoto(2)

                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_C)
                camera.state.canAddPhoto shouldBe true

                camera.removePhoto(5)

                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_C)

                camera.removePhoto(1)

                camera.photos shouldContainExactly contentsOf(PHOTO_C)

                camera.removePhoto(1)

                camera.state.photos.shouldBeEmpty()
                camera.state.canIdentify shouldBe false
                camera.state.canAddPhoto shouldBe true
            }
        }

        test("testStory1_cameraOpenedWithStartingPhotoHoldsItFirstAndTakesTwoMore") {
            runCameraTest { harness ->
                val camera = harness.open(startingPhoto = PHOTO_S)

                camera.photos shouldContainExactly contentsOf(PHOTO_S)
                camera.state.canIdentify shouldBe true

                camera.addPhoto(PHOTO_A)
                camera.addPhoto(PHOTO_B)

                camera.photos shouldContainExactly contentsOf(PHOTO_S, PHOTO_A, PHOTO_B)
                camera.state.canAddPhoto shouldBe false

                camera.addPhoto(PHOTO_C)

                camera.photos shouldContainExactly contentsOf(PHOTO_S, PHOTO_A, PHOTO_B)
            }
        }

        test("testStory1_flashTogglesOnThenOffWithoutChangingPhotos") {
            runCameraTest { harness ->
                val camera = harness.open()
                camera.addPhoto(PHOTO_A)

                camera.toggleFlash()

                camera.state.flash shouldBe FlashMode.ON
                camera.photos shouldContainExactly contentsOf(PHOTO_A)

                camera.toggleFlash()

                camera.state.flash shouldBe FlashMode.OFF
                camera.photos shouldContainExactly contentsOf(PHOTO_A)
            }
        }

        test("testStory1_identifyWithNoPhotosHandsOverNothing") {
            runCameraTest { harness ->
                val camera = harness.open()
                val handoff = RecordingIdentifyHandoff()

                camera.identify(handoff)

                handoff.handedOver.shouldBeEmpty()
            }
        }

        test("testStory1_identifyHandsOverThePhotosInOrderOncePerTapAndKeepsThem") {
            runCameraTest { harness ->
                val camera = harness.open()
                val handoff = RecordingIdentifyHandoff()
                camera.addPhoto(PHOTO_A)
                camera.addPhoto(PHOTO_C)
                camera.state.canIdentify shouldBe true

                camera.identify(handoff)

                handoff.handedOver shouldContainExactly listOf(contentsOf(PHOTO_A, PHOTO_C))
                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_C)

                camera.identify(handoff)

                handoff.handedOver shouldContainExactly
                    listOf(
                        contentsOf(PHOTO_A, PHOTO_C),
                        contentsOf(PHOTO_A, PHOTO_C),
                    )
                camera.photos shouldContainExactly contentsOf(PHOTO_A, PHOTO_C)
            }
        }
    })
