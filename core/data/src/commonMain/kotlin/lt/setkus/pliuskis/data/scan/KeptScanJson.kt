package lt.setkus.pliuskis.data.scan

import kotlinx.serialization.Serializable
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanResult
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable
internal class KeptScanJson(
    val id: String,
    val keptAtMillis: Long,
    val photos: List<String>,
    val outcome: KeptOutcomeJson? = null,
)

@Serializable
internal class KeptOutcomeJson(
    val failure: KeptScanFailure? = null,
    val answer: KeptAnswerJson? = null,
)

@Serializable
internal class KeptAnswerJson(
    val scanId: String,
    val provider: IdentificationProvider,
    val identified: Boolean,
    val reranked: Boolean = false,
    val candidates: List<CandidateJson> = emptyList(),
)

@OptIn(ExperimentalEncodingApi::class)
internal fun KeptScan.toJson(): KeptScanJson =
    KeptScanJson(
        id = id,
        keptAtMillis = keptAtMillis,
        photos = photos.map { Base64.encode(it) },
        outcome = (state as? KeptScanState.Ready)?.outcome?.toJson(),
    )

@OptIn(ExperimentalEncodingApi::class)
internal fun KeptScanJson.toKeptScan(): KeptScan =
    KeptScan(
        id = id,
        photos = photos.map { Base64.decode(it) },
        keptAtMillis = keptAtMillis,
        state = outcome?.let { KeptScanState.Ready(it.toOutcome()) } ?: KeptScanState.Waiting,
    )

private fun KeptScanOutcome.toJson(): KeptOutcomeJson =
    when (this) {
        is KeptScanOutcome.Failure -> KeptOutcomeJson(failure = reason)
        is KeptScanOutcome.Answer -> KeptOutcomeJson(answer = result.toJson())
    }

private fun KeptOutcomeJson.toOutcome(): KeptScanOutcome {
    val reason = failure
    val result = answer?.toScanResult()
    return when {
        result != null -> KeptScanOutcome.Answer(result)
        reason != null -> KeptScanOutcome.Failure(reason)
        else -> error("A ready kept scan has neither an answer nor a failure")
    }
}

private fun ScanResult.toJson(): KeptAnswerJson =
    when (this) {
        is ScanResult.Identified ->
            KeptAnswerJson(
                scanId = scanId,
                provider = provider,
                identified = true,
                reranked = reranked,
                candidates = candidates.map { it.toJson() },
            )
        is ScanResult.NoPlant -> KeptAnswerJson(scanId = scanId, provider = provider, identified = false)
    }

private fun KeptAnswerJson.toScanResult(): ScanResult =
    if (identified) {
        ScanResult.Identified(
            scanId = scanId,
            provider = provider,
            reranked = reranked,
            candidates = candidates.map(CandidateJson::toScanCandidate),
        )
    } else {
        ScanResult.NoPlant(scanId = scanId, provider = provider)
    }

private fun ScanCandidate.toJson(): CandidateJson =
    CandidateJson(
        speciesId = speciesId,
        latinName = latinName,
        commonName = commonName,
        otherCommonNames = otherCommonNames,
        score = score,
        gardenPlant = gardenPlant,
        referencePhotos = referencePhotos,
    )
