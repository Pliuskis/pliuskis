package lt.setkus.pliuskis.data.plants

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.plants.Plant

private const val PLANT_FORMAT_VERSION = 1

@Serializable
@Suppress("LongParameterList")
private class PlantJson(
    val version: Int,
    val id: String,
    val speciesId: String,
    val commonName: String? = null,
    val latinName: String,
    val basicCareOnly: Boolean,
    val nickname: String? = null,
    val room: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

private val plantJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

internal fun encodePlant(plant: Plant): ByteArray {
    val stored =
        PlantJson(
            version = PLANT_FORMAT_VERSION,
            id = plant.id,
            speciesId = plant.speciesId,
            commonName = plant.commonName,
            latinName = plant.latinName,
            basicCareOnly = plant.basicCareOnly,
            nickname = plant.nickname,
            room = plant.room,
            createdAtMillis = plant.createdAtMillis,
            updatedAtMillis = plant.updatedAtMillis,
        )
    return plantJson.encodeToString(PlantJson.serializer(), stored).encodeToByteArray()
}

internal fun decodePlant(bytes: ByteArray): Plant {
    val stored = plantJson.decodeFromString(PlantJson.serializer(), bytes.decodeToString())
    require(stored.version == PLANT_FORMAT_VERSION) { "Unknown plant format version ${stored.version}" }
    return Plant(
        id = stored.id,
        speciesId = stored.speciesId,
        commonName = stored.commonName,
        latinName = stored.latinName,
        basicCareOnly = stored.basicCareOnly,
        nickname = stored.nickname,
        room = stored.room,
        createdAtMillis = stored.createdAtMillis,
        updatedAtMillis = stored.updatedAtMillis,
    )
}
