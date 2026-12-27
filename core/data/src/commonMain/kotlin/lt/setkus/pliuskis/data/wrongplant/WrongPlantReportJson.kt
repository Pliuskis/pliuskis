package lt.setkus.pliuskis.data.wrongplant

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.wrongplant.ReportedPlant
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.data.scan.PhotoJson
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalSerializationApi::class)
internal val wrongPlantJson =
    Json {
        explicitNulls = true
        encodeDefaults = true
    }

@Serializable
internal class ReportedPlantJson(
    val speciesId: String,
    val latinName: String,
)

@Serializable
internal class WrongPlantReportJson(
    val scanId: String,
    val provider: String,
    val suggestions: List<ReportedPlantJson>,
    val correction: ReportedPlantJson?,
    val keepPhotos: Boolean,
    val photos: List<PhotoJson>,
)

@OptIn(ExperimentalEncodingApi::class)
internal fun WrongPlantReport.toJson(): WrongPlantReportJson =
    WrongPlantReportJson(
        scanId = scanId,
        provider =
            when (provider) {
                IdentificationProvider.PLANT_ID -> "plant_id"
                IdentificationProvider.PLANTNET -> "plantnet"
            },
        suggestions = suggestions.map { it.toJson() },
        correction = correction?.toJson(),
        keepPhotos = keepPhotos,
        photos = photos.map { PhotoJson(Base64.encode(it)) },
    )

private fun ReportedPlant.toJson() = ReportedPlantJson(speciesId, latinName)
