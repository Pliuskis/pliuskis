package lt.setkus.pliuskis.core.presentation.wrongplant

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.map
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.contents
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.wrongplant.ReportedPlant

class Story2WrongPlantReportSendTest :
    FunSpec({
        test("testStory2_sendingFromAConfidentResultGoesIdleSendingSentAndSendsOneReportWithoutCorrectionOrPhotos") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                val gate = CompletableDeferred<Unit>()
                harness.sender.onSend = { gate.await() }

                viewModel.wrongPlantReport.map { it.report.name }.test {
                    awaitItem() shouldBe "IDLE"
                    viewModel.sendWrongPlantReport()
                    harness.settle()
                    awaitItem() shouldBe "SENDING"
                    gate.complete(Unit)
                    harness.settle()
                    awaitItem() shouldBe "SENT"
                    cancelAndIgnoreRemainingEvents()
                }

                harness.sender.reports.size shouldBe 1
                val report = harness.sender.reports.single()
                report.scanId shouldBe "scan-confident"
                report.provider shouldBe IdentificationProvider.PLANT_ID
                report.suggestions shouldBe listOf(ReportedPlant("monstera-deliciosa", "Monstera deliciosa"))
                report.correction shouldBe null
                report.keepPhotos shouldBe false
                report.photos.shouldBeEmpty()
            }
        }

        test("testStory2_tickedBoxSendsBothPhotosInOrder") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())

                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                harness.settle()

                val report = harness.sender.reports.single()
                report.keepPhotos shouldBe true
                report.photos.contents() shouldBe listOf(PHOTO_1, PHOTO_2).contents()
            }
        }

        test("testStory2_tickedThenUntickedBoxSendsNoPhotos") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())

                viewModel.setKeepPhotos(true)
                viewModel.setKeepPhotos(false)
                viewModel.sendWrongPlantReport()
                harness.settle()

                val report = harness.sender.reports.single()
                report.keepPhotos shouldBe false
                report.photos.shouldBeEmpty()
            }
        }

        test("testStory2_lowConfidenceReportSuggestsTheThreeOptionsInOrder") {
            runReportTest { harness ->
                val viewModel = harness.scanned(lowConfidenceReportFixture(), listOf(PHOTO_1))

                viewModel.sendWrongPlantReport()
                harness.settle()

                val report = harness.sender.reports.single()
                report.scanId shouldBe "scan-low"
                report.suggestions shouldBe
                    listOf(
                        ReportedPlant("monstera-deliciosa", "Monstera deliciosa"),
                        ReportedPlant("rhaphidophora-tetrasperma", "Rhaphidophora tetrasperma"),
                        ReportedPlant("thaumatophyllum-bipinnatifidum", "Thaumatophyllum bipinnatifidum"),
                    )
            }
        }

        test("testStory2_failedSendKeepsTheChoiceAndAnotherSendThenSucceeds") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                harness.sender.onSend = { error("offline") }

                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = true, report = "FAILED", correction = "IDLE")

                harness.sender.onSend = {}
                viewModel.sendWrongPlantReport()
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = true, report = "SENT", correction = "IDLE")
                harness.sender.reports.size shouldBe 2
            }
        }

        test("testStory2_whileSendingAnotherSendAndUntickingChangeNothing") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                val gate = CompletableDeferred<Unit>()
                harness.sender.onSend = { gate.await() }

                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                harness.settle()
                viewModel.shouldShowReport(keepPhotos = true, report = "SENDING", correction = "IDLE")

                viewModel.sendWrongPlantReport()
                viewModel.setKeepPhotos(false)
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = true, report = "SENDING", correction = "IDLE")
                gate.complete(Unit)
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = true, report = "SENT", correction = "IDLE")
                harness.sender.reports.size shouldBe 1
                harness.sender.reports
                    .single()
                    .keepPhotos shouldBe true
            }
        }
    })
