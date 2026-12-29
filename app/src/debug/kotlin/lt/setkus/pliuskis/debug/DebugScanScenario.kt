package lt.setkus.pliuskis.debug

import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult

internal enum class DebugScanScenario(
    val extra: String,
) {
    CONFIDENT("confident"),
    LOW_CONFIDENCE("lowConfidence"),
    NO_PLANT("noPlant"),
    GARDEN_PLANT("gardenPlant"),
    QUEUED_OFFLINE("queuedOffline"),
    ERROR("error"),
    LIVE("live"),
    ;

    companion object {
        fun of(extra: String?): DebugScanScenario = entries.firstOrNull { it.extra == extra } ?: CONFIDENT
    }
}

internal class DebugScanRepository(
    private val scenario: DebugScanScenario,
) : ScanRepository {
    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        onPhotosSent()
        return DebugScanAnswers.answers[scenario] ?: throw failureOf(scenario)
    }

    private fun failureOf(scenario: DebugScanScenario): Exception =
        if (scenario == DebugScanScenario.QUEUED_OFFLINE) {
            ScanNetworkException()
        } else {
            IllegalStateException("Debug scan scenario $scenario has no answer")
        }
}

private object DebugScanAnswers {
    private const val SCAN_ID = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f"
    private const val CONFIDENT_SCORE = 0.92
    private const val MINI_MONSTERA_SCORE = 0.04
    private const val SPLIT_LEAF_SCORE = 0.02
    private const val PROBABLY_SCORE = 0.55
    private const val MINI_MONSTERA_LOW_SCORE = 0.30
    private const val SPLIT_LEAF_LOW_SCORE = 0.10
    private const val HYDRANGEA_SCORE = 0.88

    private val monstera =
        ScanCandidate(
            speciesId = "monstera-deliciosa",
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherCommonNames = listOf("Swiss cheese plant"),
            score = CONFIDENT_SCORE,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/m1.jpg"),
        )

    private val miniMonstera =
        ScanCandidate(
            speciesId = "rhaphidophora-tetrasperma",
            latinName = "Rhaphidophora tetrasperma",
            commonName = "Mini monstera",
            otherCommonNames = emptyList(),
            score = MINI_MONSTERA_SCORE,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/r1.jpg"),
        )

    private val splitLeaf =
        ScanCandidate(
            speciesId = "thaumatophyllum-bipinnatifidum",
            latinName = "Thaumatophyllum bipinnatifidum",
            commonName = "Split-leaf philodendron",
            otherCommonNames = emptyList(),
            score = SPLIT_LEAF_SCORE,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/t1.jpg"),
        )

    private val hydrangea =
        ScanCandidate(
            speciesId = "hydrangea-macrophylla",
            latinName = "Hydrangea macrophylla",
            commonName = "Hydrangea",
            otherCommonNames = emptyList(),
            score = HYDRANGEA_SCORE,
            gardenPlant = true,
            referencePhotos = listOf("https://example.invalid/h1.jpg"),
        )

    private fun identified(vararg candidates: ScanCandidate): ScanResult =
        ScanResult.Identified(
            scanId = SCAN_ID,
            provider = IdentificationProvider.PLANT_ID,
            reranked = false,
            candidates = candidates.toList(),
        )

    val answers: Map<DebugScanScenario, ScanResult> =
        mapOf(
            DebugScanScenario.CONFIDENT to identified(monstera, miniMonstera, splitLeaf),
            DebugScanScenario.LOW_CONFIDENCE to
                identified(
                    monstera.copy(score = PROBABLY_SCORE),
                    miniMonstera.copy(score = MINI_MONSTERA_LOW_SCORE),
                    splitLeaf.copy(score = SPLIT_LEAF_LOW_SCORE),
                ),
            DebugScanScenario.GARDEN_PLANT to identified(hydrangea),
            DebugScanScenario.NO_PLANT to
                ScanResult.NoPlant(scanId = SCAN_ID, provider = IdentificationProvider.PLANT_ID),
        )
}
