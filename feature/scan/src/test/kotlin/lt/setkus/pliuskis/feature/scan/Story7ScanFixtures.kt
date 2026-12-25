package lt.setkus.pliuskis.feature.scan

import lt.setkus.pliuskis.core.presentation.scan.ConfidenceBand
import lt.setkus.pliuskis.core.presentation.scan.KeptVariant
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanOption
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanSteps
import lt.setkus.pliuskis.core.presentation.scan.StepStatus
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanCandidate
import java.util.Base64

internal object Story7ScanFixtures {
    private const val GREEN_PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAIAAABLbSncAAAAEUlEQVR4nGOw6bHBihiGlgQAZj9BAfiTeIYAAAAASUVORK5CYII="

    val userPhoto: ByteArray = Base64.getDecoder().decode(GREEN_PNG_BASE64)

    val photos: List<ByteArray> = listOf(userPhoto)

    val monstera =
        ScanCandidate(
            speciesId = "monstera-deliciosa",
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherCommonNames = listOf("Swiss cheese plant"),
            score = 0.92,
            gardenPlant = false,
            referencePhotos =
                listOf(
                    "https://example.invalid/m1.jpg",
                    "https://example.invalid/m2.jpg",
                    "https://example.invalid/m3.jpg",
                ),
        )

    val miniMonstera =
        ScanCandidate(
            speciesId = "rhaphidophora-tetrasperma",
            latinName = "Rhaphidophora tetrasperma",
            commonName = "Mini monstera",
            otherCommonNames = emptyList(),
            score = 0.04,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/r1.jpg"),
        )

    val splitLeaf =
        ScanCandidate(
            speciesId = "thaumatophyllum-bipinnatifidum",
            latinName = "Thaumatophyllum bipinnatifidum",
            commonName = "Split-leaf philodendron",
            otherCommonNames = emptyList(),
            score = 0.02,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/t1.jpg"),
        )

    val hydrangea =
        ScanCandidate(
            speciesId = "hydrangea-macrophylla",
            latinName = "Hydrangea macrophylla",
            commonName = "Hydrangea",
            otherCommonNames = emptyList(),
            score = 0.88,
            gardenPlant = true,
            referencePhotos = listOf("https://example.invalid/h1.jpg"),
        )

    fun confident(): ScanState =
        ScanState.Identified(
            photos = photos,
            userPhoto = userPhoto,
            candidate = monstera,
            band = ConfidenceBand.VERY_LIKELY,
            gardenPlant = false,
            scanId = "scan-confident",
            provider = IdentificationProvider.PLANT_ID,
        )

    fun lowConfidence(): ScanState =
        ScanState.LowConfidence(
            photos = photos,
            userPhoto = userPhoto,
            options =
                listOf(
                    ScanOption(monstera.copy(score = 0.55), ConfidenceBand.PROBABLY),
                    ScanOption(miniMonstera.copy(score = 0.30), ConfidenceBand.NOT_SURE),
                    ScanOption(splitLeaf.copy(score = 0.10), ConfidenceBand.NOT_SURE),
                ),
            scanId = "scan-low",
            provider = IdentificationProvider.PLANT_ID,
        )

    fun gardenPlant(): ScanState =
        ScanState.Identified(
            photos = photos,
            userPhoto = userPhoto,
            candidate = hydrangea,
            band = ConfidenceBand.VERY_LIKELY,
            gardenPlant = true,
            scanId = "scan-garden",
            provider = IdentificationProvider.PLANT_ID,
        )

    fun noPlant(): ScanState = ScanState.NoPlantFound(photos = photos, userPhoto = userPhoto)

    fun identifying(): ScanState =
        ScanState.Analysing(
            photos = photos,
            steps = ScanSteps(StepStatus.ACTIVE, StepStatus.WAITING, StepStatus.WAITING),
            slow = false,
        )

    fun queuedOffline(): ScanState = ScanState.Kept(KeptVariant.OFFLINE, photos.size, userPhoto)

    fun error(reason: ScanError): ScanState = ScanState.Error(photos = photos, reason = reason)
}
