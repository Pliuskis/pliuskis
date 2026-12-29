package lt.setkus.pliuskis.core.presentation.wrongplant

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.contents
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.ReportedPlant

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

private val POTHOS_PLANT = ReportedPlant("epipremnum-aureum", "Epipremnum aureum")

private fun target(
    speciesId: String,
    latinName: String,
) = CareCardTarget(speciesId = speciesId, commonName = null, latinName = latinName, basicCareOnly = false)

class Story2WrongPlantReportCorrectionTest :
    FunSpec({
        test("testStory2_correctionGoesSendingSentLeavesTheSheetReportIdleAndSendsTheChosenPlant") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                val gate = CompletableDeferred<Unit>()
                harness.sender.onSend = { gate.await() }

                viewModel.wrongPlantReport.map { "${it.report.name}/${it.correction.name}" }.test {
                    awaitItem() shouldBe "IDLE/IDLE"
                    viewModel.reportCorrection(POTHOS)
                    harness.settle()
                    awaitItem() shouldBe "IDLE/SENDING"
                    gate.complete(Unit)
                    harness.settle()
                    awaitItem() shouldBe "IDLE/SENT"
                    cancelAndIgnoreRemainingEvents()
                }

                val report = harness.sender.reports.single()
                report.scanId shouldBe "scan-confident"
                report.correction shouldBe POTHOS_PLANT
                report.keepPhotos shouldBe false
                report.photos.shouldBeEmpty()
            }
        }

        test("testStory2_failedCorrectionEndsFailed") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                harness.sender.onSend = { error("offline") }

                viewModel.reportCorrection(POTHOS)
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "FAILED")
            }
        }

        test("testStory2_choosingTheConfidentPlantOrALowConfidenceOptionIsNotACorrection") {
            runReportTest { harness ->
                val confident = harness.scanned(confidentReportFixture())

                confident.reportCorrection(target("monstera-deliciosa", "Monstera deliciosa"))
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                confident.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")

                val low = harness.scanned(lowConfidenceReportFixture(), listOf(PHOTO_1))
                low.reportCorrection(target("rhaphidophora-tetrasperma", "Rhaphidophora tetrasperma"))
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                low.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_noPlantFoundSendsNothing") {
            runReportTest { harness ->
                val viewModel = harness.scanned(noPlantReportFixture())

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_capturingSendsNothing") {
            runReportTest { harness ->
                val viewModel = harness.viewModel()

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_analysingSendsNothing") {
            runReportTest { harness ->
                harness.repository.onIdentify = { CompletableDeferred<ScanResult>().await() }
                val viewModel = harness.viewModel()
                viewModel.scan(PHOTOS)
                harness.runCurrent()

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.runCurrent()

                harness.sender.reports.shouldBeEmpty()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_keptScanSendsNothing") {
            runReportTest(online = false) { harness ->
                val viewModel = harness.viewModel()
                viewModel.scan(PHOTOS)
                harness.settle()

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_errorSendsNothing") {
            runReportTest { harness ->
                harness.repository.onIdentify = { error("down") }
                val viewModel = harness.viewModel()
                viewModel.scan(PHOTOS)
                harness.settle()

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.settle()

                harness.sender.reports.shouldBeEmpty()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_correctionAfterASentReportKeepsTheBoxChoiceAndLeavesTheReportSent") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                harness.settle()

                viewModel.reportCorrection(POTHOS)
                harness.settle()

                harness.sender.reports.size shouldBe 2
                val second = harness.sender.reports[1]
                second.correction shouldBe POTHOS_PLANT
                second.keepPhotos shouldBe true
                second.photos.contents() shouldBe PHOTOS.contents()
                viewModel.shouldShowReport(keepPhotos = true, report = "SENT", correction = "SENT")
            }
        }

        test("testStory2_aCorrectionWaitsForTheRunningReportSend") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                harness.sender.onSend = { report -> if (report.correction == null) delay(1_000) }

                viewModel.sendWrongPlantReport()
                viewModel.reportCorrection(POTHOS)
                harness.runCurrent()

                harness.sender.reports.size shouldBe 1

                harness.settle()

                harness.sender.reports.size shouldBe 2
                harness.sender.reports[0].correction shouldBe null
                harness.sender.reports[1].correction shouldBe POTHOS_PLANT
                harness.sender.events shouldBe listOf("start:1", "end:1", "start:2", "end:2")
            }
        }
    })
