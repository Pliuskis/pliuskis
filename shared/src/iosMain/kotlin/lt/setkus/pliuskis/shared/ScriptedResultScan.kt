package lt.setkus.pliuskis.shared

import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase

private const val SURE = 0.92
private const val PROBABLY = 0.55
private const val NOT_SURE = 0.30
private const val UNLIKELY = 0.10
private const val GARDEN = 0.88

class ScriptedResultScan(
    scenario: String,
    failingReport: Boolean,
) {
    private val reportSender = ScriptedReportSender(failingReport)

    val viewModel: ScanViewModel =
        newScanViewModel(
            identifyPlant = IdentifyPlantUseCase(AnsweringScans(answerFor(scenario))),
            scanAttempts = scanAttempts(),
            keptScans = InMemoryKeptScans(),
            connectivity = OnlineScans,
            clock = { 0L },
            sendWrongPlantReport = SendWrongPlantReportUseCase(reportSender),
            checkingCareMillis = 0L,
        )

    val reportCount: Int get() = reportSender.reports.size

    val lastReportKeepPhotos: Boolean get() = reportSender.reports.lastOrNull()?.keepPhotos ?: false

    val lastReportPhotoCount: Int get() =
        reportSender.reports
            .lastOrNull()
            ?.photos
            ?.size ?: 0

    val lastReportCorrection: String get() =
        reportSender.reports
            .lastOrNull()
            ?.correction
            ?.speciesId
            .orEmpty()

    fun start(photos: List<ByteArray>) {
        viewModel.scan(photos)
    }
}

private class AnsweringScans(
    private val result: ScanResult,
) : ScanRepository {
    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        onPhotosSent()
        return result
    }
}

private fun answerFor(scenario: String): ScanResult =
    when (scenario) {
        "scanLowConfidence" ->
            ScanResult.Identified(
                "scan-low",
                IdentificationProvider.PLANT_ID,
                false,
                listOf(
                    candidate(MONSTERA, PROBABLY),
                    candidate(MINI_MONSTERA, NOT_SURE),
                    candidate(SPLIT_LEAF, UNLIKELY),
                ),
            )
        "scanGardenPlant" ->
            ScanResult.Identified(
                "scan-garden",
                IdentificationProvider.PLANT_ID,
                false,
                listOf(candidate(HYDRANGEA, GARDEN, gardenPlant = true)),
            )
        "scanNoPlant" -> ScanResult.NoPlant("scan-none", IdentificationProvider.PLANT_ID)
        else ->
            ScanResult.Identified(
                "scan-confident",
                IdentificationProvider.PLANT_ID,
                false,
                listOf(candidate(MONSTERA, SURE)),
            )
    }

private class Species(
    val id: String,
    val latin: String,
    val common: String,
    val others: List<String>,
)

private val MONSTERA = Species("monstera-deliciosa", "Monstera deliciosa", "Monstera", listOf("Swiss cheese plant"))
private val MINI_MONSTERA = Species("rhaphidophora-tetrasperma", "Rhaphidophora tetrasperma", "Mini monstera", listOf())
private val SPLIT_LEAF =
    Species(
        "thaumatophyllum-bipinnatifidum",
        "Thaumatophyllum bipinnatifidum",
        "Split-leaf philodendron",
        listOf(),
    )
private val HYDRANGEA = Species("hydrangea-macrophylla", "Hydrangea macrophylla", "Hydrangea", listOf())

private fun candidate(
    species: Species,
    score: Double,
    gardenPlant: Boolean = false,
) = ScanCandidate(
    speciesId = species.id,
    latinName = species.latin,
    commonName = species.common,
    otherCommonNames = species.others,
    score = score,
    gardenPlant = gardenPlant,
    referencePhotos = listOf("https://example.invalid/${species.id}.jpg"),
)
