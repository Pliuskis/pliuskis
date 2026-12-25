package lt.setkus.pliuskis.data.scan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanResult

private const val OUTCOME_IDENTIFIED = "identified"
private const val OUTCOME_NO_PLANT = "no_plant"
private const val PROVIDER_PLANT_ID = "plant_id"
private const val PROVIDER_PLANTNET = "plantnet"

internal val scanJson = Json { ignoreUnknownKeys = true }

@Serializable
internal class ScanRequestJson(
    val photos: List<PhotoJson>,
)

@Serializable
internal class PhotoJson(
    val data: String,
)

@Serializable
internal class ScanResponseJson(
    val scanId: String,
    val outcome: String,
    val provider: String,
    val reranked: Boolean = false,
    val candidates: List<CandidateJson> = emptyList(),
) {
    fun toScanResult(): ScanResult {
        val identificationProvider =
            when (provider) {
                PROVIDER_PLANT_ID -> IdentificationProvider.PLANT_ID
                PROVIDER_PLANTNET -> IdentificationProvider.PLANTNET
                else -> error("The scan API named an unknown provider '$provider'")
            }
        return when (outcome) {
            OUTCOME_IDENTIFIED ->
                ScanResult.Identified(
                    scanId = scanId,
                    provider = identificationProvider,
                    reranked = reranked,
                    candidates = candidates.map(CandidateJson::toScanCandidate),
                )
            OUTCOME_NO_PLANT -> ScanResult.NoPlant(scanId = scanId, provider = identificationProvider)
            else -> error("The scan API answered an unknown outcome '$outcome'")
        }
    }
}

@Serializable
@Suppress("LongParameterList")
internal class CandidateJson(
    val speciesId: String,
    val latinName: String,
    val commonName: String? = null,
    val otherCommonNames: List<String> = emptyList(),
    val score: Double,
    val gardenPlant: Boolean = false,
    val referencePhotos: List<String> = emptyList(),
) {
    fun toScanCandidate(): ScanCandidate =
        ScanCandidate(
            speciesId = speciesId,
            latinName = latinName,
            commonName = commonName,
            otherCommonNames = otherCommonNames,
            score = score,
            gardenPlant = gardenPlant,
            referencePhotos = referencePhotos,
        )
}

@Serializable
internal class ChallengeJson(
    val challenge: String,
)

@Serializable
internal class AttestRequestJson(
    val keyId: String,
    val challenge: String,
    val attestation: String,
)
