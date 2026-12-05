package lt.setkus.pliuskis.core.scan

enum class IdentificationProvider {
    PLANT_ID,

    PLANTNET,
}

@Suppress("LongParameterList")
data class ScanCandidate(
    val speciesId: String,
    val latinName: String,
    val commonName: String?,
    val otherCommonNames: List<String>,
    val score: Double,
    val gardenPlant: Boolean,
    val referencePhotos: List<String>,
)

sealed interface ScanResult {
    val scanId: String
    val provider: IdentificationProvider

    data class Identified(
        override val scanId: String,
        override val provider: IdentificationProvider,
        val reranked: Boolean,
        val candidates: List<ScanCandidate>,
    ) : ScanResult

    data class NoPlant(
        override val scanId: String,
        override val provider: IdentificationProvider,
    ) : ScanResult
}
