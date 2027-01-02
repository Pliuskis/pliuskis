package lt.setkus.pliuskis.core.plants

data class NewPlant(
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val basicCareOnly: Boolean,
    val nickname: String? = null,
    val room: String? = null,
    val photo: ByteArray? = null,
)

data class Plant(
    val id: String,
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val basicCareOnly: Boolean,
    val nickname: String?,
    val room: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val place: PlantPlace = PlantPlace(),
)
