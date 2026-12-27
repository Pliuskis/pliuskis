package lt.setkus.pliuskis.core.presentation.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.presentation.scan.MONSTERA
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.ScanResult

class Story2WrongPlantReportFreshStateTest :
    FunSpec({
        test("testStory2_confidentResultCarriesScanIdAndProviderWithAFreshReportState") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())

                val identified = viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
                identified.scanId shouldBe "scan-confident"
                identified.provider shouldBe IdentificationProvider.PLANT_ID
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_lowConfidenceResultCarriesTheScanId") {
            runReportTest { harness ->
                val viewModel = harness.scanned(lowConfidenceReportFixture(), listOf(PHOTO_1))

                val low = viewModel.state.value.shouldBeInstanceOf<ScanState.LowConfidence>()
                low.scanId shouldBe "scan-low"
                low.provider shouldBe IdentificationProvider.PLANT_ID
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_aKeptScansReadyAnswerOpensWithItsScanIdAndAFreshReportState") {
            runReportTest { harness ->
                val kept = harness.keptScans.add(listOf(PHOTO_1), 1_000)
                val answer =
                    ScanResult.Identified(
                        scanId = "scan-kept",
                        provider = IdentificationProvider.PLANT_ID,
                        reranked = false,
                        candidates = listOf(MONSTERA),
                    )
                harness.keptScans.markReady(kept.id, KeptScanOutcome.Answer(answer))

                val viewModel = harness.viewModel()
                viewModel.openReady(kept.id)
                harness.settle()

                val identified = viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
                identified.scanId shouldBe "scan-kept"
                identified.provider shouldBe IdentificationProvider.PLANT_ID
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }

        test("testStory2_retakeAndANewConfidentScanStartTheReportAgainUnticked") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                harness.settle()
                viewModel.shouldShowReport(keepPhotos = true, report = "SENT", correction = "IDLE")

                viewModel.retake()
                harness.settle()
                viewModel.scan(listOf(PHOTO_1, PHOTO_2))
                harness.settle()

                viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }
    })
