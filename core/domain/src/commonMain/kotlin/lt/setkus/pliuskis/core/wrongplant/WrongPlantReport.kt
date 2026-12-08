package lt.setkus.pliuskis.core.wrongplant

import lt.setkus.pliuskis.core.scan.IdentificationProvider

class ReportedPlant(
    val speciesId: String,
    val latinName: String,
) {
    override fun equals(other: Any?): Boolean =
        other is ReportedPlant && speciesId == other.speciesId && latinName == other.latinName

    override fun hashCode(): Int = 31 * speciesId.hashCode() + latinName.hashCode()
}

class WrongPlantReport(
    val scanId: String,
    val provider: IdentificationProvider,
    val suggestions: List<ReportedPlant>,
    val correction: ReportedPlant?,
    val keepPhotos: Boolean,
    val photos: List<ByteArray>,
)
