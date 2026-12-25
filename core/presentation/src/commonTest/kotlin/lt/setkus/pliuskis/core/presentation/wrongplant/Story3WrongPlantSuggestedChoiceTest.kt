package lt.setkus.pliuskis.core.presentation.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget

private val MONSTERA =
    CareCardTarget(
        speciesId = "monstera-deliciosa",
        commonName = null,
        latinName = "Monstera deliciosa",
        basicCareOnly = false,
    )

class Story3WrongPlantSuggestedChoiceTest :
    FunSpec({
        test("testStory3_choosingTheSuggestedPlantAfterASentCorrectionResetsTheCorrectionStatusAndSendsNothingMore") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())

                viewModel.reportCorrection(POTHOS)
                harness.settle()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "SENT")

                viewModel.reportCorrection(MONSTERA)
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
                harness.sender.reports.size shouldBe 1
            }
        }

        test("testStory3_choosingTheSuggestedPlantAfterAFailedCorrectionResetsTheCorrectionStatus") {
            runReportTest { harness ->
                val viewModel = harness.scanned(confidentReportFixture())
                harness.sender.onSend = { error("offline") }

                viewModel.reportCorrection(POTHOS)
                harness.settle()
                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "FAILED")

                viewModel.reportCorrection(MONSTERA)
                harness.settle()

                viewModel.shouldShowReport(keepPhotos = false, report = "IDLE", correction = "IDLE")
            }
        }
    })
